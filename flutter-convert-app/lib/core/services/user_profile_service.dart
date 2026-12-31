import 'package:cloud_firestore/cloud_firestore.dart';
import 'package:firebase_auth/firebase_auth.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';

import '../config/academic_functions_client.dart';
import '../config/firebase_config.dart';
import '../models/academic_enums.dart';
import '../models/roster_and_audit_models.dart';
import '../models/user_profile.dart';

class UserProfileService {
  UserProfileService(this._db, this._auth, this._functions);

  final FirebaseFirestore _db;
  final FirebaseAuth _auth;
  final AcademicFunctionsClient _functions;

  Stream<UserProfile?> observeCurrentUserProfile() {
    final user = _auth.currentUser;
    if (user == null) return Stream.value(null);
    return _db.collection('users').doc(user.uid).snapshots().map((snap) {
      if (!snap.exists || snap.data() == null) return null;
      return UserProfile.fromMap(snap.id, snap.data()!);
    });
  }

  Future<void> tryBootstrapSystemAdminIfEligible() async {
    final user = _auth.currentUser;
    if (user == null) return;
    final email = (user.email ?? '').trim().toLowerCase();
    if (email != FirebaseConfig.bootstrappedAdminEmail.toLowerCase()) return;
    final result = await _functions.bootstrapSystemAdmin();
    if (result is FunctionsCallSuccess) {
      await user.getIdToken(true);
    }
  }

  Future<void> updateDisplayNameAndNotifications({
    required String uid,
    required String displayName,
    required bool notificationsEnabled,
  }) async {
    await _db.collection('users').doc(uid).update({
      'displayName': displayName.trim(),
      'notificationsEnabled': notificationsEnabled,
      'updatedAt': FieldValue.serverTimestamp(),
    });
  }

  Future<void> submitAffiliationChangeRequest({
    required UserProfile currentProfile,
    required String requestedStudentNumber,
    required String requestedCollegeId,
    required String requestedDepartmentId,
    required String requestedMajorId,
    required String requestedGroupId,
    required AcademicYear requestedAcademicYear,
    required String reason,
  }) async {
    await _db.collection('affiliation_change_requests').add({
      'uid': currentProfile.uid,
      'studentName': currentProfile.displayName,
      'currentStudentNumber': currentProfile.studentNumber,
      'currentDepartmentId': currentProfile.departmentId,
      'requestedStudentNumber': requestedStudentNumber.trim(),
      'requestedCollegeId': requestedCollegeId,
      'requestedDepartmentId': requestedDepartmentId,
      'requestedMajorId': requestedMajorId,
      'requestedGroupId': requestedGroupId,
      'requestedAcademicYear': requestedAcademicYear.raw,
      'reason': reason.trim(),
      'status': AffiliationRequestStatus.pending.raw,
      'reviewedByUid': '',
      'reviewNote': '',
      'createdAt': FieldValue.serverTimestamp(),
      'updatedAt': FieldValue.serverTimestamp(),
    });
  }

  Future<void> assignAcademicRole({
    required String actorUid,
    required String targetUid,
    required UserRole role,
    required VerificationStatus verificationStatus,
    required List<String> assignedDepartmentIds,
    required List<String> assignedCourseCodes,
    required bool canManageDepartmentHeads,
    required bool canApproveStudents,
    required bool canManageContentAndSchedules,
    required int delegationExpiresAtMillis,
  }) async {
    final res = await _functions.assignAcademicRole(
      targetUid: targetUid,
      role: role,
      verificationStatus: verificationStatus,
      assignedDepartmentIds: assignedDepartmentIds,
      assignedCourseCodes: assignedCourseCodes,
      canManageDepartmentHeads: canManageDepartmentHeads,
      canApproveStudents: canApproveStudents,
      canManageContentAndSchedules: canManageContentAndSchedules,
      delegationExpiresAtMillis: delegationExpiresAtMillis,
    );
    if (res is FunctionsCallSuccess) return;
    if (res is FunctionsCallFailure) throw res.error;

    // Safe fallback when Cloud Functions are not yet deployed (enforced by firestore.rules)
    final batch = _db.batch();
    final staffRef = _db.collection('staff_roles').doc(targetUid);
    if (role == UserRole.departmentHead ||
        role == UserRole.dean ||
        role == UserRole.facultyMember) {
      batch.set(staffRef, {
        'uid': targetUid,
        'role': role.raw,
        'assignedDepartmentIds': assignedDepartmentIds,
        'assignedCourseCodes':
            role == UserRole.facultyMember ? assignedCourseCodes : <String>[],
        'canManageDepartmentHeads':
            role == UserRole.dean && canManageDepartmentHeads,
        'canApproveStudents': role == UserRole.dean && canApproveStudents,
        'canManageContentAndSchedules':
            role == UserRole.dean && canManageContentAndSchedules,
        'delegationExpiresAt': delegationExpiresAtMillis > 0
            ? Timestamp.fromMillisecondsSinceEpoch(delegationExpiresAtMillis)
            : null,
        'active': true,
        'assignedByUid': actorUid,
        'updatedAt': FieldValue.serverTimestamp(),
      });
    } else {
      batch.delete(staffRef);
    }

    batch.update(_db.collection('users').doc(targetUid), {
      'role': role.raw,
      'verificationStatus': verificationStatus.raw,
      'assignedDepartmentIds':
          role == UserRole.student ? <String>[] : assignedDepartmentIds,
      'assignedCourseCodes':
          role == UserRole.facultyMember ? assignedCourseCodes : <String>[],
      'canManageDepartmentHeads':
          role == UserRole.dean && canManageDepartmentHeads,
      'canApproveStudents': role == UserRole.dean && canApproveStudents,
      'canManageContentAndSchedules':
          role == UserRole.dean && canManageContentAndSchedules,
      'delegationExpiresAt': delegationExpiresAtMillis > 0
          ? Timestamp.fromMillisecondsSinceEpoch(delegationExpiresAtMillis)
          : null,
      'updatedAt': FieldValue.serverTimestamp(),
    });
    await batch.commit();
  }

  Stream<List<AffiliationChangeRequest>> observeMyAffiliationRequests(
    String uid,
  ) {
    if (uid.trim().isEmpty) return Stream.value(const []);
    return _db
        .collection('affiliation_change_requests')
        .where('uid', isEqualTo: uid)
        .snapshots()
        .map((snap) {
      final list = snap.docs
          .map((d) => AffiliationChangeRequest.fromMap(d.id, d.data()))
          .toList()
        ..sort((a, b) => b.createdAtMillis.compareTo(a.createdAtMillis));
      return list;
    });
  }

  Future<void> logAudit({
    required UserProfile actor,
    required String action,
    required String departmentId,
    required String targetType,
    required String targetId,
    required String summary,
    String outcome = 'SUCCESS',
  }) async {
    await _db.collection('audit_logs').add({
      'action': action,
      'actorUid': actor.uid,
      'actorName': actor.displayName,
      'departmentId': departmentId,
      'targetType': targetType,
      'targetId': targetId,
      'summary': summary,
      'outcome': outcome,
      'createdAt': FieldValue.serverTimestamp(),
    });
  }
}

final userProfileServiceProvider = Provider<UserProfileService>((ref) {
  return UserProfileService(
    ref.watch(firestoreProvider),
    ref.watch(firebaseAuthProvider),
    ref.watch(academicFunctionsClientProvider),
  );
});

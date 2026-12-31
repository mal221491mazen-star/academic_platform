import 'package:cloud_firestore/cloud_firestore.dart';
import 'package:firebase_auth/firebase_auth.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';

import '../../core/config/academic_functions_client.dart';
import '../../core/config/firebase_config.dart';
import '../../core/models/academic_enums.dart';
import '../../core/spreadsheet/import_security_hasher.dart';

sealed class RosterClaimOutcome {
  const RosterClaimOutcome();
}

class RosterClaimBound extends RosterClaimOutcome {
  const RosterClaimBound(this.method);
  final StudentVerificationMethod method;
}

class RosterClaimPendingManualReview extends RosterClaimOutcome {
  const RosterClaimPendingManualReview(this.message);
  final String message;
}

class RosterClaimConflictBlocked extends RosterClaimOutcome {
  const RosterClaimConflictBlocked(this.message);
  final String message;
}

class OnboardingService {
  OnboardingService(this._db, this._auth, this._functions);

  final FirebaseFirestore _db;
  final FirebaseAuth _auth;
  final AcademicFunctionsClient _functions;

  /// Dual-factor roster claim: calls `claimStudentRosterEnrollment` Cloud Function first,
  /// falling back to the atomic `student_activation_index` + `student_roster` + `users`
  /// WriteBatch enforced by `firestore.rules` when functions are not yet deployed.
  Future<RosterClaimOutcome> claimOrSubmitEnrollment({
    required String displayName,
    required String studentNumberRaw,
    required String activationCode,
    required String collegeId,
    required String departmentId,
    required String majorId,
    required String groupId,
    required AcademicYear academicYear,
  }) async {
    final user = _auth.currentUser;
    if (user == null) {
      throw StateError('يرجى تسجيل الدخول أولاً.');
    }

    final studentNumber =
        ImportSecurityHasher.normalizeStudentNumber(studentNumberRaw);
    final cleanCode = activationCode.trim();
    final cleanName = displayName.trim().isEmpty
        ? (user.displayName ?? 'طالب')
        : displayName.trim();

    if (studentNumber.isEmpty) {
      throw ArgumentError('يرجى إدخال الرقم الجامعي.');
    }

    // 1. Try deployed Cloud Function first when an activation code or roster match is attempted
    final serverResult = await _functions.claimStudentRosterEnrollment(
      studentNumber: studentNumber,
      activationCode: cleanCode,
      displayName: cleanName,
    );
    if (serverResult is FunctionsCallSuccess<ClaimRosterServerResult>) {
      return RosterClaimBound(serverResult.value.verificationMethod);
    }
    if (serverResult is FunctionsCallFailure<ClaimRosterServerResult>) {
      final code = (serverResult.codeName ?? '').toUpperCase();
      if (code == 'ALREADY_EXISTS') {
        return const RosterClaimConflictBlocked(
          'هذا الرقم الجامعي مرتبط مسبقًا بحساب آخر. يرجى مراجعة رئيس القسم.',
        );
      }
      if (code == 'PERMISSION_DENIED') {
        return const RosterClaimPendingManualReview(
          'رمز التفعيل أو البريد الجامعي غير مطابق. يمكنك إرسال طلب مراجعة يدوية لرئيس القسم.',
        );
      }
    }

    // 2. Fallback atomic batch when Cloud Function is undeployed
    if (cleanCode.isNotEmpty) {
      final ticketHash = ImportSecurityHasher.buildActivationTicketKey(
        studentNumber,
        cleanCode,
      );
      final ticketRef =
          _db.collection('student_activation_index').doc(ticketHash);
      final ticketSnap = await ticketRef.get();
      if (ticketSnap.exists && ticketSnap.data() != null) {
        final tData = ticketSnap.data()!;
        final used = (tData['used'] as bool?) ?? false;
        final boundUid = (tData['boundUid'] as String?) ?? '';
        if (used && boundUid.isNotEmpty && boundUid != user.uid) {
          return const RosterClaimConflictBlocked(
            'رمز التفعيل مستخدم مسبقًا لحساب آخر.',
          );
        }
        final rosterRef = _db.collection('student_roster').doc(studentNumber);
        final rosterSnap = await rosterRef.get();
        if (rosterSnap.exists && rosterSnap.data() != null) {
          final rData = rosterSnap.data()!;
          final batch = _db.batch();
          batch.update(ticketRef, {
            'used': true,
            'boundUid': user.uid,
            'usedAt': FieldValue.serverTimestamp(),
          });
          batch.update(rosterRef, {
            'boundUid': user.uid,
            'verificationMethod':
                StudentVerificationMethod.activationCode.raw,
            'updatedAt': FieldValue.serverTimestamp(),
          });
          batch.set(_db.collection('users').doc(user.uid), {
            'uid': user.uid,
            'displayName': cleanName,
            'studentNumber': studentNumber,
            'role': UserRole.student.raw,
            'verificationStatus': VerificationStatus.approved.raw,
            'collegeId': (rData['collegeId'] as String?) ?? collegeId,
            'departmentId': (rData['departmentId'] as String?) ?? departmentId,
            'majorId': (rData['majorId'] as String?) ?? majorId,
            'groupId': (rData['groupId'] as String?) ?? groupId,
            'academicYear':
                (rData['academicYear'] as String?) ?? academicYear.raw,
            'assignedDepartmentIds': <String>[],
            'assignedCourseCodes': <String>[],
            'rosterBound': true,
            'notificationsEnabled': true,
            'statusReason': '',
            'createdAt': FieldValue.serverTimestamp(),
            'updatedAt': FieldValue.serverTimestamp(),
          });
          await batch.commit();
          return const RosterClaimBound(
            StudentVerificationMethod.activationCode,
          );
        }
      }
    }

    // 3. Submit manual review profile for department head approval
    await _db.collection('users').doc(user.uid).set({
      'uid': user.uid,
      'displayName': cleanName,
      'studentNumber': studentNumber,
      'role': UserRole.student.raw,
      'verificationStatus': VerificationStatus.pending.raw,
      'collegeId': collegeId,
      'departmentId': departmentId,
      'majorId': majorId,
      'groupId': groupId,
      'academicYear': academicYear.raw,
      'assignedDepartmentIds': <String>[],
      'assignedCourseCodes': <String>[],
      'rosterBound': false,
      'notificationsEnabled': true,
      'statusReason': '',
      'createdAt': FieldValue.serverTimestamp(),
      'updatedAt': FieldValue.serverTimestamp(),
    }, SetOptions(merge: true));

    return const RosterClaimPendingManualReview(
      'تم إرسال طلب الانتساب إلى رئيس القسم للمراجعة والاعتماد.',
    );
  }
}

final onboardingServiceProvider = Provider<OnboardingService>((ref) {
  return OnboardingService(
    ref.watch(firestoreProvider),
    ref.watch(firebaseAuthProvider),
    ref.watch(academicFunctionsClientProvider),
  );
});

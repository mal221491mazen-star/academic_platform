import 'package:cloud_firestore/cloud_firestore.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';

import '../../core/config/firebase_config.dart';
import '../../core/models/academic_catalog_models.dart';
import '../../core/models/academic_enums.dart';
import '../../core/models/academic_post.dart';
import '../../core/models/roster_and_audit_models.dart';
import '../../core/models/user_profile.dart';
import '../../core/services/user_profile_service.dart';
import 'governance_policy.dart';
import 'student_roster_import_analyzer.dart';

class GovernanceService {
  GovernanceService(this._db, this._profileService);

  final FirebaseFirestore _db;
  final UserProfileService _profileService;

  Stream<List<UserProfile>> observeManagedUsers(UserProfile actor) {
    if (actor.isSystemAdmin) {
      return _db.collection('users').snapshots().map(
            (snap) => snap.docs
                .map((d) => UserProfile.fromMap(d.id, d.data()))
                .toList(),
          );
    }
    if (!actor.isStaff || actor.assignedDepartmentIds.isEmpty) {
      return Stream.value(const []);
    }
    return _db
        .collection('users')
        .where(
          'departmentId',
          whereIn: actor.assignedDepartmentIds.take(10).toList(),
        )
        .snapshots()
        .map(
          (snap) => snap.docs
              .map((d) => UserProfile.fromMap(d.id, d.data()))
              .toList(),
        );
  }

  Stream<List<StudentRosterEntry>> observeStudentRoster(UserProfile actor) {
    if (actor.isSystemAdmin) {
      return _db.collection('student_roster').snapshots().map(
            (snap) => snap.docs
                .map((d) => StudentRosterEntry.fromMap(d.id, d.data()))
                .toList(),
          );
    }
    if (!actor.isStaff || actor.assignedDepartmentIds.isEmpty) {
      return Stream.value(const []);
    }
    return _db
        .collection('student_roster')
        .where(
          'departmentId',
          whereIn: actor.assignedDepartmentIds.take(10).toList(),
        )
        .snapshots()
        .map(
          (snap) => snap.docs
              .map((d) => StudentRosterEntry.fromMap(d.id, d.data()))
              .toList(),
        );
  }

  Stream<List<AffiliationChangeRequest>> observeAffiliationRequests(
    UserProfile actor,
  ) {
    if (actor.isSystemAdmin) {
      return _db.collection('affiliation_change_requests').snapshots().map(
            (snap) => snap.docs
                .map((d) => AffiliationChangeRequest.fromMap(d.id, d.data()))
                .toList(),
          );
    }
    if (!actor.isStaff || actor.assignedDepartmentIds.isEmpty) {
      return Stream.value(const []);
    }
    return _db
        .collection('affiliation_change_requests')
        .where(
          'currentDepartmentId',
          whereIn: actor.assignedDepartmentIds.take(10).toList(),
        )
        .snapshots()
        .map(
          (snap) => snap.docs
              .map((d) => AffiliationChangeRequest.fromMap(d.id, d.data()))
              .toList(),
        );
  }

  Stream<List<AuditLogEntry>> observeAuditLogs(UserProfile actor) {
    if (actor.isSystemAdmin) {
      return _db
          .collection('audit_logs')
          .orderBy('createdAt', descending: true)
          .limit(100)
          .snapshots()
          .map(
            (snap) => snap.docs
                .map((d) => AuditLogEntry.fromMap(d.id, d.data()))
                .toList(),
          );
    }
    if (!actor.isStaff || actor.assignedDepartmentIds.isEmpty) {
      return Stream.value(const []);
    }
    return _db
        .collection('audit_logs')
        .where(
          'departmentId',
          whereIn: actor.assignedDepartmentIds.take(10).toList(),
        )
        .limit(100)
        .snapshots()
        .map((snap) {
      final list = snap.docs
          .map((d) => AuditLogEntry.fromMap(d.id, d.data()))
          .toList();
      list.sort((a, b) => b.createdAtMillis.compareTo(a.createdAtMillis));
      return list;
    });
  }

  Stream<List<ImportBatchRecord>> observeImportBatches(UserProfile actor) {
    if (actor.isSystemAdmin) {
      return _db
          .collection('import_batches')
          .orderBy('createdAt', descending: true)
          .limit(50)
          .snapshots()
          .map(
            (snap) => snap.docs
                .map((d) => ImportBatchRecord.fromMap(d.id, d.data()))
                .toList(),
          );
    }
    if (!actor.isStaff || actor.assignedDepartmentIds.isEmpty) {
      return Stream.value(const []);
    }
    return _db
        .collection('import_batches')
        .where(
          'departmentId',
          whereIn: actor.assignedDepartmentIds.take(10).toList(),
        )
        .limit(50)
        .snapshots()
        .map((snap) {
      final list = snap.docs
          .map((d) => ImportBatchRecord.fromMap(d.id, d.data()))
          .toList()
        ..sort((a, b) => b.createdAtMillis.compareTo(a.createdAtMillis));
      return list;
    });
  }

  Stream<List<NotificationDispatchLog>> observeNotificationDispatches(
    UserProfile actor,
  ) {
    if (actor.isSystemAdmin) {
      return _db
          .collection('notification_dispatches')
          .orderBy('createdAt', descending: true)
          .limit(50)
          .snapshots()
          .map(
            (snap) => snap.docs
                .map((d) => NotificationDispatchLog.fromMap(d.id, d.data()))
                .toList(),
          );
    }
    if (!actor.isStaff || actor.assignedDepartmentIds.isEmpty) {
      return Stream.value(const []);
    }
    return _db
        .collection('notification_dispatches')
        .where(
          'departmentId',
          whereIn: actor.assignedDepartmentIds.take(10).toList(),
        )
        .limit(50)
        .snapshots()
        .map((snap) {
      final list = snap.docs
          .map((d) => NotificationDispatchLog.fromMap(d.id, d.data()))
          .toList()
        ..sort((a, b) => b.createdAtMillis.compareTo(a.createdAtMillis));
      return list;
    });
  }


  Future<void> reviewStudentEnrollment({
    required UserProfile actor,
    required UserProfile targetStudent,
    required VerificationStatus decision,
    required String reason,
  }) async {
    GovernancePolicy.validateStudentReview(
      actor: actor,
      targetStudent: targetStudent,
      decision: decision,
      reason: reason,
    );
    await _db.collection('users').doc(targetStudent.uid).update({
      'verificationStatus': decision.raw,
      'statusReason': reason.trim(),
      'updatedAt': FieldValue.serverTimestamp(),
    });
    await _profileService.logAudit(
      actor: actor,
      action: 'STUDENT_VERIFICATION_${decision.raw}',
      departmentId: targetStudent.departmentId,
      targetType: 'USER',
      targetId: targetStudent.uid,
      summary:
          'قرار ${decision.arabicLabel} للطالب ${targetStudent.displayName} (${targetStudent.studentNumber})',
    );
  }

  Future<void> assignRole({
    required UserProfile actor,
    required UserProfile targetUser,
    required UserRole newRole,
    required List<String> assignedDepartmentIds,
    required List<String> assignedCourseCodes,
    bool canManageDepartmentHeads = false,
    bool canApproveStudents = false,
    bool canManageContentAndSchedules = false,
    int delegationExpiresAtMillis = 0,
  }) async {
    final plan = GovernancePolicy.validateRoleAssignment(
      actor: actor,
      targetUser: targetUser,
      newRole: newRole,
      assignedDepartmentIds: assignedDepartmentIds,
      assignedCourseCodes: assignedCourseCodes,
      canManageDepartmentHeads: canManageDepartmentHeads,
      canApproveStudents: canApproveStudents,
      canManageContentAndSchedules: canManageContentAndSchedules,
      delegationExpiresAtMillis: delegationExpiresAtMillis,
    );
    await _profileService.assignAcademicRole(
      actorUid: actor.uid,
      targetUid: plan.targetUid,
      role: plan.newRole,
      verificationStatus: plan.verificationStatus,
      assignedDepartmentIds: plan.assignedDepartmentIds,
      assignedCourseCodes: plan.assignedCourseCodes,
      canManageDepartmentHeads: plan.canManageDepartmentHeads,
      canApproveStudents: plan.canApproveStudents,
      canManageContentAndSchedules: plan.canManageContentAndSchedules,
      delegationExpiresAtMillis: plan.delegationExpiresAtMillis,
    );
    await _profileService.logAudit(
      actor: actor,
      action: 'ASSIGN_ROLE_${plan.newRole.raw}',
      departmentId: plan.assignedDepartmentIds.isNotEmpty
          ? plan.assignedDepartmentIds.first
          : targetUser.departmentId,
      targetType: 'USER',
      targetId: targetUser.uid,
      summary:
          'تحديث دور ${targetUser.displayName} إلى ${plan.newRole.arabicLabel}',
    );
  }

  Future<void> reviewAffiliationChangeRequest({
    required UserProfile actor,
    required AffiliationChangeRequest request,
    required AffiliationRequestStatus decision,
    required String reviewNote,
  }) async {
    GovernancePolicy.validateAffiliationReview(
      actor: actor,
      request: request,
      decision: decision,
      reviewNote: reviewNote,
    );
    final batch = _db.batch();
    batch.update(_db.collection('affiliation_change_requests').doc(request.id), {
      'status': decision.raw,
      'reviewedByUid': actor.uid,
      'reviewNote': reviewNote.trim(),
      'updatedAt': FieldValue.serverTimestamp(),
    });
    if (decision == AffiliationRequestStatus.approved) {
      batch.update(_db.collection('users').doc(request.uid), {
        'studentNumber': request.requestedStudentNumber,
        'collegeId': request.requestedCollegeId,
        'departmentId': request.requestedDepartmentId,
        'majorId': request.requestedMajorId,
        'groupId': request.requestedGroupId,
        'academicYear': request.requestedAcademicYear.raw,
        'updatedAt': FieldValue.serverTimestamp(),
      });
    }
    await batch.commit();
    await _profileService.logAudit(
      actor: actor,
      action: 'AFFILIATION_REQUEST_${decision.raw}',
      departmentId: request.requestedDepartmentId,
      targetType: 'AFFILIATION_REQUEST',
      targetId: request.id,
      summary:
          '${decision.arabicLabel} طلب تعديل الانتساب للطالب ${request.studentName}',
    );
  }

  Future<int> commitStudentRosterImport({
    required UserProfile actor,
    required String departmentId,
    required String fileName,
    required StudentImportAnalysis analysis,
  }) async {
    final committable = analysis.rows
        .where(
          (r) =>
              (r.status == StudentImportRowStatus.newEntry ||
                  r.status == StudentImportRowStatus.updateEntry) &&
              r.resolvedEntry != null,
        )
        .toList();
    if (committable.isEmpty) return 0;

    final batchDoc = _db.collection('import_batches').doc();
    var committed = 0;

    for (var i = 0; i < committable.length; i += 150) {
      final chunk = committable.skip(i).take(150);
      final writeBatch = _db.batch();
      for (final row in chunk) {
        final e = row.resolvedEntry!;
        writeBatch.set(
          _db.collection('student_roster').doc(e.studentNumber),
          {
            'studentNumber': e.studentNumber,
            'fullName': e.fullName,
            'collegeId': e.collegeId,
            'departmentId': e.departmentId,
            'majorId': e.majorId,
            'groupId': e.groupId,
            'academicYear': e.academicYear.raw,
            'universityEmail': e.universityEmail,
            'activationCodeSha256': e.activationCodeSha256,
            'boundUid': e.boundUid,
            'verificationMethod': e.verificationMethod.raw,
            'importBatchId': batchDoc.id,
            'active': true,
            'updatedAt': FieldValue.serverTimestamp(),
          },
          SetOptions(merge: true),
        );
        if (row.activationTicketKey.isNotEmpty) {
          writeBatch.set(
            _db.collection('student_activation_tickets').doc(row.activationTicketKey),
            {
              'studentNumber': e.studentNumber,
              'departmentId': e.departmentId,
              'collegeId': e.collegeId,
              'majorId': e.majorId,
              'groupId': e.groupId,
              'academicYear': e.academicYear.raw,
              'used': false,
              'usedByUid': '',
              'importBatchId': batchDoc.id,
              'updatedAt': FieldValue.serverTimestamp(),
            },
            SetOptions(merge: true),
          );
        }
        committed++;
      }
      await writeBatch.commit();
    }

    await batchDoc.set({
      'importType': 'STUDENT_ROSTER',
      'departmentId': departmentId,
      'fileName': fileName,
      'totalRows': analysis.totalRows,
      'createdCount': analysis.newCount,
      'updatedCount': analysis.updateCount,
      'skippedCount': analysis.skippedCount,
      'failedCount': analysis.errorCount,
      'uploadedByUid': actor.uid,
      'uploadedByName': actor.displayName,
      'createdAt': FieldValue.serverTimestamp(),
    });

    await _profileService.logAudit(
      actor: actor,
      action: 'IMPORT_STUDENT_ROSTER',
      departmentId: departmentId,
      targetType: 'IMPORT_BATCH',
      targetId: batchDoc.id,
      summary: 'استيراد $committed سجل طالب من $fileName',
    );
    return committed;
  }

  /// Explicit optional seeding action available ONLY to SYSTEM_ADMIN from Admin UI.
  /// Never invoked automatically on startup or login.
  Future<void> seedOptionalSamplePortalData(UserProfile actor) async {
    if (!actor.isSystemAdmin) {
      throw StateError('فقط مشرف النظام يملك صلاحية تهيئة البيانات النموذجية.');
    }

    final batch = _db.batch();
    for (final c in DefaultAcademicCatalog.colleges) {
      batch.set(_db.collection('colleges').doc(c.id), c.toCreateMap(), SetOptions(merge: true));
    }
    for (final d in DefaultAcademicCatalog.departments) {
      batch.set(_db.collection('departments').doc(d.id), d.toCreateMap(), SetOptions(merge: true));
    }
    for (final m in DefaultAcademicCatalog.majors) {
      batch.set(_db.collection('majors').doc(m.id), m.toCreateMap(), SetOptions(merge: true));
    }
    for (final g in DefaultAcademicCatalog.studyGroups) {
      batch.set(_db.collection('study_groups').doc(g.id), g.toCreateMap(), SetOptions(merge: true));
    }
    await batch.commit();

    final dept = DefaultAcademicCatalog.departments.first;
    final existingPosts = await _db.collection('posts').limit(1).get();
    if (existingPosts.docs.isEmpty) {
      final audienceKey = AcademicPost.buildAudienceKey(
        departmentId: dept.id,
        majorId: '',
        academicYear: AcademicYear.all,
      );
      await _db.collection('posts').add({
        'title': 'ترحيب ببدء الفصل الدراسي الجديد',
        'content':
            'تُرحب رئاسة قسم ${dept.nameAr} بجميع الطلبة وتدعوهم لمتابعة الجدول الأسبوعي واللوائح الأكاديمية عبر المنصة.',
        'category': PostCategory.announcement.raw,
        'status': PostStatus.published.raw,
        'scope': AcademicPostScope.department.raw,
        'collegeId': dept.collegeId,
        'departmentId': dept.id,
        'majorId': '',
        'groupId': '',
        'academicYear': AcademicYear.all.raw,
        'audienceKey': audienceKey,
        'announcementType': AnnouncementType.generalNews.raw,
        'pinned': true,
        'notifyAudience': false,
        'attachments': const <Map<String, dynamic>>[],
        'createdByUid': actor.uid,
        'createdByName': actor.displayName,
        'updatedByUid': actor.uid,
        'createdAt': FieldValue.serverTimestamp(),
        'publishedAt': FieldValue.serverTimestamp(),
        'updatedAt': FieldValue.serverTimestamp(),
      });
    }

    final existingSchedules = await _db.collection('course_schedules').limit(1).get();
    if (existingSchedules.docs.isEmpty) {
      await _db.collection('course_schedules').add({
        'collegeId': dept.collegeId,
        'departmentId': dept.id,
        'majorId': '',
        'groupId': '',
        'academicYear': AcademicYear.year1.raw,
        'dayOfWeek': WeekdayArabic.sunday.raw,
        'startTime': '08:00',
        'endTime': '10:00',
        'courseCode': 'CS101',
        'courseName': 'مقدمة في علوم الحاسوب',
        'instructorName': 'د. أحمد السالم',
        'room': 'قاعة 101',
        'sessionType': SessionType.lecture.raw,
        'academicTerm': 'الفصل الحالي',
        'notes': 'محاضرة نموذجية',
        'active': true,
        'createdByUid': actor.uid,
        'updatedByUid': actor.uid,
        'createdAt': FieldValue.serverTimestamp(),
        'updatedAt': FieldValue.serverTimestamp(),
      });
    }
  }
}

final governanceServiceProvider = Provider<GovernanceService>((ref) {
  return GovernanceService(
    ref.watch(firestoreProvider),
    ref.watch(userProfileServiceProvider),
  );
});

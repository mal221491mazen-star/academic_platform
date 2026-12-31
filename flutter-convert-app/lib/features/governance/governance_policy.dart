import '../../core/models/academic_enums.dart';
import '../../core/models/roster_and_audit_models.dart';
import '../../core/models/user_profile.dart';

class RoleAssignmentPlan {
  const RoleAssignmentPlan({
    required this.targetUid,
    required this.newRole,
    required this.verificationStatus,
    required this.assignedDepartmentIds,
    required this.assignedCourseCodes,
    required this.canManageDepartmentHeads,
    required this.canApproveStudents,
    required this.canManageContentAndSchedules,
    required this.delegationExpiresAtMillis,
  });

  final String targetUid;
  final UserRole newRole;
  final VerificationStatus verificationStatus;
  final List<String> assignedDepartmentIds;
  final List<String> assignedCourseCodes;
  final bool canManageDepartmentHeads;
  final bool canApproveStudents;
  final bool canManageContentAndSchedules;
  final int delegationExpiresAtMillis;
}

/// Pure-Dart RBAC & governance validation matching Android `GovernancePolicy.kt`
/// and `firestore.rules`.
class GovernancePolicy {
  static void validateStudentReview({
    required UserProfile actor,
    required UserProfile targetStudent,
    required VerificationStatus decision,
    required String reason,
    int? nowMillis,
  }) {
    if (!actor.canApproveStudentsIn(targetStudent.departmentId, nowMillis)) {
      throw StateError('ليست لديك صلاحية مراجعة طلبات الطلاب في هذا القسم.');
    }
    if (targetStudent.isStaff) {
      throw StateError('لا يمكن مراجعة حساب إداري عبر شاشة اعتماد الطلبة.');
    }
    if (decision == VerificationStatus.pending) {
      throw ArgumentError('يرجى اختيار قرار اعتماد أو رفض أو إيقاف.');
    }
    if ((decision == VerificationStatus.rejected ||
            decision == VerificationStatus.suspended) &&
        reason.trim().length < 5) {
      throw ArgumentError(
        'يجب كتابة سبب واضح (5 أحرف على الأقل) عند الرفض أو الإيقاف.',
      );
    }
  }

  static RoleAssignmentPlan validateRoleAssignment({
    required UserProfile actor,
    required UserProfile targetUser,
    required UserRole newRole,
    required List<String> assignedDepartmentIds,
    required List<String> assignedCourseCodes,
    bool canManageDepartmentHeads = false,
    bool canApproveStudents = false,
    bool canManageContentAndSchedules = false,
    int delegationExpiresAtMillis = 0,
    int? nowMillis,
  }) {
    final now = nowMillis ?? DateTime.now().millisecondsSinceEpoch;
    final cleanDepts = assignedDepartmentIds
        .map((e) => e.trim())
        .where((e) => e.isNotEmpty)
        .toSet()
        .toList();
    final cleanCourses = assignedCourseCodes
        .map((e) => e.trim().toUpperCase())
        .where((e) => e.isNotEmpty)
        .toSet()
        .toList();

    if (targetUser.uid == actor.uid && newRole != actor.role) {
      throw StateError('لا يمكنك تعديل دورك الإداري بنفسك.');
    }

    if (newRole == UserRole.systemAdmin) {
      throw StateError('لا يمكن ترقية مشرف نظام من داخل التطبيق.');
    }

    if (newRole == UserRole.dean) {
      if (!actor.isSystemAdmin) {
        throw StateError('فقط مشرف النظام يملك صلاحية تعيين أو تعديل العميد.');
      }
      if (cleanDepts.isEmpty) {
        throw ArgumentError('يرجى تحديد قسم واحد على الأقل ضمن نطاق العميد.');
      }
      if (delegationExpiresAtMillis > 0 && delegationExpiresAtMillis <= now) {
        throw ArgumentError('تاريخ انتهاء التفويض يجب أن يكون في المستقبل.');
      }
      return RoleAssignmentPlan(
        targetUid: targetUser.uid,
        newRole: UserRole.dean,
        verificationStatus: VerificationStatus.approved,
        assignedDepartmentIds: cleanDepts,
        assignedCourseCodes: const [],
        canManageDepartmentHeads: canManageDepartmentHeads,
        canApproveStudents: canApproveStudents,
        canManageContentAndSchedules: canManageContentAndSchedules,
        delegationExpiresAtMillis: delegationExpiresAtMillis,
      );
    }

    if (newRole == UserRole.departmentHead) {
      if (cleanDepts.isEmpty) {
        throw ArgumentError('يرجى تحديد القسم المسند لرئيس القسم.');
      }
      final allAuthorized = cleanDepts.every(
        (d) => actor.canManageDepartmentHeadsIn(d, now),
      );
      if (!allAuthorized) {
        throw StateError(
          'ليست لديك صلاحية تعيين رئيس قسم لهذا القسم أو انتهى تفويضك.',
        );
      }
      return RoleAssignmentPlan(
        targetUid: targetUser.uid,
        newRole: UserRole.departmentHead,
        verificationStatus: VerificationStatus.approved,
        assignedDepartmentIds: cleanDepts,
        assignedCourseCodes: const [],
        canManageDepartmentHeads: false,
        canApproveStudents: false,
        canManageContentAndSchedules: false,
        delegationExpiresAtMillis: 0,
      );
    }

    if (newRole == UserRole.facultyMember) {
      if (cleanDepts.isEmpty) {
        throw ArgumentError('يرجى تحديد القسم المسند لعضو هيئة التدريس.');
      }
      if (cleanCourses.isEmpty) {
        throw ArgumentError('يرجى إدخال رمز مقرر واحد على الأقل لعضو هيئة التدريس.');
      }
      final allAuthorized = cleanDepts.every(
        (d) => actor.canManageDepartmentContentIn(d, now),
      );
      if (!allAuthorized) {
        throw StateError(
          'ليست لديك صلاحية تعيين عضو هيئة تدريس لهذا القسم.',
        );
      }
      return RoleAssignmentPlan(
        targetUid: targetUser.uid,
        newRole: UserRole.facultyMember,
        verificationStatus: VerificationStatus.approved,
        assignedDepartmentIds: cleanDepts,
        assignedCourseCodes: cleanCourses,
        canManageDepartmentHeads: false,
        canApproveStudents: false,
        canManageContentAndSchedules: false,
        delegationExpiresAtMillis: 0,
      );
    }

    // Demoting back to student
    if (!actor.isSystemAdmin) {
      if (targetUser.role == UserRole.dean ||
          targetUser.role == UserRole.systemAdmin) {
        throw StateError('فقط مشرف النظام يمكنه تعديل صلاحيات العميد أو المشرف.');
      }
      if (targetUser.role == UserRole.departmentHead) {
        final allowed = targetUser.assignedDepartmentIds.every(
          (d) => actor.canManageDepartmentHeadsIn(d, now),
        );
        if (!allowed) {
          throw StateError('ليست لديك صلاحية سحب صلاحية رئيس القسم.');
        }
      } else if (targetUser.role == UserRole.facultyMember) {
        final allowed = targetUser.assignedDepartmentIds.every(
          (d) => actor.canManageDepartmentContentIn(d, now),
        );
        if (!allowed) {
          throw StateError('ليست لديك صلاحية سحب صلاحية عضو هيئة التدريس.');
        }
      }
    }

    return RoleAssignmentPlan(
      targetUid: targetUser.uid,
      newRole: UserRole.student,
      verificationStatus: VerificationStatus.approved,
      assignedDepartmentIds: const [],
      assignedCourseCodes: const [],
      canManageDepartmentHeads: false,
      canApproveStudents: false,
      canManageContentAndSchedules: false,
      delegationExpiresAtMillis: 0,
    );
  }

  static void validateAffiliationReview({
    required UserProfile actor,
    required AffiliationChangeRequest request,
    required AffiliationRequestStatus decision,
    required String reviewNote,
    int? nowMillis,
  }) {
    if (request.status != AffiliationRequestStatus.pending) {
      throw StateError('تمت معالجة هذا الطلب مسبقًا.');
    }
    final canCurrent = actor.canApproveStudentsIn(
      request.currentDepartmentId,
      nowMillis,
    );
    final canTarget = actor.canApproveStudentsIn(
      request.requestedDepartmentId,
      nowMillis,
    );
    if (!actor.isSystemAdmin && (!canCurrent && !canTarget)) {
      throw StateError('ليست لديك صلاحية مراجعة طلب تعديل الانتساب لهذا القسم.');
    }
    if (decision == AffiliationRequestStatus.rejected &&
        reviewNote.trim().length < 5) {
      throw ArgumentError('يرجى كتابة سبب واضح عند رفض طلب تعديل الانتساب.');
    }
  }
}

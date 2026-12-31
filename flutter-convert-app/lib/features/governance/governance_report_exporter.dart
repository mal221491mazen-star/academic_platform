import 'dart:io';

import 'package:collection/collection.dart';
import 'package:intl/intl.dart';
import 'package:path_provider/path_provider.dart';
import 'package:share_plus/share_plus.dart';

import '../../core/models/academic_catalog_models.dart';
import '../../core/models/academic_enums.dart';
import '../../core/models/academic_post.dart';
import '../../core/models/roster_and_audit_models.dart';
import '../../core/models/user_profile.dart';

/// Generates role-scoped UTF-8 BOM CSV reports with zero PII (no email/phone/tokens)
/// and strict Excel formula-injection neutralization.
class GovernanceReportExporter {
  static String csvSafeCell(String raw) {
    var cleaned = raw.replaceAll('\r', ' ').replaceAll('\n', ' ').trim();
    if (cleaned.isNotEmpty) {
      final first = cleaned[0];
      if (first == '=' || first == '+' || first == '-' || first == '@') {
        cleaned = "'$cleaned";
      }
    }
    final escaped = cleaned.replaceAll('"', '""');
    return '"$escaped"';
  }

  static String buildScopedReportCsv({
    required UserProfile actor,
    required List<Department> departments,
    required List<UserProfile> users,
    required List<AcademicPost> posts,
    required List<AuditLogEntry> auditLogs,
  }) {
    final allowedDeptIds = actor.isSystemAdmin
        ? departments.map((d) => d.id).toSet()
        : actor.assignedDepartmentIds.toSet();

    final scopedDepts = departments
        .where((d) => allowedDeptIds.contains(d.id))
        .toList();

    final sb = StringBuffer('\uFEFF');
    sb.writeln('نوع التقرير,القسم,إجمالي الطلبة,المعتمدون,قيد المراجعة,الإعلانات المنشورة,سجل التدقيق');

    if (actor.isStaff) {
      for (final dept in scopedDepts) {
        final deptStudents = users.where(
          (u) =>
              !u.isStaff &&
              !u.isFacultyMember &&
              u.departmentId == dept.id,
        );
        final approvedCount = deptStudents
            .where((u) => u.verificationStatus == VerificationStatus.approved)
            .length;
        final pendingCount = deptStudents
            .where((u) => u.verificationStatus == VerificationStatus.pending)
            .length;
        final publishedPosts = posts
            .where(
              (p) =>
                  p.departmentId == dept.id &&
                  p.status == PostStatus.published,
            )
            .length;
        final deptAuditCount =
            auditLogs.where((a) => a.departmentId == dept.id).length;

        sb.writeln(
          [
            csvSafeCell(actor.role.arabicLabel),
            csvSafeCell(dept.nameAr),
            csvSafeCell('${deptStudents.length}'),
            csvSafeCell('$approvedCount'),
            csvSafeCell('$pendingCount'),
            csvSafeCell('$publishedPosts'),
            csvSafeCell('$deptAuditCount'),
          ].join(','),
        );
      }
    } else {
      // Student or Faculty self-summary (strictly own profile, zero other-user data)
      final deptName = departments
              .where((d) => d.id == actor.departmentId)
              .map((d) => d.nameAr)
              .firstOrNull ??
          actor.departmentId;
      sb.writeln(
        [
          csvSafeCell('ملخص الحساب الشخصي'),
          csvSafeCell(deptName),
          csvSafeCell(actor.studentNumber),
          csvSafeCell(actor.verificationStatus.arabicLabel),
          csvSafeCell(actor.academicYear.arabicLabel),
          csvSafeCell('0'),
          csvSafeCell('0'),
        ].join(','),
      );
    }

    return sb.toString();
  }

  static Future<File> exportAndShareCsv({
    required UserProfile actor,
    required List<Department> departments,
    required List<UserProfile> users,
    required List<AcademicPost> posts,
    required List<AuditLogEntry> auditLogs,
  }) async {
    final csv = buildScopedReportCsv(
      actor: actor,
      departments: departments,
      users: users,
      posts: posts,
      auditLogs: auditLogs,
    );
    final dir = await getApplicationDocumentsDirectory();
    final stamp = DateFormat('yyyyMMdd_HHmm').format(DateTime.now());
    final file = File(
      '${dir.path}${Platform.pathSeparator}academic_report_$stamp.csv',
    );
    await file.writeAsString(csv, flush: true);
    await Share.shareXFiles(
      [XFile(file.path)],
      subject: 'تقرير منصة القسم الأكاديمية',
    );
    return file;
  }
}

import 'package:collection/collection.dart';
import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';

import '../../core/models/academic_catalog_models.dart';
import '../../core/models/academic_enums.dart';
import '../../core/models/academic_post.dart';
import '../../core/models/roster_and_audit_models.dart';
import '../../core/models/user_profile.dart';
import '../../core/theme/app_colors.dart';
import '../../core/ui/shared_widgets.dart';
import 'admin_governance_dialogs.dart';
import 'governance_report_exporter.dart';
import 'governance_service.dart';

/// Full-screen Dean Oversight & Analytics Dashboard mirroring Kotlin `DeanDashboardScreen.kt` 1:1.
class DeanDashboardScreen extends ConsumerStatefulWidget {
  const DeanDashboardScreen({
    super.key,
    required this.actor,
    required this.activeDepartmentId,
    required this.departments,
    required this.managedUsers,
    required this.posts,
    required this.auditLogs,
    this.importBatches = const [],
    this.notificationDispatches = const [],
    this.onSelectDepartment,
    this.onBack,
  });

  final UserProfile actor;
  final String activeDepartmentId;
  final List<Department> departments;
  final List<UserProfile> managedUsers;
  final List<AcademicPost> posts;
  final List<AuditLogEntry> auditLogs;
  final List<ImportBatchRecord> importBatches;
  final List<NotificationDispatchLog> notificationDispatches;
  final ValueChanged<String>? onSelectDepartment;
  final VoidCallback? onBack;

  @override
  ConsumerState<DeanDashboardScreen> createState() =>
      _DeanDashboardScreenState();
}

class _DeanDashboardScreenState extends ConsumerState<DeanDashboardScreen> {
  late String _selectedDeptId;
  bool _exporting = false;

  @override
  void initState() {
    super.initState();
    _selectedDeptId = widget.activeDepartmentId;
  }

  @override
  void didUpdateWidget(covariant DeanDashboardScreen oldWidget) {
    super.didUpdateWidget(oldWidget);
    if (oldWidget.activeDepartmentId != widget.activeDepartmentId &&
        widget.activeDepartmentId.isNotEmpty) {
      _selectedDeptId = widget.activeDepartmentId;
    }
  }

  void _snack(String msg) {
    if (!mounted) return;
    ScaffoldMessenger.of(context).showSnackBar(SnackBar(content: Text(msg)));
  }

  @override
  Widget build(BuildContext context) {
    final scheme = Theme.of(context).colorScheme;
    final actor = widget.actor;
    final supervisedDepts = actor.isSystemAdmin
        ? widget.departments
        : widget.departments
            .where((d) => actor.assignedDepartmentIds.contains(d.id))
            .toList();

    final effectiveDeptId = supervisedDepts.any((d) => d.id == _selectedDeptId)
        ? _selectedDeptId
        : (supervisedDepts.isNotEmpty
            ? supervisedDepts.first.id
            : widget.activeDepartmentId);

    final activeDept =
        supervisedDepts.where((d) => d.id == effectiveDeptId).firstOrNull;

    final deptPosts = widget.posts
        .where((p) => effectiveDeptId.isEmpty || p.departmentId == effectiveDeptId)
        .toList();
    final publishedPostsCount =
        deptPosts.where((p) => p.status == PostStatus.published).length;
    final draftPostsCount =
        deptPosts.where((p) => p.status == PostStatus.draft).length;

    final deptUsers = widget.managedUsers
        .where(
          (u) =>
              effectiveDeptId.isEmpty ||
              u.departmentId == effectiveDeptId ||
              u.assignedDepartmentIds.contains(effectiveDeptId),
        )
        .toList();
    final approvedStudents = deptUsers
        .where((u) => !u.isStaff && !u.isFacultyMember && u.isApproved)
        .toList();
    final pendingStudentsCount = deptUsers
        .where(
          (u) =>
              !u.isStaff &&
              !u.isFacultyMember &&
              u.verificationStatus == VerificationStatus.pending,
        )
        .length;
    final staffMembers = deptUsers
        .where(
          (u) =>
              u.role == UserRole.departmentHead ||
              u.role == UserRole.facultyMember ||
              u.role == UserRole.dean,
        )
        .toList()
      ..sort((a, b) => a.role.index.compareTo(b.role.index));

    final canManageHeads = actor.canManageDepartmentHeadsIn(effectiveDeptId);
    final deptBatches = widget.importBatches
        .where((b) => effectiveDeptId.isEmpty || b.departmentId == effectiveDeptId)
        .toList();
    final deptDispatches = widget.notificationDispatches
        .where((n) => effectiveDeptId.isEmpty || n.departmentId == effectiveDeptId)
        .toList();

    return Scaffold(
      appBar: AppBar(
        leading: IconButton(
          key: const ValueKey<String>('dean_dashboard_back_button'),
          tooltip: 'رجوع',
          icon: const Icon(Icons.arrow_back_rounded),
          onPressed: widget.onBack ?? () => Navigator.of(context).maybePop(),
        ),
        title: Column(
          crossAxisAlignment: CrossAxisAlignment.start,
          children: [
            const Text('لوحة إشراف العميد والتقارير'),
            Text(
              activeDept?.nameAr ?? actor.role.arabicLabel,
              style: Theme.of(context).textTheme.labelSmall?.copyWith(
                    color: scheme.onSurfaceVariant,
                  ),
            ),
          ],
        ),
        actions: [
          IconButton(
            key: const ValueKey<String>('dean_dashboard_export_csv_button'),
            tooltip: 'تصدير التقرير الشامل (CSV)',
            onPressed: _exporting
                ? null
                : () async {
                    setState(() => _exporting = true);
                    try {
                      await GovernanceReportExporter.exportAndShareCsv(
                        actor: actor,
                        departments: widget.departments,
                        users: widget.managedUsers,
                        posts: widget.posts,
                        auditLogs: widget.auditLogs,
                      );
                    } catch (e) {
                      _snack('تعذر تصدير التقرير: $e');
                    } finally {
                      if (mounted) setState(() => _exporting = false);
                    }
                  },
            icon: _exporting
                ? const SizedBox(
                    width: 18,
                    height: 18,
                    child: CircularProgressIndicator(strokeWidth: 2),
                  )
                : const Icon(Icons.download_rounded),
          ),
        ],
      ),
      body: Center(
        child: ConstrainedBox(
          constraints: const BoxConstraints(maxWidth: 880),
          child: ListView(
            padding: const EdgeInsets.fromLTRB(16, 12, 16, 40),
            children: [
              // Supervised department switcher chips
              if (supervisedDepts.length > 1) ...[
                SingleChildScrollView(
                  scrollDirection: Axis.horizontal,
                  child: Row(
                    children: [
                      for (final dept in supervisedDepts)
                        Padding(
                          padding: const EdgeInsetsDirectional.only(end: 8),
                          child: ChoiceChip(
                            key: ValueKey<String>('dean_dept_chip_${dept.id}'),
                            label: Text(dept.nameAr),
                            selected: dept.id == effectiveDeptId,
                            onSelected: (_) {
                              setState(() => _selectedDeptId = dept.id);
                              widget.onSelectDepartment?.call(dept.id);
                            },
                          ),
                        ),
                    ],
                  ),
                ),
                const SizedBox(height: 12),
              ],

              // Delegation / Read-only Shield Banner
              _buildDelegationBanner(context, actor),
              const SizedBox(height: 14),

              // 6 KPI StatTiles in 3x2 grid (2 columns on compact, 3 on wide)
              LayoutBuilder(
                builder: (ctx, box) {
                  final cols = box.maxWidth >= 560 ? 3 : 2;
                  return GridView.count(
                    crossAxisCount: cols,
                    shrinkWrap: true,
                    physics: const NeverScrollableScrollPhysics(),
                    mainAxisSpacing: 10,
                    crossAxisSpacing: 10,
                    childAspectRatio: cols == 3 ? 1.85 : 1.7,
                    children: [
                      StatTile(
                        key: const ValueKey<String>('dean_kpi_total_posts'),
                        title: 'إجمالي المنشورات',
                        value: '${deptPosts.length}',
                        accentColor: scheme.primary,
                      ),
                      StatTile(
                        key: const ValueKey<String>('dean_kpi_published_posts'),
                        title: 'المنشورة',
                        value: '$publishedPostsCount',
                        accentColor: AppColors.statusApprovedFg,
                      ),
                      StatTile(
                        key: const ValueKey<String>('dean_kpi_draft_posts'),
                        title: 'المسودات',
                        value: '$draftPostsCount',
                        accentColor: AppColors.warmGold,
                      ),
                      StatTile(
                        key: const ValueKey<String>('dean_kpi_approved_students'),
                        title: 'طلاب معتمدون',
                        value: '${approvedStudents.length}',
                        accentColor: AppColors.deepAcademicTeal,
                      ),
                      StatTile(
                        key: const ValueKey<String>('dean_kpi_pending_students'),
                        title: 'قيد الانتظار',
                        value: '$pendingStudentsCount',
                        accentColor: AppColors.statusPendingFg,
                      ),
                      StatTile(
                        key: const ValueKey<String>('dean_kpi_staff_count'),
                        title: 'كادر القسم',
                        value: '${staffMembers.length}',
                        accentColor: scheme.tertiary,
                      ),
                    ],
                  );
                },
              ),
              const SizedBox(height: 20),

              // Department Staff List with Edit Role button gated by canManageDepartmentHeadsIn
              _SectionHeader(
                icon: Icons.badge_outlined,
                title: 'الكادر الإداري والأكاديمي للقسم (${staffMembers.length})',
              ),
              const SizedBox(height: 8),
              if (staffMembers.isEmpty)
                const Card(
                  child: Padding(
                    padding: EdgeInsets.all(16),
                    child: Text('لا يوجد كادر مكلّف في هذا القسم حالياً.'),
                  ),
                )
              else
                for (final member in staffMembers)
                  Card(
                    margin: const EdgeInsets.only(bottom: 8),
                    child: ListTile(
                      leading: CircleAvatar(
                        backgroundColor: scheme.primaryContainer,
                        foregroundColor: scheme.onPrimaryContainer,
                        child: Icon(
                          member.role == UserRole.departmentHead
                              ? Icons.account_balance_rounded
                              : Icons.school_rounded,
                          size: 20,
                        ),
                      ),
                      title: Text(
                        member.displayName.isEmpty
                            ? member.uid
                            : member.displayName,
                        style: Theme.of(context).textTheme.titleSmall?.copyWith(
                              fontWeight: FontWeight.w700,
                            ),
                      ),
                      subtitle: Text(
                        '${member.role.arabicLabel}'
                        '${member.assignedCourseCodes.isNotEmpty ? ' • المقررات: ${member.assignedCourseCodes.join(', ')}' : ''}',
                      ),
                      trailing: canManageHeads &&
                              member.uid != actor.uid &&
                              !member.isSystemAdmin &&
                              !(actor.isDean && member.role == UserRole.dean)
                          ? OutlinedButton(
                              key: ValueKey<String>(
                                'dean_edit_staff_${member.uid}',
                              ),
                              onPressed: () =>
                                  _editUserRole(context, member, effectiveDeptId),
                              child: const Text('تعديل'),
                            )
                          : StatusChip(
                              label: member.role.arabicLabel,
                              backgroundColor: scheme.secondaryContainer,
                              foregroundColor: scheme.onSecondaryContainer,
                            ),
                    ),
                  ),

              // Promotable Approved Students (when delegated or System Admin)
              if (canManageHeads && approvedStudents.isNotEmpty) ...[
                const SizedBox(height: 18),
                _SectionHeader(
                  icon: Icons.person_add_alt_1_outlined,
                  title: 'ترقية أو تكليف من الحسابات المعتمدة',
                ),
                const SizedBox(height: 8),
                for (final student in approvedStudents.take(8))
                  Card(
                    margin: const EdgeInsets.only(bottom: 8),
                    child: ListTile(
                      title: Text(
                        student.displayName.isEmpty
                            ? student.studentNumber
                            : student.displayName,
                      ),
                      subtitle: Text(
                        'الرقم الجامعي: ${student.studentNumber} • ${student.academicYear.arabicLabel}',
                      ),
                      trailing: FilledButton.tonal(
                        key: ValueKey<String>('dean_promote_${student.uid}'),
                        onPressed: () =>
                            _editUserRole(context, student, effectiveDeptId),
                        child: const Text('تكليف دور'),
                      ),
                    ),
                  ),
              ],

              // Recent Import Batches
              const SizedBox(height: 18),
              _SectionHeader(
                icon: Icons.upload_file_rounded,
                title: 'سجل عمليات الاستيراد (${deptBatches.length})',
              ),
              const SizedBox(height: 8),
              if (deptBatches.isEmpty)
                const Card(
                  child: Padding(
                    padding: EdgeInsets.all(14),
                    child: Text('لا توجد عمليات استيراد مسجّلة لهذا القسم بعد.'),
                  ),
                )
              else
                for (final batch in deptBatches.take(6))
                  Card(
                    margin: const EdgeInsets.only(bottom: 8),
                    child: ListTile(
                      leading: Icon(
                        batch.importType == 'SCHEDULE'
                            ? Icons.calendar_month_rounded
                            : Icons.groups_rounded,
                        color: scheme.primary,
                      ),
                      title: Text(
                        batch.fileName.isEmpty ? batch.importType : batch.fileName,
                      ),
                      subtitle: Text(
                        'إضافة ${batch.createdCount} • تحديث ${batch.updatedCount} • أخطاء ${batch.failedCount}'
                        ' • ${ArabicDateTimeFormatter.formatDateTime(batch.createdAtMillis)}',
                      ),
                    ),
                  ),

              // Recent Notification Dispatch Logs
              const SizedBox(height: 18),
              _SectionHeader(
                icon: Icons.notifications_active_outlined,
                title: 'سجل إرسال التنبيهات (${deptDispatches.length})',
              ),
              const SizedBox(height: 8),
              if (deptDispatches.isEmpty)
                const Card(
                  child: Padding(
                    padding: EdgeInsets.all(14),
                    child: Text('لا توجد سجلات إرسال تنبيهات مسجّلة لهذا القسم.'),
                  ),
                )
              else
                for (final dispatch in deptDispatches.take(6))
                  Card(
                    margin: const EdgeInsets.only(bottom: 8),
                    child: ListTile(
                      leading: Icon(
                        Icons.campaign_outlined,
                        color: scheme.secondary,
                      ),
                      title: Text(
                        dispatch.title.isEmpty ? dispatch.audienceKey : dispatch.title,
                      ),
                      subtitle: Text(
                        'مستهدف: ${dispatch.targetCount} • تم الإرسال: ${dispatch.sentCount} • فشل: ${dispatch.failedCount}'
                        ' • ${ArabicDateTimeFormatter.formatDateTime(dispatch.createdAtMillis)}',
                      ),
                      trailing: StatusChip(
                        label: dispatch.status,
                        backgroundColor: dispatch.failedCount == 0
                            ? AppColors.statusApprovedBg
                            : AppColors.statusPendingBg,
                        foregroundColor: dispatch.failedCount == 0
                            ? AppColors.statusApprovedFg
                            : AppColors.statusPendingFg,
                      ),
                    ),
                  ),
            ],
          ),
        ),
      ),
    );
  }

  Widget _buildDelegationBanner(BuildContext context, UserProfile actor) {
    final scheme = Theme.of(context).colorScheme;
    if (actor.isSystemAdmin) {
      return Container(
        key: const ValueKey<String>('dean_delegation_banner'),
        padding: const EdgeInsets.all(14),
        decoration: BoxDecoration(
          color: scheme.primaryContainer.withValues(alpha: 0.7),
          borderRadius: BorderRadius.circular(16),
          border: Border.all(color: scheme.primary.withValues(alpha: 0.3)),
        ),
        child: Row(
          children: [
            Icon(Icons.verified_user_rounded, color: scheme.primary),
            const SizedBox(width: 10),
            Expanded(
              child: Text(
                'صلاحية مدير النظام الكاملة: يمكنك الإشراف على جميع الأقسام وتكليف العمداء ورؤساء الأقسام والكادر وتفويض الصلاحيات.',
                style: Theme.of(context).textTheme.bodySmall?.copyWith(
                      color: scheme.onPrimaryContainer,
                      fontWeight: FontWeight.w600,
                    ),
              ),
            ),
          ],
        ),
      );
    }

    final expired = actor.hasExpiredDelegation();
    final hasAnyFlag = actor.canManageDepartmentHeads ||
        actor.canApproveStudents ||
        actor.canManageContentAndSchedules;
    final activeDelegation = hasAnyFlag && actor.hasActiveDelegation();

    final bg = expired
        ? scheme.errorContainer
        : activeDelegation
            ? AppColors.statusApprovedBg
            : scheme.secondaryContainer;
    final fg = expired
        ? scheme.onErrorContainer
        : activeDelegation
            ? AppColors.statusApprovedFg
            : scheme.onSecondaryContainer;

    final activeLabels = <String>[
      if (actor.canManageDepartmentHeads) 'إدارة رؤساء الأقسام',
      if (actor.canApproveStudents) 'اعتماد الطلبة',
      if (actor.canManageContentAndSchedules) 'إدارة المحتوى والجداول',
    ];

    final message = expired
        ? 'انتهت صلاحية التفويض الإداري المؤقت بتاريخ ${ArabicDateTimeFormatter.formatDateTime(actor.delegationExpiresAtMillis)} — تعمل حالياً بوضع الإشراف والقراءة والتقارير فقط.'
        : activeDelegation
            ? 'تفويض إداري نشط: ${activeLabels.join(' • ')}'
                '${actor.delegationExpiresAtMillis > 0 ? ' (ينتهي في ${ArabicDateTimeFormatter.formatDateTime(actor.delegationExpiresAtMillis)})' : ' (دائم)'}'
            : 'وضع إشراف العميد (قراءة وتقارير فقط): لم تُمنح صلاحيات تنفيذية حالياً، ويمكنك متابعة المؤشرات وتصدير التقارير.';

    return Container(
      key: const ValueKey<String>('dean_delegation_banner'),
      padding: const EdgeInsets.all(14),
      decoration: BoxDecoration(
        color: bg,
        borderRadius: BorderRadius.circular(16),
      ),
      child: Row(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          Icon(
            expired
                ? Icons.gpp_bad_outlined
                : activeDelegation
                    ? Icons.verified_user_outlined
                    : Icons.shield_outlined,
            color: fg,
          ),
          const SizedBox(width: 10),
          Expanded(
            child: Text(
              message,
              style: Theme.of(context).textTheme.bodySmall?.copyWith(
                    color: fg,
                    fontWeight: FontWeight.w600,
                  ),
            ),
          ),
        ],
      ),
    );
  }

  Future<void> _editUserRole(
    BuildContext context,
    UserProfile target,
    String activeDeptId,
  ) async {
    final res = await showRoleAssignmentDialog(
      context: context,
      actor: widget.actor,
      target: target,
      departments: widget.departments,
      activeDepartmentId: activeDeptId,
    );
    if (res == null) return;
    try {
      await ref.read(governanceServiceProvider).assignRole(
            actor: widget.actor,
            targetUser: target,
            newRole: res.newRole,
            assignedDepartmentIds: res.assignedDepartmentIds,
            assignedCourseCodes: res.assignedCourseCodes,
            canManageDepartmentHeads: res.canManageDepartmentHeads,
            canApproveStudents: res.canApproveStudents,
            canManageContentAndSchedules: res.canManageContentAndSchedules,
            delegationExpiresAtMillis: res.delegationExpiresAtMillis,
          );
      _snack('تم تحديث التكليف الأكاديمي بنجاح.');
    } catch (e) {
      _snack('$e');
    }
  }
}

class _SectionHeader extends StatelessWidget {
  const _SectionHeader({required this.icon, required this.title});

  final IconData icon;
  final String title;

  @override
  Widget build(BuildContext context) {
    final scheme = Theme.of(context).colorScheme;
    return Row(
      children: [
        Icon(icon, size: 19, color: scheme.primary),
        const SizedBox(width: 8),
        Expanded(
          child: Text(
            title,
            style: Theme.of(context).textTheme.titleSmall?.copyWith(
                  fontWeight: FontWeight.w700,
                ),
          ),
        ),
      ],
    );
  }
}

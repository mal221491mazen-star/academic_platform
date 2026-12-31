import 'package:collection/collection.dart';
import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';

import '../../core/l10n/app_strings.dart';
import '../../core/models/academic_catalog_models.dart';
import '../../core/models/academic_enums.dart';
import '../../core/models/academic_post.dart';
import '../../core/models/roster_and_audit_models.dart';
import '../../core/models/user_profile.dart';
import '../../core/services/catalog_service.dart';
import '../../core/theme/app_colors.dart';
import '../../core/ui/shared_widgets.dart';
import '../schedule/schedule_import_screen.dart';
import '../schedule/schedule_models.dart';
import 'admin_governance_dialogs.dart';
import 'governance_report_exporter.dart';
import 'governance_service.dart';
import 'student_import_screen.dart';

enum _AdminUserFilter {
  all('الكل'),
  pending('قيد المراجعة'),
  staff('الكادر الأكاديمي'),
  students('الطلاب');

  const _AdminUserFilter(this.arabicLabel);
  final String arabicLabel;
}

/// 3-Tab Governance & Department Administration Screen mirroring Kotlin `AdminManagementScreen.kt` 1:1.
class AdminManagementScreen extends ConsumerStatefulWidget {
  const AdminManagementScreen({
    super.key,
    required this.actor,
    required this.activeDepartmentId,
    required this.departments,
    required this.majors,
    required this.groups,
    required this.managedUsers,
    required this.roster,
    required this.affiliationRequests,
    required this.posts,
    required this.auditLogs,
    this.colleges = DefaultAcademicCatalog.colleges,
    this.schedules = const [],
    this.importBatches = const [],
    this.onSelectDepartment,
    this.onOpenDeanDashboard,
    this.onQuickNavigateTab,
  });

  final UserProfile actor;
  final String activeDepartmentId;
  final List<College> colleges;
  final List<Department> departments;
  final List<Major> majors;
  final List<StudyGroup> groups;
  final List<UserProfile> managedUsers;
  final List<StudentRosterEntry> roster;
  final List<AffiliationChangeRequest> affiliationRequests;
  final List<AcademicPost> posts;
  final List<AuditLogEntry> auditLogs;
  final List<CourseScheduleEntry> schedules;
  final List<ImportBatchRecord> importBatches;
  final ValueChanged<String>? onSelectDepartment;
  final VoidCallback? onOpenDeanDashboard;
  final ValueChanged<PortalTab>? onQuickNavigateTab;

  @override
  ConsumerState<AdminManagementScreen> createState() =>
      _AdminManagementScreenState();
}

class _AdminManagementScreenState extends ConsumerState<AdminManagementScreen> {
  String _userSearch = '';
  _AdminUserFilter _userFilter = _AdminUserFilter.all;
  bool _busy = false;

  void _snack(String msg) {
    if (!mounted) return;
    ScaffoldMessenger.of(context).showSnackBar(SnackBar(content: Text(msg)));
  }

  String _deptName(String id) =>
      widget.departments.where((d) => d.id == id).map((d) => d.nameAr).firstOrNull ??
      (id.isEmpty ? 'عام' : id);

  bool _canAssignRoleTo(UserProfile target) {
    final actor = widget.actor;
    if (target.uid == actor.uid) return false;
    if (actor.isSystemAdmin) return true;
    if (target.isSystemAdmin) return false;
    if (actor.isDean &&
        actor.canManageDepartmentHeadsIn(widget.activeDepartmentId)) {
      return target.role != UserRole.dean;
    }
    if (actor.isDepartmentHead &&
        actor.assignedDepartmentIds.contains(widget.activeDepartmentId)) {
      return target.role == UserRole.student ||
          target.role == UserRole.facultyMember;
    }
    return false;
  }

  @override
  Widget build(BuildContext context) {
    final scheme = Theme.of(context).colorScheme;
    final actor = widget.actor;
    final deptId = widget.activeDepartmentId;

    final switchableDepts = actor.isSystemAdmin
        ? widget.departments
        : widget.departments
            .where((d) => actor.assignedDepartmentIds.contains(d.id))
            .toList();

    final usersTabLabel = actor.isDepartmentHead
        ? 'الطلاب والطلبات'
        : 'المستخدمون والطلبات';

    return DefaultTabController(
      length: 3,
      child: Center(
        child: ConstrainedBox(
          constraints: const BoxConstraints(maxWidth: 900),
          child: Column(
            children: [
              // Expired delegation warning banner
              if (actor.hasExpiredDelegation())
                Padding(
                  padding: const EdgeInsets.fromLTRB(16, 10, 16, 0),
                  child: Container(
                    padding: const EdgeInsets.all(12),
                    decoration: BoxDecoration(
                      color: scheme.errorContainer,
                      borderRadius: BorderRadius.circular(14),
                    ),
                    child: Row(
                      children: [
                        Icon(
                          Icons.gpp_bad_outlined,
                          color: scheme.onErrorContainer,
                          size: 20,
                        ),
                        const SizedBox(width: 10),
                        Expanded(
                          child: Text(
                            'انتهت صلاحية التفويض الإداري المؤقت — تعمل الآن بوضع القراءة والإشراف فقط.',
                            style: Theme.of(context)
                                .textTheme
                                .bodySmall
                                ?.copyWith(
                                  color: scheme.onErrorContainer,
                                  fontWeight: FontWeight.w600,
                                ),
                          ),
                        ),
                      ],
                    ),
                  ),
                ),

              // Multi-department switcher chips for Dean / SystemAdmin / multi-dept Head
              if (switchableDepts.length > 1)
                Padding(
                  padding: const EdgeInsets.fromLTRB(16, 10, 16, 4),
                  child: SizedBox(
                    height: 38,
                    child: ListView.separated(
                      scrollDirection: Axis.horizontal,
                      itemCount: switchableDepts.length,
                      separatorBuilder: (_, __) => const SizedBox(width: 8),
                      itemBuilder: (_, idx) {
                        final d = switchableDepts[idx];
                        return ChoiceChip(
                          key: ValueKey<String>('admin_dept_chip_${d.id}'),
                          label: Text(d.nameAr),
                          selected: d.id == deptId,
                          onSelected: (_) =>
                              widget.onSelectDepartment?.call(d.id),
                        );
                      },
                    ),
                  ),
                ),

              // 3 Kotlin-matching Admin tabs
              TabBar(
                key: const ValueKey<String>('admin_tab_bar'),
                labelStyle: Theme.of(context).textTheme.labelLarge?.copyWith(
                      fontWeight: FontWeight.w700,
                    ),
                tabs: [
                  const Tab(text: 'الإدارة والمحتوى'),
                  Tab(text: usersTabLabel),
                  const Tab(text: 'الهيكل والتدقيق'),
                ],
              ),

              Expanded(
                child: TabBarView(
                  children: [
                    _buildOverviewTab(context),
                    _buildUsersAndRequestsTab(context),
                    _buildStructureAndAuditTab(context),
                  ],
                ),
              ),
            ],
          ),
        ),
      ),
    );
  }

  // ---------------------------------------------------------------------------
  // TAB 1: الإدارة والمحتوى
  // ---------------------------------------------------------------------------
  Widget _buildOverviewTab(BuildContext context) {
    final scheme = Theme.of(context).colorScheme;
    final actor = widget.actor;
    final deptId = widget.activeDepartmentId;

    final deptPosts = widget.posts
        .where((p) => deptId.isEmpty || p.departmentId == deptId)
        .toList();
    final draftPosts =
        deptPosts.where((p) => p.status == PostStatus.draft).length;
    final deptStudents = widget.managedUsers
        .where(
          (u) =>
              !u.isStaff &&
              !u.isFacultyMember &&
              (deptId.isEmpty || u.departmentId == deptId),
        )
        .toList();
    final approvedCount = deptStudents.where((u) => u.isApproved).length;
    final pendingCount = deptStudents
        .where((u) => u.verificationStatus == VerificationStatus.pending)
        .length;

    final canApprove = actor.canApproveStudentsIn(deptId);
    final canManageContent = actor.canManageDepartmentContentIn(deptId);

    return ListView(
      padding: const EdgeInsets.fromLTRB(16, 14, 16, 96),
      children: [
        // 4 KPI StatTiles (2x2 grid)
        GridView.count(
          crossAxisCount: 2,
          shrinkWrap: true,
          physics: const NeverScrollableScrollPhysics(),
          mainAxisSpacing: 10,
          crossAxisSpacing: 10,
          childAspectRatio: 1.85,
          children: [
            StatTile(
              key: const ValueKey<String>('admin_stat_posts'),
              title: 'المنشورات',
              value: '${deptPosts.length}',
              accentColor: scheme.primary,
            ),
            StatTile(
              key: const ValueKey<String>('admin_stat_approved'),
              title: 'المعتمدون',
              value: '$approvedCount',
              accentColor: AppColors.statusApprovedFg,
            ),
            StatTile(
              key: const ValueKey<String>('admin_stat_pending'),
              title: 'بانتظار الاعتماد',
              value: '$pendingCount',
              accentColor: AppColors.statusPendingFg,
            ),
            StatTile(
              key: const ValueKey<String>('admin_stat_drafts'),
              title: 'المسودات',
              value: '$draftPosts',
              accentColor: AppColors.warmGold,
            ),
          ],
        ),
        const SizedBox(height: 14),

        // Prominent Dean Oversight Dashboard button for Dean & System Admin
        if (actor.isDean || actor.isSystemAdmin) ...[
          FilledButton.icon(
            key: const ValueKey<String>('open_dean_dashboard_button'),
            style: FilledButton.styleFrom(
              minimumSize: const Size.fromHeight(50),
              backgroundColor: AppColors.deepAcademicTeal,
            ),
            onPressed: widget.onOpenDeanDashboard,
            icon: const Icon(Icons.analytics_outlined),
            label: const Text('فتح لوحة إشراف العميد والتقارير'),
          ),
          const SizedBox(height: 14),
        ],

        // Quick Actions Row
        Text(
          'إجراءات سريعة',
          style: Theme.of(context).textTheme.titleSmall?.copyWith(
                fontWeight: FontWeight.w700,
              ),
        ),
        const SizedBox(height: 8),
        Wrap(
          spacing: 8,
          runSpacing: 8,
          children: [
            if (canManageContent)
              FilledButton.tonalIcon(
                key: const ValueKey<String>('admin_quick_publish_post'),
                onPressed: () =>
                    widget.onQuickNavigateTab?.call(PortalTab.feed),
                icon: const Icon(Icons.campaign_rounded, size: 18),
                label: const Text('نشر إعلان'),
              ),
            if (canApprove)
              FilledButton.icon(
                key: const ValueKey<String>('admin_import_roster_button'),
                onPressed: () {
                  Navigator.of(context).push(
                    MaterialPageRoute<void>(
                      builder: (_) => StudentImportScreen(
                        actor: actor,
                        departmentId: deptId,
                        departments: widget.departments,
                        majors: widget.majors,
                        groups: widget.groups,
                        existingRoster: widget.roster,
                      ),
                    ),
                  );
                },
                icon: const Icon(Icons.upload_file_rounded, size: 18),
                label: const Text('استيراد الطلاب Excel'),
              ),
            if (canManageContent)
              OutlinedButton.icon(
                key: const ValueKey<String>('admin_import_schedule_button'),
                onPressed: () {
                  Navigator.of(context).push(
                    MaterialPageRoute<void>(
                      builder: (_) => ScheduleImportScreen(
                        actor: actor,
                        departmentId: deptId,
                        departments: widget.departments,
                        majors: widget.majors,
                        groups: widget.groups,
                        existingSchedules: widget.schedules,
                      ),
                    ),
                  );
                },
                icon: const Icon(Icons.calendar_month_rounded, size: 18),
                label: const Text('استيراد الجدول Excel'),
              ),
          ],
        ),
        const SizedBox(height: 18),

        // Recent Department Posts
        Text(
          'أحدث منشورات القسم (${deptPosts.length})',
          style: Theme.of(context).textTheme.titleSmall?.copyWith(
                fontWeight: FontWeight.w700,
              ),
        ),
        const SizedBox(height: 8),
        if (deptPosts.isEmpty)
          const EmptyAcademicState(
            icon: Icons.campaign_outlined,
            title: 'لا توجد منشورات في هذا القسم بعد',
            subtitle: 'يمكن للكادر نشر الإعلانات والمهام من تبويب إعلانات القسم.',
          )
        else
          for (final post in deptPosts.take(10))
            Padding(
              padding: const EdgeInsets.only(bottom: 10),
              child: AcademicPostCard(
                post: post,
                audienceText: _deptName(post.departmentId),
                showStatusChip: true,
                onTap: () => widget.onQuickNavigateTab?.call(PortalTab.feed),
              ),
            ),
      ],
    );
  }

  // ---------------------------------------------------------------------------
  // TAB 2: المستخدمون والطلبات (أو الطلاب والطلبات)
  // ---------------------------------------------------------------------------
  Widget _buildUsersAndRequestsTab(BuildContext context) {
    final scheme = Theme.of(context).colorScheme;
    final actor = widget.actor;
    final deptId = widget.activeDepartmentId;
    final canApprove = actor.canApproveStudentsIn(deptId);

    final pendingAffiliation = widget.affiliationRequests
        .where(
          (r) =>
              r.status == AffiliationRequestStatus.pending &&
              (deptId.isEmpty ||
                  r.currentDepartmentId == deptId ||
                  r.requestedDepartmentId == deptId),
        )
        .toList();

    final deptUsers = widget.managedUsers.where((u) {
      if (deptId.isNotEmpty &&
          u.departmentId != deptId &&
          !u.assignedDepartmentIds.contains(deptId)) {
        return false;
      }
      switch (_userFilter) {
        case _AdminUserFilter.all:
          break;
        case _AdminUserFilter.pending:
          if (u.verificationStatus != VerificationStatus.pending) return false;
        case _AdminUserFilter.staff:
          if (!u.isStaff && !u.isFacultyMember) return false;
        case _AdminUserFilter.students:
          if (u.isStaff || u.isFacultyMember) return false;
      }
      final q = _userSearch.trim().toLowerCase();
      if (q.isEmpty) return true;
      return u.displayName.toLowerCase().contains(q) ||
          u.studentNumber.toLowerCase().contains(q) ||
          u.role.arabicLabel.contains(q);
    }).toList()
      ..sort((a, b) {
        if (a.verificationStatus == VerificationStatus.pending &&
            b.verificationStatus != VerificationStatus.pending) {
          return -1;
        }
        if (b.verificationStatus == VerificationStatus.pending &&
            a.verificationStatus != VerificationStatus.pending) {
          return 1;
        }
        return a.displayName.compareTo(b.displayName);
      });

    return ListView(
      padding: const EdgeInsets.fromLTRB(16, 12, 16, 96),
      children: [
        FlutterPillSearchBar(
          query: _userSearch,
          onQueryChange: (v) => setState(() => _userSearch = v),
          placeholderText: 'ابحث بالاسم أو الرقم الجامعي...',
          resultCountLabel: '${deptUsers.length} حساب',
          testKey: 'admin_users_search',
        ),
        const SizedBox(height: 10),
        SingleChildScrollView(
          scrollDirection: Axis.horizontal,
          child: Row(
            children: [
              for (final f in _AdminUserFilter.values)
                Padding(
                  padding: const EdgeInsetsDirectional.only(end: 8),
                  child: FilterChip(
                    key: ValueKey<String>('admin_user_filter_${f.name}'),
                    label: Text(f.arabicLabel),
                    selected: _userFilter == f,
                    onSelected: (_) => setState(() => _userFilter = f),
                  ),
                ),
            ],
          ),
        ),

        // Pending Affiliation Change Requests Section
        if (pendingAffiliation.isNotEmpty) ...[
          const SizedBox(height: 14),
          Row(
            children: [
              Icon(Icons.swap_horiz_rounded, size: 19, color: scheme.secondary),
              const SizedBox(width: 6),
              Text(
                'طلبات تعديل الانتساب المعلقة (${pendingAffiliation.length})',
                style: Theme.of(context).textTheme.titleSmall?.copyWith(
                      fontWeight: FontWeight.w700,
                    ),
              ),
            ],
          ),
          const SizedBox(height: 8),
          for (final req in pendingAffiliation)
            Card(
              margin: const EdgeInsets.only(bottom: 10),
              child: Padding(
                padding: const EdgeInsets.all(14),
                child: Column(
                  crossAxisAlignment: CrossAxisAlignment.start,
                  children: [
                    Row(
                      children: [
                        Expanded(
                          child: Text(
                            '${req.studentName} (${req.currentStudentNumber})',
                            style: Theme.of(context)
                                .textTheme
                                .titleSmall
                                ?.copyWith(fontWeight: FontWeight.w700),
                          ),
                        ),
                        const StatusPill(
                          text: 'طلب تعديل',
                          bg: AppColors.statusPendingBg,
                          fg: AppColors.statusPendingFg,
                        ),
                      ],
                    ),
                    const SizedBox(height: 6),
                    Text(
                      'المطلوب: ${_deptName(req.requestedDepartmentId)} • ${req.requestedAcademicYear.arabicLabel}',
                      style: Theme.of(context).textTheme.bodySmall,
                    ),
                    const SizedBox(height: 2),
                    Text(
                      'السبب: ${req.reason}',
                      style: Theme.of(context).textTheme.bodySmall?.copyWith(
                            color: scheme.onSurfaceVariant,
                          ),
                    ),
                    if (canApprove) ...[
                      const SizedBox(height: 10),
                      Wrap(
                        spacing: 8,
                        children: [
                          FilledButton.tonal(
                            onPressed: () => _reviewAffiliation(
                              req,
                              AffiliationRequestStatus.approved,
                              'تمت الموافقة على التعديل.',
                            ),
                            child: const Text('موافقة'),
                          ),
                          OutlinedButton(
                            onPressed: () =>
                                _promptRejectAffiliation(context, req),
                            child: const Text('رفض'),
                          ),
                        ],
                      ),
                    ],
                  ],
                ),
              ),
            ),
        ],

        const SizedBox(height: 14),
        if (deptUsers.isEmpty)
          const EmptyAcademicState(
            icon: Icons.people_outline_rounded,
            title: 'لا توجد حسابات مطابقة',
            subtitle: 'جرّب تغيير الفلتر أو البحث باسم أو رقم جامعي آخر.',
          )
        else
          for (final u in deptUsers)
            _buildUserCard(
              context,
              user: u,
              canApprove: canApprove && !u.isStaff && !u.isFacultyMember,
              canEditRole: _canAssignRoleTo(u),
            ),
      ],
    );
  }

  Widget _buildUserCard(
    BuildContext context, {
    required UserProfile user,
    required bool canApprove,
    required bool canEditRole,
  }) {
    final scheme = Theme.of(context).colorScheme;
    return Card(
      margin: const EdgeInsets.only(bottom: 10),
      child: Padding(
        padding: const EdgeInsets.all(14),
        child: Column(
          crossAxisAlignment: CrossAxisAlignment.start,
          children: [
            Row(
              children: [
                CircleAvatar(
                  radius: 20,
                  backgroundColor: user.isStaff || user.isFacultyMember
                      ? scheme.primaryContainer
                      : scheme.surfaceContainerHighest,
                  foregroundColor: user.isStaff || user.isFacultyMember
                      ? scheme.onPrimaryContainer
                      : scheme.onSurfaceVariant,
                  child: Icon(
                    user.isStaff
                        ? Icons.admin_panel_settings_outlined
                        : user.isFacultyMember
                            ? Icons.school_outlined
                            : Icons.person_outline_rounded,
                    size: 20,
                  ),
                ),
                const SizedBox(width: 10),
                Expanded(
                  child: Column(
                    crossAxisAlignment: CrossAxisAlignment.start,
                    children: [
                      Text(
                        user.displayName.isEmpty
                            ? (user.studentNumber.isEmpty
                                ? user.uid
                                : user.studentNumber)
                            : user.displayName,
                        style: Theme.of(context).textTheme.titleSmall?.copyWith(
                              fontWeight: FontWeight.w700,
                            ),
                      ),
                      const SizedBox(height: 2),
                      Text(
                        [
                          user.role.arabicLabel,
                          if (user.studentNumber.isNotEmpty)
                            'الرقم: ${user.studentNumber}',
                          if (user.academicYear != AcademicYear.all)
                            user.academicYear.arabicLabel,
                        ].join(' • '),
                        style: Theme.of(context).textTheme.bodySmall?.copyWith(
                              color: scheme.onSurfaceVariant,
                            ),
                      ),
                    ],
                  ),
                ),
                VerificationStatusChip(status: user.verificationStatus),
              ],
            ),
            if (user.assignedCourseCodes.isNotEmpty) ...[
              const SizedBox(height: 6),
              Text(
                'المقررات المسندة: ${user.assignedCourseCodes.join('، ')}',
                style: Theme.of(context).textTheme.labelSmall?.copyWith(
                      color: scheme.primary,
                      fontWeight: FontWeight.w600,
                    ),
              ),
            ],
            if (user.statusReason.trim().isNotEmpty) ...[
              const SizedBox(height: 6),
              Text(
                'ملاحظة الحالة: ${user.statusReason}',
                style: Theme.of(context).textTheme.bodySmall?.copyWith(
                      color: scheme.error,
                    ),
              ),
            ],
            if (canApprove || canEditRole) ...[
              const SizedBox(height: 10),
              Wrap(
                spacing: 8,
                runSpacing: 8,
                children: [
                  if (canApprove && !user.isApproved)
                    FilledButton.tonalIcon(
                      key: ValueKey<String>('approve_student_${user.uid}'),
                      onPressed: () => _reviewStudent(
                        user,
                        VerificationStatus.approved,
                        '',
                      ),
                      icon: const Icon(Icons.check_circle_outline, size: 17),
                      label: const Text('اعتماد'),
                    ),
                  if (canApprove &&
                      user.verificationStatus != VerificationStatus.rejected)
                    OutlinedButton(
                      key: ValueKey<String>('reject_student_${user.uid}'),
                      onPressed: () => _promptStudentReason(
                        context,
                        user,
                        VerificationStatus.rejected,
                      ),
                      child: const Text('رفض'),
                    ),
                  if (canApprove &&
                      user.verificationStatus != VerificationStatus.suspended)
                    OutlinedButton(
                      key: ValueKey<String>('suspend_student_${user.uid}'),
                      style: OutlinedButton.styleFrom(
                        foregroundColor: scheme.error,
                      ),
                      onPressed: () => _promptStudentReason(
                        context,
                        user,
                        VerificationStatus.suspended,
                      ),
                      child: const Text('تعليق'),
                    ),
                  if (canEditRole)
                    OutlinedButton.icon(
                      key: ValueKey<String>('assign_role_${user.uid}'),
                      onPressed: () => _openAssignRoleDialog(context, user),
                      icon: const Icon(Icons.manage_accounts_outlined, size: 17),
                      label: const Text('تعديل الدور'),
                    ),
                ],
              ),
            ],
          ],
        ),
      ),
    );
  }

  // ---------------------------------------------------------------------------
  // TAB 3: الهيكل والتدقيق
  // ---------------------------------------------------------------------------
  Widget _buildStructureAndAuditTab(BuildContext context) {
    final scheme = Theme.of(context).colorScheme;
    final actor = widget.actor;
    final deptId = widget.activeDepartmentId;
    final activeDept =
        widget.departments.where((d) => d.id == deptId).firstOrNull;
    final deptMajors =
        widget.majors.where((m) => m.departmentId == deptId).toList();
    final deptGroups =
        widget.groups.where((g) => g.departmentId == deptId).toList();
    final canManageStructure =
        actor.isSystemAdmin || actor.canManageDepartmentContentIn(deptId);

    return ListView(
      padding: const EdgeInsets.fromLTRB(16, 14, 16, 96),
      children: [
        // CSV Export Card
        Card(
          child: ListTile(
            key: const ValueKey<String>('admin_export_csv_button'),
            leading: CircleAvatar(
              backgroundColor: scheme.primaryContainer,
              foregroundColor: scheme.onPrimaryContainer,
              child: const Icon(Icons.table_view_rounded),
            ),
            title: const Text('تصدير التقرير الإداري الشامل (CSV)'),
            subtitle: const Text(
              'يشمل إحصائيات القسم والمنشورات والحسابات وسجل التدقيق',
            ),
            trailing: _busy
                ? const SizedBox(
                    width: 20,
                    height: 20,
                    child: CircularProgressIndicator(strokeWidth: 2),
                  )
                : const Icon(Icons.share_outlined),
            onTap: _busy
                ? null
                : () async {
                    setState(() => _busy = true);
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
                      if (mounted) setState(() => _busy = false);
                    }
                  },
          ),
        ),
        const SizedBox(height: 12),

        // Academic Structure Card (Add Department / Major / Study Group)
        Card(
          child: Padding(
            padding: const EdgeInsets.all(14),
            child: Column(
              crossAxisAlignment: CrossAxisAlignment.start,
              children: [
                Text(
                  'الهيكل الأكاديمي — ${activeDept?.nameAr ?? 'القسم'}',
                  style: Theme.of(context).textTheme.titleSmall?.copyWith(
                        fontWeight: FontWeight.w700,
                      ),
                ),
                const SizedBox(height: 6),
                Text(
                  'التخصصات (${deptMajors.length}): ${deptMajors.isEmpty ? 'لا يوجد' : deptMajors.map((m) => m.nameAr).join(' • ')}',
                  style: Theme.of(context).textTheme.bodySmall,
                ),
                const SizedBox(height: 4),
                Text(
                  'المجموعات (${deptGroups.length}): ${deptGroups.isEmpty ? 'لا يوجد' : deptGroups.map((g) => g.nameAr).join(' • ')}',
                  style: Theme.of(context).textTheme.bodySmall,
                ),
                if (canManageStructure) ...[
                  const SizedBox(height: 12),
                  Wrap(
                    spacing: 8,
                    runSpacing: 8,
                    children: [
                      if (actor.isSystemAdmin)
                        FilledButton.tonalIcon(
                          key: const ValueKey<String>('admin_add_dept_btn'),
                          onPressed: () => _handleAddDepartment(context),
                          icon: const Icon(Icons.add_business_outlined, size: 18),
                          label: const Text('إضافة قسم'),
                        ),
                      if (activeDept != null)
                        OutlinedButton.icon(
                          key: const ValueKey<String>('admin_add_major_btn'),
                          onPressed: () =>
                              _handleAddMajor(context, activeDept),
                          icon: const Icon(Icons.school_outlined, size: 18),
                          label: const Text('إضافة تخصص'),
                        ),
                      if (activeDept != null)
                        OutlinedButton.icon(
                          key: const ValueKey<String>('admin_add_group_btn'),
                          onPressed: () => _handleAddStudyGroup(
                            context,
                            activeDept,
                            deptMajors,
                          ),
                          icon: const Icon(Icons.groups_outlined, size: 18),
                          label: const Text('مجموعة A/B'),
                        ),
                    ],
                  ),
                ],
              ],
            ),
          ),
        ),

        // System Admin Optional Sample Data Seed Card
        if (actor.isSystemAdmin) ...[
          const SizedBox(height: 12),
          Card(
            child: Padding(
              padding: const EdgeInsets.all(14),
              child: Column(
                crossAxisAlignment: CrossAxisAlignment.start,
                children: [
                  Text(
                    AppStrings.adminSeedSampleTitle,
                    style: Theme.of(context)
                        .textTheme
                        .titleSmall
                        ?.copyWith(fontWeight: FontWeight.w700),
                  ),
                  const SizedBox(height: 6),
                  Text(
                    AppStrings.adminSeedSampleDesc,
                    style: Theme.of(context).textTheme.bodySmall,
                  ),
                  const SizedBox(height: 10),
                  OutlinedButton.icon(
                    key: const ValueKey<String>('admin_seed_sample_button'),
                    onPressed:
                        _busy ? null : () => _confirmSeedSampleData(context),
                    icon: const Icon(Icons.auto_fix_high_rounded, size: 18),
                    label: const Text(AppStrings.adminSeedSampleButton),
                  ),
                ],
              ),
            ),
          ),
        ],

        // Recent Import Batches
        if (widget.importBatches.isNotEmpty) ...[
          const SizedBox(height: 16),
          Text(
            'أحدث عمليات الاستيراد (${widget.importBatches.length})',
            style: Theme.of(context).textTheme.titleSmall?.copyWith(
                  fontWeight: FontWeight.w700,
                ),
          ),
          const SizedBox(height: 8),
          for (final b in widget.importBatches.take(5))
            Card(
              margin: const EdgeInsets.only(bottom: 8),
              child: ListTile(
                leading: Icon(
                  b.importType == 'SCHEDULE'
                      ? Icons.calendar_month_outlined
                      : Icons.upload_file_outlined,
                  color: scheme.primary,
                ),
                title: Text(b.fileName.isEmpty ? b.importType : b.fileName),
                subtitle: Text(
                  '${b.uploadedByName} • إضافة ${b.createdCount} • تحديث ${b.updatedCount} • أخطاء ${b.failedCount}',
                ),
              ),
            ),
        ],

        // Audit Logs
        const SizedBox(height: 16),
        Text(
          'سجل التدقيق والحوكمة (${widget.auditLogs.length})',
          style: Theme.of(context).textTheme.titleSmall?.copyWith(
                fontWeight: FontWeight.w700,
              ),
        ),
        const SizedBox(height: 8),
        if (widget.auditLogs.isEmpty)
          const EmptyAcademicState(
            icon: Icons.history_rounded,
            title: 'سجل التدقيق فارغ',
            subtitle: 'تُوثّق جميع قرارات الاعتماد وإسناد الأدوار والاستيراد هنا.',
          )
        else
          for (final log in widget.auditLogs)
            Card(
              margin: const EdgeInsets.only(bottom: 8),
              child: ListTile(
                leading: Icon(
                  Icons.verified_user_outlined,
                  color: scheme.primary,
                ),
                title: Text(log.summary.isEmpty ? log.action : log.summary),
                subtitle: Text(
                  '${log.actorName} • ${log.action} • ${ArabicDateTimeFormatter.formatDateTime(log.createdAtMillis)}',
                ),
              ),
            ),
      ],
    );
  }

  // ---------------------------------------------------------------------------
  // Actions
  // ---------------------------------------------------------------------------
  Future<void> _reviewStudent(
    UserProfile student,
    VerificationStatus decision,
    String reason,
  ) async {
    try {
      await ref.read(governanceServiceProvider).reviewStudentEnrollment(
            actor: widget.actor,
            targetStudent: student,
            decision: decision,
            reason: reason,
          );
      _snack('تم تحديث حالة الطالب بنجاح.');
    } catch (e) {
      _snack('$e');
    }
  }

  Future<void> _promptStudentReason(
    BuildContext context,
    UserProfile student,
    VerificationStatus decision,
  ) async {
    final isSuspend = decision == VerificationStatus.suspended;
    final reason = await showStudentStatusReasonDialog(
      context: context,
      title: isSuspend ? 'تعليق حساب الطالب' : 'رفض طلب التحقق',
      subtitle:
          'سيظهر هذا السبب للطالب (${student.displayName}) ويُوثّق في سجل التدقيق.',
      confirmLabel: isSuspend ? 'تأكيد التعليق' : 'تأكيد الرفض',
    );
    if (reason == null) return;
    await _reviewStudent(student, decision, reason);
  }

  Future<void> _reviewAffiliation(
    AffiliationChangeRequest req,
    AffiliationRequestStatus decision,
    String note,
  ) async {
    try {
      await ref.read(governanceServiceProvider).reviewAffiliationChangeRequest(
            actor: widget.actor,
            request: req,
            decision: decision,
            reviewNote: note,
          );
      _snack('تمت معالجة طلب تعديل الانتساب.');
    } catch (e) {
      _snack('$e');
    }
  }

  Future<void> _promptRejectAffiliation(
    BuildContext context,
    AffiliationChangeRequest req,
  ) async {
    final reason = await showStudentStatusReasonDialog(
      context: context,
      title: 'سبب رفض طلب تعديل الانتساب',
      subtitle: 'اكتب سبباً واضحاً للطالب (${req.studentName}).',
      confirmLabel: 'رفض الطلب',
    );
    if (reason == null) return;
    await _reviewAffiliation(req, AffiliationRequestStatus.rejected, reason);
  }

  Future<void> _openAssignRoleDialog(
    BuildContext context,
    UserProfile target,
  ) async {
    final res = await showRoleAssignmentDialog(
      context: context,
      actor: widget.actor,
      target: target,
      departments: widget.departments,
      activeDepartmentId: widget.activeDepartmentId,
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
      _snack('تم تحديث الدور الأكاديمي بنجاح.');
    } catch (e) {
      _snack('$e');
    }
  }

  Future<void> _handleAddDepartment(BuildContext context) async {
    final dept = await showAddDepartmentDialog(
      context: context,
      colleges: widget.colleges,
    );
    if (dept == null) return;
    try {
      await ref.read(catalogServiceProvider).saveDepartment(dept);
      _snack('تمت إضافة القسم بنجاح.');
    } catch (e) {
      _snack('تعذر حفظ القسم: $e');
    }
  }

  Future<void> _handleAddMajor(
    BuildContext context,
    Department dept,
  ) async {
    final major = await showAddMajorDialog(context: context, department: dept);
    if (major == null) return;
    try {
      await ref.read(catalogServiceProvider).saveMajor(major);
      _snack('تمت إضافة التخصص بنجاح.');
    } catch (e) {
      _snack('تعذر حفظ التخصص: $e');
    }
  }

  Future<void> _handleAddStudyGroup(
    BuildContext context,
    Department dept,
    List<Major> deptMajors,
  ) async {
    final group = await showAddStudyGroupDialog(
      context: context,
      department: dept,
      departmentMajors: deptMajors,
    );
    if (group == null) return;
    try {
      await ref.read(catalogServiceProvider).saveStudyGroup(group);
      _snack('تمت إضافة المجموعة الدراسية بنجاح.');
    } catch (e) {
      _snack('تعذر حفظ المجموعة: $e');
    }
  }

  Future<void> _confirmSeedSampleData(BuildContext context) async {
    final ok = await showDialog<bool>(
      context: context,
      builder: (ctx) => AlertDialog(
        title: const Text(AppStrings.adminSeedSampleDialogTitle),
        content: const Text(AppStrings.adminSeedSampleDialogBody),
        actions: [
          TextButton(
            onPressed: () => Navigator.pop(ctx, false),
            child: const Text(AppStrings.actionCancel),
          ),
          FilledButton(
            onPressed: () => Navigator.pop(ctx, true),
            child: const Text(AppStrings.adminSeedSampleConfirm),
          ),
        ],
      ),
    );
    if (ok != true) return;
    setState(() => _busy = true);
    try {
      await ref
          .read(governanceServiceProvider)
          .seedOptionalSamplePortalData(widget.actor);
      _snack(AppStrings.adminSeedSampleSuccess);
    } catch (_) {
      _snack(AppStrings.adminSeedSampleError);
    } finally {
      if (mounted) setState(() => _busy = false);
    }
  }
}

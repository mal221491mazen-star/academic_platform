import 'package:collection/collection.dart';
import 'package:firebase_auth/firebase_auth.dart';
import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';

import '../../core/l10n/app_strings.dart';
import '../../core/models/academic_catalog_models.dart';
import '../../core/models/academic_enums.dart';
import '../../core/models/academic_post.dart';
import '../../core/models/roster_and_audit_models.dart';
import '../../core/models/user_profile.dart';
import '../../core/notifications/notification_service.dart';
import '../../core/services/user_preferences_service.dart';
import '../../core/services/user_profile_service.dart';
import '../../core/theme/app_colors.dart';
import '../../core/ui/shared_widgets.dart';
import '../auth/auth_service.dart';
import '../governance/governance_report_exporter.dart';

/// Academic Profile & Settings Screen mirroring Kotlin `ProfileScreen.kt` 1:1.
class ProfileScreen extends ConsumerStatefulWidget {
  const ProfileScreen({
    super.key,
    required this.profile,
    required this.colleges,
    required this.departments,
    required this.majors,
    required this.groups,
    required this.managedUsers,
    required this.posts,
    required this.auditLogs,
    this.myAffiliationRequests = const [],
    this.userEmail,
    this.onOpenSavedAnnouncements,
    this.onOpenSavedRegulations,
  });

  final UserProfile profile;
  final List<College> colleges;
  final List<Department> departments;
  final List<Major> majors;
  final List<StudyGroup> groups;
  final List<UserProfile> managedUsers;
  final List<AcademicPost> posts;
  final List<AuditLogEntry> auditLogs;
  final List<AffiliationChangeRequest> myAffiliationRequests;
  final String? userEmail;
  final VoidCallback? onOpenSavedAnnouncements;
  final VoidCallback? onOpenSavedRegulations;

  @override
  ConsumerState<ProfileScreen> createState() => _ProfileScreenState();
}

class _ProfileScreenState extends ConsumerState<ProfileScreen> {
  bool _savingNotif = false;

  String _collegeName(String id) =>
      widget.colleges.where((c) => c.id == id).map((c) => c.nameAr).firstOrNull ??
      (id.isEmpty ? 'غير محدد' : id);

  String _deptName(String id) =>
      widget.departments.where((d) => d.id == id).map((d) => d.nameAr).firstOrNull ??
      (id.isEmpty ? 'غير محدد' : id);

  String _majorName(String id) =>
      widget.majors.where((m) => m.id == id).map((m) => m.nameAr).firstOrNull ??
      (id.isEmpty ? 'عام' : id);

  String _groupName(String id) =>
      widget.groups.where((g) => g.id == id).map((g) => g.nameAr).firstOrNull ??
      (id.isEmpty ? 'غير محددة' : id);

  String _resolveUserEmail() {
    if (widget.userEmail != null) return widget.userEmail!;
    try {
      return FirebaseAuth.instance.currentUser?.email ?? '';
    } catch (_) {
      return '';
    }
  }

  @override
  Widget build(BuildContext context) {
    final scheme = Theme.of(context).colorScheme;
    final p = widget.profile;
    final email = _resolveUserEmail();
    final prefs = ref.watch(userPreferencesProvider);
    final savedAnnouncementsCount = prefs.bookmarkedAnnouncementIds.length;
    final savedRegulationsCount = prefs.bookmarkedRegulationIds.length;

    final assignedDeptNames = p.assignedDepartmentIds
        .map(_deptName)
        .where((s) => s.isNotEmpty)
        .toList();

    final delegationFlags = <String>[
      if (p.canManageDepartmentHeads) 'إدارة رؤساء الأقسام',
      if (p.canApproveStudents) 'اعتماد الطلبة',
      if (p.canManageContentAndSchedules) 'إدارة المحتوى والجداول',
    ];

    return Center(
      child: ConstrainedBox(
        constraints: const BoxConstraints(maxWidth: 780),
        child: ListView(
          padding: const EdgeInsets.fromLTRB(16, 12, 16, 80),
          children: [
            // Identity & Academic Info Card
            Card(
              child: Padding(
                padding: const EdgeInsets.all(18),
                child: Column(
                  crossAxisAlignment: CrossAxisAlignment.start,
                  children: [
                    Row(
                      children: [
                        CircleAvatar(
                          radius: 30,
                          backgroundColor: scheme.primaryContainer,
                          foregroundColor: scheme.onPrimaryContainer,
                          child: const Icon(Icons.person_rounded, size: 32),
                        ),
                        const SizedBox(width: 14),
                        Expanded(
                          child: Column(
                            crossAxisAlignment: CrossAxisAlignment.start,
                            children: [
                              Text(
                                p.displayName.isEmpty
                                    ? 'مستخدم المنصة'
                                    : p.displayName,
                                style: Theme.of(context)
                                    .textTheme
                                    .titleMedium
                                    ?.copyWith(fontWeight: FontWeight.w700),
                              ),
                              if (email.isNotEmpty) ...[
                                const SizedBox(height: 2),
                                Text(
                                  email,
                                  style: Theme.of(context)
                                      .textTheme
                                      .bodySmall
                                      ?.copyWith(
                                        color: scheme.onSurfaceVariant,
                                      ),
                                ),
                              ],
                              const SizedBox(height: 6),
                              Wrap(
                                spacing: 6,
                                runSpacing: 6,
                                children: [
                                  StatusChip(
                                    label: p.role.arabicLabel,
                                    backgroundColor: scheme.primaryContainer,
                                    foregroundColor: scheme.onPrimaryContainer,
                                  ),
                                  VerificationStatusChip(
                                    status: p.verificationStatus,
                                  ),
                                ],
                              ),
                            ],
                          ),
                        ),
                      ],
                    ),
                    const Divider(height: 24),
                    if (!p.isStaff && !p.isFacultyMember)
                      _InfoRow(
                        label: 'الرقم الجامعي',
                        value:
                            p.studentNumber.isEmpty ? '—' : p.studentNumber,
                      ),
                    if (p.collegeId.isNotEmpty)
                      _InfoRow(
                        label: 'الكلية',
                        value: _collegeName(p.collegeId),
                      ),
                    _InfoRow(label: 'القسم', value: _deptName(p.departmentId)),
                    if (!p.isStaff && !p.isFacultyMember) ...[
                      _InfoRow(
                        label: 'التخصص',
                        value: _majorName(p.majorId),
                      ),
                      _InfoRow(
                        label: 'المجموعة',
                        value: _groupName(p.groupId),
                      ),
                      _InfoRow(
                        label: 'السنة الدراسية',
                        value: p.academicYear.arabicLabel,
                      ),
                    ],
                    if (assignedDeptNames.isNotEmpty)
                      _InfoRow(
                        label: 'الأقسام المكلّف بها',
                        value: assignedDeptNames.join('، '),
                      ),
                    if (p.assignedCourseCodes.isNotEmpty)
                      _InfoRow(
                        label: 'المقررات المسندة',
                        value: p.assignedCourseCodes.join('، '),
                      ),
                    if (p.isDean) ...[
                      _InfoRow(
                        label: 'تفويض العميد',
                        value: delegationFlags.isEmpty
                            ? 'إشراف وقراءة وتقارير فقط'
                            : p.hasExpiredDelegation()
                                ? 'منتهي الصلاحية (${delegationFlags.join(' • ')})'
                                : delegationFlags.join(' • '),
                      ),
                      if (p.delegationExpiresAtMillis > 0)
                        _InfoRow(
                          label: 'انتهاء التفويض',
                          value: ArabicDateTimeFormatter.formatDateTime(
                            p.delegationExpiresAtMillis,
                          ),
                        ),
                    ],
                    if (p.statusReason.trim().isNotEmpty)
                      _InfoRow(
                        label: 'ملاحظة الإدارة',
                        value: p.statusReason,
                      ),
                    if (p.isIdentityLockedForStudentEdit()) ...[
                      const SizedBox(height: 12),
                      Container(
                        padding: const EdgeInsets.all(10),
                        decoration: BoxDecoration(
                          color: scheme.surfaceContainerHighest,
                          borderRadius: BorderRadius.circular(12),
                        ),
                        child: const Row(
                          children: [
                            Icon(Icons.lock_outline_rounded, size: 18),
                            SizedBox(width: 8),
                            Expanded(
                              child: Text(
                                'تم توثيق هويتك الأكاديمية وقفل التعديل المباشر. لأي تغيير يرجى تقديم طلب تعديل انتساب.',
                              ),
                            ),
                          ],
                        ),
                      ),
                    ],
                  ],
                ),
              ),
            ),
            const SizedBox(height: 12),

            // Student's submitted Affiliation Change Requests History
            if (!p.isStaff &&
                !p.isFacultyMember &&
                widget.myAffiliationRequests.isNotEmpty) ...[
              Card(
                child: Padding(
                  padding: const EdgeInsets.all(14),
                  child: Column(
                    crossAxisAlignment: CrossAxisAlignment.start,
                    children: [
                      Text(
                        'سجل طلبات تعديل الانتساب (${widget.myAffiliationRequests.length})',
                        style: Theme.of(context).textTheme.titleSmall?.copyWith(
                              fontWeight: FontWeight.w700,
                            ),
                      ),
                      const SizedBox(height: 8),
                      for (final req in widget.myAffiliationRequests.take(5))
                        Padding(
                          padding: const EdgeInsets.only(bottom: 8),
                          child: Container(
                            padding: const EdgeInsets.all(10),
                            decoration: BoxDecoration(
                              color: scheme.surfaceContainerHighest
                                  .withValues(alpha: 0.45),
                              borderRadius: BorderRadius.circular(12),
                            ),
                            child: Column(
                              crossAxisAlignment: CrossAxisAlignment.start,
                              children: [
                                Row(
                                  children: [
                                    Expanded(
                                      child: Text(
                                        '${_deptName(req.requestedDepartmentId)} • ${req.requestedAcademicYear.arabicLabel}',
                                        style: Theme.of(context)
                                            .textTheme
                                            .labelMedium
                                            ?.copyWith(
                                              fontWeight: FontWeight.w700,
                                            ),
                                      ),
                                    ),
                                    _affiliationStatusPill(req.status),
                                  ],
                                ),
                                const SizedBox(height: 4),
                                Text(
                                  'السبب: ${req.reason}',
                                  style: Theme.of(context).textTheme.bodySmall,
                                ),
                                if (req.reviewNote.trim().isNotEmpty) ...[
                                  const SizedBox(height: 2),
                                  Text(
                                    'رد الإدارة: ${req.reviewNote}',
                                    style: Theme.of(context)
                                        .textTheme
                                        .bodySmall
                                        ?.copyWith(
                                          color: scheme.primary,
                                          fontWeight: FontWeight.w600,
                                        ),
                                  ),
                                ],
                              ],
                            ),
                          ),
                        ),
                    ],
                  ),
                ),
              ),
              const SizedBox(height: 12),
            ],

            // Saved Items & Bookmarks Quick-Access Card
            Card(
              key: const ValueKey<String>('profile_saved_items_card'),
              child: Padding(
                padding: const EdgeInsets.all(16),
                child: Column(
                  crossAxisAlignment: CrossAxisAlignment.start,
                  children: [
                    Row(
                      children: [
                        Icon(
                          Icons.bookmark_rounded,
                          size: 20,
                          color: scheme.secondary,
                        ),
                        const SizedBox(width: 8),
                        Expanded(
                          child: Column(
                            crossAxisAlignment: CrossAxisAlignment.start,
                            children: [
                              Text(
                                AppStrings.savedItemsTitle,
                                style: Theme.of(context)
                                    .textTheme
                                    .titleMedium
                                    ?.copyWith(fontWeight: FontWeight.w700),
                              ),
                              Text(
                                AppStrings.savedItemsSubtitle,
                                style: Theme.of(context)
                                    .textTheme
                                    .bodySmall
                                    ?.copyWith(color: scheme.onSurfaceVariant),
                              ),
                            ],
                          ),
                        ),
                      ],
                    ),
                    const SizedBox(height: 12),
                    Row(
                      children: [
                        Expanded(
                          child: InteractiveQuickStatPill(
                            testKey: 'profile_open_saved_announcements',
                            icon: Icons.campaign_rounded,
                            value: '$savedAnnouncementsCount',
                            label: AppStrings.savedAnnouncementsCount(
                              savedAnnouncementsCount,
                            ),
                            onTap: () => widget.onOpenSavedAnnouncements?.call(),
                          ),
                        ),
                        const SizedBox(width: 10),
                        Expanded(
                          child: InteractiveQuickStatPill(
                            testKey: 'profile_open_saved_regulations',
                            icon: Icons.gavel_rounded,
                            value: '$savedRegulationsCount',
                            label: AppStrings.savedRegulationsCount(
                              savedRegulationsCount,
                            ),
                            highlighted: savedRegulationsCount > 0,
                            onTap: () => widget.onOpenSavedRegulations?.call(),
                          ),
                        ),
                      ],
                    ),
                  ],
                ),
              ),
            ),
            const SizedBox(height: 12),

            // Appearance & Persisted Dark Mode Switcher Card
            Card(
              key: const ValueKey<String>('theme_preference_card'),
              child: Padding(
                padding: const EdgeInsets.all(16),
                child: Column(
                  crossAxisAlignment: CrossAxisAlignment.start,
                  children: [
                    Text(
                      AppStrings.themeSectionTitle,
                      style: Theme.of(context)
                          .textTheme
                          .titleMedium
                          ?.copyWith(fontWeight: FontWeight.w700),
                    ),
                    const SizedBox(height: 4),
                    Text(
                      AppStrings.themeSectionSubtitle,
                      style: Theme.of(context)
                          .textTheme
                          .bodySmall
                          ?.copyWith(color: scheme.onSurfaceVariant),
                    ),
                    const SizedBox(height: 12),
                    SizedBox(
                      width: double.infinity,
                      child: SegmentedButton<AppThemePreference>(
                        key: const ValueKey<String>('theme_mode_segmented'),
                        showSelectedIcon: false,
                        segments: const [
                          ButtonSegment<AppThemePreference>(
                            value: AppThemePreference.system,
                            icon: Icon(Icons.brightness_auto_rounded, size: 18),
                            label: Text(
                              AppStrings.themeModeSystem,
                              key: ValueKey<String>('theme_mode_system'),
                            ),
                          ),
                          ButtonSegment<AppThemePreference>(
                            value: AppThemePreference.light,
                            icon: Icon(Icons.light_mode_rounded, size: 18),
                            label: Text(
                              AppStrings.themeModeLight,
                              key: ValueKey<String>('theme_mode_light'),
                            ),
                          ),
                          ButtonSegment<AppThemePreference>(
                            value: AppThemePreference.dark,
                            icon: Icon(Icons.dark_mode_rounded, size: 18),
                            label: Text(
                              AppStrings.themeModeDark,
                              key: ValueKey<String>('theme_mode_dark'),
                            ),
                          ),
                        ],
                        selected: <AppThemePreference>{prefs.themePreference},
                        onSelectionChanged: (selection) {
                          if (selection.isNotEmpty) {
                            ref
                                .read(userPreferencesProvider.notifier)
                                .setThemePreference(selection.first);
                          }
                        },
                      ),
                    ),
                  ],
                ),
              ),
            ),
            const SizedBox(height: 12),

            // Notifications Toggle syncing FCM token
            Card(
              child: SwitchListTile(
                key: const ValueKey<String>('profile_notifications_switch'),
                title: const Text('استقبال التنبيهات الفورية وتذكيرات المهام'),
                subtitle: const Text(
                  'يؤدي التفعيل إلى تسجيل رمز الجهاز لتصلك الإعلانات العاجلة وتذكير الـ 24 ساعة.',
                ),
                value: p.notificationsEnabled,
                onChanged: _savingNotif
                    ? null
                    : (enabled) async {
                        setState(() => _savingNotif = true);
                        try {
                          await ref
                              .read(userProfileServiceProvider)
                              .updateDisplayNameAndNotifications(
                                uid: p.uid,
                                displayName: p.displayName,
                                notificationsEnabled: enabled,
                              );
                          await ref
                              .read(notificationServiceProvider)
                              .syncCurrentDeviceToken(
                                uid: p.uid,
                                notificationsEnabled: enabled,
                              );
                        } finally {
                          if (mounted) setState(() => _savingNotif = false);
                        }
                      },
              ),
            ),
            const SizedBox(height: 12),

            if (!p.isStaff && !p.isFacultyMember) ...[
              Card(
                child: ListTile(
                  key: const ValueKey<String>(
                    'profile_request_affiliation_button',
                  ),
                  leading: const Icon(Icons.swap_horiz_rounded),
                  title: const Text('طلب تعديل الانتساب الأكاديمي'),
                  subtitle: const Text(
                    'تغيير الكلية أو القسم أو التخصص أو المجموعة بموافقة رئيس القسم',
                  ),
                  trailing: const Icon(Icons.chevron_right_rounded),
                  onTap: () => _openAffiliationRequestDialog(context),
                ),
              ),
              const SizedBox(height: 12),
            ],

            Card(
              child: ListTile(
                key: const ValueKey<String>('profile_export_report_button'),
                leading: const Icon(Icons.download_rounded),
                title: const Text('تصدير ملخص أكاديمي (CSV)'),
                subtitle: const Text(
                  'ملف آمن بصلاحية دورك بدون بيانات اتصال شخصية',
                ),
                trailing: const Icon(Icons.share_outlined),
                onTap: () async {
                  try {
                    await GovernanceReportExporter.exportAndShareCsv(
                      actor: p,
                      departments: widget.departments,
                      users: widget.managedUsers,
                      posts: widget.posts,
                      auditLogs: widget.auditLogs,
                    );
                  } catch (e) {
                    if (context.mounted) {
                      ScaffoldMessenger.of(context).showSnackBar(
                        SnackBar(content: Text('تعذر تصدير التقرير: $e')),
                      );
                    }
                  }
                },
              ),
            ),
            const SizedBox(height: 20),

            OutlinedButton.icon(
              key: const ValueKey<String>('profile_sign_out_button'),
              style: OutlinedButton.styleFrom(
                minimumSize: const Size.fromHeight(48),
                foregroundColor: scheme.error,
                side: BorderSide(color: scheme.error.withValues(alpha: 0.45)),
              ),
              onPressed: () => ref.read(authServiceProvider).signOut(),
              icon: const Icon(Icons.logout_rounded),
              label: const Text(AppStrings.signOut),
            ),
          ],
        ),
      ),
    );
  }

  Widget _affiliationStatusPill(AffiliationRequestStatus status) {
    final isDark = Theme.of(context).brightness == Brightness.dark;
    final (Color bg, Color fg) = switch (status) {
      AffiliationRequestStatus.approved => (
          isDark ? AppColors.darkStatusApprovedBg : AppColors.statusApprovedBg,
          isDark ? AppColors.darkStatusApprovedFg : AppColors.statusApprovedFg,
        ),
      AffiliationRequestStatus.rejected => (
          isDark ? AppColors.darkStatusRejectedBg : AppColors.statusRejectedBg,
          isDark ? AppColors.darkStatusRejectedFg : AppColors.statusRejectedFg,
        ),
      AffiliationRequestStatus.pending => (
          isDark ? AppColors.darkStatusPendingBg : AppColors.statusPendingBg,
          isDark ? AppColors.darkStatusPendingFg : AppColors.statusPendingFg,
        ),
    };
    return StatusPill(text: status.arabicLabel, bg: bg, fg: fg);
  }

  /// Cascading College -> Department -> Major -> StudyGroup -> AcademicYear dialog.
  Future<void> _openAffiliationRequestDialog(BuildContext context) async {
    final reasonCtrl = TextEditingController();
    final studentNumCtrl = TextEditingController(
      text: widget.profile.studentNumber,
    );

    var collegeId = widget.profile.collegeId.isNotEmpty
        ? widget.profile.collegeId
        : (widget.colleges.isNotEmpty ? widget.colleges.first.id : '');
    var deptId = widget.profile.departmentId;
    var majorId = widget.profile.majorId;
    var groupId = widget.profile.groupId;
    var year = widget.profile.academicYear == AcademicYear.all
        ? AcademicYear.year1
        : widget.profile.academicYear;

    final ok = await showDialog<bool>(
      context: context,
      builder: (ctx) => StatefulBuilder(
        builder: (ctx, setModalState) {
          final filteredDepts = widget.departments
              .where((d) => collegeId.isEmpty || d.collegeId == collegeId)
              .toList();
          if (filteredDepts.isNotEmpty &&
              !filteredDepts.any((d) => d.id == deptId)) {
            deptId = filteredDepts.first.id;
          }
          final filteredMajors = widget.majors
              .where((m) => m.departmentId == deptId)
              .toList();
          if (!filteredMajors.any((m) => m.id == majorId)) {
            majorId = filteredMajors.isNotEmpty ? filteredMajors.first.id : '';
          }
          final filteredGroups = widget.groups
              .where(
                (g) =>
                    g.departmentId == deptId &&
                    (g.majorId.isEmpty || g.majorId == majorId),
              )
              .toList();
          if (!filteredGroups.any((g) => g.id == groupId)) {
            groupId = filteredGroups.isNotEmpty ? filteredGroups.first.id : '';
          }

          return AlertDialog(
            title: const Text('طلب تعديل الانتساب الأكاديمي'),
            content: SizedBox(
              width: 420,
              child: SingleChildScrollView(
                child: Column(
                  mainAxisSize: MainAxisSize.min,
                  children: [
                    TextField(
                      controller: studentNumCtrl,
                      decoration: const InputDecoration(
                        labelText: 'الرقم الجامعي',
                      ),
                    ),
                    const SizedBox(height: 10),
                    DropdownButtonFormField<String>(
                      value: widget.colleges.any((c) => c.id == collegeId)
                          ? collegeId
                          : null,
                      decoration: const InputDecoration(labelText: 'الكلية'),
                      items: [
                        for (final c in widget.colleges)
                          DropdownMenuItem(value: c.id, child: Text(c.nameAr)),
                      ],
                      onChanged: (v) {
                        if (v != null) {
                          setModalState(() {
                            collegeId = v;
                            deptId = '';
                            majorId = '';
                            groupId = '';
                          });
                        }
                      },
                    ),
                    const SizedBox(height: 10),
                    DropdownButtonFormField<String>(
                      value: filteredDepts.any((d) => d.id == deptId)
                          ? deptId
                          : null,
                      decoration: const InputDecoration(
                        labelText: 'القسم المطلوب',
                      ),
                      items: [
                        for (final d in filteredDepts)
                          DropdownMenuItem(value: d.id, child: Text(d.nameAr)),
                      ],
                      onChanged: (v) {
                        if (v != null) {
                          setModalState(() {
                            deptId = v;
                            majorId = '';
                            groupId = '';
                          });
                        }
                      },
                    ),
                    if (filteredMajors.isNotEmpty) ...[
                      const SizedBox(height: 10),
                      DropdownButtonFormField<String>(
                        value: filteredMajors.any((m) => m.id == majorId)
                            ? majorId
                            : null,
                        decoration: const InputDecoration(labelText: 'التخصص'),
                        items: [
                          for (final m in filteredMajors)
                            DropdownMenuItem(
                              value: m.id,
                              child: Text(m.nameAr),
                            ),
                        ],
                        onChanged: (v) {
                          if (v != null) {
                            setModalState(() {
                              majorId = v;
                              groupId = '';
                            });
                          }
                        },
                      ),
                    ],
                    if (filteredGroups.isNotEmpty) ...[
                      const SizedBox(height: 10),
                      DropdownButtonFormField<String>(
                        value: filteredGroups.any((g) => g.id == groupId)
                            ? groupId
                            : null,
                        decoration: const InputDecoration(
                          labelText: 'المجموعة الدراسية',
                        ),
                        items: [
                          for (final g in filteredGroups)
                            DropdownMenuItem(
                              value: g.id,
                              child: Text(g.nameAr),
                            ),
                        ],
                        onChanged: (v) {
                          if (v != null) setModalState(() => groupId = v);
                        },
                      ),
                    ],
                    const SizedBox(height: 10),
                    DropdownButtonFormField<AcademicYear>(
                      value: year,
                      decoration: const InputDecoration(
                        labelText: 'السنة الدراسية',
                      ),
                      items: [
                        for (final y in AcademicYear.selectableStudentYears)
                          DropdownMenuItem(
                            value: y,
                            child: Text(y.arabicLabel),
                          ),
                      ],
                      onChanged: (v) {
                        if (v != null) setModalState(() => year = v);
                      },
                    ),
                    const SizedBox(height: 10),
                    TextField(
                      controller: reasonCtrl,
                      decoration: const InputDecoration(
                        labelText: 'سبب التعديل (5 أحرف على الأقل)',
                      ),
                      maxLines: 3,
                    ),
                  ],
                ),
              ),
            ),
            actions: [
              TextButton(
                onPressed: () => Navigator.pop(ctx, false),
                child: const Text(AppStrings.actionCancel),
              ),
              FilledButton(
                onPressed: () => Navigator.pop(ctx, true),
                child: const Text('إرسال الطلب'),
              ),
            ],
          );
        },
      ),
    );

    final submittedReason = reasonCtrl.text.trim();
    final submittedStudentNum = studentNumCtrl.text.trim();
    reasonCtrl.dispose();
    studentNumCtrl.dispose();

    if (ok != true || !mounted) return;
    if (submittedReason.length < 5) {
      ScaffoldMessenger.of(context).showSnackBar(
        const SnackBar(
          content: Text('يرجى كتابة سبب واضح (5 أحرف على الأقل).'),
        ),
      );
      return;
    }

    final targetDept =
        widget.departments.where((d) => d.id == deptId).firstOrNull;
    try {
      await ref.read(userProfileServiceProvider).submitAffiliationChangeRequest(
            currentProfile: widget.profile,
            requestedStudentNumber: submittedStudentNum.isEmpty
                ? widget.profile.studentNumber
                : submittedStudentNum,
            requestedCollegeId: targetDept?.collegeId ?? collegeId,
            requestedDepartmentId: deptId,
            requestedMajorId: majorId,
            requestedGroupId: groupId,
            requestedAcademicYear: year,
            reason: submittedReason,
          );
      if (mounted) {
        ScaffoldMessenger.of(context).showSnackBar(
          const SnackBar(content: Text('تم إرسال طلب تعديل الانتساب للمراجعة.')),
        );
      }
    } catch (e) {
      if (mounted) {
        ScaffoldMessenger.of(context).showSnackBar(
          SnackBar(content: Text('تعذر إرسال الطلب: $e')),
        );
      }
    }
  }
}

class _InfoRow extends StatelessWidget {
  const _InfoRow({required this.label, required this.value});

  final String label;
  final String value;

  @override
  Widget build(BuildContext context) {
    final scheme = Theme.of(context).colorScheme;
    return Padding(
      padding: const EdgeInsets.symmetric(vertical: 4),
      child: Row(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          SizedBox(
            width: 122,
            child: Text(
              label,
              style: Theme.of(context)
                  .textTheme
                  .bodySmall
                  ?.copyWith(color: scheme.onSurfaceVariant),
            ),
          ),
          Expanded(
            child: Text(
              value,
              style: Theme.of(context)
                  .textTheme
                  .bodyMedium
                  ?.copyWith(fontWeight: FontWeight.w600),
            ),
          ),
        ],
      ),
    );
  }
}

import 'dart:io';

import 'package:collection/collection.dart';
import 'package:file_picker/file_picker.dart';
import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:path_provider/path_provider.dart';

import '../../core/l10n/app_strings.dart';
import '../../core/models/academic_catalog_models.dart';
import '../../core/models/academic_enums.dart';
import '../../core/models/academic_post.dart';
import '../../core/models/user_profile.dart';
import '../../core/services/user_preferences_service.dart';
import '../../core/storage/cloud_storage_service.dart';
import '../../core/storage/offline_cache_registry.dart';
import '../../core/theme/app_colors.dart';
import '../../core/ui/shared_widgets.dart';
import 'announcements_service.dart';

enum _AnnouncementScopeFilter {
  all('الكل'),
  department('إعلانات القسم'),
  university('تعميمات الجامعة'),
  pinnedOnly('المثبتة');

  const _AnnouncementScopeFilter(this.arabicLabel);
  final String arabicLabel;
}

enum _StaffBoardTab {
  all('الكل'),
  published('المنشورة'),
  pinned('المثبتة'),
  draftsAndArchived('المسودات والأرشيف');

  const _StaffBoardTab(this.arabicLabel);
  final String arabicLabel;
}

class AnnouncementFeedScreen extends ConsumerStatefulWidget {
  const AnnouncementFeedScreen({
    super.key,
    required this.profile,
    required this.departments,
    required this.posts,
    required this.activeDeptId,
    required this.onShowMessage,
    this.majors = const [],
    this.studyGroups = const [],
    this.todayScheduleCount = 0,
    this.pendingTasksCount = 0,
    this.urgentTasksCount = 0,
    this.regulationsCount = 0,
    this.unreadNotificationsCount = 0,
    this.pendingApprovalsCount = 0,
    this.onSelectDepartment,
    this.onQuickNavigateTab,
    this.initialSavedOnly = false,
  });

  final UserProfile profile;
  final List<Department> departments;
  final List<Major> majors;
  final List<StudyGroup> studyGroups;
  final List<AcademicPost> posts;
  final String activeDeptId;
  final ValueChanged<String> onShowMessage;
  final int todayScheduleCount;
  final int pendingTasksCount;
  final int urgentTasksCount;
  final int regulationsCount;
  final int unreadNotificationsCount;
  final int pendingApprovalsCount;
  final ValueChanged<String>? onSelectDepartment;
  final ValueChanged<PortalTab>? onQuickNavigateTab;
  final bool initialSavedOnly;

  @override
  ConsumerState<AnnouncementFeedScreen> createState() =>
      _AnnouncementFeedScreenState();
}

class _AnnouncementFeedScreenState
    extends ConsumerState<AnnouncementFeedScreen> {
  String _search = '';
  AnnouncementType? _typeFilter;
  _AnnouncementScopeFilter _scopeFilter = _AnnouncementScopeFilter.all;
  AcademicYear? _selectedYear;
  bool _onlyTargetedToMyYear = false;
  late bool _showSavedOnly;
  bool _showFiltersPanel = false;
  _StaffBoardTab _staffBoardTab = _StaffBoardTab.all;
  bool _isBusy = false;

  @override
  void initState() {
    super.initState();
    _showSavedOnly = widget.initialSavedOnly;
  }

  @override
  void didUpdateWidget(covariant AnnouncementFeedScreen oldWidget) {
    super.didUpdateWidget(oldWidget);
    if (oldWidget.initialSavedOnly != widget.initialSavedOnly) {
      _showSavedOnly = widget.initialSavedOnly;
    }
  }

  bool get _canViewManagementScope =>
      widget.profile.isStaff || widget.profile.isFacultyMember;

  bool get _canCreate =>
      widget.profile.canCreateAnyCourseContent(widget.activeDeptId);

  bool _canManagePost(AcademicPost post) {
    if (widget.profile.isSystemAdmin) return true;
    if (post.scope == AcademicPostScope.university) return false;
    return widget.profile.canManageCourse(post.departmentId, post.courseCode);
  }

  List<AcademicPost> get _deptScopedPosts {
    return widget.posts.where((p) {
      if (!_canViewManagementScope && p.status != PostStatus.published) {
        return false;
      }
      if (p.scope == AcademicPostScope.university) return true;
      if (widget.activeDeptId.isEmpty) return true;
      return p.departmentId == widget.activeDeptId;
    }).toList();
  }

  List<AcademicPost> _filteredPosts(Set<String> bookmarkedIds) {
    final q = _search.trim().toLowerCase();
    return _deptScopedPosts.where((p) {
      if (_showSavedOnly && !bookmarkedIds.contains(p.id)) {
        return false;
      }
      if (_canViewManagementScope) {
        switch (_staffBoardTab) {
          case _StaffBoardTab.all:
            break;
          case _StaffBoardTab.published:
            if (p.status != PostStatus.published) return false;
          case _StaffBoardTab.pinned:
            if (!p.pinned) return false;
          case _StaffBoardTab.draftsAndArchived:
            if (p.status == PostStatus.published) return false;
        }
      }

      if (!_canViewManagementScope && _onlyTargetedToMyYear) {
        final matchesYear = p.academicYear == widget.profile.academicYear;
        final matchesMajor = widget.profile.majorId.isNotEmpty &&
            p.majorId == widget.profile.majorId;
        if (!matchesYear && !matchesMajor) return false;
      }

      if (_typeFilter != null && p.announcementType != _typeFilter) {
        return false;
      }

      switch (_scopeFilter) {
        case _AnnouncementScopeFilter.all:
          break;
        case _AnnouncementScopeFilter.department:
          if (p.scope != AcademicPostScope.department) return false;
        case _AnnouncementScopeFilter.university:
          if (p.scope != AcademicPostScope.university) return false;
        case _AnnouncementScopeFilter.pinnedOnly:
          if (!p.pinned) return false;
      }

      if (_selectedYear != null &&
          _selectedYear != AcademicYear.all &&
          p.academicYear != _selectedYear &&
          p.academicYear != AcademicYear.all) {
        return false;
      }

      if (q.isEmpty) return true;
      return p.title.toLowerCase().contains(q) ||
          p.content.toLowerCase().contains(q) ||
          p.createdByName.toLowerCase().contains(q) ||
          p.courseCode.toLowerCase().contains(q);
    }).toList();
  }

  bool get _hasCustomFilters =>
      _search.trim().isNotEmpty ||
      _typeFilter != null ||
      _scopeFilter != _AnnouncementScopeFilter.all ||
      _selectedYear != null ||
      _onlyTargetedToMyYear ||
      _showSavedOnly;

  void _resetFilters() {
    setState(() {
      _search = '';
      _typeFilter = null;
      _scopeFilter = _AnnouncementScopeFilter.all;
      _selectedYear = null;
      _onlyTargetedToMyYear = false;
      _showSavedOnly = false;
      _staffBoardTab = _StaffBoardTab.all;
    });
  }

  Future<void> _toggleBookmark(AcademicPost post) async {
    final added = await ref
        .read(userPreferencesProvider.notifier)
        .toggleAnnouncementBookmark(widget.profile.uid, post.id);
    widget.onShowMessage(
      added
          ? AppStrings.bookmarkAddedFeedback
          : AppStrings.bookmarkRemovedFeedback,
    );
  }

  Future<void> _togglePin(AcademicPost post) async {
    setState(() => _isBusy = true);
    try {
      await ref
          .read(announcementsServiceProvider)
          .togglePin(actor: widget.profile, post: post);
      widget.onShowMessage(
        post.pinned ? 'تم إلغاء تثبيت الإعلان.' : 'تم تثبيت الإعلان أعلى اللوحة.',
      );
    } catch (e) {
      widget.onShowMessage('تعذر تحديث حالة التثبيت: $e');
    } finally {
      if (mounted) setState(() => _isBusy = false);
    }
  }

  Future<void> _quickPublish(AcademicPost post) async {
    setState(() => _isBusy = true);
    try {
      await ref
          .read(announcementsServiceProvider)
          .quickPublish(actor: widget.profile, post: post);
      widget.onShowMessage('تم نشر الإعلان بنجاح.');
    } catch (e) {
      widget.onShowMessage('تعذر نشر الإعلان: $e');
    } finally {
      if (mounted) setState(() => _isBusy = false);
    }
  }

  @override
  Widget build(BuildContext context) {
    final scheme = Theme.of(context).colorScheme;
    final prefs = ref.watch(userPreferencesProvider);
    final bookmarkedIds = prefs.bookmarkedAnnouncementIds;
    final activeDept = widget.departments
        .firstWhereOrNull((d) => d.id == widget.activeDeptId);
    final deptName = activeDept?.nameAr ?? 'القسم الأكاديمي';
    final scoped = _deptScopedPosts;
    final savedCount = scoped.where((p) => bookmarkedIds.contains(p.id)).length;
    final filtered = _filteredPosts(bookmarkedIds);

    final nowMs = DateTime.now().millisecondsSinceEpoch;
    const ms48h = 48 * 60 * 60 * 1000;
    const ms7d = 7 * 24 * 60 * 60 * 1000;
    final thisWeekCount = scoped
        .where((p) => (p.publishedAtMillis ?? p.createdAtMillis) >= nowMs - ms7d)
        .length;

    final pinnedPosts = filtered.where((p) => p.pinned).toList();
    final nonPinned = filtered.where((p) => !p.pinned).toList();
    final recent48h = nonPinned
        .where((p) => (p.publishedAtMillis ?? p.createdAtMillis) >= nowMs - ms48h)
        .toList();
    final thisWeek = nonPinned.where((p) {
      final ts = p.publishedAtMillis ?? p.createdAtMillis;
      return ts < nowMs - ms48h && ts >= nowMs - ms7d;
    }).toList();
    final earlier = nonPinned
        .where((p) => (p.publishedAtMillis ?? p.createdAtMillis) < nowMs - ms7d)
        .toList();

    final allowedDepts = widget.profile.isSystemAdmin
        ? widget.departments
        : widget.departments
            .where((d) => widget.profile.assignedDepartmentIds.contains(d.id))
            .toList();

    return Scaffold(
      backgroundColor: Colors.transparent,
      floatingActionButton: _canCreate
          ? FloatingActionButton.extended(
              key: const ValueKey<String>('btn_create_post'),
              onPressed: () => _openComposerDialog(context),
              icon: const Icon(Icons.add_rounded),
              label: const Text('نشر إعلان'),
            )
          : null,
      body: Align(
        alignment: Alignment.topCenter,
        child: ConstrainedBox(
          constraints: const BoxConstraints(maxWidth: 820),
          child: ListView(
            padding: const EdgeInsets.fromLTRB(16, 12, 16, 96),
            children: [
              // Summary Hero Card matching Kotlin AnnouncementSummaryHeaderCard
              _AnnouncementSummaryHeaderCard(
                deptName: deptName,
                totalCount: scoped.length,
                thisWeekCount: thisWeekCount,
                isStudent: !_canViewManagementScope,
                onlyTargetedToMyYear: _onlyTargetedToMyYear,
                onToggleTargeted: (val) =>
                    setState(() => _onlyTargetedToMyYear = val),
                onTapThisWeek: () => setState(() {
                  _scopeFilter = _AnnouncementScopeFilter.all;
                  _typeFilter = null;
                }),
              ),
              const SizedBox(height: 12),

              // 4 Interactive Quick Stat Pills matching Kotlin
              SingleChildScrollView(
                scrollDirection: Axis.horizontal,
                child: Row(
                  children: [
                    InteractiveQuickStatPill(
                      testKey: 'quick_stat_schedule',
                      icon: Icons.calendar_month_rounded,
                      value: '${widget.todayScheduleCount}',
                      label: 'حصص اليوم',
                      onTap: () =>
                          widget.onQuickNavigateTab?.call(PortalTab.schedule),
                    ),
                    const SizedBox(width: 8),
                    InteractiveQuickStatPill(
                      testKey: 'quick_stat_tasks',
                      icon: Icons.task_alt_rounded,
                      value: '${widget.pendingTasksCount}',
                      label: 'المهام النشطة',
                      highlighted: widget.urgentTasksCount > 0,
                      onTap: () =>
                          widget.onQuickNavigateTab?.call(PortalTab.tasks),
                    ),
                    const SizedBox(width: 8),
                    InteractiveQuickStatPill(
                      testKey: 'quick_stat_regulations',
                      icon: Icons.gavel_rounded,
                      value: '${widget.regulationsCount}',
                      label: 'اللوائح PDF',
                      onTap: () =>
                          widget.onQuickNavigateTab?.call(PortalTab.regulations),
                    ),
                    const SizedBox(width: 8),
                    if (widget.profile.isStaff)
                      InteractiveQuickStatPill(
                        testKey: 'quick_stat_approvals',
                        icon: Icons.admin_panel_settings_rounded,
                        value: '${widget.pendingApprovalsCount}',
                        label: 'طلبات الاعتماد',
                        highlighted: widget.pendingApprovalsCount > 0,
                        onTap: () =>
                            widget.onQuickNavigateTab?.call(PortalTab.admin),
                      )
                    else
                      InteractiveQuickStatPill(
                        testKey: 'quick_stat_notifications',
                        icon: Icons.notifications_active_rounded,
                        value: '${widget.unreadNotificationsCount}',
                        label: 'تنبيهات جديدة',
                        highlighted: widget.unreadNotificationsCount > 0,
                        onTap: () => widget.onQuickNavigateTab
                            ?.call(PortalTab.notifications),
                      ),
                  ],
                ),
              ),

              // Department switcher chips for multi-dept staff/faculty
              if (_canViewManagementScope &&
                  allowedDepts.length > 1 &&
                  widget.onSelectDepartment != null) ...[
                const SizedBox(height: 12),
                SingleChildScrollView(
                  scrollDirection: Axis.horizontal,
                  child: Row(
                    children: allowedDepts
                        .map(
                          (dept) => Padding(
                            padding: const EdgeInsetsDirectional.only(end: 8),
                            child: FilterChip(
                              selected: widget.activeDeptId == dept.id,
                              onSelected: (_) =>
                                  widget.onSelectDepartment!(dept.id),
                              label: Text(dept.nameAr),
                            ),
                          ),
                        )
                        .toList(),
                  ),
                ),
              ],

              const SizedBox(height: 12),
              FlutterPillSearchBar(
                query: _search,
                onQueryChange: (v) => setState(() => _search = v),
                placeholderText: 'ابحث في الإعلانات والتعاميم والمقررات...',
                resultCountLabel:
                    _search.trim().isNotEmpty ? '${filtered.length}' : null,
                testKey: 'announcements_search_input',
              ),
              const SizedBox(height: 10),

              // Announcement Type Filter Chips + Saved Filter
              SingleChildScrollView(
                scrollDirection: Axis.horizontal,
                child: Row(
                  children: [
                    FilterChip(
                      label: const Text('الكل'),
                      selected: _typeFilter == null && !_showSavedOnly,
                      onSelected: (_) => setState(() {
                        _typeFilter = null;
                        _showSavedOnly = false;
                      }),
                    ),
                    const SizedBox(width: 8),
                    FilterChip(
                      key: const ValueKey<String>('ann_filter_saved'),
                      avatar: Icon(
                        _showSavedOnly
                            ? Icons.bookmark_rounded
                            : Icons.bookmark_border_rounded,
                        size: 16,
                      ),
                      label: Text(AppStrings.filterSavedChip(savedCount)),
                      selected: _showSavedOnly,
                      onSelected: (_) => setState(
                        () => _showSavedOnly = !_showSavedOnly,
                      ),
                    ),
                    const SizedBox(width: 8),
                    ...AnnouncementType.values.map(
                      (t) => Padding(
                        padding: const EdgeInsetsDirectional.only(end: 8),
                        child: FilterChip(
                          label: Text(t.arabicLabel),
                          selected: _typeFilter == t,
                          onSelected: (_) => setState(
                            () => _typeFilter = _typeFilter == t ? null : t,
                          ),
                        ),
                      ),
                    ),
                  ],
                ),
              ),
              const SizedBox(height: 10),

              // Expandable Scope & Academic Year Filter Card matching Kotlin
              _AnnouncementFilterCard(
                expanded: _showFiltersPanel,
                onToggleExpanded: () =>
                    setState(() => _showFiltersPanel = !_showFiltersPanel),
                scopeFilter: _scopeFilter,
                onSelectScope: (s) => setState(() => _scopeFilter = s),
                selectedYear: _selectedYear,
                onSelectYear: (y) => setState(
                  () => _selectedYear = _selectedYear == y ? null : y,
                ),
                hasCustomFilters: _hasCustomFilters,
                onResetFilters: _resetFilters,
              ),

              // Staff Board Status Tabs (الكل / المنشورة / المثبتة / المسودات والأرشيف)
              if (_canViewManagementScope) ...[
                const SizedBox(height: 10),
                SingleChildScrollView(
                  scrollDirection: Axis.horizontal,
                  child: Row(
                    children: _StaffBoardTab.values.map((tab) {
                      final selected = _staffBoardTab == tab;
                      return Padding(
                        padding: const EdgeInsetsDirectional.only(end: 8),
                        child: ChoiceChip(
                          label: Text(tab.arabicLabel),
                          selected: selected,
                          selectedColor: scheme.primaryContainer,
                          onSelected: (_) =>
                              setState(() => _staffBoardTab = tab),
                        ),
                      );
                    }).toList(),
                  ),
                ),
              ],

              const SizedBox(height: 12),

              if (filtered.isEmpty)
                EmptyAcademicState(
                  icon: _showSavedOnly
                      ? Icons.bookmark_border_rounded
                      : Icons.campaign_outlined,
                  title: _showSavedOnly
                      ? AppStrings.emptySavedAnnouncementsTitle
                      : 'لا توجد إعلانات مطابقة',
                  subtitle: _showSavedOnly
                      ? AppStrings.emptySavedAnnouncementsSubtitle
                      : _hasCustomFilters
                          ? 'جرّب تغيير البحث أو مسح الفلاتر لعرض جميع إعلانات القسم.'
                          : 'ستظهر إعلانات القسم وتعاميم الجامعة فور نشرها.',
                  action: _hasCustomFilters
                      ? OutlinedButton(
                          onPressed: _resetFilters,
                          child: const Text('عرض كل الإعلانات'),
                        )
                      : null,
                )
              else ...[
                if (pinnedPosts.isNotEmpty) ...[
                  _AnnouncementSectionHeader(
                    title: 'الإعلانات المثبّتة',
                    count: pinnedPosts.length,
                  ),
                  const SizedBox(height: 6),
                  ...pinnedPosts.map(
                    (post) => Padding(
                      padding: const EdgeInsets.only(bottom: 12),
                      child: _AnnouncementCard(
                        post: post,
                        departments: widget.departments,
                        majors: widget.majors,
                        studyGroups: widget.studyGroups,
                        isRecent:
                            (post.publishedAtMillis ?? post.createdAtMillis) >=
                                nowMs - ms48h,
                        showStatusChip: _canViewManagementScope,
                        canManage: _canManagePost(post),
                        isBusy: _isBusy,
                        isBookmarked: bookmarkedIds.contains(post.id),
                        onToggleBookmark: () => _toggleBookmark(post),
                        onTap: () => _openPostDetail(context, post),
                        onTogglePin: () => _togglePin(post),
                        onEdit: () =>
                            _openComposerDialog(context, existing: post),
                        onQuickPublish: () => _quickPublish(post),
                      ),
                    ),
                  ),
                ],
                if (recent48h.isNotEmpty) ...[
                  _AnnouncementSectionHeader(
                    title: 'أحدث الأخبار والتحديثات',
                    count: recent48h.length,
                  ),
                  const SizedBox(height: 6),
                  ...recent48h.map(
                    (post) => Padding(
                      padding: const EdgeInsets.only(bottom: 12),
                      child: _AnnouncementCard(
                        post: post,
                        departments: widget.departments,
                        majors: widget.majors,
                        studyGroups: widget.studyGroups,
                        isRecent: true,
                        showStatusChip: _canViewManagementScope,
                        canManage: _canManagePost(post),
                        isBusy: _isBusy,
                        isBookmarked: bookmarkedIds.contains(post.id),
                        onToggleBookmark: () => _toggleBookmark(post),
                        onTap: () => _openPostDetail(context, post),
                        onTogglePin: () => _togglePin(post),
                        onEdit: () =>
                            _openComposerDialog(context, existing: post),
                        onQuickPublish: () => _quickPublish(post),
                      ),
                    ),
                  ),
                ],
                if (thisWeek.isNotEmpty) ...[
                  _AnnouncementSectionHeader(
                    title: 'خلال هذا الأسبوع',
                    count: thisWeek.length,
                  ),
                  const SizedBox(height: 6),
                  ...thisWeek.map(
                    (post) => Padding(
                      padding: const EdgeInsets.only(bottom: 12),
                      child: _AnnouncementCard(
                        post: post,
                        departments: widget.departments,
                        majors: widget.majors,
                        studyGroups: widget.studyGroups,
                        isRecent: false,
                        showStatusChip: _canViewManagementScope,
                        canManage: _canManagePost(post),
                        isBusy: _isBusy,
                        isBookmarked: bookmarkedIds.contains(post.id),
                        onToggleBookmark: () => _toggleBookmark(post),
                        onTap: () => _openPostDetail(context, post),
                        onTogglePin: () => _togglePin(post),
                        onEdit: () =>
                            _openComposerDialog(context, existing: post),
                        onQuickPublish: () => _quickPublish(post),
                      ),
                    ),
                  ),
                ],
                if (earlier.isNotEmpty) ...[
                  _AnnouncementSectionHeader(
                    title: 'أخبار وإعلانات سابقة',
                    count: earlier.length,
                  ),
                  const SizedBox(height: 6),
                  ...earlier.map(
                    (post) => Padding(
                      padding: const EdgeInsets.only(bottom: 12),
                      child: _AnnouncementCard(
                        post: post,
                        departments: widget.departments,
                        majors: widget.majors,
                        studyGroups: widget.studyGroups,
                        isRecent: false,
                        showStatusChip: _canViewManagementScope,
                        canManage: _canManagePost(post),
                        isBusy: _isBusy,
                        isBookmarked: bookmarkedIds.contains(post.id),
                        onToggleBookmark: () => _toggleBookmark(post),
                        onTap: () => _openPostDetail(context, post),
                        onTogglePin: () => _togglePin(post),
                        onEdit: () =>
                            _openComposerDialog(context, existing: post),
                        onQuickPublish: () => _quickPublish(post),
                      ),
                    ),
                  ),
                ],
              ],
            ],
          ),
        ),
      ),
    );
  }

  void _openPostDetail(BuildContext context, AcademicPost post) {
    showModalBottomSheet<void>(
      context: context,
      isScrollControlled: true,
      useSafeArea: true,
      shape: const RoundedRectangleBorder(
        borderRadius: BorderRadius.vertical(top: Radius.circular(24)),
      ),
      builder: (_) => _PostDetailSheet(
        post: post,
        departments: widget.departments,
        majors: widget.majors,
        studyGroups: widget.studyGroups,
        canManage: _canManagePost(post),
        onEdit: () {
          Navigator.pop(context);
          _openComposerDialog(context, existing: post);
        },
        onShowMessage: widget.onShowMessage,
      ),
    );
  }

  Future<void> _openComposerDialog(
    BuildContext context, {
    AcademicPost? existing,
  }) async {
    final titleCtrl = TextEditingController(text: existing?.title ?? '');
    final contentCtrl = TextEditingController(text: existing?.content ?? '');
    final courseCtrl = TextEditingController(text: existing?.courseCode ?? '');
    var scope = existing?.scope ??
        (widget.profile.isSystemAdmin
            ? AcademicPostScope.department
            : AcademicPostScope.department);
    var type = existing?.announcementType ?? AnnouncementType.generalNews;
    var status = existing?.status ?? PostStatus.published;
    var majorId = existing?.majorId ?? '';
    var groupId = existing?.groupId ?? '';
    var year = existing?.academicYear ?? AcademicYear.all;
    var pinned = existing?.pinned ?? false;
    var notify = existing?.notifyAudience ?? true;
    final pickedFiles = <File>[];
    var saving = false;

    final deptMajors = widget.majors
        .where((m) => m.departmentId == widget.activeDeptId)
        .toList();
    final deptGroups = widget.studyGroups
        .where((g) => g.departmentId == widget.activeDeptId)
        .toList();

    await showDialog<void>(
      context: context,
      builder: (dialogCtx) => StatefulBuilder(
        builder: (ctx, setModalState) => AlertDialog(
          title: Text(
            existing == null ? 'إنشاء إعلان أكاديمي' : 'تعديل الإعلان الأكاديمي',
          ),
          content: SizedBox(
            width: 480,
            child: SingleChildScrollView(
              child: Column(
                mainAxisSize: MainAxisSize.min,
                crossAxisAlignment: CrossAxisAlignment.stretch,
                children: [
                  TextField(
                    controller: titleCtrl,
                    decoration:
                        const InputDecoration(labelText: 'عنوان الإعلان *'),
                  ),
                  const SizedBox(height: 10),
                  TextField(
                    controller: contentCtrl,
                    maxLines: 4,
                    decoration: const InputDecoration(
                      labelText: 'تفاصيل الإعلان *',
                    ),
                  ),
                  const SizedBox(height: 10),
                  DropdownButtonFormField<AnnouncementType>(
                    value: type,
                    decoration: const InputDecoration(labelText: 'نوع الإعلان'),
                    items: AnnouncementType.values
                        .map(
                          (t) => DropdownMenuItem(
                            value: t,
                            child: Text(t.arabicLabel),
                          ),
                        )
                        .toList(),
                    onChanged: (v) {
                      if (v != null) setModalState(() => type = v);
                    },
                  ),
                  const SizedBox(height: 10),
                  DropdownButtonFormField<PostStatus>(
                    value: status,
                    decoration: const InputDecoration(labelText: 'حالة النشر'),
                    items: PostStatus.values
                        .map(
                          (s) => DropdownMenuItem(
                            value: s,
                            child: Text(s.arabicLabel),
                          ),
                        )
                        .toList(),
                    onChanged: (v) {
                      if (v != null) setModalState(() => status = v);
                    },
                  ),
                  if (widget.profile.isSystemAdmin) ...[
                    const SizedBox(height: 10),
                    DropdownButtonFormField<AcademicPostScope>(
                      value: scope,
                      decoration: const InputDecoration(labelText: 'نطاق النشر'),
                      items: AcademicPostScope.values
                          .map(
                            (s) => DropdownMenuItem(
                              value: s,
                              child: Text(s.arabicLabel),
                            ),
                          )
                          .toList(),
                      onChanged: (v) {
                        if (v != null) setModalState(() => scope = v);
                      },
                    ),
                  ],
                  if (scope == AcademicPostScope.department) ...[
                    if (deptMajors.isNotEmpty) ...[
                      const SizedBox(height: 10),
                      DropdownButtonFormField<String>(
                        value: deptMajors.any((m) => m.id == majorId)
                            ? majorId
                            : '',
                        decoration:
                            const InputDecoration(labelText: 'التخصص المستهدف'),
                        items: [
                          const DropdownMenuItem(
                            value: '',
                            child: Text('كل التخصصات في القسم'),
                          ),
                          ...deptMajors.map(
                            (m) => DropdownMenuItem(
                              value: m.id,
                              child: Text(m.nameAr),
                            ),
                          ),
                        ],
                        onChanged: (v) =>
                            setModalState(() => majorId = v ?? ''),
                      ),
                    ],
                    if (deptGroups.isNotEmpty) ...[
                      const SizedBox(height: 10),
                      DropdownButtonFormField<String>(
                        value: deptGroups.any((g) => g.id == groupId)
                            ? groupId
                            : '',
                        decoration: const InputDecoration(
                          labelText: 'المجموعة الدراسية',
                        ),
                        items: [
                          const DropdownMenuItem(
                            value: '',
                            child: Text('كل المجموعات'),
                          ),
                          ...deptGroups.map(
                            (g) => DropdownMenuItem(
                              value: g.id,
                              child: Text(g.nameAr),
                            ),
                          ),
                        ],
                        onChanged: (v) =>
                            setModalState(() => groupId = v ?? ''),
                      ),
                    ],
                    const SizedBox(height: 10),
                    DropdownButtonFormField<AcademicYear>(
                      value: year,
                      decoration:
                          const InputDecoration(labelText: 'السنة الدراسية'),
                      items: AcademicYear.values
                          .map(
                            (y) => DropdownMenuItem(
                              value: y,
                              child: Text(y.arabicLabel),
                            ),
                          )
                          .toList(),
                      onChanged: (v) {
                        if (v != null) setModalState(() => year = v);
                      },
                    ),
                    const SizedBox(height: 10),
                    TextField(
                      controller: courseCtrl,
                      decoration: InputDecoration(
                        labelText: widget.profile.isFacultyMember
                            ? 'رمز المقرر المكلف به (إلزامي لعضو هيئة التدريس)'
                            : 'رمز المقرر (اختياري)',
                      ),
                    ),
                  ],
                  const SizedBox(height: 8),
                  SwitchListTile(
                    value: pinned,
                    onChanged: (v) => setModalState(() => pinned = v),
                    title: const Text('تثبيت الإعلان أعلى اللوحة'),
                    contentPadding: EdgeInsets.zero,
                  ),
                  SwitchListTile(
                    value: notify,
                    onChanged: (v) => setModalState(() => notify = v),
                    title: const Text('إرسال إشعار فوري للجمهور المستهدف'),
                    contentPadding: EdgeInsets.zero,
                  ),
                  OutlinedButton.icon(
                    onPressed: () async {
                      final picked = await FilePicker.platform.pickFiles(
                        allowMultiple: true,
                      );
                      if (picked == null) return;
                      setModalState(() {
                        for (final f in picked.files) {
                          if (f.path != null) pickedFiles.add(File(f.path!));
                        }
                      });
                    },
                    icon: const Icon(Icons.attach_file_rounded),
                    label: Text(
                      pickedFiles.isEmpty
                          ? 'إرفاق ملفات (PDF / صور / مستندات)'
                          : 'تم اختيار ${pickedFiles.length} مرفق جديد',
                    ),
                  ),
                ],
              ),
            ),
          ),
          actions: [
            TextButton(
              onPressed: saving ? null : () => Navigator.pop(dialogCtx),
              child: const Text('إلغاء'),
            ),
            FilledButton(
              onPressed: saving
                  ? null
                  : () async {
                      if (titleCtrl.text.trim().isEmpty ||
                          contentCtrl.text.trim().isEmpty) {
                        widget.onShowMessage(
                          'يرجى إدخال عنوان وتفاصيل الإعلان.',
                        );
                        return;
                      }
                      setModalState(() => saving = true);
                      try {
                        final activeDept = widget.departments.firstWhereOrNull(
                          (d) => d.id == widget.activeDeptId,
                        );
                        await ref.read(announcementsServiceProvider).savePost(
                              actor: widget.profile,
                              existingId: existing?.id,
                              title: titleCtrl.text,
                              content: contentCtrl.text,
                              category: PostCategory.announcement,
                              status: status,
                              scope: scope,
                              collegeId: activeDept?.collegeId ??
                                  widget.profile.collegeId,
                              departmentId: widget.activeDeptId,
                              majorId: majorId,
                              groupId: groupId,
                              academicYear: year,
                              announcementType: type,
                              pinned: pinned,
                              notifyAudience: notify,
                              courseCode: courseCtrl.text,
                              existingAttachments:
                                  existing?.attachments ?? const [],
                              newLocalAttachments: pickedFiles,
                            );
                        if (dialogCtx.mounted) Navigator.pop(dialogCtx);
                        widget.onShowMessage(
                          existing == null
                              ? 'تم حفظ الإعلان بنجاح.'
                              : 'تم تحديث الإعلان بنجاح.',
                        );
                      } catch (e) {
                        widget.onShowMessage('تعذر حفظ الإعلان: $e');
                      } finally {
                        if (ctx.mounted) setModalState(() => saving = false);
                      }
                    },
              child: saving
                  ? const SizedBox(
                      width: 18,
                      height: 18,
                      child: CircularProgressIndicator(
                        strokeWidth: 2,
                        color: Colors.white,
                      ),
                    )
                  : Text(existing == null ? 'نشر الإعلان' : 'حفظ التعديلات'),
            ),
          ],
        ),
      ),
    );
  }
}

class _AnnouncementSummaryHeaderCard extends StatelessWidget {
  const _AnnouncementSummaryHeaderCard({
    required this.deptName,
    required this.totalCount,
    required this.thisWeekCount,
    required this.isStudent,
    required this.onlyTargetedToMyYear,
    required this.onToggleTargeted,
    required this.onTapThisWeek,
  });

  final String deptName;
  final int totalCount;
  final int thisWeekCount;
  final bool isStudent;
  final bool onlyTargetedToMyYear;
  final ValueChanged<bool> onToggleTargeted;
  final VoidCallback onTapThisWeek;

  @override
  Widget build(BuildContext context) {
    final theme = Theme.of(context);
    final scheme = theme.colorScheme;
    return Container(
      decoration: BoxDecoration(
        borderRadius: BorderRadius.circular(22),
        gradient: LinearGradient(
          colors: AppColors.heroGradient(theme.brightness),
          begin: AlignmentDirectional.centerStart,
          end: AlignmentDirectional.centerEnd,
        ),
      ),
      padding: const EdgeInsets.all(18),
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.stretch,
        children: [
          Row(
            children: [
              Expanded(
                child: Column(
                  crossAxisAlignment: CrossAxisAlignment.start,
                  children: [
                    Text(
                      'لوحة أخبار وإعلانات القسم',
                      style: theme.textTheme.titleLarge?.copyWith(
                        color: Colors.white,
                        fontWeight: FontWeight.w700,
                      ),
                    ),
                    const SizedBox(height: 2),
                    Text(
                      '$deptName • $totalCount إعلان متاح',
                      style: theme.textTheme.bodySmall?.copyWith(
                        color: Colors.white.withValues(alpha: 0.9),
                      ),
                    ),
                  ],
                ),
              ),
              Material(
                color: scheme.secondary,
                borderRadius: BorderRadius.circular(14),
                child: InkWell(
                  onTap: onTapThisWeek,
                  borderRadius: BorderRadius.circular(14),
                  child: Padding(
                    padding: const EdgeInsets.symmetric(
                      horizontal: 12,
                      vertical: 6,
                    ),
                    child: Column(
                      children: [
                        Text(
                          'هذا الأسبوع',
                          style: theme.textTheme.labelSmall?.copyWith(
                            color: scheme.onSecondary,
                          ),
                        ),
                        Text(
                          '$thisWeekCount جديد',
                          style: theme.textTheme.labelLarge?.copyWith(
                            color: scheme.onSecondary,
                            fontWeight: FontWeight.w700,
                          ),
                        ),
                      ],
                    ),
                  ),
                ),
              ),
            ],
          ),
          if (isStudent) ...[
            const SizedBox(height: 12),
            Wrap(
              spacing: 8,
              runSpacing: 8,
              children: [
                _HeroTogglePill(
                  label: 'كل إعلانات القسم',
                  selected: !onlyTargetedToMyYear,
                  onTap: () => onToggleTargeted(false),
                ),
                _HeroTogglePill(
                  label: 'المخصصة لسنتي وتخصصي',
                  selected: onlyTargetedToMyYear,
                  onTap: () => onToggleTargeted(true),
                ),
              ],
            ),
          ],
        ],
      ),
    );
  }
}

class _HeroTogglePill extends StatelessWidget {
  const _HeroTogglePill({
    required this.label,
    required this.selected,
    required this.onTap,
  });

  final String label;
  final bool selected;
  final VoidCallback onTap;

  @override
  Widget build(BuildContext context) {
    return Material(
      color: selected ? Colors.white : Colors.white.withValues(alpha: 0.16),
      borderRadius: BorderRadius.circular(999),
      child: InkWell(
        onTap: onTap,
        borderRadius: BorderRadius.circular(999),
        child: Padding(
          padding: const EdgeInsets.symmetric(horizontal: 12, vertical: 7),
          child: Row(
            mainAxisSize: MainAxisSize.min,
            children: [
              if (selected) ...[
                const Icon(
                  Icons.check_rounded,
                  size: 16,
                  color: AppColors.deepAcademicTeal,
                ),
                const SizedBox(width: 6),
              ],
              Text(
                label,
                style: Theme.of(context).textTheme.labelMedium?.copyWith(
                      color:
                          selected ? AppColors.deepAcademicTeal : Colors.white,
                      fontWeight: FontWeight.w600,
                    ),
              ),
            ],
          ),
        ),
      ),
    );
  }
}

class _AnnouncementFilterCard extends StatelessWidget {
  const _AnnouncementFilterCard({
    required this.expanded,
    required this.onToggleExpanded,
    required this.scopeFilter,
    required this.onSelectScope,
    required this.selectedYear,
    required this.onSelectYear,
    required this.hasCustomFilters,
    required this.onResetFilters,
  });

  final bool expanded;
  final VoidCallback onToggleExpanded;
  final _AnnouncementScopeFilter scopeFilter;
  final ValueChanged<_AnnouncementScopeFilter> onSelectScope;
  final AcademicYear? selectedYear;
  final ValueChanged<AcademicYear> onSelectYear;
  final bool hasCustomFilters;
  final VoidCallback onResetFilters;

  @override
  Widget build(BuildContext context) {
    final scheme = Theme.of(context).colorScheme;
    return Card(
      child: Padding(
        padding: const EdgeInsets.symmetric(horizontal: 14, vertical: 10),
        child: Column(
          children: [
            InkWell(
              onTap: onToggleExpanded,
              borderRadius: BorderRadius.circular(10),
              child: Padding(
                padding: const EdgeInsets.symmetric(vertical: 4),
                child: Row(
                  children: [
                    Icon(
                      Icons.filter_list_rounded,
                      size: 20,
                      color: scheme.primary,
                    ),
                    const SizedBox(width: 8),
                    Expanded(
                      child: Text(
                        'تصفية حسب النطاق والسنة الدراسية',
                        style: Theme.of(context).textTheme.titleSmall,
                      ),
                    ),
                    if (hasCustomFilters)
                      TextButton.icon(
                        onPressed: onResetFilters,
                        icon: const Icon(Icons.clear_rounded, size: 16),
                        label: const Text('مسح'),
                      ),
                    Icon(
                      expanded
                          ? Icons.expand_less_rounded
                          : Icons.expand_more_rounded,
                      color: scheme.onSurfaceVariant,
                    ),
                  ],
                ),
              ),
            ),
            if (expanded) ...[
              const SizedBox(height: 8),
              SingleChildScrollView(
                scrollDirection: Axis.horizontal,
                child: Row(
                  children: _AnnouncementScopeFilter.values
                      .map(
                        (f) => Padding(
                          padding: const EdgeInsetsDirectional.only(end: 8),
                          child: FilterChip(
                            selected: scopeFilter == f,
                            onSelected: (_) => onSelectScope(f),
                            label: Text(f.arabicLabel),
                          ),
                        ),
                      )
                      .toList(),
                ),
              ),
              const SizedBox(height: 8),
              SingleChildScrollView(
                scrollDirection: Axis.horizontal,
                child: Row(
                  children: AcademicYear.values
                      .map(
                        (y) => Padding(
                          padding: const EdgeInsetsDirectional.only(end: 8),
                          child: FilterChip(
                            selected: selectedYear == y,
                            onSelected: (_) => onSelectYear(y),
                            selectedColor: scheme.secondaryContainer,
                            label: Text(y.arabicLabel),
                          ),
                        ),
                      )
                      .toList(),
                ),
              ),
            ],
          ],
        ),
      ),
    );
  }
}

class _AnnouncementSectionHeader extends StatelessWidget {
  const _AnnouncementSectionHeader({
    required this.title,
    required this.count,
  });

  final String title;
  final int count;

  @override
  Widget build(BuildContext context) {
    final scheme = Theme.of(context).colorScheme;
    return Padding(
      padding: const EdgeInsets.only(top: 4),
      child: Row(
        mainAxisAlignment: MainAxisAlignment.spaceBetween,
        children: [
          Text(
            title,
            style: Theme.of(context).textTheme.titleMedium?.copyWith(
                  color: scheme.primary,
                  fontWeight: FontWeight.w700,
                ),
          ),
          Text(
            '$count إعلان',
            style: Theme.of(context)
                .textTheme
                .labelMedium
                ?.copyWith(color: scheme.onSurfaceVariant),
          ),
        ],
      ),
    );
  }
}

class _AnnouncementCard extends StatelessWidget {
  const _AnnouncementCard({
    required this.post,
    required this.departments,
    required this.majors,
    required this.studyGroups,
    required this.isRecent,
    required this.showStatusChip,
    required this.canManage,
    required this.isBusy,
    required this.isBookmarked,
    required this.onToggleBookmark,
    required this.onTap,
    required this.onTogglePin,
    required this.onEdit,
    required this.onQuickPublish,
  });

  final AcademicPost post;
  final List<Department> departments;
  final List<Major> majors;
  final List<StudyGroup> studyGroups;
  final bool isRecent;
  final bool showStatusChip;
  final bool canManage;
  final bool isBusy;
  final bool isBookmarked;
  final VoidCallback onToggleBookmark;
  final VoidCallback onTap;
  final VoidCallback onTogglePin;
  final VoidCallback onEdit;
  final VoidCallback onQuickPublish;

  @override
  Widget build(BuildContext context) {
    final scheme = Theme.of(context).colorScheme;
    final deptName =
        departments.firstWhereOrNull((d) => d.id == post.departmentId)?.nameAr ??
            'القسم';
    final majorLabel =
        majors.firstWhereOrNull((m) => m.id == post.majorId)?.nameAr ??
            'إعلان عام للقسم';
    final groupLabel =
        studyGroups.firstWhereOrNull((g) => g.id == post.groupId)?.nameAr;

    final audienceParts = <String>[
      if (post.scope == AcademicPostScope.university)
        'على مستوى الجامعة'
      else ...[
        deptName,
        if (post.isSharedCourse) 'مقرر مشترك' else majorLabel,
        if (groupLabel != null && groupLabel.isNotEmpty) groupLabel,
        if (post.courseCode.isNotEmpty) post.courseCode,
      ],
    ];
    final audienceText = audienceParts.join(' • ');

    final accentColor = post.pinned
        ? scheme.secondary
        : post.announcementType == AnnouncementType.urgent
            ? scheme.error
            : (post.majorId.isNotEmpty || post.academicYear != AcademicYear.all)
                ? scheme.secondary
                : scheme.primary;

    final containerColor = post.pinned
        ? scheme.secondaryContainer.withValues(alpha: 0.24)
        : scheme.surface;
    final borderColor = post.pinned
        ? scheme.secondary.withValues(alpha: 0.55)
        : scheme.outline.withValues(alpha: 0.45);
    final displayTime = ArabicDateTimeFormatter.formatDateTime(
      post.publishedAtMillis ?? post.updatedAtMillis,
    );

    return Card(
      key: ValueKey<String>('announcement_card_${post.id}'),
      color: containerColor,
      elevation: post.pinned ? 3 : 2,
      shape: RoundedRectangleBorder(
        borderRadius: BorderRadius.circular(18),
        side: BorderSide(color: borderColor, width: post.pinned ? 1.5 : 1),
      ),
      clipBehavior: Clip.antiAlias,
      child: InkWell(
        onTap: onTap,
        child: IntrinsicHeight(
          child: Row(
            crossAxisAlignment: CrossAxisAlignment.stretch,
            children: [
              Container(width: 6, color: accentColor),
              Expanded(
                child: Padding(
                  padding: const EdgeInsets.all(14),
                  child: Column(
                    crossAxisAlignment: CrossAxisAlignment.start,
                    children: [
                      Row(
                        children: [
                          Expanded(
                            child: Wrap(
                              spacing: 6,
                              runSpacing: 4,
                              crossAxisAlignment: WrapCrossAlignment.center,
                              children: [
                                AnnouncementTypeBadge(
                                  type: post.announcementType,
                                ),
                                if (post.pinned)
                                  const PinnedAnnouncementBadge()
                                else if (isRecent)
                                  Container(
                                    padding: const EdgeInsets.symmetric(
                                      horizontal: 8,
                                      vertical: 4,
                                    ),
                                    decoration: BoxDecoration(
                                      color: scheme.secondaryContainer,
                                      borderRadius: BorderRadius.circular(8),
                                    ),
                                    child: Row(
                                      mainAxisSize: MainAxisSize.min,
                                      children: [
                                        Container(
                                          width: 6,
                                          height: 6,
                                          decoration: BoxDecoration(
                                            color: scheme.secondary,
                                            shape: BoxShape.circle,
                                          ),
                                        ),
                                        const SizedBox(width: 4),
                                        Text(
                                          'جديد',
                                          style: Theme.of(context)
                                              .textTheme
                                              .labelSmall
                                              ?.copyWith(
                                                color:
                                                    scheme.onSecondaryContainer,
                                                fontWeight: FontWeight.w700,
                                              ),
                                        ),
                                      ],
                                    ),
                                  ),
                              ],
                            ),
                          ),
                          const SizedBox(width: 6),
                          if (showStatusChip)
                            PostStatusChip(status: post.status)
                          else
                            Container(
                              padding: const EdgeInsets.symmetric(
                                horizontal: 8,
                                vertical: 4,
                              ),
                              decoration: BoxDecoration(
                                color: scheme.surfaceContainerHighest,
                                borderRadius: BorderRadius.circular(8),
                              ),
                              child: Text(
                                post.academicYear.arabicLabel,
                                style: Theme.of(context)
                                    .textTheme
                                    .labelSmall
                                    ?.copyWith(
                                      color: scheme.onSurfaceVariant,
                                      fontWeight: FontWeight.w600,
                                    ),
                              ),
                            ),
                        ],
                      ),
                      const SizedBox(height: 8),
                      Text(
                        post.title,
                        style: Theme.of(context)
                            .textTheme
                            .titleMedium
                            ?.copyWith(fontWeight: FontWeight.w700),
                        maxLines: 2,
                        overflow: TextOverflow.ellipsis,
                      ),
                      const SizedBox(height: 6),
                      Text(
                        post.content,
                        style: Theme.of(context)
                            .textTheme
                            .bodyMedium
                            ?.copyWith(color: scheme.onSurfaceVariant),
                        maxLines: 3,
                        overflow: TextOverflow.ellipsis,
                      ),
                      const SizedBox(height: 8),
                      Row(
                        children: [
                          Icon(
                            Icons.person_rounded,
                            size: 15,
                            color: scheme.onSurfaceVariant,
                          ),
                          const SizedBox(width: 4),
                          Expanded(
                            child: Text(
                              '${post.createdByName} • $displayTime',
                              style: Theme.of(context).textTheme.bodySmall,
                              maxLines: 1,
                              overflow: TextOverflow.ellipsis,
                            ),
                          ),
                          if (post.attachments.isNotEmpty)
                            Container(
                              padding: const EdgeInsets.symmetric(
                                horizontal: 8,
                                vertical: 4,
                              ),
                              decoration: BoxDecoration(
                                color: scheme.surfaceContainerHighest,
                                borderRadius: BorderRadius.circular(8),
                              ),
                              child: Row(
                                mainAxisSize: MainAxisSize.min,
                                children: [
                                  Icon(
                                    Icons.attach_file_rounded,
                                    size: 14,
                                    color: scheme.primary,
                                  ),
                                  const SizedBox(width: 4),
                                  Text(
                                    '${post.attachments.length} مرفق',
                                    style: Theme.of(context)
                                        .textTheme
                                        .labelSmall
                                        ?.copyWith(
                                          color: scheme.primary,
                                          fontWeight: FontWeight.w600,
                                        ),
                                  ),
                                ],
                              ),
                            ),
                        ],
                      ),
                      const SizedBox(height: 8),
                      Divider(
                        height: 1,
                        color: scheme.outline.withValues(alpha: 0.2),
                      ),
                      const SizedBox(height: 4),
                      Row(
                        children: [
                          Icon(
                            Icons.school_rounded,
                            size: 14,
                            color: scheme.onSurfaceVariant,
                          ),
                          const SizedBox(width: 5),
                          Expanded(
                            child: Text(
                              audienceText,
                              style: Theme.of(context).textTheme.labelSmall,
                              maxLines: 1,
                              overflow: TextOverflow.ellipsis,
                            ),
                          ),
                          IconButton(
                            key: ValueKey<String>(
                              'bookmark_announcement_${post.id}',
                            ),
                            onPressed: onToggleBookmark,
                            tooltip: isBookmarked
                                ? AppStrings.bookmarkRemoveCd
                                : AppStrings.bookmarkAddCd,
                            icon: Icon(
                              isBookmarked
                                  ? Icons.bookmark_rounded
                                  : Icons.bookmark_border_rounded,
                              size: 20,
                              color: isBookmarked
                                  ? scheme.secondary
                                  : scheme.onSurfaceVariant,
                            ),
                          ),
                          if (canManage) ...[
                            if (post.status != PostStatus.published)
                              TextButton.icon(
                                key: ValueKey<String>('ann_publish_${post.id}'),
                                onPressed: isBusy ? null : onQuickPublish,
                                icon: const Icon(Icons.publish_rounded, size: 16),
                                label: const Text('نشر'),
                              ),
                            IconButton(
                              key: ValueKey<String>('ann_pin_${post.id}'),
                              onPressed: isBusy ? null : onTogglePin,
                              tooltip: post.pinned
                                  ? 'إلغاء التثبيت'
                                  : 'تثبيت أعلى اللوحة',
                              icon: Icon(
                                post.pinned
                                    ? Icons.push_pin_rounded
                                    : Icons.push_pin_outlined,
                                size: 19,
                                color: post.pinned
                                    ? scheme.secondary
                                    : scheme.onSurfaceVariant,
                              ),
                            ),
                            IconButton(
                              key: ValueKey<String>('ann_edit_${post.id}'),
                              onPressed: isBusy ? null : onEdit,
                              tooltip: 'تعديل الإعلان',
                              icon: Icon(
                                Icons.edit_rounded,
                                size: 19,
                                color: scheme.primary,
                              ),
                            ),
                          ] else
                            Text(
                              'التفاصيل',
                              style: Theme.of(context)
                                  .textTheme
                                  .labelSmall
                                  ?.copyWith(
                                    color: scheme.primary,
                                    fontWeight: FontWeight.w700,
                                  ),
                            ),
                        ],
                      ),
                    ],
                  ),
                ),
              ),
            ],
          ),
        ),
      ),
    );
  }
}

class _PostDetailSheet extends ConsumerStatefulWidget {
  const _PostDetailSheet({
    required this.post,
    required this.departments,
    required this.majors,
    required this.studyGroups,
    required this.canManage,
    required this.onEdit,
    required this.onShowMessage,
  });

  final AcademicPost post;
  final List<Department> departments;
  final List<Major> majors;
  final List<StudyGroup> studyGroups;
  final bool canManage;
  final VoidCallback onEdit;
  final ValueChanged<String> onShowMessage;

  @override
  ConsumerState<_PostDetailSheet> createState() => _PostDetailSheetState();
}

class _PostDetailSheetState extends ConsumerState<_PostDetailSheet> {
  Directory? _cacheRoot;
  final Set<int> _downloadingIndexes = {};

  @override
  void initState() {
    super.initState();
    _initCacheRoot();
  }

  Future<void> _initCacheRoot() async {
    try {
      final dir = await getTemporaryDirectory();
      if (mounted) setState(() => _cacheRoot = dir);
    } catch (_) {}
  }

  @override
  Widget build(BuildContext context) {
    final post = widget.post;
    final scheme = Theme.of(context).colorScheme;
    final deptName = widget.departments
            .firstWhereOrNull((d) => d.id == post.departmentId)
            ?.nameAr ??
        'القسم';
    final majorName =
        widget.majors.firstWhereOrNull((m) => m.id == post.majorId)?.nameAr ??
            'عام للقسم';

    return DraggableScrollableSheet(
      expand: false,
      initialChildSize: 0.78,
      maxChildSize: 0.94,
      builder: (ctx, scrollCtrl) => ListView(
        controller: scrollCtrl,
        padding: const EdgeInsets.all(20),
        children: [
          Center(
            child: Container(
              width: 42,
              height: 4,
              margin: const EdgeInsets.only(bottom: 14),
              decoration: BoxDecoration(
                color: scheme.outline.withValues(alpha: 0.5),
                borderRadius: BorderRadius.circular(999),
              ),
            ),
          ),
          Wrap(
            spacing: 8,
            runSpacing: 6,
            children: [
              AnnouncementTypeBadge(type: post.announcementType),
              if (post.pinned) const PinnedAnnouncementBadge(),
              PostStatusChip(status: post.status),
            ],
          ),
          const SizedBox(height: 12),
          Text(
            post.title,
            style: Theme.of(context)
                .textTheme
                .headlineSmall
                ?.copyWith(fontWeight: FontWeight.w700),
          ),
          const SizedBox(height: 6),
          Text(
            '${post.createdByName} • $deptName • $majorName • ${ArabicDateTimeFormatter.formatDateTime(post.publishedAtMillis ?? post.updatedAtMillis)}',
            style: Theme.of(context)
                .textTheme
                .bodySmall
                ?.copyWith(color: scheme.onSurfaceVariant),
          ),
          const SizedBox(height: 14),
          const Divider(),
          const SizedBox(height: 12),
          SelectableText(
            post.content,
            style: Theme.of(context).textTheme.bodyLarge,
          ),
          if (post.attachments.isNotEmpty) ...[
            const SizedBox(height: 20),
            Text(
              'المرفقات (${post.attachments.length})',
              style: Theme.of(context)
                  .textTheme
                  .titleMedium
                  ?.copyWith(fontWeight: FontWeight.w700),
            ),
            const SizedBox(height: 10),
            ...post.attachments.asMap().entries.map((entry) {
              final idx = entry.key;
              final att = entry.value;
              final cached = _cacheRoot != null &&
                  OfflineCacheRegistry.isAttachmentCached(
                    cacheRootDir: _cacheRoot!,
                    fileName: att.fileName,
                    urlOrReference: att.urlOrReference,
                  );
              final loading = _downloadingIndexes.contains(idx);
              return Padding(
                padding: const EdgeInsets.only(bottom: 10),
                child: Card(
                  child: ListTile(
                    leading: Icon(
                      Icons.attach_file_rounded,
                      color: scheme.primary,
                    ),
                    title: Text(att.fileName),
                    subtitle: Wrap(
                      spacing: 8,
                      crossAxisAlignment: WrapCrossAlignment.center,
                      children: [
                        Text(att.formattedSize),
                        if (cached)
                          OfflineAvailableBadge(tagSuffix: 'att_$idx'),
                      ],
                    ),
                    trailing: loading
                        ? const SizedBox(
                            width: 24,
                            height: 24,
                            child: CircularProgressIndicator(strokeWidth: 2),
                          )
                        : IconButton(
                            onPressed: () async {
                              setState(() => _downloadingIndexes.add(idx));
                              try {
                                final storage =
                                    ref.read(cloudStorageServiceProvider);
                                final file = await storage.downloadAttachment(
                                  fileName: att.fileName,
                                  urlOrReference: att.urlOrReference,
                                );
                                if (mounted) setState(() {});
                                await storage.openLocalFile(file);
                              } catch (e) {
                                widget.onShowMessage('تعذر فتح المرفق: $e');
                              } finally {
                                if (mounted) {
                                  setState(
                                    () => _downloadingIndexes.remove(idx),
                                  );
                                }
                              }
                            },
                            icon: Icon(
                              cached
                                  ? Icons.open_in_new_rounded
                                  : Icons.download_rounded,
                            ),
                            tooltip: cached ? 'فتح الملف' : 'تنزيل وفتح',
                          ),
                  ),
                ),
              );
            }),
          ],
          if (widget.canManage) ...[
            const SizedBox(height: 16),
            FilledButton.icon(
              onPressed: widget.onEdit,
              icon: const Icon(Icons.edit_rounded),
              label: const Text('تعديل هذا الإعلان'),
            ),
          ],
        ],
      ),
    );
  }
}

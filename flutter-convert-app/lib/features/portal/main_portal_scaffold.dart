import 'package:collection/collection.dart';
import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';

import '../../core/config/connectivity_service.dart';
import '../../core/l10n/app_strings.dart';
import '../../core/models/academic_catalog_models.dart';
import '../../core/models/academic_enums.dart';
import '../../core/models/academic_post.dart';
import '../../core/models/roster_and_audit_models.dart';
import '../../core/models/user_profile.dart';
import '../../core/notifications/notification_service.dart';
import '../../core/services/catalog_service.dart';
import '../../core/services/user_preferences_service.dart';
import '../../core/services/user_profile_service.dart';
import '../../core/ui/shared_widgets.dart';
import '../announcements/announcement_feed_screen.dart';
import '../announcements/announcements_service.dart';
import '../governance/admin_management_screen.dart';
import '../governance/dean_dashboard_screen.dart';
import '../governance/governance_service.dart';
import '../notifications/notifications_screen.dart';
import '../notifications/notifications_service.dart';
import '../profile/profile_screen.dart';
import '../regulations/regulation_document.dart';
import '../regulations/regulations_screen.dart';
import '../regulations/regulations_service.dart';
import '../schedule/schedule_models.dart';
import '../schedule/schedule_screen.dart';
import '../schedule/schedule_service.dart';
import '../tasks/task_models.dart';
import '../tasks/tasks_screen.dart';
import '../tasks/tasks_service.dart';

final _postsStreamProvider =
    StreamProvider.family<List<AcademicPost>, UserProfile>(
  (ref, p) => ref.watch(announcementsServiceProvider).observePostsForUser(p),
);

final _schedulesStreamProvider =
    StreamProvider.family<List<CourseScheduleEntry>, UserProfile>(
  (ref, p) => ref.watch(scheduleServiceProvider).observeSchedules(p),
);

final _exceptionsStreamProvider =
    StreamProvider.family<List<ScheduleException>, UserProfile>(
  (ref, p) => ref.watch(scheduleServiceProvider).observeScheduleExceptions(p),
);

final _tasksStreamProvider =
    StreamProvider.family<List<AcademicTask>, UserProfile>(
  (ref, p) => ref.watch(tasksServiceProvider).observeTasks(p),
);

final _completedTaskIdsProvider = StreamProvider.family<Set<String>, String>(
  (ref, uid) => ref.watch(tasksServiceProvider).observeCompletedTaskIds(uid),
);

final _regulationsStreamProvider =
    StreamProvider.family<List<RegulationDocument>, UserProfile>(
  (ref, p) => ref.watch(regulationsServiceProvider).observeRegulations(p),
);

final _notificationsStreamProvider =
    StreamProvider.family<List<TargetedNotification>, UserProfile>(
  (ref, p) => ref.watch(notificationsServiceProvider).observeNotifications(p),
);

final _readNotifIdsProvider = StreamProvider.family<Set<String>, String>(
  (ref, uid) =>
      ref.watch(notificationsServiceProvider).observeReadNotificationIds(uid),
);

final _managedUsersProvider =
    StreamProvider.family<List<UserProfile>, UserProfile>(
  (ref, p) => ref.watch(governanceServiceProvider).observeManagedUsers(p),
);

final _rosterProvider =
    StreamProvider.family<List<StudentRosterEntry>, UserProfile>(
  (ref, p) => ref.watch(governanceServiceProvider).observeStudentRoster(p),
);

final _affiliationRequestsProvider =
    StreamProvider.family<List<AffiliationChangeRequest>, UserProfile>(
  (ref, p) =>
      ref.watch(governanceServiceProvider).observeAffiliationRequests(p),
);

final _myAffiliationRequestsProvider =
    StreamProvider.family<List<AffiliationChangeRequest>, String>(
  (ref, uid) =>
      ref.watch(userProfileServiceProvider).observeMyAffiliationRequests(uid),
);

final _auditLogsProvider =
    StreamProvider.family<List<AuditLogEntry>, UserProfile>(
  (ref, p) => ref.watch(governanceServiceProvider).observeAuditLogs(p),
);

final _importBatchesProvider =
    StreamProvider.family<List<ImportBatchRecord>, UserProfile>(
  (ref, p) => ref.watch(governanceServiceProvider).observeImportBatches(p),
);

final _notificationDispatchesProvider =
    StreamProvider.family<List<NotificationDispatchLog>, UserProfile>(
  (ref, p) =>
      ref.watch(governanceServiceProvider).observeNotificationDispatches(p),
);

/// Main Portal Navigation Shell mirroring Kotlin `MainPortalScaffold.kt` 1:1.
/// - Compact (`< 600dp`): 5 bottom tabs (Staff: Feed/Schedule/Tasks/Regulations/Admin + top-right Notifications & Profile; Student/Faculty: Feed/Schedule/Tasks/Regulations/Profile + top-right Notifications)
/// - Wide (`>= 600dp`): Side `NavigationRail` with all 7 (staff) or 6 (student/faculty) tabs
/// - Full-screen overlays: `DeanDashboardScreen`, mobile `NotificationsScreen`, mobile staff `ProfileScreen`
class MainPortalScaffold extends ConsumerStatefulWidget {
  const MainPortalScaffold({super.key, required this.profile});

  final UserProfile profile;

  @override
  ConsumerState<MainPortalScaffold> createState() => _MainPortalScaffoldState();
}

class _MainPortalScaffoldState extends ConsumerState<MainPortalScaffold> {
  PortalTab _activeTab = PortalTab.feed;
  String? _selectedDeptId;
  bool _showDeanDashboard = false;
  bool _showMobileNotifications = false;
  bool _showMobileStaffProfile = false;
  bool _openSavedAnnouncementsOnly = false;
  bool _openSavedRegulationsOnly = false;

  @override
  void initState() {
    super.initState();
    WidgetsBinding.instance.addPostFrameCallback((_) {
      ref.read(userPreferencesProvider.notifier).loadForUser(widget.profile.uid);
      ref.read(notificationServiceProvider).syncCurrentDeviceToken(
            uid: widget.profile.uid,
            notificationsEnabled: widget.profile.notificationsEnabled,
          );
    });
  }

  List<PortalTab> get _wideTabs => <PortalTab>[
        PortalTab.feed,
        PortalTab.schedule,
        PortalTab.tasks,
        PortalTab.regulations,
        PortalTab.notifications,
        if (widget.profile.isStaff) PortalTab.admin,
        PortalTab.profile,
      ];

  List<PortalTab> get _mobileBottomTabs => <PortalTab>[
        PortalTab.feed,
        PortalTab.schedule,
        PortalTab.tasks,
        PortalTab.regulations,
        if (widget.profile.isStaff) PortalTab.admin else PortalTab.profile,
      ];

  String _resolveActiveDeptId(List<Department> departments) {
    if (widget.profile.isSystemAdmin) {
      if (_selectedDeptId != null &&
          departments.any((d) => d.id == _selectedDeptId)) {
        return _selectedDeptId!;
      }
      return departments.isNotEmpty ? departments.first.id : '';
    }
    if (widget.profile.isStaff || widget.profile.isFacultyMember) {
      if (_selectedDeptId != null &&
          widget.profile.assignedDepartmentIds.contains(_selectedDeptId)) {
        return _selectedDeptId!;
      }
      return widget.profile.assignedDepartmentIds.isNotEmpty
          ? widget.profile.assignedDepartmentIds.first
          : widget.profile.departmentId;
    }
    return widget.profile.departmentId;
  }

  String _titleForTab(PortalTab tab) {
    switch (tab) {
      case PortalTab.feed:
        return AppStrings.titleTabFeed;
      case PortalTab.schedule:
        return AppStrings.titleTabSchedule;
      case PortalTab.tasks:
        return AppStrings.titleTabTasks;
      case PortalTab.regulations:
        return AppStrings.titleTabRegulations;
      case PortalTab.notifications:
        return AppStrings.titleTabNotifications;
      case PortalTab.admin:
        return widget.profile.isDean
            ? AppStrings.titleTabAdminDean
            : AppStrings.titleTabAdmin;
      case PortalTab.profile:
        return AppStrings.titleTabProfile;
    }
  }

  WeekdayArabic _todayWeekdayArabic() {
    switch (DateTime.now().weekday) {
      case DateTime.saturday:
        return WeekdayArabic.saturday;
      case DateTime.sunday:
        return WeekdayArabic.sunday;
      case DateTime.monday:
        return WeekdayArabic.monday;
      case DateTime.tuesday:
        return WeekdayArabic.tuesday;
      case DateTime.wednesday:
        return WeekdayArabic.wednesday;
      case DateTime.thursday:
        return WeekdayArabic.thursday;
      case DateTime.friday:
        return WeekdayArabic.friday;
      default:
        return WeekdayArabic.sunday;
    }
  }

  void _navigateToTab(PortalTab tab, {required bool isWide}) {
    setState(() {
      _showDeanDashboard = false;
      _openSavedAnnouncementsOnly = false;
      _openSavedRegulationsOnly = false;
      if (!isWide && tab == PortalTab.notifications) {
        _showMobileNotifications = true;
        _showMobileStaffProfile = false;
      } else if (!isWide && widget.profile.isStaff && tab == PortalTab.profile) {
        _showMobileStaffProfile = true;
        _showMobileNotifications = false;
      } else {
        _showMobileNotifications = false;
        _showMobileStaffProfile = false;
        _activeTab = tab;
      }
    });
  }

  void _openSavedAnnouncements() {
    setState(() {
      _showDeanDashboard = false;
      _showMobileNotifications = false;
      _showMobileStaffProfile = false;
      _openSavedAnnouncementsOnly = true;
      _openSavedRegulationsOnly = false;
      _activeTab = PortalTab.feed;
    });
  }

  void _openSavedRegulations() {
    setState(() {
      _showDeanDashboard = false;
      _showMobileNotifications = false;
      _showMobileStaffProfile = false;
      _openSavedAnnouncementsOnly = false;
      _openSavedRegulationsOnly = true;
      _activeTab = PortalTab.regulations;
    });
  }

  @override
  Widget build(BuildContext context) {
    final profile = widget.profile;
    final scheme = Theme.of(context).colorScheme;
    final isOnline = ref.watch(isOnlineProvider).valueOrNull ?? true;
    final colleges =
        ref.watch(collegesProvider).valueOrNull ?? DefaultAcademicCatalog.colleges;
    final departments = ref.watch(departmentsProvider).valueOrNull ??
        DefaultAcademicCatalog.departments;
    final majors =
        ref.watch(majorsProvider).valueOrNull ?? DefaultAcademicCatalog.majors;
    final groups = ref.watch(studyGroupsProvider).valueOrNull ??
        DefaultAcademicCatalog.studyGroups;

    final posts = ref.watch(_postsStreamProvider(profile)).valueOrNull ?? const [];
    final schedules =
        ref.watch(_schedulesStreamProvider(profile)).valueOrNull ?? const [];
    final exceptions =
        ref.watch(_exceptionsStreamProvider(profile)).valueOrNull ?? const [];
    final tasks = ref.watch(_tasksStreamProvider(profile)).valueOrNull ?? const [];
    final completedTaskIds =
        ref.watch(_completedTaskIdsProvider(profile.uid)).valueOrNull ??
            const <String>{};
    final regulations =
        ref.watch(_regulationsStreamProvider(profile)).valueOrNull ?? const [];
    final notifications =
        ref.watch(_notificationsStreamProvider(profile)).valueOrNull ?? const [];
    final readNotifIds =
        ref.watch(_readNotifIdsProvider(profile.uid)).valueOrNull ??
            const <String>{};
    final managedUsers = profile.isStaff
        ? (ref.watch(_managedUsersProvider(profile)).valueOrNull ?? const [])
        : const <UserProfile>[];
    final roster = profile.isStaff
        ? (ref.watch(_rosterProvider(profile)).valueOrNull ?? const [])
        : const <StudentRosterEntry>[];
    final affiliationRequests = profile.isStaff
        ? (ref.watch(_affiliationRequestsProvider(profile)).valueOrNull ??
            const [])
        : const <AffiliationChangeRequest>[];
    final myAffiliationRequests = !profile.isStaff && !profile.isFacultyMember
        ? (ref.watch(_myAffiliationRequestsProvider(profile.uid)).valueOrNull ??
            const [])
        : const <AffiliationChangeRequest>[];
    final auditLogs = profile.isStaff
        ? (ref.watch(_auditLogsProvider(profile)).valueOrNull ?? const [])
        : const <AuditLogEntry>[];
    final importBatches = profile.isStaff
        ? (ref.watch(_importBatchesProvider(profile)).valueOrNull ?? const [])
        : const <ImportBatchRecord>[];
    final notificationDispatches = profile.isStaff
        ? (ref.watch(_notificationDispatchesProvider(profile)).valueOrNull ??
            const [])
        : const <NotificationDispatchLog>[];

    final activeDeptId = _resolveActiveDeptId(departments);
    final activeDeptName = departments
            .where((d) => d.id == activeDeptId)
            .map((d) => d.nameAr)
            .firstOrNull ??
        'القسم الأكاديمي';

    final unreadCount =
        notifications.where((n) => !readNotifIds.contains(n.id)).length;
    final pendingApprovalsCount = managedUsers
            .where(
              (u) =>
                  !u.isStaff &&
                  !u.isFacultyMember &&
                  u.verificationStatus == VerificationStatus.pending &&
                  (activeDeptId.isEmpty || u.departmentId == activeDeptId),
            )
            .length +
        affiliationRequests
            .where(
              (r) =>
                  r.status == AffiliationRequestStatus.pending &&
                  (activeDeptId.isEmpty ||
                      r.currentDepartmentId == activeDeptId ||
                      r.requestedDepartmentId == activeDeptId),
            )
            .length;

    final todayDay = _todayWeekdayArabic();
    final todayScheduleCount = schedules
        .where(
          (s) =>
              s.dayOfWeek == todayDay &&
              (activeDeptId.isEmpty || s.departmentId == activeDeptId),
        )
        .length;
    final nowMillis = DateTime.now().millisecondsSinceEpoch;
    final activeTasks = tasks
        .where((t) => !completedTaskIds.contains(t.id))
        .toList();
    final urgentTasksCount = activeTasks
        .where(
          (t) =>
              t.dueAtMillis > 0 &&
              t.dueAtMillis - nowMillis <= const Duration(hours: 48).inMilliseconds,
        )
        .length;

    // Full-screen Dean Oversight Dashboard overlay
    if (_showDeanDashboard && (profile.isDean || profile.isSystemAdmin)) {
      return DeanDashboardScreen(
        actor: profile,
        activeDepartmentId: activeDeptId,
        departments: departments,
        managedUsers: managedUsers,
        posts: posts,
        auditLogs: auditLogs,
        importBatches: importBatches,
        notificationDispatches: notificationDispatches,
        onSelectDepartment: (id) => setState(() => _selectedDeptId = id),
        onBack: () => setState(() => _showDeanDashboard = false),
      );
    }

    return LayoutBuilder(
      builder: (context, constraints) {
        final isWide = constraints.maxWidth >= 600;

        // Mobile Full-Screen Notifications Overlay
        if (!isWide && _showMobileNotifications) {
          return Scaffold(
            appBar: AppBar(
              leading: IconButton(
                tooltip: 'رجوع',
                icon: const Icon(Icons.arrow_back_rounded),
                onPressed: () =>
                    setState(() => _showMobileNotifications = false),
              ),
              title: const Text(AppStrings.titleTabNotifications),
            ),
            body: Column(
              children: [
                AnimatedSize(
                  duration: const Duration(milliseconds: 220),
                  child: isOnline
                      ? const SizedBox.shrink()
                      : const OfflineBanner(),
                ),
                Expanded(
                  child: NotificationsScreen(
                    profile: profile,
                    notifications: notifications,
                    readIds: readNotifIds,
                    onNavigateToTab: (tab) =>
                        _navigateToTab(tab, isWide: false),
                  ),
                ),
              ],
            ),
          );
        }

        // Mobile Full-Screen Staff Profile Overlay
        if (!isWide && profile.isStaff && _showMobileStaffProfile) {
          return Scaffold(
            appBar: AppBar(
              leading: IconButton(
                tooltip: 'رجوع',
                icon: const Icon(Icons.arrow_back_rounded),
                onPressed: () =>
                    setState(() => _showMobileStaffProfile = false),
              ),
              title: const Text(AppStrings.titleTabProfile),
            ),
            body: Column(
              children: [
                AnimatedSize(
                  duration: const Duration(milliseconds: 220),
                  child: isOnline
                      ? const SizedBox.shrink()
                      : const OfflineBanner(),
                ),
                Expanded(
                  child: ProfileScreen(
                    profile: profile,
                    colleges: colleges,
                    departments: departments,
                    majors: majors,
                    groups: groups,
                    managedUsers: managedUsers,
                    posts: posts,
                    auditLogs: auditLogs,
                    myAffiliationRequests: myAffiliationRequests,
                    onOpenSavedAnnouncements: _openSavedAnnouncements,
                    onOpenSavedRegulations: _openSavedRegulations,
                  ),
                ),
              ],
            ),
          );
        }

        final wideTabs = _wideTabs;
        final mobileTabs = _mobileBottomTabs;
        final effectiveTab = (isWide ? wideTabs : mobileTabs).contains(_activeTab)
            ? _activeTab
            : PortalTab.feed;

        Widget buildBody() {
          switch (effectiveTab) {
            case PortalTab.feed:
              return AnnouncementFeedScreen(
                profile: profile,
                departments: departments,
                majors: majors,
                studyGroups: groups,
                posts: posts,
                activeDeptId: activeDeptId,
                todayScheduleCount: todayScheduleCount,
                pendingTasksCount: activeTasks.length,
                urgentTasksCount: urgentTasksCount,
                regulationsCount: regulations.length,
                unreadNotificationsCount: unreadCount,
                pendingApprovalsCount: pendingApprovalsCount,
                initialSavedOnly: _openSavedAnnouncementsOnly,
                onSelectDepartment: (id) =>
                    setState(() => _selectedDeptId = id),
                onQuickNavigateTab: (tab) =>
                    _navigateToTab(tab, isWide: isWide),
                onShowMessage: (msg) {
                  ScaffoldMessenger.of(context)
                      .showSnackBar(SnackBar(content: Text(msg)));
                },
              );
            case PortalTab.schedule:
              return ScheduleScreen(
                profile: profile,
                activeDepartmentId: activeDeptId,
                schedules: schedules,
                exceptions: exceptions,
                departments: departments,
                majors: majors,
                groups: groups,
              );
            case PortalTab.tasks:
              return TasksScreen(
                profile: profile,
                activeDepartmentId: activeDeptId,
                tasks: tasks,
                completedTaskIds: completedTaskIds,
                departments: departments,
              );
            case PortalTab.regulations:
              return RegulationsScreen(
                profile: profile,
                activeDepartmentId: activeDeptId,
                regulations: regulations,
                initialSavedOnly: _openSavedRegulationsOnly,
              );
            case PortalTab.notifications:
              return NotificationsScreen(
                profile: profile,
                notifications: notifications,
                readIds: readNotifIds,
                onNavigateToTab: (tab) => _navigateToTab(tab, isWide: isWide),
              );
            case PortalTab.admin:
              return AdminManagementScreen(
                actor: profile,
                activeDepartmentId: activeDeptId,
                colleges: colleges,
                departments: departments,
                majors: majors,
                groups: groups,
                managedUsers: managedUsers,
                roster: roster,
                affiliationRequests: affiliationRequests,
                posts: posts,
                auditLogs: auditLogs,
                schedules: schedules,
                importBatches: importBatches,
                onSelectDepartment: (id) =>
                    setState(() => _selectedDeptId = id),
                onOpenDeanDashboard: () =>
                    setState(() => _showDeanDashboard = true),
                onQuickNavigateTab: (tab) =>
                    _navigateToTab(tab, isWide: isWide),
              );
            case PortalTab.profile:
              return ProfileScreen(
                profile: profile,
                colleges: colleges,
                departments: departments,
                majors: majors,
                groups: groups,
                managedUsers: managedUsers,
                posts: posts,
                auditLogs: auditLogs,
                myAffiliationRequests: myAffiliationRequests,
                onOpenSavedAnnouncements: _openSavedAnnouncements,
                onOpenSavedRegulations: _openSavedRegulations,
              );
          }
        }

        final content = Column(
          children: [
            AnimatedSize(
              duration: const Duration(milliseconds: 220),
              child: isOnline ? const SizedBox.shrink() : const OfflineBanner(),
            ),
            Expanded(child: buildBody()),
          ],
        );

        return Scaffold(
          appBar: AppBar(
            titleSpacing: 16,
            title: Column(
              crossAxisAlignment: CrossAxisAlignment.start,
              children: [
                Text(
                  _titleForTab(effectiveTab),
                  style: Theme.of(context).textTheme.titleMedium?.copyWith(
                        fontWeight: FontWeight.w700,
                      ),
                ),
                Text(
                  '$activeDeptName • ${profile.role.arabicLabel}',
                  style: Theme.of(context).textTheme.labelSmall?.copyWith(
                        color: scheme.onSurfaceVariant,
                      ),
                  maxLines: 1,
                  overflow: TextOverflow.ellipsis,
                ),
              ],
            ),
            bottom: PreferredSize(
              preferredSize: const Size.fromHeight(1),
              child: Divider(
                height: 1,
                thickness: 1,
                color: scheme.outline.withValues(alpha: 0.25),
              ),
            ),
            actions: [
              if (!isWide) ...[
                Padding(
                  padding: const EdgeInsetsDirectional.only(end: 6),
                  child: IconButton.filledTonal(
                    key: const ValueKey<String>('topbar_notifications_button'),
                    tooltip: AppStrings.titleTabNotifications,
                    onPressed: () =>
                        setState(() => _showMobileNotifications = true),
                    icon: unreadCount > 0
                        ? Badge.count(
                            count: unreadCount,
                            child: const Icon(
                              Icons.notifications_outlined,
                              size: 20,
                            ),
                          )
                        : const Icon(Icons.notifications_outlined, size: 20),
                  ),
                ),
                if (profile.isStaff)
                  Padding(
                    padding: const EdgeInsetsDirectional.only(end: 10),
                    child: IconButton.filledTonal(
                      key: const ValueKey<String>('topbar_profile_button'),
                      tooltip: AppStrings.titleTabProfile,
                      onPressed: () =>
                          setState(() => _showMobileStaffProfile = true),
                      icon: const Icon(Icons.person_outline_rounded, size: 20),
                    ),
                  ),
              ],
            ],
          ),
          body: isWide
              ? Row(
                  children: [
                    NavigationRail(
                      selectedIndex: wideTabs.indexOf(effectiveTab),
                      labelType: NavigationRailLabelType.all,
                      onDestinationSelected: (i) => setState(() {
                        _openSavedAnnouncementsOnly = false;
                        _openSavedRegulationsOnly = false;
                        _activeTab = wideTabs[i];
                      }),
                      destinations: [
                        for (final tab in wideTabs)
                          NavigationRailDestination(
                            icon: _tabIcon(
                              tab,
                              unreadCount: unreadCount,
                              pendingApprovalsCount: pendingApprovalsCount,
                            ),
                            label: Text(tab.arabicLabel),
                          ),
                      ],
                    ),
                    VerticalDivider(
                      width: 1,
                      color: scheme.outline.withValues(alpha: 0.25),
                    ),
                    Expanded(child: content),
                  ],
                )
              : content,
          bottomNavigationBar: isWide
              ? null
              : NavigationBar(
                  selectedIndex: mobileTabs.indexOf(effectiveTab),
                  onDestinationSelected: (i) => setState(() {
                    _openSavedAnnouncementsOnly = false;
                    _openSavedRegulationsOnly = false;
                    _activeTab = mobileTabs[i];
                  }),
                  destinations: [
                    for (final tab in mobileTabs)
                      NavigationDestination(
                        icon: _tabIcon(
                          tab,
                          unreadCount: unreadCount,
                          pendingApprovalsCount: pendingApprovalsCount,
                        ),
                        label: tab.arabicLabel,
                      ),
                  ],
                ),
        );
      },
    );
  }

  Widget _tabIcon(
    PortalTab tab, {
    required int unreadCount,
    required int pendingApprovalsCount,
  }) {
    if (tab == PortalTab.notifications && unreadCount > 0) {
      return Badge.count(count: unreadCount, child: Icon(tab.icon));
    }
    if (tab == PortalTab.admin && pendingApprovalsCount > 0) {
      return Badge.count(count: pendingApprovalsCount, child: Icon(tab.icon));
    }
    return Icon(tab.icon);
  }
}

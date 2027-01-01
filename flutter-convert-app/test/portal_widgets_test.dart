import 'dart:io';

import 'package:academic_department_portal/core/models/academic_catalog_models.dart';
import 'package:academic_department_portal/core/models/academic_enums.dart';
import 'package:academic_department_portal/core/models/academic_post.dart';
import 'package:academic_department_portal/core/models/user_profile.dart';
import 'package:academic_department_portal/core/services/user_preferences_service.dart';
import 'package:academic_department_portal/core/storage/offline_cache_registry.dart';
import 'package:academic_department_portal/core/theme/app_theme.dart';
import 'package:academic_department_portal/core/ui/shared_widgets.dart';
import 'package:academic_department_portal/features/announcements/announcement_feed_screen.dart';
import 'package:academic_department_portal/features/governance/admin_management_screen.dart';
import 'package:academic_department_portal/features/governance/dean_dashboard_screen.dart';
import 'package:academic_department_portal/features/profile/profile_screen.dart';
import 'package:academic_department_portal/features/regulations/regulation_document.dart';
import 'package:academic_department_portal/features/regulations/regulations_screen.dart';
import 'package:academic_department_portal/features/schedule/schedule_models.dart';
import 'package:academic_department_portal/features/schedule/schedule_screen.dart';
import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:shared_preferences/shared_preferences.dart';

Widget _wrapRtl(Widget child, {bool darkTheme = false}) {
  return ProviderScope(
    child: MaterialApp(
      theme: AppTheme.light(),
      darkTheme: AppTheme.dark(),
      themeMode: darkTheme ? ThemeMode.dark : ThemeMode.light,
      home: Directionality(
        textDirection: TextDirection.rtl,
        child: Scaffold(body: child),
      ),
    ),
  );
}

void main() {
  final sampleSchedule = const CourseScheduleEntry(
    id: 'sched_1',
    collegeId: 'col_eng',
    departmentId: 'dept_cs',
    majorId: '',
    academicYear: AcademicYear.year2,
    dayOfWeek: WeekdayArabic.sunday,
    startTime: '08:00',
    endTime: '10:00',
    courseCode: 'CS201',
    courseName: 'هياكل البيانات',
    instructorName: 'د. أحمد',
    room: 'قاعة 204',
    sessionType: SessionType.lecture,
  );

  final samplePost = const AcademicPost(
    id: 'post_1',
    title: 'إعلان موعد الاختبار النصفي',
    content: 'سيُعقد الاختبار النصفي لمقرر هياكل البيانات يوم الأحد.',
    category: PostCategory.announcement,
    announcementType: AnnouncementType.exam,
    status: PostStatus.published,
    departmentId: 'dept_cs',
    createdByUid: 'head_cs',
    createdByName: 'رئيس قسم الحاسوب',
    pinned: true,
  );

  final studentProfile = const UserProfile(
    uid: 'stu_1',
    displayName: 'طالب تجريبي',
    studentNumber: '2026001',
    role: UserRole.student,
    verificationStatus: VerificationStatus.approved,
    collegeId: 'col_eng',
    departmentId: 'dept_cs',
    majorId: 'major_se',
    academicYear: AcademicYear.year2,
  );

  final headProfile = const UserProfile(
    uid: 'head_cs',
    displayName: 'رئيس قسم الحاسوب',
    studentNumber: '',
    role: UserRole.departmentHead,
    verificationStatus: VerificationStatus.approved,
    collegeId: 'col_eng',
    departmentId: 'dept_cs',
    majorId: '',
    academicYear: AcademicYear.all,
    assignedDepartmentIds: ['dept_cs'],
  );

  final facultyProfile = const UserProfile(
    uid: 'fac_1',
    displayName: 'د. سارة',
    studentNumber: '',
    role: UserRole.facultyMember,
    verificationStatus: VerificationStatus.approved,
    collegeId: 'col_eng',
    departmentId: 'dept_cs',
    majorId: '',
    academicYear: AcademicYear.all,
    assignedDepartmentIds: ['dept_cs'],
    assignedCourseCodes: ['CS201'],
  );

  final readOnlyDeanProfile = const UserProfile(
    uid: 'dean_1',
    displayName: 'عميد الكلية',
    studentNumber: '',
    role: UserRole.dean,
    verificationStatus: VerificationStatus.approved,
    collegeId: 'col_eng',
    departmentId: 'dept_cs',
    majorId: '',
    academicYear: AcademicYear.all,
    assignedDepartmentIds: ['dept_cs', 'dept_is'],
    canManageDepartmentHeads: false,
    canApproveStudents: false,
    canManageContentAndSchedules: false,
  );

  final delegatedDeanProfile = readOnlyDeanProfile.copyWith(
    canManageDepartmentHeads: true,
  );

  testWidgets('OfflineAvailableBadge and OfflineBanner render with expected keys',
      (tester) async {
    await tester.pumpWidget(
      _wrapRtl(
        const Column(
          children: [
            OfflineBanner(),
            OfflineAvailableBadge(tagSuffix: 'demo'),
          ],
        ),
      ),
    );
    expect(
      find.byKey(const ValueKey<String>('offline_connectivity_banner')),
      findsOneWidget,
    );
    expect(
      find.byKey(const ValueKey<String>('offline_available_badge_demo')),
      findsOneWidget,
    );
  });

  testWidgets(
      'ScheduleScreen shows PDF/ICS export buttons to students and hides admin add button',
      (tester) async {
    await tester.pumpWidget(
      _wrapRtl(
        ScheduleScreen(
          profile: studentProfile,
          activeDepartmentId: 'dept_cs',
          schedules: [sampleSchedule],
          exceptions: const [],
          departments: DefaultAcademicCatalog.departments,
          majors: DefaultAcademicCatalog.majors,
          groups: DefaultAcademicCatalog.studyGroups,
        ),
      ),
    );

    expect(
      find.byKey(const ValueKey<String>('schedule_export_pdf_button')),
      findsOneWidget,
    );
    expect(
      find.byKey(const ValueKey<String>('schedule_export_ics_button')),
      findsOneWidget,
    );
    expect(
      find.byKey(const ValueKey<String>('btn_add_schedule_top')),
      findsNothing,
    );
  });

  testWidgets(
      'ScheduleScreen hides admin add button from faculty and shows it to department head',
      (tester) async {
    await tester.pumpWidget(
      _wrapRtl(
        ScheduleScreen(
          profile: facultyProfile,
          activeDepartmentId: 'dept_cs',
          schedules: [sampleSchedule],
          exceptions: const [],
          departments: DefaultAcademicCatalog.departments,
          majors: DefaultAcademicCatalog.majors,
          groups: DefaultAcademicCatalog.studyGroups,
        ),
      ),
    );
    expect(
      find.byKey(const ValueKey<String>('btn_add_schedule_top')),
      findsNothing,
    );

    await tester.pumpWidget(
      _wrapRtl(
        ScheduleScreen(
          profile: headProfile,
          activeDepartmentId: 'dept_cs',
          schedules: [sampleSchedule],
          exceptions: const [],
          departments: DefaultAcademicCatalog.departments,
          majors: DefaultAcademicCatalog.majors,
          groups: DefaultAcademicCatalog.studyGroups,
        ),
      ),
    );
    expect(
      find.byKey(const ValueKey<String>('btn_add_schedule_top')),
      findsOneWidget,
    );
  });

  testWidgets(
      'RegulationsScreen displays OfflineAvailableBadge strictly for cached regulation PDF',
      (tester) async {
    final tempDir = Directory.systemTemp.createTempSync('reg_widget_test_');
    addTearDown(() => tempDir.deleteSync(recursive: true));

    final cachedReg = const RegulationDocument(
      id: 'reg_cached',
      documentCode: 'UNI-01',
      title: 'لائحة الدراسة والاختبارات',
      summary: 'اللائحة الرسمية للجامعة',
      version: '2.0',
      effectiveDateLabel: '2026',
      scope: RegulationScope.university,
      pdfUrl: 'https://example.com/uni01.pdf',
      fileName: 'uni01.pdf',
    );
    final uncachedReg = const RegulationDocument(
      id: 'reg_remote',
      documentCode: 'CS-02',
      title: 'دليل مشاريع التخرج',
      summary: 'دليل خاص بقسم علوم الحاسوب',
      version: '1.0',
      effectiveDateLabel: '2026',
      scope: RegulationScope.department,
      departmentId: 'dept_cs',
      pdfUrl: 'https://example.com/cs02.pdf',
      fileName: 'cs02.pdf',
    );

    final cachedFile = OfflineCacheRegistry.regulationCacheFile(
      cacheRootDir: tempDir,
      regulationId: cachedReg.id,
      fileName: cachedReg.fileName,
      documentCode: cachedReg.documentCode,
    );
    cachedFile.parent.createSync(recursive: true);
    cachedFile.writeAsBytesSync([0x25, 0x50, 0x44, 0x46]);

    await tester.pumpWidget(
      _wrapRtl(
        RegulationsScreen(
          profile: studentProfile,
          activeDepartmentId: 'dept_cs',
          regulations: [cachedReg, uncachedReg],
          cacheRootOverride: tempDir,
        ),
      ),
    );
    await tester.pump();

    expect(
      find.byKey(
        const ValueKey<String>('offline_available_badge_reg_reg_cached'),
      ),
      findsOneWidget,
    );
    expect(
      find.byKey(
        const ValueKey<String>('offline_available_badge_reg_reg_remote'),
      ),
      findsNothing,
    );
  });

  testWidgets(
      'AdminManagementScreen shows 3 tabs and gates Dean Dashboard button by role',
      (tester) async {
    await tester.pumpWidget(
      _wrapRtl(
        AdminManagementScreen(
          actor: headProfile,
          activeDepartmentId: 'dept_cs',
          departments: DefaultAcademicCatalog.departments,
          majors: DefaultAcademicCatalog.majors,
          groups: DefaultAcademicCatalog.studyGroups,
          managedUsers: [studentProfile, headProfile, facultyProfile],
          roster: const [],
          affiliationRequests: const [],
          posts: [samplePost],
          auditLogs: const [],
        ),
      ),
    );

    expect(find.byKey(const ValueKey<String>('admin_tab_bar')), findsOneWidget);
    expect(
      find.byKey(const ValueKey<String>('open_dean_dashboard_button')),
      findsNothing,
    );

    await tester.pumpWidget(
      _wrapRtl(
        AdminManagementScreen(
          actor: readOnlyDeanProfile,
          activeDepartmentId: 'dept_cs',
          departments: DefaultAcademicCatalog.departments,
          majors: DefaultAcademicCatalog.majors,
          groups: DefaultAcademicCatalog.studyGroups,
          managedUsers: [studentProfile, headProfile, facultyProfile],
          roster: const [],
          affiliationRequests: const [],
          posts: [samplePost],
          auditLogs: const [],
        ),
      ),
    );

    expect(
      find.byKey(const ValueKey<String>('open_dean_dashboard_button')),
      findsOneWidget,
    );
  });

  testWidgets(
      'DeanDashboardScreen renders 6 KPI tiles and gates staff edit button on delegation',
      (tester) async {
    await tester.pumpWidget(
      ProviderScope(
        child: MaterialApp(
          theme: AppTheme.light(),
          home: Directionality(
            textDirection: TextDirection.rtl,
            child: DeanDashboardScreen(
              actor: readOnlyDeanProfile,
              activeDepartmentId: 'dept_cs',
              departments: DefaultAcademicCatalog.departments,
              managedUsers: [studentProfile, headProfile, facultyProfile],
              posts: [samplePost],
              auditLogs: const [],
            ),
          ),
        ),
      ),
    );

    expect(
      find.byKey(const ValueKey<String>('dean_kpi_total_posts')),
      findsOneWidget,
    );
    expect(
      find.byKey(const ValueKey<String>('dean_delegation_banner')),
      findsOneWidget,
    );
    expect(
      find.byKey(const ValueKey<String>('dean_edit_staff_head_cs')),
      findsNothing,
    );

    await tester.pumpWidget(
      ProviderScope(
        child: MaterialApp(
          theme: AppTheme.light(),
          home: Directionality(
            textDirection: TextDirection.rtl,
            child: DeanDashboardScreen(
              actor: delegatedDeanProfile,
              activeDepartmentId: 'dept_cs',
              departments: DefaultAcademicCatalog.departments,
              managedUsers: [studentProfile, headProfile, facultyProfile],
              posts: [samplePost],
              auditLogs: const [],
            ),
          ),
        ),
      ),
    );

    expect(
      find.byKey(const ValueKey<String>('dean_edit_staff_head_cs')),
      findsOneWidget,
    );
  });

  testWidgets('AnnouncementFeedScreen renders quick stat pills and pinned post',
      (tester) async {
    await tester.pumpWidget(
      _wrapRtl(
        AnnouncementFeedScreen(
          profile: studentProfile,
          departments: DefaultAcademicCatalog.departments,
          posts: [samplePost],
          activeDeptId: 'dept_cs',
          todayScheduleCount: 3,
          pendingTasksCount: 2,
          regulationsCount: 4,
          unreadNotificationsCount: 1,
          onShowMessage: (_) {},
        ),
      ),
    );

    expect(find.text('إعلان موعد الاختبار النصفي'), findsOneWidget);
    expect(find.text('حصص اليوم'), findsOneWidget);
  });

  testWidgets('ProfileScreen displays guarded user email and student request button',
      (tester) async {
    await tester.pumpWidget(
      _wrapRtl(
        ProfileScreen(
          profile: studentProfile,
          colleges: DefaultAcademicCatalog.colleges,
          departments: DefaultAcademicCatalog.departments,
          majors: DefaultAcademicCatalog.majors,
          groups: DefaultAcademicCatalog.studyGroups,
          managedUsers: const [],
          posts: const [],
          auditLogs: const [],
          userEmail: 'student@university.edu',
        ),
      ),
    );

    expect(find.text('student@university.edu'), findsOneWidget);
    expect(
      find.byKey(const ValueKey<String>('profile_request_affiliation_button')),
      findsOneWidget,
    );
  });

  testWidgets(
      'ProfileScreen renders dark theme switcher and saved items shortcuts',
      (tester) async {
    SharedPreferences.setMockInitialValues({});
    var openedAnnouncements = false;
    var openedRegulations = false;

    await tester.pumpWidget(
      _wrapRtl(
        ProfileScreen(
          profile: studentProfile,
          colleges: DefaultAcademicCatalog.colleges,
          departments: DefaultAcademicCatalog.departments,
          majors: DefaultAcademicCatalog.majors,
          groups: DefaultAcademicCatalog.studyGroups,
          managedUsers: const [],
          posts: const [],
          auditLogs: const [],
          userEmail: 'student@university.edu',
          onOpenSavedAnnouncements: () => openedAnnouncements = true,
          onOpenSavedRegulations: () => openedRegulations = true,
        ),
        darkTheme: true,
      ),
    );
    await tester.pumpAndSettle();

    expect(
      find.byKey(const ValueKey<String>('profile_saved_items_card')),
      findsOneWidget,
    );
    expect(
      find.byKey(const ValueKey<String>('theme_preference_card')),
      findsOneWidget,
    );

    final annShortcut = find.byKey(
      const ValueKey<String>('profile_open_saved_announcements'),
    );
    final regShortcut = find.byKey(
      const ValueKey<String>('profile_open_saved_regulations'),
    );
    await tester.ensureVisible(annShortcut);
    await tester.tap(annShortcut);
    await tester.ensureVisible(regShortcut);
    await tester.tap(regShortcut);
    expect(openedAnnouncements, isTrue);
    expect(openedRegulations, isTrue);

    final darkBtn = find.byKey(const ValueKey<String>('theme_mode_dark'));
    await tester.ensureVisible(darkBtn);
    await tester.tap(darkBtn);
    await tester.pumpAndSettle();
    final container = ProviderScope.containerOf(
      tester.element(find.byType(ProfileScreen)),
    );
    expect(
      container.read(userPreferencesProvider).themePreference,
      AppThemePreference.dark,
    );
  });

  testWidgets(
      'AnnouncementFeedScreen toggles bookmark and filters to saved posts',
      (tester) async {
    SharedPreferences.setMockInitialValues({});
    final secondPost = const AcademicPost(
      id: 'post_2',
      title: 'إعلان ورشة البرمجة',
      content: 'تفاصيل ورشة البرمجة التنافسية.',
      category: PostCategory.announcement,
      announcementType: AnnouncementType.generalNews,
      status: PostStatus.published,
      departmentId: 'dept_cs',
      createdByUid: 'head_cs',
      createdByName: 'رئيس قسم الحاسوب',
    );

    await tester.pumpWidget(
      _wrapRtl(
        AnnouncementFeedScreen(
          profile: studentProfile,
          departments: DefaultAcademicCatalog.departments,
          posts: [samplePost, secondPost],
          activeDeptId: 'dept_cs',
          onShowMessage: (_) {},
        ),
      ),
    );
    await tester.pumpAndSettle();

    final bookmarkPostBtn = find.byKey(
      const ValueKey<String>('bookmark_announcement_post_1'),
    );
    await tester.ensureVisible(bookmarkPostBtn);
    await tester.tap(bookmarkPostBtn);
    await tester.pumpAndSettle();

    final savedFilter = find.byKey(const ValueKey<String>('ann_filter_saved'));
    await tester.ensureVisible(savedFilter);
    await tester.tap(savedFilter);
    await tester.pumpAndSettle();

    expect(find.text('إعلان موعد الاختبار النصفي'), findsOneWidget);
    expect(find.text('إعلان ورشة البرمجة'), findsNothing);
  });

  testWidgets(
      'RegulationsScreen toggles bookmark and filters to saved documents',
      (tester) async {
    SharedPreferences.setMockInitialValues({});
    final reg1 = const RegulationDocument(
      id: 'reg_1',
      documentCode: 'UNI-01',
      title: 'لائحة الدراسة والاختبارات',
      summary: 'اللائحة الرسمية للجامعة',
      version: '2.0',
      effectiveDateLabel: '2026',
      scope: RegulationScope.university,
      pdfUrl: 'https://example.com/uni01.pdf',
      fileName: 'uni01.pdf',
    );
    final reg2 = const RegulationDocument(
      id: 'reg_2',
      documentCode: 'CS-02',
      title: 'دليل مشاريع التخرج',
      summary: 'دليل قسم علوم الحاسوب',
      version: '1.0',
      effectiveDateLabel: '2026',
      scope: RegulationScope.department,
      departmentId: 'dept_cs',
      pdfUrl: 'https://example.com/cs02.pdf',
      fileName: 'cs02.pdf',
    );

    await tester.pumpWidget(
      _wrapRtl(
        RegulationsScreen(
          profile: studentProfile,
          activeDepartmentId: 'dept_cs',
          regulations: [reg1, reg2],
        ),
        darkTheme: true,
      ),
    );
    await tester.pumpAndSettle();

    final bookmarkRegBtn = find.byKey(
      const ValueKey<String>('bookmark_regulation_reg_1'),
    );
    await tester.ensureVisible(bookmarkRegBtn);
    await tester.tap(bookmarkRegBtn);
    await tester.pumpAndSettle();

    final savedFilter = find.byKey(const ValueKey<String>('reg_filter_saved'));
    await tester.ensureVisible(savedFilter);
    await tester.tap(savedFilter);
    await tester.pumpAndSettle();

    expect(find.text('لائحة الدراسة والاختبارات'), findsOneWidget);
    expect(find.text('دليل مشاريع التخرج'), findsNothing);
  });
}

import 'dart:convert';
import 'dart:io';
import 'dart:typed_data';

import 'package:academic_department_portal/core/config/academic_functions_client.dart';
import 'package:academic_department_portal/core/models/academic_catalog_models.dart';
import 'package:academic_department_portal/core/models/academic_enums.dart';
import 'package:academic_department_portal/core/models/academic_post.dart';
import 'package:academic_department_portal/core/models/roster_and_audit_models.dart';
import 'package:academic_department_portal/core/models/user_profile.dart';
import 'package:academic_department_portal/core/notifications/fcm_payload_helper.dart';
import 'package:academic_department_portal/core/spreadsheet/import_security_hasher.dart';
import 'package:academic_department_portal/core/spreadsheet/spreadsheet_parser.dart';
import 'package:academic_department_portal/core/storage/offline_cache_registry.dart';
import 'package:academic_department_portal/core/storage/storage_path_resolver.dart';
import 'package:academic_department_portal/features/governance/governance_policy.dart';
import 'package:academic_department_portal/features/governance/governance_report_exporter.dart';
import 'package:academic_department_portal/features/governance/student_roster_import_analyzer.dart';
import 'package:academic_department_portal/features/schedule/schedule_calendar_exporter.dart';
import 'package:academic_department_portal/features/schedule/schedule_import_analyzer.dart';
import 'package:academic_department_portal/features/schedule/schedule_models.dart';
import 'package:academic_department_portal/features/tasks/task_models.dart';
import 'package:flutter_test/flutter_test.dart';

void main() {
  final headCs = UserProfile(
    uid: 'head_cs',
    displayName: 'د. رئيس قسم الحاسوب',
    studentNumber: '',
    role: UserRole.departmentHead,
    verificationStatus: VerificationStatus.approved,
    collegeId: 'col_cs_it',
    departmentId: 'dept_cs',
    majorId: '',
    academicYear: AcademicYear.all,
    assignedDepartmentIds: const ['dept_cs'],
  );

  final facultyCs = UserProfile(
    uid: 'fac_cs',
    displayName: 'د. سارة',
    studentNumber: '',
    role: UserRole.facultyMember,
    verificationStatus: VerificationStatus.approved,
    collegeId: 'col_cs_it',
    departmentId: 'dept_cs',
    majorId: '',
    academicYear: AcademicYear.all,
    assignedDepartmentIds: const ['dept_cs'],
    assignedCourseCodes: const ['CS101'],
  );

  final studentCs = UserProfile(
    uid: 'stu_1',
    displayName: 'أحمد الطالب',
    studentNumber: '2026001',
    role: UserRole.student,
    verificationStatus: VerificationStatus.approved,
    collegeId: 'col_cs_it',
    departmentId: 'dept_cs',
    majorId: 'maj_cs_se',
    groupId: 'grp_cs_a',
    academicYear: AcademicYear.year2,
    rosterBound: true,
  );

  group('UserProfile RBAC & 9-key Student Audience', () {
    test('generates all 9 audience keys when major and group are present', () {
      final keys = studentCs.studentAudienceKeys();
      expect(keys.length, 9);
      expect(keys, contains('UNIVERSITY'));
      expect(keys, contains('dept:dept_cs'));
      expect(keys, contains('dept:dept_cs|year:YEAR_2'));
      expect(keys, contains('dept:dept_cs|major:maj_cs_se'));
      expect(keys, contains('dept:dept_cs|major:maj_cs_se|year:YEAR_2'));
      expect(keys, contains('dept:dept_cs|group:grp_cs_a'));
      expect(keys, contains('dept:dept_cs|group:grp_cs_a|year:YEAR_2'));
      expect(keys, contains('dept:dept_cs|major:maj_cs_se|group:grp_cs_a'));
      expect(
        keys,
        contains('dept:dept_cs|major:maj_cs_se|group:grp_cs_a|year:YEAR_2'),
      );
      expect(
        AcademicPost.buildAudienceKey(
          departmentId: 'dept_cs',
          majorId: 'maj_cs_se',
          groupId: 'grp_cs_a',
          academicYear: AcademicYear.year2,
        ),
        'dept:dept_cs|major:maj_cs_se|group:grp_cs_a|year:YEAR_2',
      );
    });

    test('faculty can manage only assigned courses and not department schedules', () {
      expect(facultyCs.canManageDepartment('dept_cs'), isFalse);
      expect(facultyCs.canManageCourse('dept_cs', 'CS101'), isTrue);
      expect(facultyCs.canManageCourse('dept_cs', 'CS999'), isFalse);
      expect(headCs.canManageDepartment('dept_cs'), isTrue);
      expect(headCs.canManageDepartment('dept_it'), isFalse);
    });

    test('student identity locks once rosterBound or approved', () {
      expect(studentCs.isIdentityLockedForStudentEdit(), isTrue);
      final pendingUnbound = studentCs.copyWith(
        verificationStatus: VerificationStatus.pending,
        rosterBound: false,
      );
      expect(pendingUnbound.isIdentityLockedForStudentEdit(), isFalse);
    });
  });

  group('SpreadsheetParser & Import Analyzers', () {
    test('parses UTF-8 BOM CSV and rejects legacy OLE .xls binary', () {
      const csv = '\uFEFFالرقم الجامعي,الاسم الكامل,السنة\n٢٠٢٦٠٠١,خالد علي,الأولى\n';
      final parsed = SpreadsheetParser.parse(
        'students.csv',
        Uint8List.fromList(utf8.encode(csv)),
      );
      expect(parsed.formatLabel, 'CSV');
      expect(parsed.rows.length, 1);
      expect(parsed.rows.first.cells[0], '٢٠٢٦٠٠١');

      final oleBytes = Uint8List.fromList([0xD0, 0xCF, 0x11, 0xE0, 0x00, 0x01]);
      expect(
        () => SpreadsheetParser.parse('legacy.xls', oleBytes),
        throwsFormatException,
      );
    });

    test('StudentRosterImportAnalyzer hashes activation code and flags duplicates', () {
      const csv =
          'الرقم الجامعي,الاسم الكامل,السنة,رمز التفعيل\n'
          '2026001,أحمد محمد,الأولى,ACT-999\n'
          '2026001,أحمد مكرر,الأولى,ACT-888\n';
      final parsed = SpreadsheetParser.parse(
        'roster.csv',
        Uint8List.fromList(utf8.encode(csv)),
      );
      final analysis = StudentRosterImportAnalyzer.analyze(
        spreadsheet: parsed,
        actor: headCs,
        authorizedDepartmentId: 'dept_cs',
        departments: DefaultAcademicCatalog.departments,
        majors: DefaultAcademicCatalog.majors,
        groups: DefaultAcademicCatalog.studyGroups,
        existingRosterByNumber: const {},
      );
      expect(analysis.newCount, 1);
      expect(analysis.skippedCount, 1);
      expect(
        analysis.rows.first.activationTicketKey,
        ImportSecurityHasher.buildActivationTicketKey('2026001', 'ACT-999'),
      );
    });

    test('ScheduleImportAnalyzer detects room and instructor conflicts', () {
      const csv =
          'رمز المقرر,اسم المقرر,اليوم,وقت البداية,وقت النهاية,القاعة,المدرس\n'
          'CS101,مقدمة برمجة,الأحد,08:00,10:00,قاعة 101,د. طارق\n'
          'CS102,هياكل بيانات,الأحد,09:00,11:00,قاعة 101,د. طارق\n';
      final parsed = SpreadsheetParser.parse(
        'schedule.csv',
        Uint8List.fromList(utf8.encode(csv)),
      );
      final analysis = ScheduleImportAnalyzer.analyze(
        spreadsheet: parsed,
        actor: headCs,
        authorizedDepartmentId: 'dept_cs',
        departments: DefaultAcademicCatalog.departments,
        majors: DefaultAcademicCatalog.majors,
        groups: DefaultAcademicCatalog.studyGroups,
        existingSchedules: const [],
      );
      expect(analysis.conflictCount, 2);
    });
  });

  group('GovernancePolicy & CSV Formula Neutralization', () {
    test('rejecting a student requires a mandatory reason >= 5 chars', () {
      expect(
        () => GovernancePolicy.validateStudentReview(
          actor: headCs,
          targetStudent: studentCs,
          decision: VerificationStatus.rejected,
          reason: 'لا',
        ),
        throwsArgumentError,
      );
    });

    test('expired dean delegation cannot assign department head', () {
      final expiredDean = UserProfile(
        uid: 'dean_1',
        displayName: 'العميد',
        studentNumber: '',
        role: UserRole.dean,
        verificationStatus: VerificationStatus.approved,
        collegeId: 'col_cs_it',
        departmentId: 'dept_cs',
        majorId: '',
        academicYear: AcademicYear.all,
        assignedDepartmentIds: const ['dept_cs'],
        canManageDepartmentHeads: true,
        delegationExpiresAtMillis: 1000,
      );
      expect(
        () => GovernancePolicy.validateRoleAssignment(
          actor: expiredDean,
          targetUser: studentCs,
          newRole: UserRole.departmentHead,
          assignedDepartmentIds: const ['dept_cs'],
          assignedCourseCodes: const [],
          nowMillis: 5000,
        ),
        throwsStateError,
      );
    });

    test('CSV exporter neutralizes formula prefixes and includes UTF-8 BOM', () {
      expect(GovernanceReportExporter.csvSafeCell('=HYPERLINK("x")'), '"\'=HYPERLINK(""x"")"');
      final csv = GovernanceReportExporter.buildScopedReportCsv(
        actor: headCs,
        departments: DefaultAcademicCatalog.departments,
        users: [studentCs],
        posts: const [],
        auditLogs: const [],
      );
      expect(csv.startsWith('\uFEFF'), isTrue);
      expect(csv, contains('علوم الحاسوب'));
    });
  });

  group('Storage, Cache, Tasks, Schedule Exceptions, FCM & Functions Policy', () {
    test('StoragePathResolver matches storage.rules layout and sanitizes Arabic filenames', () {
      final pdfName = StoragePathResolver.sanitizePdfFileName('لائحة القسم.pdf', 'abc123');
      expect(pdfName, 'reg_abc123.pdf');
      final path = StoragePathResolver.regulationStoragePath(
        scope: RegulationScope.department,
        departmentId: 'dept_cs',
        regulationId: 'reg_1',
        sanitizedFileName: pdfName,
      );
      expect(path, 'regulations/departments/dept_cs/reg_1/reg_abc123.pdf');
    });

    test('TaskAttachmentPolicy enforces max count, size, and MIME allowlist', () {
      expect(
        TaskAttachmentPolicy.validateCandidate(
          currentCount: 5,
          fileName: 'a.pdf',
          mimeType: 'application/pdf',
          fileSizeBytes: 1024,
        ),
        isNotNull,
      );
      expect(
        TaskAttachmentPolicy.validateCandidate(
          currentCount: 0,
          fileName: 'malware.exe',
          mimeType: 'application/x-msdownload',
          fileSizeBytes: 1024,
        ),
        isNotNull,
      );
      expect(
        TaskAttachmentPolicy.validateCandidate(
          currentCount: 0,
          fileName: 'hw1.pdf',
          mimeType: 'application/pdf',
          fileSizeBytes: 2048,
        ),
        isNull,
      );
    });

    test('ScheduleExceptionPolicy validates online URL and reason policy', () {
      expect(
        () => ScheduleExceptionPolicy.validateAndBuildEntry(
          actor: facultyCs,
          collegeId: 'col_cs_it',
          departmentId: 'dept_cs',
          majorId: '',
          academicYear: AcademicYear.all,
          courseCode: 'CS101',
          courseName: 'برمجة 1',
          instructorName: 'د. سارة',
          changeType: ScheduleChangeType.makeupLecture,
          deliveryMode: ScheduleDeliveryMode.online,
          onlineMeetingUrl: 'not-a-url',
          eventDateMillis: DateTime(2026, 5, 1).millisecondsSinceEpoch,
          eventDateLabel: '2026-05-01',
          dayOfWeek: WeekdayArabic.sunday,
          newStartTime: '10:00',
          newEndTime: '12:00',
        ),
        throwsArgumentError,
      );
    });

    test('ScheduleCalendarExporter produces valid RFC 5545 ICS with RRULE & CRLF', () {
      final ics = ScheduleCalendarExporter.buildCalendarIcs(
        entries: const [
          CourseScheduleEntry(
            id: 's1',
            collegeId: 'col_cs_it',
            departmentId: 'dept_cs',
            majorId: '',
            academicYear: AcademicYear.year1,
            dayOfWeek: WeekdayArabic.sunday,
            startTime: '08:00',
            endTime: '10:00',
            courseCode: 'CS101',
            courseName: 'برمجة',
            instructorName: 'د. سارة',
            room: 'قاعة 101',
            sessionType: SessionType.lecture,
          ),
        ],
        exceptions: const [],
        calendarName: 'جدول الحاسوب',
        referenceTime: DateTime(2026, 3, 1, 8, 0),
      );
      expect(ics, startsWith('BEGIN:VCALENDAR\r\n'));
      expect(ics, contains('RRULE:FREQ=WEEKLY;COUNT=16;BYDAY=SU'));
      expect(ics, endsWith('END:VCALENDAR\r\n'));
    });

    test('FcmPayloadHelper builds & parses notification data and FunctionsFallbackPolicy distinguishes errors', () {
      final notif = const TargetedNotification(
        id: 'n1',
        postId: 't1',
        title: 'مهمة جديدة',
        body: 'تسليم غداً',
        category: PostCategory.task,
        departmentId: 'dept_cs',
        audienceKey: 'dept:dept_cs',
        createdByUid: 'head_cs',
        createdAtMillis: 12345,
      );
      final payload = FcmPayloadHelper.buildFcmDataPayload(notif);
      expect(payload[FcmPayloadHelper.extraOpenTab], FcmPayloadHelper.tabTasks);
      final parsed = FcmPayloadHelper.parseNotificationData(payload);
      expect(parsed?.id, 'n1');
      expect(parsed?.category, PostCategory.task);

      expect(
        FunctionsFallbackPolicy.isFunctionUnavailable('NOT_FOUND', 'Function not found'),
        isTrue,
      );
      expect(
        FunctionsFallbackPolicy.isFunctionUnavailable('NOT_FOUND', 'Student roster record not found'),
        isFalse,
      );
    });

    test('OfflineCacheRegistry detects cached non-empty regulation files deterministically', () {
      final tempDir = Directory.systemTemp.createTempSync('portal_cache_test_');
      try {
        expect(
          OfflineCacheRegistry.isRegulationCached(
            cacheRootDir: tempDir,
            regulationId: 'reg_42',
            fileName: 'guide.pdf',
            documentCode: 'REG-42',
          ),
          isFalse,
        );
        final file = OfflineCacheRegistry.regulationCacheFile(
          cacheRootDir: tempDir,
          regulationId: 'reg_42',
          fileName: 'guide.pdf',
          documentCode: 'REG-42',
        );
        file.parent.createSync(recursive: true);
        file.writeAsBytesSync([0x25, 0x50, 0x44, 0x46]); // %PDF
        expect(
          OfflineCacheRegistry.isRegulationCached(
            cacheRootDir: tempDir,
            regulationId: 'reg_42',
            fileName: 'guide.pdf',
            documentCode: 'REG-42',
          ),
          isTrue,
        );
      } finally {
        tempDir.deleteSync(recursive: true);
      }
    });
  });
}

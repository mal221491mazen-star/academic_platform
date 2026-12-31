/// All domain enums using exact uppercase Firestore wire values matching Android & `firestore.rules`.

enum WeekdayArabic {
  saturday('SATURDAY', 'السبت', 1, 'SA', DateTime.saturday),
  sunday('SUNDAY', 'الأحد', 2, 'SU', DateTime.sunday),
  monday('MONDAY', 'الاثنين', 3, 'MO', DateTime.monday),
  tuesday('TUESDAY', 'الثلاثاء', 4, 'TU', DateTime.tuesday),
  wednesday('WEDNESDAY', 'الأربعاء', 5, 'WE', DateTime.wednesday),
  thursday('THURSDAY', 'الخميس', 6, 'TH', DateTime.thursday);

  const WeekdayArabic(
    this.raw,
    this.arabicLabel,
    this.sortOrder,
    this.icsByDay,
    this.dartWeekday,
  );

  final String raw;
  final String arabicLabel;
  final int sortOrder;
  final String icsByDay;
  final int dartWeekday;

  static WeekdayArabic fromRaw(String? raw) {
    return WeekdayArabic.values.firstWhere(
      (e) => e.raw == raw,
      orElse: () => WeekdayArabic.saturday,
    );
  }

  static WeekdayArabic fromArabicOrRaw(String raw) {
    final clean = raw.trim().replaceAll('إ', 'ا').replaceAll('أ', 'ا');
    for (final d in WeekdayArabic.values) {
      if (d.raw.toLowerCase() == clean.toLowerCase()) return d;
      final normLabel = d.arabicLabel.replaceAll('إ', 'ا').replaceAll('أ', 'ا');
      if (normLabel == clean || normLabel.replaceFirst('ال', '') == clean) {
        return d;
      }
    }
    return WeekdayArabic.sunday;
  }

  static WeekdayArabic todayOrSaturday() {
    final nowDay = DateTime.now().weekday;
    for (final d in WeekdayArabic.values) {
      if (d.dartWeekday == nowDay) return d;
    }
    return WeekdayArabic.saturday;
  }
}

enum UserRole {
  student('STUDENT', 'طالب'),
  facultyMember('FACULTY_MEMBER', 'عضو هيئة تدريس'),
  departmentHead('DEPARTMENT_HEAD', 'رئيس قسم'),
  dean('DEAN', 'عميد'),
  systemAdmin('SYSTEM_ADMIN', 'مشرف نظام');

  const UserRole(this.raw, this.arabicLabel);
  final String raw;
  final String arabicLabel;

  static UserRole fromRaw(String? raw) {
    return UserRole.values.firstWhere(
      (e) => e.raw == raw,
      orElse: () => UserRole.student,
    );
  }
}

enum StudentVerificationMethod {
  none('NONE', 'مراجعة إدارية'),
  emailMatch('EMAIL_MATCH', 'تطابق البريد الجامعي'),
  activationCode('ACTIVATION_CODE', 'رمز تفعيل لمرة واحدة'),
  adminManual('ADMIN_MANUAL', 'اعتماد إداري مباشر');

  const StudentVerificationMethod(this.raw, this.arabicLabel);
  final String raw;
  final String arabicLabel;

  static StudentVerificationMethod fromRaw(String? raw) {
    return StudentVerificationMethod.values.firstWhere(
      (e) => e.raw == raw,
      orElse: () => StudentVerificationMethod.none,
    );
  }
}

enum AffiliationRequestStatus {
  pending('PENDING', 'قيد المراجعة'),
  approved('APPROVED', 'معتمد'),
  rejected('REJECTED', 'مرفوض');

  const AffiliationRequestStatus(this.raw, this.arabicLabel);
  final String raw;
  final String arabicLabel;

  static AffiliationRequestStatus fromRaw(String? raw) {
    return AffiliationRequestStatus.values.firstWhere(
      (e) => e.raw == raw,
      orElse: () => AffiliationRequestStatus.pending,
    );
  }
}

enum VerificationStatus {
  pending('PENDING', 'قيد المراجعة'),
  approved('APPROVED', 'معتمد'),
  rejected('REJECTED', 'مرفوض'),
  suspended('SUSPENDED', 'موقوف');

  const VerificationStatus(this.raw, this.arabicLabel);
  final String raw;
  final String arabicLabel;

  static VerificationStatus fromRaw(String? raw) {
    return VerificationStatus.values.firstWhere(
      (e) => e.raw == raw,
      orElse: () => VerificationStatus.pending,
    );
  }
}

enum PostCategory {
  announcement('ANNOUNCEMENT', 'إعلان'),
  schedule('SCHEDULE', 'جدول'),
  regulation('REGULATION', 'لائحة'),
  document('DOCUMENT', 'مستند'),
  task('TASK', 'مهمة');

  const PostCategory(this.raw, this.arabicLabel);
  final String raw;
  final String arabicLabel;

  static PostCategory fromRaw(String? raw) {
    return PostCategory.values.firstWhere(
      (e) => e.raw == raw,
      orElse: () => PostCategory.announcement,
    );
  }
}

enum AcademicPostScope {
  department('DEPARTMENT', 'نطاق القسم'),
  university('UNIVERSITY', 'نطاق الجامعة');

  const AcademicPostScope(this.raw, this.arabicLabel);
  final String raw;
  final String arabicLabel;

  static AcademicPostScope fromRaw(String? raw) {
    return AcademicPostScope.values.firstWhere(
      (e) => e.raw == raw,
      orElse: () => AcademicPostScope.department,
    );
  }
}

enum RegulationScope {
  university('UNIVERSITY', 'لائحة جامعة'),
  department('DEPARTMENT', 'لائحة قسم');

  const RegulationScope(this.raw, this.arabicLabel);
  final String raw;
  final String arabicLabel;

  static RegulationScope fromRaw(String? raw) {
    return RegulationScope.values.firstWhere(
      (e) => e.raw == raw,
      orElse: () => RegulationScope.university,
    );
  }
}

enum AnnouncementType {
  generalNews('GENERAL_NEWS', 'خبر القسم'),
  academicUpdate('ACADEMIC_UPDATE', 'تحديث أكاديمي'),
  urgent('URGENT', 'عاجل ومهم'),
  examNotice('EXAM_NOTICE', 'تعميم اختبارات'),
  event('EVENT', 'فعالية ولقاء');

  const AnnouncementType(this.raw, this.arabicLabel);
  final String raw;
  final String arabicLabel;

  static AnnouncementType fromRaw(String? raw) {
    return AnnouncementType.values.firstWhere(
      (e) => e.raw == raw,
      orElse: () => AnnouncementType.generalNews,
    );
  }
}

enum PostStatus {
  draft('DRAFT', 'مسودة'),
  published('PUBLISHED', 'منشور'),
  archived('ARCHIVED', 'مؤرشف'),
  withdrawn('WITHDRAWN', 'مسحوب');

  const PostStatus(this.raw, this.arabicLabel);
  final String raw;
  final String arabicLabel;

  static PostStatus fromRaw(String? raw) {
    return PostStatus.values.firstWhere(
      (e) => e.raw == raw,
      orElse: () => PostStatus.draft,
    );
  }
}

enum AcademicYear {
  all('ALL', 'جميع السنوات'),
  year1('YEAR_1', 'السنة الأولى'),
  year2('YEAR_2', 'السنة الثانية'),
  year3('YEAR_3', 'السنة الثالثة'),
  year4('YEAR_4', 'السنة الرابعة'),
  year5('YEAR_5', 'السنة الخامسة');

  const AcademicYear(this.raw, this.arabicLabel);
  final String raw;
  final String arabicLabel;

  static const List<AcademicYear> selectableStudentYears = [
    AcademicYear.year1,
    AcademicYear.year2,
    AcademicYear.year3,
    AcademicYear.year4,
    AcademicYear.year5,
  ];

  static AcademicYear fromRaw(String? raw) {
    return AcademicYear.values.firstWhere(
      (e) => e.raw == raw,
      orElse: () => AcademicYear.all,
    );
  }

  static AcademicYear? parseFlexible(String raw) {
    final s = raw.trim().toUpperCase();
    for (final y in AcademicYear.values) {
      if (y.raw == s || y.arabicLabel == raw.trim()) return y;
    }
    if (s == '1' || s == '١' || s.contains('الأولى') || s.contains('اولى')) {
      return AcademicYear.year1;
    }
    if (s == '2' || s == '٢' || s.contains('الثانية') || s.contains('ثانية')) {
      return AcademicYear.year2;
    }
    if (s == '3' || s == '٣' || s.contains('الثالثة') || s.contains('ثالثة')) {
      return AcademicYear.year3;
    }
    if (s == '4' || s == '٤' || s.contains('الرابعة') || s.contains('رابعة')) {
      return AcademicYear.year4;
    }
    if (s == '5' || s == '٥' || s.contains('الخامسة') || s.contains('خامسة')) {
      return AcademicYear.year5;
    }
    if (s == 'ALL' || s.contains('الكل') || s.contains('جميع')) {
      return AcademicYear.all;
    }
    return null;
  }
}

enum SessionType {
  lecture('LECTURE', 'محاضرة'),
  lab('LAB', 'معمل عملي'),
  tutorial('TUTORIAL', 'تمارين');

  const SessionType(this.raw, this.arabicLabel);
  final String raw;
  final String arabicLabel;

  static SessionType fromRaw(String? raw) {
    return SessionType.values.firstWhere(
      (e) => e.raw == raw,
      orElse: () => SessionType.lecture,
    );
  }

  static SessionType parseFlexible(String raw) {
    final s = raw.trim();
    if (s.contains('معمل') || s.contains('عملي') || s.toUpperCase() == 'LAB') {
      return SessionType.lab;
    }
    if (s.contains('تمارين') ||
        s.contains('تطبيق') ||
        s.toUpperCase() == 'TUTORIAL') {
      return SessionType.tutorial;
    }
    return SessionType.lecture;
  }
}

enum ScheduleChangeType {
  makeupLecture('MAKEUP_LECTURE', 'محاضرة تعويضية'),
  timeChange('TIME_CHANGE', 'تغيير وقت مؤقت'),
  roomChange('ROOM_CHANGE', 'تغيير قاعة مؤقت'),
  cancellation('CANCELLATION', 'إلغاء / تأجيل حصة');

  const ScheduleChangeType(this.raw, this.arabicLabel);
  final String raw;
  final String arabicLabel;

  static ScheduleChangeType fromRaw(String? raw) {
    return ScheduleChangeType.values.firstWhere(
      (e) => e.raw == raw,
      orElse: () => ScheduleChangeType.makeupLecture,
    );
  }
}

enum ScheduleChangeStatus {
  draft('DRAFT', 'مسودة'),
  published('PUBLISHED', 'منشورة'),
  cancelled('CANCELLED', 'ملغاة'),
  completed('COMPLETED', 'منتهية');

  const ScheduleChangeStatus(this.raw, this.arabicLabel);
  final String raw;
  final String arabicLabel;

  static ScheduleChangeStatus fromRaw(String? raw) {
    return ScheduleChangeStatus.values.firstWhere(
      (e) => e.raw == raw,
      orElse: () => ScheduleChangeStatus.published,
    );
  }
}

enum ScheduleDeliveryMode {
  inPerson('IN_PERSON', 'حضوري في قاعة'),
  online('ONLINE', 'عن بُعد (رابط)');

  const ScheduleDeliveryMode(this.raw, this.arabicLabel);
  final String raw;
  final String arabicLabel;

  static ScheduleDeliveryMode fromRaw(String? raw) {
    return ScheduleDeliveryMode.values.firstWhere(
      (e) => e.raw == raw,
      orElse: () => ScheduleDeliveryMode.inPerson,
    );
  }
}

enum MakeupRelationType {
  additional('ADDITIONAL', 'إضافة لمحاضرة أخرى'),
  replacement('REPLACEMENT', 'بديل عن محاضرة أُلغيت');

  const MakeupRelationType(this.raw, this.arabicLabel);
  final String raw;
  final String arabicLabel;

  static MakeupRelationType fromRaw(String? raw) {
    return MakeupRelationType.values.firstWhere(
      (e) => e.raw == raw,
      orElse: () => MakeupRelationType.additional,
    );
  }
}

enum AcademicTaskType {
  assignment('ASSIGNMENT', 'تكليف عملي'),
  project('PROJECT', 'مشروع مقرر'),
  quiz('QUIZ', 'اختبار قصير'),
  exam('EXAM', 'اختبار فصلي'),
  lab('LAB', 'تقرير معمل'),
  presentation('PRESENTATION', 'عرض تقديمي');

  const AcademicTaskType(this.raw, this.arabicLabel);
  final String raw;
  final String arabicLabel;

  static AcademicTaskType fromRaw(String? raw) {
    return AcademicTaskType.values.firstWhere(
      (e) => e.raw == raw,
      orElse: () => AcademicTaskType.assignment,
    );
  }
}

enum TaskPriority {
  high('HIGH', 'أولوية عالية'),
  medium('MEDIUM', 'أولوية متوسطة'),
  low('LOW', 'أولوية عادية');

  const TaskPriority(this.raw, this.arabicLabel);
  final String raw;
  final String arabicLabel;

  static TaskPriority fromRaw(String? raw) {
    return TaskPriority.values.firstWhere(
      (e) => e.raw == raw,
      orElse: () => TaskPriority.medium,
    );
  }
}

import 'package:cloud_firestore/cloud_firestore.dart';

class College {
  const College({
    required this.id,
    required this.nameAr,
    this.nameEn = '',
    this.active = true,
    this.sortOrder = 0,
  });

  final String id;
  final String nameAr;
  final String nameEn;
  final bool active;
  final int sortOrder;

  factory College.fromMap(String id, Map<String, dynamic> data) => College(
        id: id,
        nameAr: (data['nameAr'] as String?) ?? '',
        nameEn: (data['nameEn'] as String?) ?? '',
        active: (data['active'] as bool?) ?? true,
        sortOrder: ((data['sortOrder'] as num?) ?? 0).toInt(),
      );

  Map<String, dynamic> toCreateMap() => {
        'nameAr': nameAr,
        'nameEn': nameEn,
        'active': active,
        'sortOrder': sortOrder,
        'createdAt': FieldValue.serverTimestamp(),
        'updatedAt': FieldValue.serverTimestamp(),
      };
}

class Department {
  const Department({
    required this.id,
    required this.collegeId,
    required this.nameAr,
    this.nameEn = '',
    this.code = '',
    this.active = true,
    this.sortOrder = 0,
    this.requireScheduleChangeReason = false,
  });

  final String id;
  final String collegeId;
  final String nameAr;
  final String nameEn;
  final String code;
  final bool active;
  final int sortOrder;
  final bool requireScheduleChangeReason;

  factory Department.fromMap(String id, Map<String, dynamic> data) => Department(
        id: id,
        collegeId: (data['collegeId'] as String?) ?? '',
        nameAr: (data['nameAr'] as String?) ?? '',
        nameEn: (data['nameEn'] as String?) ?? '',
        code: (data['code'] as String?) ?? '',
        active: (data['active'] as bool?) ?? true,
        sortOrder: ((data['sortOrder'] as num?) ?? 0).toInt(),
        requireScheduleChangeReason:
            (data['requireScheduleChangeReason'] as bool?) ?? false,
      );

  Map<String, dynamic> toCreateMap() => {
        'collegeId': collegeId,
        'nameAr': nameAr,
        'nameEn': nameEn,
        'code': code,
        'active': active,
        'sortOrder': sortOrder,
        'requireScheduleChangeReason': requireScheduleChangeReason,
        'createdAt': FieldValue.serverTimestamp(),
        'updatedAt': FieldValue.serverTimestamp(),
      };
}

class Major {
  const Major({
    required this.id,
    required this.collegeId,
    required this.departmentId,
    required this.nameAr,
    this.nameEn = '',
    this.active = true,
    this.sortOrder = 0,
  });

  final String id;
  final String collegeId;
  final String departmentId;
  final String nameAr;
  final String nameEn;
  final bool active;
  final int sortOrder;

  factory Major.fromMap(String id, Map<String, dynamic> data) => Major(
        id: id,
        collegeId: (data['collegeId'] as String?) ?? '',
        departmentId: (data['departmentId'] as String?) ?? '',
        nameAr: (data['nameAr'] as String?) ?? '',
        nameEn: (data['nameEn'] as String?) ?? '',
        active: (data['active'] as bool?) ?? true,
        sortOrder: ((data['sortOrder'] as num?) ?? 0).toInt(),
      );

  Map<String, dynamic> toCreateMap() => {
        'collegeId': collegeId,
        'departmentId': departmentId,
        'nameAr': nameAr,
        'nameEn': nameEn,
        'active': active,
        'sortOrder': sortOrder,
        'createdAt': FieldValue.serverTimestamp(),
        'updatedAt': FieldValue.serverTimestamp(),
      };
}

class StudyGroup {
  const StudyGroup({
    required this.id,
    required this.collegeId,
    required this.departmentId,
    this.majorId = '',
    required this.nameAr,
    this.code = '',
    this.active = true,
    this.sortOrder = 0,
  });

  final String id;
  final String collegeId;
  final String departmentId;
  final String majorId;
  final String nameAr;
  final String code;
  final bool active;
  final int sortOrder;

  factory StudyGroup.fromMap(String id, Map<String, dynamic> data) => StudyGroup(
        id: id,
        collegeId: (data['collegeId'] as String?) ?? '',
        departmentId: (data['departmentId'] as String?) ?? '',
        majorId: (data['majorId'] as String?) ?? '',
        nameAr: (data['nameAr'] as String?) ?? '',
        code: (data['code'] as String?) ?? '',
        active: (data['active'] as bool?) ?? true,
        sortOrder: ((data['sortOrder'] as num?) ?? 0).toInt(),
      );

  Map<String, dynamic> toCreateMap() => {
        'collegeId': collegeId,
        'departmentId': departmentId,
        'majorId': majorId,
        'nameAr': nameAr,
        'code': code,
        'active': active,
        'sortOrder': sortOrder,
        'createdAt': FieldValue.serverTimestamp(),
        'updatedAt': FieldValue.serverTimestamp(),
      };
}

class DefaultAcademicCatalog {
  static const List<College> colleges = [
    College(
      id: 'col_eng',
      nameAr: 'كلية الهندسة وتقنية المعلومات',
      nameEn: 'Engineering & IT',
      sortOrder: 1,
    ),
    College(
      id: 'col_sci',
      nameAr: 'كلية العلوم الإدارية والإنسانية',
      nameEn: 'Administrative & Humanities',
      sortOrder: 2,
    ),
  ];

  static const List<Department> departments = [
    Department(
      id: 'dept_cs',
      collegeId: 'col_eng',
      nameAr: 'قسم علوم الحاسوب',
      nameEn: 'Computer Science',
      code: 'CS',
      sortOrder: 1,
    ),
    Department(
      id: 'dept_is',
      collegeId: 'col_eng',
      nameAr: 'قسم نظم المعلومات',
      nameEn: 'Information Systems',
      code: 'IS',
      sortOrder: 2,
    ),
    Department(
      id: 'dept_ce',
      collegeId: 'col_eng',
      nameAr: 'قسم هندسة الشبكات',
      nameEn: 'Network Engineering',
      code: 'NE',
      sortOrder: 3,
    ),
    Department(
      id: 'dept_ba',
      collegeId: 'col_sci',
      nameAr: 'قسم إدارة الأعمال',
      nameEn: 'Business Administration',
      code: 'BA',
      sortOrder: 4,
    ),
  ];

  static const List<Major> majors = [
    Major(
      id: 'major_ai',
      collegeId: 'col_eng',
      departmentId: 'dept_cs',
      nameAr: 'الذكاء الاصطناعي وعلوم البيانات',
      nameEn: 'AI & Data Science',
      sortOrder: 1,
    ),
    Major(
      id: 'major_se',
      collegeId: 'col_eng',
      departmentId: 'dept_cs',
      nameAr: 'هندسة البرمجيات',
      nameEn: 'Software Engineering',
      sortOrder: 2,
    ),
    Major(
      id: 'major_bis',
      collegeId: 'col_eng',
      departmentId: 'dept_is',
      nameAr: 'نظم المعلومات الإدارية',
      nameEn: 'Business Information Systems',
      sortOrder: 3,
    ),
    Major(
      id: 'major_sec',
      collegeId: 'col_eng',
      departmentId: 'dept_ce',
      nameAr: 'الأمن السيبراني والشبكات',
      nameEn: 'Cybersecurity & Networks',
      sortOrder: 4,
    ),
    Major(
      id: 'major_mgt',
      collegeId: 'col_sci',
      departmentId: 'dept_ba',
      nameAr: 'الإدارة الرقمية',
      nameEn: 'Digital Management',
      sortOrder: 5,
    ),
  ];

  static const List<StudyGroup> studyGroups = [
    StudyGroup(
      id: 'grp_cs_a',
      collegeId: 'col_eng',
      departmentId: 'dept_cs',
      nameAr: 'المجموعة A',
      code: 'A',
      sortOrder: 1,
    ),
    StudyGroup(
      id: 'grp_cs_b',
      collegeId: 'col_eng',
      departmentId: 'dept_cs',
      nameAr: 'المجموعة B',
      code: 'B',
      sortOrder: 2,
    ),
    StudyGroup(
      id: 'grp_is_a',
      collegeId: 'col_eng',
      departmentId: 'dept_is',
      nameAr: 'المجموعة A',
      code: 'A',
      sortOrder: 3,
    ),
    StudyGroup(
      id: 'grp_ce_a',
      collegeId: 'col_eng',
      departmentId: 'dept_ce',
      nameAr: 'المجموعة A',
      code: 'A',
      sortOrder: 4,
    ),
    StudyGroup(
      id: 'grp_ba_a',
      collegeId: 'col_sci',
      departmentId: 'dept_ba',
      nameAr: 'المجموعة A',
      code: 'A',
      sortOrder: 5,
    ),
  ];
}

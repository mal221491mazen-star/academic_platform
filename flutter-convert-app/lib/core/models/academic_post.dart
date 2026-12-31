import 'package:cloud_firestore/cloud_firestore.dart';

import 'academic_enums.dart';
import 'roster_and_audit_models.dart';
import 'user_profile.dart';

class PostAttachment {
  const PostAttachment({
    required this.fileName,
    required this.mimeType,
    required this.sizeBytes,
    required this.urlOrReference,
  });

  final String fileName;
  final String mimeType;
  final int sizeBytes;
  final String urlOrReference;

  String get formattedSize {
    if (sizeBytes <= 0) return 'مرجع مرفق';
    if (sizeBytes < 1024) return '$sizeBytes بايت';
    if (sizeBytes < 1024 * 1024) return '${sizeBytes ~/ 1024} ك.ب';
    return '${(sizeBytes / (1024 * 1024)).toStringAsFixed(1)} م.ب';
  }

  PostAttachment copyWith({
    String? fileName,
    String? mimeType,
    int? sizeBytes,
    String? urlOrReference,
  }) =>
      PostAttachment(
        fileName: fileName ?? this.fileName,
        mimeType: mimeType ?? this.mimeType,
        sizeBytes: sizeBytes ?? this.sizeBytes,
        urlOrReference: urlOrReference ?? this.urlOrReference,
      );

  factory PostAttachment.fromMap(Map<String, dynamic> map) => PostAttachment(
        fileName: (map['fileName'] as String?) ?? '',
        mimeType: (map['mimeType'] as String?) ?? 'application/octet-stream',
        sizeBytes: ((map['sizeBytes'] as num?) ?? 0).toInt(),
        urlOrReference: (map['urlOrReference'] as String?) ?? '',
      );

  Map<String, dynamic> toMap() => {
        'fileName': fileName,
        'mimeType': mimeType,
        'sizeBytes': sizeBytes,
        'urlOrReference': urlOrReference,
      };
}

class UploadProgressState {
  const UploadProgressState({
    this.isUploading = false,
    this.progress = 0.0,
    this.statusLabel = '',
    this.completedFiles = 0,
    this.totalFiles = 0,
  });

  final bool isUploading;
  final double progress;
  final String statusLabel;
  final int completedFiles;
  final int totalFiles;
}

class AcademicPost {
  const AcademicPost({
    required this.id,
    required this.title,
    required this.content,
    required this.category,
    required this.status,
    required this.collegeId,
    required this.departmentId,
    required this.majorId,
    this.groupId = '',
    required this.academicYear,
    required this.audienceKey,
    this.scope = AcademicPostScope.department,
    this.courseCode = '',
    this.isSharedCourse = false,
    this.dueAtMillis,
    this.courseName,
    this.taskInstructions,
    this.attachments = const [],
    this.notifyAudience = true,
    this.pinned = false,
    this.announcementType = AnnouncementType.generalNews,
    required this.createdByUid,
    required this.createdByName,
    required this.updatedByUid,
    this.createdAtMillis = 0,
    this.publishedAtMillis,
    this.updatedAtMillis = 0,
  });

  final String id;
  final String title;
  final String content;
  final PostCategory category;
  final PostStatus status;
  final String collegeId;
  final String departmentId;
  final String majorId;
  final String groupId;
  final AcademicYear academicYear;
  final String audienceKey;
  final AcademicPostScope scope;
  final String courseCode;
  final bool isSharedCourse;
  final int? dueAtMillis;
  final String? courseName;
  final String? taskInstructions;
  final List<PostAttachment> attachments;
  final bool notifyAudience;
  final bool pinned;
  final AnnouncementType announcementType;
  final String createdByUid;
  final String createdByName;
  final String updatedByUid;
  final int createdAtMillis;
  final int? publishedAtMillis;
  final int updatedAtMillis;

  static const String universityAudienceKey = 'UNIVERSITY';
  static const int maxAttachmentSizeBytes = 10 * 1024 * 1024;
  static const int maxAttachments = 5;
  static const Set<String> allowedMimeTypes = {
    'application/pdf',
    'image/png',
    'image/jpeg',
    'image/webp',
    'application/msword',
    'application/vnd.openxmlformats-officedocument.wordprocessingml.document',
    'application/vnd.ms-excel',
    'application/vnd.openxmlformats-officedocument.spreadsheetml.sheet',
    'text/plain',
  };

  static String buildAudienceKey({
    required String departmentId,
    required String majorId,
    required AcademicYear academicYear,
    String groupId = '',
    AcademicPostScope scope = AcademicPostScope.department,
  }) {
    if (scope == AcademicPostScope.university) return universityAudienceKey;
    final sb = StringBuffer('dept:$departmentId');
    if (majorId.trim().isNotEmpty) sb.write('|major:$majorId');
    if (groupId.trim().isNotEmpty) sb.write('|group:$groupId');
    if (academicYear != AcademicYear.all) sb.write('|year:${academicYear.raw}');
    return sb.toString();
  }

  static int estimateTargetAudienceCount({
    required String departmentId,
    required String majorId,
    required String groupId,
    required AcademicYear academicYear,
    required List<UserProfile> approvedUsers,
    required List<StudentRosterEntry> roster,
    AcademicPostScope scope = AcademicPostScope.department,
    bool isSharedCourse = false,
  }) {
    if (scope == AcademicPostScope.university) {
      final matchingApproved = approvedUsers
          .where((u) => u.isApproved && !u.isStaff && !u.isFacultyMember)
          .length;
      final matchingRoster = roster.where((r) => r.active).length;
      return matchingApproved > matchingRoster
          ? matchingApproved
          : matchingRoster;
    }
    final effectiveMajor = isSharedCourse ? '' : majorId;
    final effectiveGroup = isSharedCourse ? '' : groupId;
    final matchingApproved = approvedUsers.where((u) {
      return u.isApproved &&
          !u.isStaff &&
          !u.isFacultyMember &&
          u.departmentId == departmentId &&
          (effectiveMajor.isEmpty || u.majorId == effectiveMajor) &&
          (effectiveGroup.isEmpty || u.groupId == effectiveGroup) &&
          (academicYear == AcademicYear.all || u.academicYear == academicYear);
    }).length;
    final matchingRoster = roster.where((r) {
      return r.active &&
          r.departmentId == departmentId &&
          (effectiveMajor.isEmpty || r.majorId == effectiveMajor) &&
          (effectiveGroup.isEmpty || r.groupId == effectiveGroup) &&
          (academicYear == AcademicYear.all || r.academicYear == academicYear);
    }).length;
    return matchingApproved > matchingRoster ? matchingApproved : matchingRoster;
  }

  factory AcademicPost.fromMap(String id, Map<String, dynamic> data) {
    int? readNullableTs(dynamic v) {
      if (v is Timestamp) return v.millisecondsSinceEpoch;
      if (v is int && v > 0) return v;
      return null;
    }

    final rawAtts = data['attachments'];
    final attachments = rawAtts is List
        ? rawAtts
            .whereType<Map>()
            .map((m) => PostAttachment.fromMap(Map<String, dynamic>.from(m)))
            .toList()
        : const <PostAttachment>[];

    return AcademicPost(
      id: id,
      title: (data['title'] as String?) ?? '',
      content: (data['content'] as String?) ?? '',
      category: PostCategory.fromRaw(data['category'] as String?),
      status: PostStatus.fromRaw(data['status'] as String?),
      collegeId: (data['collegeId'] as String?) ?? '',
      departmentId: (data['departmentId'] as String?) ?? '',
      majorId: (data['majorId'] as String?) ?? '',
      groupId: (data['groupId'] as String?) ?? '',
      academicYear: AcademicYear.fromRaw(data['academicYear'] as String?),
      audienceKey: (data['audienceKey'] as String?) ?? '',
      scope: AcademicPostScope.fromRaw(data['scope'] as String?),
      courseCode: (data['courseCode'] as String?) ?? '',
      isSharedCourse: (data['isSharedCourse'] as bool?) ?? false,
      dueAtMillis: readNullableTs(data['dueAt']),
      courseName: data['courseName'] as String?,
      taskInstructions: data['taskInstructions'] as String?,
      attachments: attachments,
      notifyAudience: (data['notifyAudience'] as bool?) ?? true,
      pinned: (data['pinned'] as bool?) ?? false,
      announcementType:
          AnnouncementType.fromRaw(data['announcementType'] as String?),
      createdByUid: (data['createdByUid'] as String?) ?? '',
      createdByName: (data['createdByName'] as String?) ?? '',
      updatedByUid: (data['updatedByUid'] as String?) ?? '',
      createdAtMillis: readNullableTs(data['createdAt']) ?? 0,
      publishedAtMillis: readNullableTs(data['publishedAt']),
      updatedAtMillis: readNullableTs(data['updatedAt']) ?? 0,
    );
  }
}

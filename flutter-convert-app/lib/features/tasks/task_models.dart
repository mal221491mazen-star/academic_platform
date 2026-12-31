import 'package:cloud_firestore/cloud_firestore.dart';

import '../../core/models/academic_enums.dart';
import '../../core/models/academic_post.dart';

int _readTsMillis(dynamic v) {
  if (v is Timestamp) return v.millisecondsSinceEpoch;
  if (v is int) return v;
  return 0;
}

class AcademicTask {
  const AcademicTask({
    required this.id,
    required this.collegeId,
    required this.departmentId,
    required this.majorId,
    this.groupId = '',
    required this.academicYear,
    required this.audienceKey,
    required this.courseCode,
    required this.courseName,
    required this.title,
    required this.description,
    required this.taskType,
    required this.priority,
    required this.dueAtMillis,
    this.submissionInstructions = '',
    this.attachments = const [],
    this.reminder24hEnabled = true,
    this.createdByUid = '',
    this.createdByName = '',
    this.status = PostStatus.published,
    this.createdAtMillis = 0,
    this.updatedAtMillis = 0,
  });

  final String id;
  final String collegeId;
  final String departmentId;
  final String majorId;
  final String groupId;
  final AcademicYear academicYear;
  final String audienceKey;
  final String courseCode;
  final String courseName;
  final String title;
  final String description;
  final AcademicTaskType taskType;
  final TaskPriority priority;
  final int dueAtMillis;
  final String submissionInstructions;
  final List<PostAttachment> attachments;
  final bool reminder24hEnabled;
  final String createdByUid;
  final String createdByName;
  final PostStatus status;
  final int createdAtMillis;
  final int updatedAtMillis;

  factory AcademicTask.fromMap(String id, Map<String, dynamic> data) {
    final rawAttachments = data['attachments'];
    final parsedAttachments = <PostAttachment>[];
    if (rawAttachments is List) {
      for (final item in rawAttachments) {
        if (item is Map) {
          parsedAttachments.add(
            PostAttachment.fromMap(Map<String, dynamic>.from(item)),
          );
        }
      }
    }
    return AcademicTask(
      id: id,
      collegeId: (data['collegeId'] as String?) ?? '',
      departmentId: (data['departmentId'] as String?) ?? '',
      majorId: (data['majorId'] as String?) ?? '',
      groupId: (data['groupId'] as String?) ?? '',
      academicYear: AcademicYear.fromRaw(data['academicYear'] as String?),
      audienceKey: (data['audienceKey'] as String?) ?? '',
      courseCode: (data['courseCode'] as String?) ?? '',
      courseName: (data['courseName'] as String?) ?? '',
      title: (data['title'] as String?) ?? '',
      description: (data['description'] as String?) ?? '',
      taskType: AcademicTaskType.fromRaw(data['taskType'] as String?),
      priority: TaskPriority.fromRaw(data['priority'] as String?),
      dueAtMillis: _readTsMillis(data['dueAt']),
      submissionInstructions: (data['submissionInstructions'] as String?) ?? '',
      attachments: parsedAttachments,
      reminder24hEnabled: (data['reminder24hEnabled'] as bool?) ?? true,
      createdByUid: (data['createdByUid'] as String?) ?? '',
      createdByName: (data['createdByName'] as String?) ?? '',
      status: PostStatus.fromRaw(data['status'] as String?),
      createdAtMillis: _readTsMillis(data['createdAt']),
      updatedAtMillis: _readTsMillis(data['updatedAt']),
    );
  }
}

/// Validates task attachment limits and MIME allowlist matching `storage.rules`.
class TaskAttachmentPolicy {
  static const int maxAttachmentsPerTask = 5;
  static const int maxFileSizeBytes = 10 * 1024 * 1024; // 10 MB

  static const Set<String> allowedMimeTypes = {
    'application/pdf',
    'image/jpeg',
    'image/png',
    'image/webp',
    'application/msword',
    'application/vnd.openxmlformats-officedocument.wordprocessingml.document',
    'application/vnd.ms-excel',
    'application/vnd.openxmlformats-officedocument.spreadsheetml.sheet',
    'text/plain',
    'text/csv',
  };

  static String? validateCandidate({
    required int currentCount,
    required String fileName,
    required String mimeType,
    required int fileSizeBytes,
  }) {
    if (currentCount >= maxAttachmentsPerTask) {
      return 'الحد الأقصى للمرفقات هو $maxAttachmentsPerTask ملفات لكل مهمة.';
    }
    if (fileName.trim().isEmpty) {
      return 'اسم الملف غير صالح.';
    }
    if (fileSizeBytes <= 0) {
      return 'الملف المختار فارغ.';
    }
    if (fileSizeBytes > maxFileSizeBytes) {
      return 'حجم الملف يتجاوز الحد الأقصى المسموح (10 ميجابايت).';
    }
    final cleanMime = mimeType.trim().toLowerCase();
    if (!allowedMimeTypes.contains(cleanMime)) {
      return 'صيغة الملف غير مدعومة ($mimeType).';
    }
    return null;
  }

  static String inferMimeType(String fileName) {
    final lower = fileName.trim().toLowerCase();
    if (lower.endsWith('.pdf')) return 'application/pdf';
    if (lower.endsWith('.png')) return 'image/png';
    if (lower.endsWith('.jpg') || lower.endsWith('.jpeg')) return 'image/jpeg';
    if (lower.endsWith('.webp')) return 'image/webp';
    if (lower.endsWith('.doc')) return 'application/msword';
    if (lower.endsWith('.docx')) {
      return 'application/vnd.openxmlformats-officedocument.wordprocessingml.document';
    }
    if (lower.endsWith('.xls')) return 'application/vnd.ms-excel';
    if (lower.endsWith('.xlsx')) {
      return 'application/vnd.openxmlformats-officedocument.spreadsheetml.sheet';
    }
    if (lower.endsWith('.csv')) return 'text/csv';
    if (lower.endsWith('.txt')) return 'text/plain';
    return 'application/octet-stream';
  }
}

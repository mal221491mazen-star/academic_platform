import 'package:cloud_firestore/cloud_firestore.dart';

import 'academic_enums.dart';

int _tsMillis(dynamic v) {
  if (v is Timestamp) return v.millisecondsSinceEpoch;
  if (v is int) return v;
  return 0;
}

class StudentRosterEntry {
  const StudentRosterEntry({
    required this.studentNumber,
    required this.fullName,
    required this.collegeId,
    required this.departmentId,
    required this.majorId,
    required this.groupId,
    required this.academicYear,
    this.universityEmail = '',
    this.activationCodeSha256 = '',
    this.boundUid = '',
    this.verificationMethod = StudentVerificationMethod.none,
    this.importBatchId = '',
    this.active = true,
    this.updatedAtMillis = 0,
  });

  final String studentNumber;
  final String fullName;
  final String collegeId;
  final String departmentId;
  final String majorId;
  final String groupId;
  final AcademicYear academicYear;
  final String universityEmail;
  final String activationCodeSha256;
  final String boundUid;
  final StudentVerificationMethod verificationMethod;
  final String importBatchId;
  final bool active;
  final int updatedAtMillis;

  factory StudentRosterEntry.fromMap(String id, Map<String, dynamic> data) =>
      StudentRosterEntry(
        studentNumber: ((data['studentNumber'] as String?) ?? '').isEmpty
            ? id
            : (data['studentNumber'] as String),
        fullName: (data['fullName'] as String?) ?? '',
        collegeId: (data['collegeId'] as String?) ?? '',
        departmentId: (data['departmentId'] as String?) ?? '',
        majorId: (data['majorId'] as String?) ?? '',
        groupId: (data['groupId'] as String?) ?? '',
        academicYear: AcademicYear.fromRaw(data['academicYear'] as String?),
        universityEmail: (data['universityEmail'] as String?) ?? '',
        activationCodeSha256: (data['activationCodeSha256'] as String?) ?? '',
        boundUid: (data['boundUid'] as String?) ?? '',
        verificationMethod: StudentVerificationMethod.fromRaw(
          data['verificationMethod'] as String?,
        ),
        importBatchId: (data['importBatchId'] as String?) ?? '',
        active: (data['active'] as bool?) ?? true,
        updatedAtMillis: _tsMillis(data['updatedAt']),
      );
}

class AffiliationChangeRequest {
  const AffiliationChangeRequest({
    required this.id,
    required this.uid,
    required this.studentName,
    required this.currentStudentNumber,
    required this.currentDepartmentId,
    required this.requestedStudentNumber,
    required this.requestedCollegeId,
    required this.requestedDepartmentId,
    required this.requestedMajorId,
    required this.requestedGroupId,
    required this.requestedAcademicYear,
    required this.reason,
    this.status = AffiliationRequestStatus.pending,
    this.reviewedByUid = '',
    this.reviewNote = '',
    this.createdAtMillis = 0,
    this.updatedAtMillis = 0,
  });

  final String id;
  final String uid;
  final String studentName;
  final String currentStudentNumber;
  final String currentDepartmentId;
  final String requestedStudentNumber;
  final String requestedCollegeId;
  final String requestedDepartmentId;
  final String requestedMajorId;
  final String requestedGroupId;
  final AcademicYear requestedAcademicYear;
  final String reason;
  final AffiliationRequestStatus status;
  final String reviewedByUid;
  final String reviewNote;
  final int createdAtMillis;
  final int updatedAtMillis;

  factory AffiliationChangeRequest.fromMap(
    String id,
    Map<String, dynamic> data,
  ) =>
      AffiliationChangeRequest(
        id: id,
        uid: (data['uid'] as String?) ?? '',
        studentName: (data['studentName'] as String?) ?? '',
        currentStudentNumber: (data['currentStudentNumber'] as String?) ?? '',
        currentDepartmentId: (data['currentDepartmentId'] as String?) ?? '',
        requestedStudentNumber:
            (data['requestedStudentNumber'] as String?) ?? '',
        requestedCollegeId: (data['requestedCollegeId'] as String?) ?? '',
        requestedDepartmentId: (data['requestedDepartmentId'] as String?) ?? '',
        requestedMajorId: (data['requestedMajorId'] as String?) ?? '',
        requestedGroupId: (data['requestedGroupId'] as String?) ?? '',
        requestedAcademicYear:
            AcademicYear.fromRaw(data['requestedAcademicYear'] as String?),
        reason: (data['reason'] as String?) ?? '',
        status: AffiliationRequestStatus.fromRaw(data['status'] as String?),
        reviewedByUid: (data['reviewedByUid'] as String?) ?? '',
        reviewNote: (data['reviewNote'] as String?) ?? '',
        createdAtMillis: _tsMillis(data['createdAt']),
        updatedAtMillis: _tsMillis(data['updatedAt']),
      );
}

class ImportBatchRecord {
  const ImportBatchRecord({
    required this.id,
    required this.importType,
    required this.departmentId,
    required this.fileName,
    required this.totalRows,
    required this.createdCount,
    required this.updatedCount,
    required this.skippedCount,
    required this.failedCount,
    this.partialFailureSummary = '',
    required this.uploadedByUid,
    required this.uploadedByName,
    this.createdAtMillis = 0,
  });

  final String id;
  final String importType;
  final String departmentId;
  final String fileName;
  final int totalRows;
  final int createdCount;
  final int updatedCount;
  final int skippedCount;
  final int failedCount;
  final String partialFailureSummary;
  final String uploadedByUid;
  final String uploadedByName;
  final int createdAtMillis;

  factory ImportBatchRecord.fromMap(String id, Map<String, dynamic> data) =>
      ImportBatchRecord(
        id: id,
        importType: (data['importType'] as String?) ?? '',
        departmentId: (data['departmentId'] as String?) ?? '',
        fileName: (data['fileName'] as String?) ?? '',
        totalRows: ((data['totalRows'] as num?) ?? 0).toInt(),
        createdCount: ((data['createdCount'] as num?) ?? 0).toInt(),
        updatedCount: ((data['updatedCount'] as num?) ?? 0).toInt(),
        skippedCount: ((data['skippedCount'] as num?) ?? 0).toInt(),
        failedCount: ((data['failedCount'] as num?) ?? 0).toInt(),
        partialFailureSummary: (data['partialFailureSummary'] as String?) ?? '',
        uploadedByUid: (data['uploadedByUid'] as String?) ?? '',
        uploadedByName: (data['uploadedByName'] as String?) ?? '',
        createdAtMillis: _tsMillis(data['createdAt']),
      );
}

class TargetedNotification {
  const TargetedNotification({
    required this.id,
    required this.postId,
    required this.title,
    required this.body,
    required this.category,
    required this.departmentId,
    this.groupId = '',
    required this.audienceKey,
    required this.createdByUid,
    required this.createdAtMillis,
    this.isRead = false,
  });

  final String id;
  final String postId;
  final String title;
  final String body;
  final PostCategory category;
  final String departmentId;
  final String groupId;
  final String audienceKey;
  final String createdByUid;
  final int createdAtMillis;
  final bool isRead;

  TargetedNotification copyWith({bool? isRead}) => TargetedNotification(
        id: id,
        postId: postId,
        title: title,
        body: body,
        category: category,
        departmentId: departmentId,
        groupId: groupId,
        audienceKey: audienceKey,
        createdByUid: createdByUid,
        createdAtMillis: createdAtMillis,
        isRead: isRead ?? this.isRead,
      );

  factory TargetedNotification.fromMap(
    String id,
    Map<String, dynamic> data, {
    bool isRead = false,
  }) =>
      TargetedNotification(
        id: id,
        postId: (data['postId'] as String?) ?? '',
        title: (data['title'] as String?) ?? '',
        body: (data['body'] as String?) ?? '',
        category: PostCategory.fromRaw(data['category'] as String?),
        departmentId: (data['departmentId'] as String?) ?? '',
        groupId: (data['groupId'] as String?) ?? '',
        audienceKey: (data['audienceKey'] as String?) ?? '',
        createdByUid: (data['createdByUid'] as String?) ?? '',
        createdAtMillis: _tsMillis(data['createdAt']),
        isRead: isRead,
      );
}

class AuditLogEntry {
  const AuditLogEntry({
    required this.id,
    required this.action,
    required this.actorUid,
    required this.actorName,
    required this.departmentId,
    required this.targetType,
    required this.targetId,
    required this.summary,
    this.outcome = 'SUCCESS',
    this.scope = '',
    required this.createdAtMillis,
  });

  final String id;
  final String action;
  final String actorUid;
  final String actorName;
  final String departmentId;
  final String targetType;
  final String targetId;
  final String summary;
  final String outcome;
  final String scope;
  final int createdAtMillis;

  factory AuditLogEntry.fromMap(String id, Map<String, dynamic> data) =>
      AuditLogEntry(
        id: id,
        action: (data['action'] as String?) ?? '',
        actorUid: (data['actorUid'] as String?) ?? '',
        actorName: (data['actorName'] as String?) ?? '',
        departmentId: (data['departmentId'] as String?) ?? '',
        targetType: (data['targetType'] as String?) ?? '',
        targetId: (data['targetId'] as String?) ?? '',
        summary: (data['summary'] as String?) ?? '',
        outcome: (data['outcome'] as String?) ?? 'SUCCESS',
        scope: (data['scope'] as String?) ?? '',
        createdAtMillis: _tsMillis(data['createdAt']),
      );
}

class NotificationDispatchLog {
  const NotificationDispatchLog({
    required this.id,
    required this.notificationId,
    required this.title,
    required this.departmentId,
    required this.audienceKey,
    required this.targetCount,
    required this.sentCount,
    required this.failedCount,
    required this.status,
    this.createdAtMillis = 0,
  });

  final String id;
  final String notificationId;
  final String title;
  final String departmentId;
  final String audienceKey;
  final int targetCount;
  final int sentCount;
  final int failedCount;
  final String status;
  final int createdAtMillis;

  factory NotificationDispatchLog.fromMap(
    String id,
    Map<String, dynamic> data,
  ) =>
      NotificationDispatchLog(
        id: id,
        notificationId: (data['notificationId'] as String?) ?? '',
        title: (data['title'] as String?) ?? '',
        departmentId: (data['departmentId'] as String?) ?? '',
        audienceKey: (data['audienceKey'] as String?) ?? '',
        targetCount: ((data['targetCount'] as num?) ?? 0).toInt(),
        sentCount: ((data['sentCount'] as num?) ?? 0).toInt(),
        failedCount: ((data['failedCount'] as num?) ?? 0).toInt(),
        status: (data['status'] as String?) ?? 'SENT',
        createdAtMillis: _tsMillis(data['createdAt']),
      );
}


import 'dart:io';

import 'package:cloud_firestore/cloud_firestore.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';

import '../../core/config/firebase_config.dart';
import '../../core/models/academic_enums.dart';
import '../../core/models/academic_post.dart';
import '../../core/models/user_profile.dart';
import '../../core/notifications/notification_service.dart';
import '../../core/storage/cloud_storage_service.dart';
import 'task_models.dart';

class PendingTaskAttachment {
  const PendingTaskAttachment({
    required this.file,
    required this.fileName,
    required this.mimeType,
    required this.fileSizeBytes,
  });

  final File file;
  final String fileName;
  final String mimeType;
  final int fileSizeBytes;
}

class TasksService {
  TasksService(this._db, this._storage, this._notifications);

  final FirebaseFirestore _db;
  final CloudStorageService _storage;
  final NotificationService _notifications;

  Stream<List<AcademicTask>> observeTasks(UserProfile profile) {
    if (profile.isSystemAdmin) {
      return _db.collection('academic_tasks').snapshots().map(
            (snap) => snap.docs
                .map((d) => AcademicTask.fromMap(d.id, d.data()))
                .toList(),
          );
    }
    if (profile.isStaff || profile.isFacultyMember) {
      if (profile.assignedDepartmentIds.isEmpty) return Stream.value(const []);
      return _db
          .collection('academic_tasks')
          .where(
            'departmentId',
            whereIn: profile.assignedDepartmentIds.take(10).toList(),
          )
          .snapshots()
          .map(
            (snap) => snap.docs
                .map((d) => AcademicTask.fromMap(d.id, d.data()))
                .toList(),
          );
    }
    final keys = profile.studentAudienceKeys();
    if (keys.isEmpty) return Stream.value(const []);
    return _db
        .collection('academic_tasks')
        .where('status', isEqualTo: PostStatus.published.raw)
        .where('audienceKey', whereIn: keys.take(10).toList())
        .snapshots()
        .map(
          (snap) => snap.docs
              .map((d) => AcademicTask.fromMap(d.id, d.data()))
              .toList(),
        );
  }

  Stream<Set<String>> observeCompletedTaskIds(String uid) {
    if (uid.trim().isEmpty) return Stream.value(const <String>{});
    return _db
        .collection('users')
        .doc(uid)
        .collection('completed_tasks')
        .snapshots()
        .map((snap) => snap.docs.map((d) => d.id).toSet());
  }

  Future<void> toggleTaskCompleted({
    required String uid,
    required AcademicTask task,
    required bool completed,
  }) async {
    final docRef = _db
        .collection('users')
        .doc(uid)
        .collection('completed_tasks')
        .doc(task.id);
    if (completed) {
      await docRef.set({
        'taskId': task.id,
        'completedAt': FieldValue.serverTimestamp(),
      });
      await _notifications.cancelTaskReminder(task.id);
    } else {
      await docRef.delete();
      if (task.reminder24hEnabled) {
        await _notifications.scheduleTask24hReminder(
          taskId: task.id,
          title: task.title,
          courseName: task.courseName,
          dueAtMillis: task.dueAtMillis,
        );
      }
    }
  }

  Future<void> sync24hReminders({
    required List<AcademicTask> tasks,
    required Set<String> completedIds,
    required bool notificationsEnabled,
  }) async {
    if (!notificationsEnabled) return;
    for (final task in tasks) {
      if (completedIds.contains(task.id) ||
          !task.reminder24hEnabled ||
          task.status != PostStatus.published) {
        await _notifications.cancelTaskReminder(task.id);
      } else {
        await _notifications.scheduleTask24hReminder(
          taskId: task.id,
          title: task.title,
          courseName: task.courseName,
          dueAtMillis: task.dueAtMillis,
        );
      }
    }
  }

  Future<void> createTask({
    required UserProfile actor,
    required String collegeId,
    required String departmentId,
    required String majorId,
    required String groupId,
    required AcademicYear academicYear,
    required String courseCode,
    required String courseName,
    required String title,
    required String description,
    required AcademicTaskType taskType,
    required TaskPriority priority,
    required int dueAtMillis,
    required String submissionInstructions,
    required List<PendingTaskAttachment> pendingAttachments,
    void Function(UploadProgressState state)? onProgress,
  }) async {
    final cleanCode = courseCode.trim().toUpperCase();
    if (!actor.canManageCourse(departmentId, cleanCode)) {
      throw StateError('ليست لديك صلاحية إنشاء مهمة لهذا المقرر.');
    }

    final docRef = _db.collection('academic_tasks').doc();
    final uploaded = <PostAttachment>[];
    for (var i = 0; i < pendingAttachments.length; i++) {
      final item = pendingAttachments[i];
      onProgress?.call(
        UploadProgressState(
          isUploading: true,
          progress: i / pendingAttachments.length,
          statusLabel: 'رفع المرفق ${i + 1} من ${pendingAttachments.length}...',
        ),
      );
      final url = await _storage.uploadTaskAttachment(
        file: item.file,
        departmentId: departmentId,
        taskId: docRef.id,
        originalFileName: item.fileName,
        mimeType: item.mimeType,
        onProgress: (p) {
          final overall = (i + p) / pendingAttachments.length;
          onProgress?.call(
            UploadProgressState(
              isUploading: true,
              progress: overall,
              statusLabel: 'رفع ${item.fileName}...',
            ),
          );
        },
      );
      uploaded.add(
        PostAttachment(
          fileName: item.fileName,
          mimeType: item.mimeType,
          sizeBytes: item.fileSizeBytes,
          urlOrReference: url,
        ),
      );
    }

    final audienceKey = AcademicPost.buildAudienceKey(
      departmentId: departmentId,
      majorId: majorId,
      groupId: groupId,
      academicYear: academicYear,
    );

    await docRef.set({
      'collegeId': collegeId,
      'departmentId': departmentId,
      'majorId': majorId,
      'groupId': groupId,
      'academicYear': academicYear.raw,
      'audienceKey': audienceKey,
      'courseCode': cleanCode,
      'courseName': courseName.trim(),
      'title': title.trim(),
      'description': description.trim(),
      'taskType': taskType.raw,
      'priority': priority.raw,
      'dueAt': Timestamp.fromMillisecondsSinceEpoch(dueAtMillis),
      'submissionInstructions': submissionInstructions.trim(),
      'attachments': uploaded.map((a) => a.toMap()).toList(),
      'reminder24hEnabled': true,
      'createdByUid': actor.uid,
      'createdByName': actor.displayName,
      'status': PostStatus.published.raw,
      'createdAt': FieldValue.serverTimestamp(),
      'updatedAt': FieldValue.serverTimestamp(),
    });

    await _db.collection('notifications').add({
      'postId': docRef.id,
      'title': 'مهمة جديدة: ${title.trim()}',
      'body': '$courseName ($cleanCode)',
      'category': PostCategory.task.raw,
      'departmentId': departmentId,
      'groupId': groupId,
      'audienceKey': audienceKey,
      'createdByUid': actor.uid,
      'createdAt': FieldValue.serverTimestamp(),
    });

    onProgress?.call(const UploadProgressState());
  }
}

final tasksServiceProvider = Provider<TasksService>((ref) {
  return TasksService(
    ref.watch(firestoreProvider),
    ref.watch(cloudStorageServiceProvider),
    ref.watch(notificationServiceProvider),
  );
});

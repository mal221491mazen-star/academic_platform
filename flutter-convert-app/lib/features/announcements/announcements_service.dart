import 'dart:io';

import 'package:cloud_firestore/cloud_firestore.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';

import '../../core/config/firebase_config.dart';
import '../../core/models/academic_enums.dart';
import '../../core/models/academic_post.dart';
import '../../core/models/user_profile.dart';
import '../../core/storage/cloud_storage_service.dart';

class AnnouncementsService {
  AnnouncementsService(this._db, this._storage);

  final FirebaseFirestore _db;
  final CloudStorageService _storage;

  Stream<List<AcademicPost>> observePostsForUser(UserProfile profile) {
    if (profile.isSystemAdmin) {
      return _db.collection('posts').snapshots().map(_mapAndSort);
    }
    if (profile.isStaff || profile.isFacultyMember) {
      final depts = profile.assignedDepartmentIds;
      if (depts.isEmpty) return Stream.value(const []);
      return _db
          .collection('posts')
          .where('departmentId', whereIn: depts.take(10).toList())
          .snapshots()
          .map(_mapAndSort);
    }
    final keys = profile.studentAudienceKeys();
    if (keys.isEmpty) return Stream.value(const []);
    return _db
        .collection('posts')
        .where('status', isEqualTo: PostStatus.published.raw)
        .where('audienceKey', whereIn: keys.take(10).toList())
        .snapshots()
        .map(_mapAndSort);
  }

  List<AcademicPost> _mapAndSort(QuerySnapshot<Map<String, dynamic>> snap) {
    final items = snap.docs
        .map((d) => AcademicPost.fromMap(d.id, d.data()))
        .toList();
    items.sort((a, b) {
      if (a.pinned != b.pinned) return a.pinned ? -1 : 1;
      return b.createdAtMillis.compareTo(a.createdAtMillis);
    });
    return items;
  }

  Future<void> savePost({
    required UserProfile actor,
    String? existingId,
    required String title,
    required String content,
    required PostCategory category,
    required PostStatus status,
    required AcademicPostScope scope,
    required String collegeId,
    required String departmentId,
    required String majorId,
    required String groupId,
    required AcademicYear academicYear,
    required AnnouncementType announcementType,
    required bool pinned,
    required bool notifyAudience,
    String courseCode = '',
    List<File> newLocalAttachments = const [],
    List<PostAttachment> existingAttachments = const [],
    void Function(double progress)? onUploadProgress,
  }) async {
    final docRef = existingId == null || existingId.isEmpty
        ? _db.collection('posts').doc()
        : _db.collection('posts').doc(existingId);

    final uploaded = <PostAttachment>[...existingAttachments];
    for (var i = 0; i < newLocalAttachments.length; i++) {
      final file = newLocalAttachments[i];
      final name = file.uri.pathSegments.isEmpty
          ? 'attachment_$i.pdf'
          : file.uri.pathSegments.last;
      final mime = _inferMime(name);
      final url = await _storage.uploadPostAttachment(
        file: file,
        scope: scope,
        departmentId: departmentId,
        postId: docRef.id,
        originalFileName: name,
        mimeType: mime,
        onProgress: onUploadProgress,
      );
      uploaded.add(
        PostAttachment(
          fileName: name,
          mimeType: mime,
          sizeBytes: await file.length(),
          urlOrReference: url,
        ),
      );
    }

    final audienceKey = AcademicPost.buildAudienceKey(
      departmentId: scope == AcademicPostScope.university ? '' : departmentId,
      majorId: scope == AcademicPostScope.university ? '' : majorId,
      groupId: scope == AcademicPostScope.university ? '' : groupId,
      academicYear: academicYear,
      scope: scope,
    );

    final payload = <String, dynamic>{
      'title': title.trim(),
      'content': content.trim(),
      'category': category.raw,
      'status': status.raw,
      'scope': scope.raw,
      'collegeId': scope == AcademicPostScope.university ? '' : collegeId,
      'departmentId': scope == AcademicPostScope.university ? '' : departmentId,
      'majorId': scope == AcademicPostScope.university ? '' : majorId,
      'groupId': scope == AcademicPostScope.university ? '' : groupId,
      'academicYear': academicYear.raw,
      'audienceKey': audienceKey,
      'courseCode': courseCode.trim().toUpperCase(),
      'announcementType': announcementType.raw,
      'pinned': pinned,
      'notifyAudience': notifyAudience,
      'attachments': uploaded.map((a) => a.toMap()).toList(),
      'updatedByUid': actor.uid,
      'updatedAt': FieldValue.serverTimestamp(),
    };

    if (existingId == null || existingId.isEmpty) {
      payload['createdByUid'] = actor.uid;
      payload['createdByName'] = actor.displayName;
      payload['createdAt'] = FieldValue.serverTimestamp();
      if (status == PostStatus.published) {
        payload['publishedAt'] = FieldValue.serverTimestamp();
      }
      await docRef.set(payload);
    } else {
      if (status == PostStatus.published) {
        payload['publishedAt'] = FieldValue.serverTimestamp();
      }
      await docRef.update(payload);
    }

    if (status == PostStatus.published && notifyAudience) {
      await _db.collection('notifications').add({
        'postId': docRef.id,
        'title': title.trim(),
        'body': content.trim().length > 160
            ? '${content.trim().substring(0, 160)}...'
            : content.trim(),
        'category': category.raw,
        'departmentId': scope == AcademicPostScope.university ? '' : departmentId,
        'groupId': scope == AcademicPostScope.university ? '' : groupId,
        'audienceKey': audienceKey,
        'createdByUid': actor.uid,
        'createdAt': FieldValue.serverTimestamp(),
      });
    }
  }

  Future<void> togglePin({
    required UserProfile actor,
    required AcademicPost post,
  }) async {
    await _db.collection('posts').doc(post.id).update({
      'pinned': !post.pinned,
      'updatedByUid': actor.uid,
      'updatedAt': FieldValue.serverTimestamp(),
    });
  }

  Future<void> quickPublish({
    required UserProfile actor,
    required AcademicPost post,
  }) async {
    await _db.collection('posts').doc(post.id).update({
      'status': PostStatus.published.raw,
      'publishedAt': FieldValue.serverTimestamp(),
      'updatedByUid': actor.uid,
      'updatedAt': FieldValue.serverTimestamp(),
    });
  }

  String _inferMime(String name) {
    final lower = name.toLowerCase();
    if (lower.endsWith('.pdf')) return 'application/pdf';
    if (lower.endsWith('.png')) return 'image/png';
    if (lower.endsWith('.jpg') || lower.endsWith('.jpeg')) return 'image/jpeg';
    if (lower.endsWith('.webp')) return 'image/webp';
    if (lower.endsWith('.docx')) {
      return 'application/vnd.openxmlformats-officedocument.wordprocessingml.document';
    }
    if (lower.endsWith('.xlsx')) {
      return 'application/vnd.openxmlformats-officedocument.spreadsheetml.sheet';
    }
    return 'text/plain';
  }
}

final announcementsServiceProvider = Provider<AnnouncementsService>((ref) {
  return AnnouncementsService(
    ref.watch(firestoreProvider),
    ref.watch(cloudStorageServiceProvider),
  );
});

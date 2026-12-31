import 'package:cloud_firestore/cloud_firestore.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';

import '../../core/config/firebase_config.dart';
import '../../core/models/roster_and_audit_models.dart';
import '../../core/models/user_profile.dart';

class NotificationsService {
  NotificationsService(this._db);

  final FirebaseFirestore _db;

  Stream<List<TargetedNotification>> observeNotifications(UserProfile profile) {
    if (profile.isSystemAdmin) {
      return _db.collection('notifications').snapshots().map(_mapAndSort);
    }
    if (profile.isStaff || profile.isFacultyMember) {
      if (profile.assignedDepartmentIds.isEmpty) return Stream.value(const []);
      return _db
          .collection('notifications')
          .where(
            'departmentId',
            whereIn: profile.assignedDepartmentIds.take(10).toList(),
          )
          .snapshots()
          .map(_mapAndSort);
    }
    final keys = profile.studentAudienceKeys();
    if (keys.isEmpty) return Stream.value(const []);
    return _db
        .collection('notifications')
        .where('audienceKey', whereIn: keys.take(10).toList())
        .snapshots()
        .map(_mapAndSort);
  }

  List<TargetedNotification> _mapAndSort(
    QuerySnapshot<Map<String, dynamic>> snap,
  ) {
    final items = snap.docs
        .map((d) => TargetedNotification.fromMap(d.id, d.data()))
        .toList();
    items.sort((a, b) => b.createdAtMillis.compareTo(a.createdAtMillis));
    return items;
  }

  Stream<Set<String>> observeReadNotificationIds(String uid) {
    if (uid.trim().isEmpty) return Stream.value(const <String>{});
    return _db
        .collection('users')
        .doc(uid)
        .collection('read_notifications')
        .snapshots()
        .map((snap) => snap.docs.map((d) => d.id).toSet());
  }

  Future<void> markAsRead({
    required String uid,
    required String notificationId,
  }) async {
    await _db
        .collection('users')
        .doc(uid)
        .collection('read_notifications')
        .doc(notificationId)
        .set({
      'notificationId': notificationId,
      'readAt': FieldValue.serverTimestamp(),
    });
  }

  Future<void> markAllAsRead({
    required String uid,
    required List<String> notificationIds,
  }) async {
    if (notificationIds.isEmpty) return;
    final batch = _db.batch();
    for (final id in notificationIds.take(200)) {
      final ref = _db
          .collection('users')
          .doc(uid)
          .collection('read_notifications')
          .doc(id);
      batch.set(ref, {
        'notificationId': id,
        'readAt': FieldValue.serverTimestamp(),
      });
    }
    await batch.commit();
  }
}

final notificationsServiceProvider = Provider<NotificationsService>((ref) {
  return NotificationsService(ref.watch(firestoreProvider));
});

import 'dart:io';

import 'package:cloud_firestore/cloud_firestore.dart';
import 'package:firebase_auth/firebase_auth.dart';
import 'package:firebase_messaging/firebase_messaging.dart';
import 'package:flutter_local_notifications/flutter_local_notifications.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:shared_preferences/shared_preferences.dart';
import 'package:timezone/data/latest_all.dart' as tz;
import 'package:timezone/timezone.dart' as tz;

import '../config/firebase_config.dart';
import 'fcm_payload_helper.dart';

class NotificationService {
  NotificationService(this._db, this._auth, this._messaging);

  final FirebaseFirestore _db;
  final FirebaseAuth _auth;
  final FirebaseMessaging _messaging;
  final FlutterLocalNotificationsPlugin _local =
      FlutterLocalNotificationsPlugin();
  bool _initialized = false;

  static const String _deptChannelId = 'academic_department_channel';
  static const String _reminderChannelId = 'task_reminder_channel';

  Future<void> initialize({
    void Function(String? payload)? onSelectPayload,
  }) async {
    if (_initialized) return;
    tz.initializeTimeZones();
    const androidInit = AndroidInitializationSettings('@mipmap/ic_launcher');
    const iosInit = DarwinInitializationSettings();
    await _local.initialize(
      const InitializationSettings(android: androidInit, iOS: iosInit),
      onDidReceiveNotificationResponse: (resp) =>
          onSelectPayload?.call(resp.payload),
    );
    await _messaging.requestPermission(alert: true, badge: true, sound: true);
    _initialized = true;
  }

  Future<void> syncCurrentDeviceToken({
    required String uid,
    required bool notificationsEnabled,
  }) async {
    if (uid.trim().isEmpty || _auth.currentUser?.uid != uid) return;
    final prefs = await SharedPreferences.getInstance();
    await prefs.setBool('notif_enabled_$uid', notificationsEnabled);
    if (notificationsEnabled) {
      final token = await _messaging.getToken();
      if (token != null && FcmPayloadHelper.isValidToken(token)) {
        await registerToken(uid: uid, token: token);
      }
    } else {
      await unregisterCurrentDeviceToken(uid);
    }
  }

  Future<void> registerToken({
    required String uid,
    required String token,
  }) async {
    if (uid.trim().isEmpty || _auth.currentUser?.uid != uid) return;
    final cleanToken = token.trim();
    if (!FcmPayloadHelper.isValidToken(cleanToken)) return;

    final prefs = await SharedPreferences.getInstance();
    final previousToken = prefs.getString('last_fcm_token_$uid');
    final tokensCol = _db.collection('users').doc(uid).collection('fcm_tokens');
    final docId = FcmPayloadHelper.tokenDocumentId(cleanToken);

    // Note: firestore.rules currently validates platform == 'ANDROID'; keep compatible on Android
    final platform = Platform.isIOS
        ? FcmPayloadHelper.platformIos
        : FcmPayloadHelper.platformAndroid;

    await tokensCol.doc(docId).set({
      'token': cleanToken,
      'platform': platform,
      'updatedAt': FieldValue.serverTimestamp(),
    });

    if (previousToken != null &&
        previousToken.isNotEmpty &&
        previousToken != cleanToken) {
      final oldId = FcmPayloadHelper.tokenDocumentId(previousToken);
      try {
        await tokensCol.doc(oldId).delete();
      } catch (_) {}
    }
    await prefs.setString('last_fcm_token_$uid', cleanToken);
  }

  Future<void> unregisterCurrentDeviceToken(String uid) async {
    if (uid.trim().isEmpty || _auth.currentUser?.uid != uid) return;
    final prefs = await SharedPreferences.getInstance();
    final lastToken = prefs.getString('last_fcm_token_$uid');
    final tokenToDelete =
        (lastToken != null && FcmPayloadHelper.isValidToken(lastToken))
            ? lastToken
            : await _messaging.getToken();
    if (tokenToDelete != null && FcmPayloadHelper.isValidToken(tokenToDelete)) {
      final docId = FcmPayloadHelper.tokenDocumentId(tokenToDelete);
      try {
        await _db
            .collection('users')
            .doc(uid)
            .collection('fcm_tokens')
            .doc(docId)
            .delete();
      } catch (_) {}
    }
    await prefs.remove('last_fcm_token_$uid');
  }

  /// Schedules a local reminder 24 hours before a task due date (survives reboot via Manifest boot receiver).
  Future<void> scheduleTask24hReminder({
    required String taskId,
    required String title,
    required String courseName,
    required int dueAtMillis,
  }) async {
    final triggerMillis = dueAtMillis - const Duration(hours: 24).inMilliseconds;
    if (triggerMillis <= DateTime.now().millisecondsSinceEpoch) return;
    await initialize();
    final scheduled = tz.TZDateTime.fromMillisecondsSinceEpoch(
      tz.local,
      triggerMillis,
    );
    await _local.zonedSchedule(
      taskId.hashCode & 0x7FFFFFFF,
      'تذكير بموعد تسليم: $title',
      'المقرر: $courseName — متبقي 24 ساعة على موعد التسليم.',
      scheduled,
      const NotificationDetails(
        android: AndroidNotificationDetails(
          _reminderChannelId,
          'تذكيرات مواعيد المهام',
          channelDescription:
              'إشعارات محلية قبل 24 ساعة من موعد تسليم المهام الأكاديمية',
          importance: Importance.high,
          priority: Priority.high,
        ),
        iOS: DarwinNotificationDetails(),
      ),
      androidScheduleMode: AndroidScheduleMode.inexactAllowWhileIdle,
      uiLocalNotificationDateInterpretation:
          UILocalNotificationDateInterpretation.absoluteTime,
      payload: 'TASK:$taskId',
    );
  }

  Future<void> cancelTaskReminder(String taskId) async {
    await _local.cancel(taskId.hashCode & 0x7FFFFFFF);
  }

  Future<void> showForegroundNotification({
    required String id,
    required String title,
    required String body,
    String? payload,
  }) async {
    await initialize();
    await _local.show(
      id.hashCode & 0x7FFFFFFF,
      title,
      body,
      const NotificationDetails(
        android: AndroidNotificationDetails(
          _deptChannelId,
          'تنبيهات القسم الأكاديمية',
          channelDescription:
              'إشعارات الإعلانات والجداول والمهام الجديدة الموجهة لمجموعتك الأكاديمية',
          importance: Importance.high,
          priority: Priority.high,
        ),
        iOS: DarwinNotificationDetails(),
      ),
      payload: payload,
    );
  }
}

final notificationServiceProvider = Provider<NotificationService>((ref) {
  return NotificationService(
    ref.watch(firestoreProvider),
    ref.watch(firebaseAuthProvider),
    ref.watch(firebaseMessagingProvider),
  );
});

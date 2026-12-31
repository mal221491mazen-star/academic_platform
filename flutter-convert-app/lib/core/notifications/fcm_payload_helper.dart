import 'dart:convert';

import 'package:crypto/crypto.dart';

import '../models/academic_enums.dart';
import '../models/roster_and_audit_models.dart';

/// Pure-Dart helper matching Android `FcmPayloadHelper` and `sendTargetedPushNotification` Cloud Function.
class FcmPayloadHelper {
  static const int minTokenLength = 20;
  static const int maxTokenLength = 512;
  static const String platformAndroid = 'ANDROID';
  static const String platformIos = 'IOS';

  static const String extraNotificationId = 'notification_id';
  static const String extraPostId = 'post_id';
  static const String extraTaskId = 'task_id';
  static const String extraOpenTab = 'open_tab';
  static const String tabTasks = 'TASKS';
  static const String tabSchedule = 'SCHEDULE';
  static const String tabRegulations = 'REGULATIONS';

  static const String keyCategory = 'category';
  static const String keyDepartmentId = 'departmentId';
  static const String keyAudienceKey = 'audienceKey';
  static const String keyTitle = 'title';
  static const String keyBody = 'body';

  static bool isValidToken(String? token) {
    final clean = (token ?? '').trim();
    return clean.length >= minTokenLength &&
        clean.length <= maxTokenLength &&
        !RegExp(r'\s').hasMatch(clean);
  }

  static String tokenDocumentId(String token) {
    return sha256.convert(utf8.encode(token.trim())).toString();
  }

  static String? buildOpenTabForCategory(PostCategory category) {
    switch (category) {
      case PostCategory.task:
        return tabTasks;
      case PostCategory.schedule:
        return tabSchedule;
      case PostCategory.regulation:
        return tabRegulations;
      case PostCategory.announcement:
      case PostCategory.document:
        return null;
    }
  }

  static Map<String, String> buildFcmDataPayload(
    TargetedNotification notification,
  ) {
    final map = <String, String>{
      extraNotificationId: notification.id,
      extraPostId: notification.postId,
      keyCategory: notification.category.raw,
      keyDepartmentId: notification.departmentId,
      keyAudienceKey: notification.audienceKey,
      keyTitle: notification.title,
      keyBody: notification.body,
    };
    if (notification.category == PostCategory.task &&
        notification.postId.trim().isNotEmpty) {
      map[extraTaskId] = notification.postId;
    }
    final tab = buildOpenTabForCategory(notification.category);
    if (tab != null) {
      map[extraOpenTab] = tab;
    }
    return map;
  }

  static TargetedNotification? parseNotificationData(
    Map<String, dynamic> rawData, {
    String? fallbackTitle,
    String? fallbackBody,
    String? fallbackId,
  }) {
    String str(String key) => (rawData[key]?.toString() ?? '').trim();

    final notifId = str(extraNotificationId).isNotEmpty
        ? str(extraNotificationId)
        : (fallbackId ?? '').trim();
    if (notifId.isEmpty) return null;

    final category = PostCategory.fromRaw(str(keyCategory));
    final postId = str(extraPostId).isNotEmpty
        ? str(extraPostId)
        : str(extraTaskId);
    final title = str(keyTitle).isNotEmpty
        ? str(keyTitle)
        : ((fallbackTitle ?? '').trim().isNotEmpty
            ? fallbackTitle!.trim()
            : category.arabicLabel);
    final body = str(keyBody).isNotEmpty
        ? str(keyBody)
        : ((fallbackBody ?? '').trim().isNotEmpty ? fallbackBody!.trim() : title);

    return TargetedNotification(
      id: notifId,
      postId: postId,
      title: title,
      body: body,
      category: category,
      departmentId: str(keyDepartmentId),
      audienceKey: str(keyAudienceKey),
      createdByUid: '',
      createdAtMillis: DateTime.now().millisecondsSinceEpoch,
      isRead: false,
    );
  }
}

import 'package:academic_department_portal/core/services/user_preferences_service.dart';
import 'package:flutter/material.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:shared_preferences/shared_preferences.dart';

void main() {
  setUp(() {
    SharedPreferences.setMockInitialValues({});
  });

  test('defaults to system theme and empty bookmarks', () async {
    final notifier = UserPreferencesNotifier();
    await notifier.loadForUser('stu_1');

    expect(notifier.state.themePreference, AppThemePreference.system);
    expect(notifier.state.themePreference.themeMode, ThemeMode.system);
    expect(notifier.state.bookmarkedAnnouncementIds, isEmpty);
    expect(notifier.state.bookmarkedRegulationIds, isEmpty);
    expect(notifier.state.totalBookmarksCount, 0);
  });

  test('persists theme preference across reloads', () async {
    final notifier = UserPreferencesNotifier();
    await notifier.loadForUser('stu_1');

    await notifier.setThemePreference(AppThemePreference.dark);
    expect(notifier.state.themePreference, AppThemePreference.dark);
    expect(notifier.state.themePreference.themeMode, ThemeMode.dark);

    final reloaded = UserPreferencesNotifier();
    await reloaded.loadForUser('stu_1');
    expect(reloaded.state.themePreference, AppThemePreference.dark);

    await reloaded.setThemePreference(AppThemePreference.light);
    final reloadedLight = UserPreferencesNotifier();
    await reloadedLight.loadForUser('stu_1');
    expect(reloadedLight.state.themePreference, AppThemePreference.light);
  });

  test('toggles and persists announcement and regulation bookmarks', () async {
    final notifier = UserPreferencesNotifier();
    await notifier.loadForUser('stu_1');

    final addedPost =
        await notifier.toggleAnnouncementBookmark('stu_1', 'post_1');
    final addedReg = await notifier.toggleRegulationBookmark('stu_1', 'reg_1');

    expect(addedPost, isTrue);
    expect(addedReg, isTrue);
    expect(notifier.state.bookmarkedAnnouncementIds, {'post_1'});
    expect(notifier.state.bookmarkedRegulationIds, {'reg_1'});
    expect(notifier.state.totalBookmarksCount, 2);

    final reloaded = UserPreferencesNotifier();
    await reloaded.loadForUser('stu_1');
    expect(reloaded.state.bookmarkedAnnouncementIds, {'post_1'});
    expect(reloaded.state.bookmarkedRegulationIds, {'reg_1'});

    final removedPost =
        await reloaded.toggleAnnouncementBookmark('stu_1', 'post_1');
    expect(removedPost, isFalse);
    expect(reloaded.state.bookmarkedAnnouncementIds, isEmpty);
    expect(reloaded.state.totalBookmarksCount, 1);
  });

  test('isolates bookmarks per user and ignores empty IDs', () async {
    final notifier = UserPreferencesNotifier();
    await notifier.loadForUser('stu_1');

    expect(await notifier.toggleAnnouncementBookmark('stu_1', '  '), isFalse);
    expect(await notifier.toggleRegulationBookmark('stu_1', ''), isFalse);

    await notifier.toggleAnnouncementBookmark('stu_1', 'post_a');

    final secondUser = UserPreferencesNotifier();
    await secondUser.loadForUser('stu_2');
    expect(secondUser.state.bookmarkedAnnouncementIds, isEmpty);

    await secondUser.toggleRegulationBookmark('stu_2', 'reg_b');
    expect(secondUser.state.bookmarkedRegulationIds, {'reg_b'});

    await notifier.loadForUser('stu_1');
    expect(notifier.state.bookmarkedAnnouncementIds, {'post_a'});
    expect(notifier.state.bookmarkedRegulationIds, isEmpty);
  });
}

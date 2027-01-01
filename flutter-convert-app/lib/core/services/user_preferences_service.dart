import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:shared_preferences/shared_preferences.dart';

enum AppThemePreference {
  system('SYSTEM', 'النظام'),
  light('LIGHT', 'فاتح'),
  dark('DARK', 'داكن');

  const AppThemePreference(this.raw, this.arabicLabel);
  final String raw;
  final String arabicLabel;

  ThemeMode get themeMode {
    switch (this) {
      case AppThemePreference.system:
        return ThemeMode.system;
      case AppThemePreference.light:
        return ThemeMode.light;
      case AppThemePreference.dark:
        return ThemeMode.dark;
    }
  }

  static AppThemePreference fromRaw(String? raw) {
    final normalized = (raw ?? '').trim().toUpperCase();
    for (final value in AppThemePreference.values) {
      if (value.raw == normalized) return value;
    }
    return AppThemePreference.system;
  }
}

class UserPreferencesState {
  const UserPreferencesState({
    this.themePreference = AppThemePreference.system,
    this.bookmarkedAnnouncementIds = const {},
    this.bookmarkedRegulationIds = const {},
    this.activeUserId = '',
  });

  final AppThemePreference themePreference;
  final Set<String> bookmarkedAnnouncementIds;
  final Set<String> bookmarkedRegulationIds;
  final String activeUserId;

  int get totalBookmarksCount =>
      bookmarkedAnnouncementIds.length + bookmarkedRegulationIds.length;

  UserPreferencesState copyWith({
    AppThemePreference? themePreference,
    Set<String>? bookmarkedAnnouncementIds,
    Set<String>? bookmarkedRegulationIds,
    String? activeUserId,
  }) {
    return UserPreferencesState(
      themePreference: themePreference ?? this.themePreference,
      bookmarkedAnnouncementIds:
          bookmarkedAnnouncementIds ?? this.bookmarkedAnnouncementIds,
      bookmarkedRegulationIds:
          bookmarkedRegulationIds ?? this.bookmarkedRegulationIds,
      activeUserId: activeUserId ?? this.activeUserId,
    );
  }
}

class UserPreferencesNotifier extends StateNotifier<UserPreferencesState> {
  UserPreferencesNotifier({Future<SharedPreferences> Function()? prefsFactory})
      : _prefsFactory = prefsFactory ?? SharedPreferences.getInstance,
        super(const UserPreferencesState()) {
    loadForUser('');
  }

  static const String _themeModeKey = 'theme_mode';

  final Future<SharedPreferences> Function() _prefsFactory;

  static String _annKey(String userId) =>
      'bookmarked_announcements_${userId.trim().isEmpty ? 'guest' : userId.trim()}';

  static String _regKey(String userId) =>
      'bookmarked_regulations_${userId.trim().isEmpty ? 'guest' : userId.trim()}';

  Future<void> loadForUser(String userId) async {
    try {
      final prefs = await _prefsFactory();
      final theme = AppThemePreference.fromRaw(prefs.getString(_themeModeKey));
      final annIds = (prefs.getStringList(_annKey(userId)) ?? const []).toSet();
      final regIds = (prefs.getStringList(_regKey(userId)) ?? const []).toSet();
      if (!mounted) return;
      state = UserPreferencesState(
        themePreference: theme,
        bookmarkedAnnouncementIds: annIds,
        bookmarkedRegulationIds: regIds,
        activeUserId: userId,
      );
    } catch (_) {
      // Safe fallback in isolated widget tests without platform channels
      if (!mounted) return;
      state = state.copyWith(activeUserId: userId);
    }
  }

  Future<void> setThemePreference(AppThemePreference preference) async {
    state = state.copyWith(themePreference: preference);
    try {
      final prefs = await _prefsFactory();
      await prefs.setString(_themeModeKey, preference.raw);
    } catch (_) {}
  }

  Future<bool> toggleAnnouncementBookmark(String userId, String postId) async {
    final cleanId = postId.trim();
    if (cleanId.isEmpty) return false;
    final next = Set<String>.from(state.bookmarkedAnnouncementIds);
    final isNowSaved = !next.contains(cleanId);
    if (isNowSaved) {
      next.add(cleanId);
    } else {
      next.remove(cleanId);
    }
    state = state.copyWith(
      bookmarkedAnnouncementIds: next,
      activeUserId: userId,
    );
    try {
      final prefs = await _prefsFactory();
      await prefs.setStringList(_annKey(userId), next.toList());
    } catch (_) {}
    return isNowSaved;
  }

  Future<bool> toggleRegulationBookmark(
    String userId,
    String regulationId,
  ) async {
    final cleanId = regulationId.trim();
    if (cleanId.isEmpty) return false;
    final next = Set<String>.from(state.bookmarkedRegulationIds);
    final isNowSaved = !next.contains(cleanId);
    if (isNowSaved) {
      next.add(cleanId);
    } else {
      next.remove(cleanId);
    }
    state = state.copyWith(
      bookmarkedRegulationIds: next,
      activeUserId: userId,
    );
    try {
      final prefs = await _prefsFactory();
      await prefs.setStringList(_regKey(userId), next.toList());
    } catch (_) {}
    return isNowSaved;
  }
}

final userPreferencesProvider =
    StateNotifierProvider<UserPreferencesNotifier, UserPreferencesState>(
  (ref) => UserPreferencesNotifier(),
);

import 'package:flutter/material.dart';
import 'package:flutter_localizations/flutter_localizations.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';

import 'core/config/firebase_config.dart';
import 'core/l10n/app_strings.dart';
import 'core/models/user_profile.dart';
import 'core/services/user_preferences_service.dart';
import 'core/services/user_profile_service.dart';
import 'core/theme/app_theme.dart';
import 'features/auth/auth_screen.dart';
import 'features/auth/auth_service.dart';
import 'features/onboarding/enrollment_onboarding_screen.dart';
import 'features/onboarding/verification_pending_screen.dart';
import 'features/portal/main_portal_scaffold.dart';

final _currentUserProfileProvider = StreamProvider<UserProfile?>((ref) {
  final authUser = ref.watch(authStateProvider).valueOrNull;
  if (authUser == null) return Stream.value(null);
  return ref.watch(userProfileServiceProvider).observeCurrentUserProfile();
});

Future<void> main() async {
  WidgetsFlutterBinding.ensureInitialized();
  await initializeAcademicFirebase();
  runApp(const ProviderScope(child: AcademicDepartmentApp()));
}

class AcademicDepartmentApp extends ConsumerWidget {
  const AcademicDepartmentApp({super.key});

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final prefs = ref.watch(userPreferencesProvider);
    return MaterialApp(
      title: AppStrings.appName,
      debugShowCheckedModeBanner: false,
      locale: const Locale('ar'),
      supportedLocales: const [Locale('ar')],
      localizationsDelegates: const [
        GlobalMaterialLocalizations.delegate,
        GlobalWidgetsLocalizations.delegate,
        GlobalCupertinoLocalizations.delegate,
      ],
      theme: AppTheme.light(),
      darkTheme: AppTheme.dark(),
      themeMode: prefs.themePreference.themeMode,
      home: const Directionality(
        textDirection: TextDirection.rtl,
        child: _PortalAuthGate(),
      ),
    );
  }
}

class _PortalAuthGate extends ConsumerWidget {
  const _PortalAuthGate();

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final authState = ref.watch(authStateProvider);
    return authState.when(
      loading: () => const Scaffold(
        body: Center(child: CircularProgressIndicator()),
      ),
      error: (err, _) => Scaffold(
        body: Center(child: Text('تعذر الاتصال بخدمة المصادقة: $err')),
      ),
      data: (firebaseUser) {
        if (firebaseUser == null) {
          return const AuthScreen();
        }
        final profileAsync = ref.watch(_currentUserProfileProvider);
        return profileAsync.when(
          loading: () => const Scaffold(
            body: Center(child: CircularProgressIndicator()),
          ),
          error: (err, _) => Scaffold(
            body: Center(child: Text('تعذر تحميل ملفك الأكاديمي: $err')),
          ),
          data: (profile) {
            if (profile == null) {
              return const EnrollmentOnboardingScreen();
            }
            if (!profile.isApproved && !profile.isSystemAdmin) {
              return VerificationPendingScreen(profile: profile);
            }
            return MainPortalScaffold(profile: profile);
          },
        );
      },
    );
  }
}

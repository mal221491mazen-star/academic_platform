import 'package:firebase_auth/firebase_auth.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:google_sign_in/google_sign_in.dart';

import '../../core/config/firebase_config.dart';
import '../../core/notifications/notification_service.dart';
import '../../core/services/user_profile_service.dart';

class AuthService {
  AuthService(this._auth, this._notifications, this._profileService);

  final FirebaseAuth _auth;
  final NotificationService _notifications;
  final UserProfileService _profileService;

  Stream<User?> authStateChanges() => _auth.authStateChanges();

  Future<UserCredential> signInWithGoogle() async {
    final googleUser = await GoogleSignIn().signIn();
    if (googleUser == null) {
      throw StateError('تم إلغاء تسجيل الدخول بحساب Google.');
    }
    final googleAuth = await googleUser.authentication;
    final credential = GoogleAuthProvider.credential(
      accessToken: googleAuth.accessToken,
      idToken: googleAuth.idToken,
    );
    final result = await _auth.signInWithCredential(credential);
    await _profileService.tryBootstrapSystemAdminIfEligible();
    return result;
  }

  Future<void> signOut() async {
    final uid = _auth.currentUser?.uid;
    if (uid != null && uid.isNotEmpty) {
      await _notifications.unregisterCurrentDeviceToken(uid);
    }
    try {
      await GoogleSignIn().signOut();
    } catch (_) {}
    await _auth.signOut();
  }
}

final authServiceProvider = Provider<AuthService>((ref) {
  return AuthService(
    ref.watch(firebaseAuthProvider),
    ref.watch(notificationServiceProvider),
    ref.watch(userProfileServiceProvider),
  );
});

final authStateProvider = StreamProvider<User?>(
  (ref) => ref.watch(authServiceProvider).authStateChanges(),
);

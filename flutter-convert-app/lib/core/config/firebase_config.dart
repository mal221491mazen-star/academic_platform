import 'package:cloud_firestore/cloud_firestore.dart';
import 'package:cloud_functions/cloud_functions.dart';
import 'package:firebase_app_check/firebase_app_check.dart';
import 'package:firebase_auth/firebase_auth.dart';
import 'package:firebase_core/firebase_core.dart';
import 'package:firebase_messaging/firebase_messaging.dart';
import 'package:firebase_storage/firebase_storage.dart';
import 'package:flutter/foundation.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';

/// Shared Firebase backend constants matching the live Android project.
class FirebaseConfig {
  static const String projectId = 'gen-lang-client-0723638232';
  static const String storageBucket = 'gen-lang-client-0723638232.firebasestorage.app';
  static const String firestoreDatabaseId =
      'ai-studio-android-d8c37d98-7d49-42e6-9607-3386cb1858fd';
  static const String functionsRegion = 'us-central1';
  static const String bootstrappedAdminEmail = 'maz719alhajouri@gmail.com';
}

/// Initializes Firebase Core, App Check, and named Firestore offline persistence.
///
/// On Android, place `google-services.json` in `android/app/` (already aligned
/// with package `com.aistudio.academicdept.kqvtrm`) or run `flutterfire configure`
/// to generate `lib/firebase_options.dart` for Android/iOS/Web.
Future<FirebaseApp> initializeAcademicFirebase() async {
  final app = Firebase.apps.isEmpty
      ? await Firebase.initializeApp()
      : Firebase.app();

  // Enable App Check (Debug provider in debug builds, Play Integrity / DeviceCheck in release)
  try {
    await FirebaseAppCheck.instance.activate(
      androidProvider: kDebugMode
          ? AndroidProvider.debug
          : AndroidProvider.playIntegrity,
      appleProvider: kDebugMode
          ? AppleProvider.debug
          : AppleProvider.appAttestWithDeviceCheckFallback,
    );
  } catch (_) {
    // Non-fatal in local test or simulator runs without App Check attestation
  }

  // Configure named Firestore database with offline persistence enabled
  final firestore = FirebaseFirestore.instanceFor(
    app: app,
    databaseId: FirebaseConfig.firestoreDatabaseId,
  );
  firestore.settings = const Settings(
    persistenceEnabled: true,
    cacheSizeBytes: Settings.CACHE_SIZE_UNLIMITED,
  );

  return app;
}

final firebaseAuthProvider = Provider<FirebaseAuth>((ref) => FirebaseAuth.instance);

final firestoreProvider = Provider<FirebaseFirestore>((ref) {
  return FirebaseFirestore.instanceFor(
    app: Firebase.app(),
    databaseId: FirebaseConfig.firestoreDatabaseId,
  );
});

final firebaseStorageProvider = Provider<FirebaseStorage>((ref) {
  return FirebaseStorage.instanceFor(
    app: Firebase.app(),
    bucket: 'gs://${FirebaseConfig.storageBucket}',
  );
});

final firebaseFunctionsProvider = Provider<FirebaseFunctions>((ref) {
  return FirebaseFunctions.instanceFor(
    app: Firebase.app(),
    region: FirebaseConfig.functionsRegion,
  );
});

final firebaseMessagingProvider = Provider<FirebaseMessaging>((ref) {
  return FirebaseMessaging.instance;
});

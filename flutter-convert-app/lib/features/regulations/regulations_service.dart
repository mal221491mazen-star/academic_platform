import 'dart:io';

import 'package:cloud_firestore/cloud_firestore.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';

import '../../core/config/firebase_config.dart';
import '../../core/models/academic_enums.dart';
import '../../core/models/academic_post.dart';
import '../../core/models/user_profile.dart';
import '../../core/storage/cloud_storage_service.dart';
import 'regulation_document.dart';

class RegulationsService {
  RegulationsService(this._db, this._storage);

  final FirebaseFirestore _db;
  final CloudStorageService _storage;

  Stream<List<RegulationDocument>> observeRegulations(UserProfile profile) {
    return _db
        .collection('regulations')
        .where('active', isEqualTo: true)
        .snapshots()
        .map((snap) {
      final all = snap.docs
          .map((d) => RegulationDocument.fromMap(d.id, d.data()))
          .toList();
      if (profile.isSystemAdmin) return all;
      final allowedDepts = <String>{
        if (profile.departmentId.isNotEmpty) profile.departmentId,
        ...profile.assignedDepartmentIds,
      };
      return all.where((doc) {
        if (doc.scope == RegulationScope.university) return true;
        return allowedDepts.contains(doc.departmentId);
      }).toList()
        ..sort((a, b) => b.updatedAtMillis.compareTo(a.updatedAtMillis));
    });
  }

  Future<void> uploadAndSaveRegulation({
    required UserProfile actor,
    required String documentCode,
    required String title,
    required String summary,
    required String version,
    required String effectiveDateLabel,
    required RegulationScope scope,
    required String departmentId,
    required String categoryLabel,
    required File pdfFile,
    required String originalFileName,
    required int fileSizeBytes,
    void Function(UploadProgressState state)? onProgress,
  }) async {
    if (scope == RegulationScope.university && !actor.isSystemAdmin) {
      throw StateError('فقط مشرف النظام يملك صلاحية نشر لوائح الجامعة.');
    }
    if (scope == RegulationScope.department &&
        !actor.canManageDepartmentContentIn(departmentId)) {
      throw StateError('ليست لديك صلاحية نشر لوائح هذا القسم.');
    }

    final docRef = _db.collection('regulations').doc();
    onProgress?.call(
      const UploadProgressState(
        isUploading: true,
        progress: 0.1,
        statusLabel: 'جارٍ رفع ملف اللائحة PDF...',
      ),
    );

    final pdfUrl = await _storage.uploadRegulationPdf(
      file: pdfFile,
      scope: scope,
      departmentId: scope == RegulationScope.university ? '' : departmentId,
      regulationId: docRef.id,
      originalFileName: originalFileName,
      onProgress: (p) {
        onProgress?.call(
          UploadProgressState(
            isUploading: true,
            progress: p,
            statusLabel: 'جارٍ رفع ملف اللائحة PDF (${(p * 100).round()}%)...',
          ),
        );
      },
    );

    final sizeLabel = fileSizeBytes >= 1024 * 1024
        ? '${(fileSizeBytes / (1024 * 1024)).toStringAsFixed(1)} م.ب'
        : '${(fileSizeBytes / 1024).ceil()} ك.ب';

    await docRef.set({
      'documentCode': documentCode.trim().toUpperCase(),
      'title': title.trim(),
      'summary': summary.trim(),
      'version': version.trim().isEmpty ? '1.0' : version.trim(),
      'effectiveDateLabel': effectiveDateLabel.trim(),
      'scope': scope.raw,
      'departmentId': scope == RegulationScope.university ? '' : departmentId,
      'categoryLabel': categoryLabel.trim(),
      'pdfUrl': pdfUrl,
      'fileName': originalFileName,
      'fileSizeLabel': sizeLabel,
      'searchableText':
          '${documentCode.trim()} ${title.trim()} ${summary.trim()} ${categoryLabel.trim()}',
      'updatedByUid': actor.uid,
      'updatedByName': actor.displayName,
      'updatedAt': FieldValue.serverTimestamp(),
      'active': true,
    });

    onProgress?.call(const UploadProgressState());
  }
}

final regulationsServiceProvider = Provider<RegulationsService>((ref) {
  return RegulationsService(
    ref.watch(firestoreProvider),
    ref.watch(cloudStorageServiceProvider),
  );
});

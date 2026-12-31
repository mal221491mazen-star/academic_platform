import 'dart:io';

import 'package:firebase_storage/firebase_storage.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:http/http.dart' as http;
import 'package:open_filex/open_filex.dart';
import 'package:path_provider/path_provider.dart';

import '../config/firebase_config.dart';
import '../models/academic_enums.dart';
import 'offline_cache_registry.dart';
import 'storage_path_resolver.dart';

class CloudStorageService {
  CloudStorageService(this._storage);

  final FirebaseStorage _storage;

  Future<Directory> cacheRoot() => getTemporaryDirectory();

  Future<String> uploadRegulationPdf({
    required File file,
    required RegulationScope scope,
    required String departmentId,
    required String regulationId,
    required String originalFileName,
    void Function(double progress)? onProgress,
  }) async {
    final seed = DateTime.now().millisecondsSinceEpoch.toRadixString(36);
    final sanitized = StoragePathResolver.sanitizePdfFileName(
      originalFileName,
      seed,
    );
    final path = StoragePathResolver.regulationStoragePath(
      scope: scope,
      departmentId: departmentId,
      regulationId: regulationId,
      sanitizedFileName: sanitized,
    );
    return _uploadFile(
      file: file,
      storagePath: path,
      contentType: 'application/pdf',
      onProgress: onProgress,
    );
  }

  Future<String> uploadPostAttachment({
    required File file,
    required AcademicPostScope scope,
    required String departmentId,
    required String postId,
    required String originalFileName,
    required String mimeType,
    void Function(double progress)? onProgress,
  }) async {
    final seed = DateTime.now().millisecondsSinceEpoch.toRadixString(36);
    final sanitized = StoragePathResolver.sanitizeAttachmentFileName(
      rawFileName: originalFileName,
      mimeType: mimeType,
      uniqueSeed: seed,
    );
    final path = StoragePathResolver.postAttachmentStoragePath(
      scope: scope,
      departmentId: departmentId,
      postId: postId,
      sanitizedFileName: sanitized,
    );
    return _uploadFile(
      file: file,
      storagePath: path,
      contentType: mimeType,
      onProgress: onProgress,
    );
  }

  Future<String> uploadTaskAttachment({
    required File file,
    required String departmentId,
    required String taskId,
    required String originalFileName,
    required String mimeType,
    void Function(double progress)? onProgress,
  }) async {
    final seed = DateTime.now().millisecondsSinceEpoch.toRadixString(36);
    final sanitized = StoragePathResolver.sanitizeAttachmentFileName(
      rawFileName: originalFileName,
      mimeType: mimeType,
      uniqueSeed: seed,
    );
    final path = StoragePathResolver.taskAttachmentStoragePath(
      departmentId: departmentId,
      taskId: taskId,
      sanitizedFileName: sanitized,
    );
    return _uploadFile(
      file: file,
      storagePath: path,
      contentType: mimeType,
      onProgress: onProgress,
    );
  }

  Future<String> _uploadFile({
    required File file,
    required String storagePath,
    required String contentType,
    void Function(double progress)? onProgress,
  }) async {
    final ref = _storage.ref(storagePath);
    final task = ref.putFile(file, SettableMetadata(contentType: contentType));
    task.snapshotEvents.listen((snap) {
      if (snap.totalBytes > 0) {
        onProgress?.call(snap.bytesTransferred / snap.totalBytes);
      }
    });
    final completed = await task;
    return completed.ref.getDownloadURL();
  }

  /// Downloads a regulation PDF into the deterministic cache path, falling back
  /// to the existing cached file when offline or download fails.
  Future<File> downloadRegulationPdf({
    required String regulationId,
    required String fileName,
    required String documentCode,
    required String pdfUrl,
    bool forceRefresh = false,
  }) async {
    final root = await cacheRoot();
    final dest = OfflineCacheRegistry.regulationCacheFile(
      cacheRootDir: root,
      regulationId: regulationId,
      fileName: fileName,
      documentCode: documentCode,
    );
    if (!forceRefresh && OfflineCacheRegistry.isCachedNonEmpty(dest)) {
      return dest;
    }
    try {
      await _downloadUrlToFile(pdfUrl, dest);
      return dest;
    } catch (_) {
      if (OfflineCacheRegistry.isCachedNonEmpty(dest)) {
        return dest;
      }
      rethrow;
    }
  }

  /// Downloads a task/post attachment into deterministic cache path with offline fallback.
  Future<File> downloadAttachment({
    required String fileName,
    required String mimeType,
    required String urlOrReference,
    bool forceRefresh = false,
  }) async {
    final root = await cacheRoot();
    final dest = OfflineCacheRegistry.attachmentCacheFile(
      cacheRootDir: root,
      fileName: fileName,
      mimeType: mimeType,
      urlOrReference: urlOrReference,
    );
    if (!forceRefresh && OfflineCacheRegistry.isCachedNonEmpty(dest)) {
      return dest;
    }
    try {
      await _downloadUrlToFile(urlOrReference, dest);
      return dest;
    } catch (_) {
      if (OfflineCacheRegistry.isCachedNonEmpty(dest)) {
        return dest;
      }
      rethrow;
    }
  }

  Future<void> openLocalFile(File file) async {
    await OpenFilex.open(file.path);
  }

  Future<void> _downloadUrlToFile(String url, File destination) async {
    await destination.parent.create(recursive: true);
    if (url.startsWith('gs://')) {
      final ref = _storage.refFromURL(url);
      await ref.writeToFile(destination);
      return;
    }
    final response = await http.get(Uri.parse(url));
    if (response.statusCode < 200 || response.statusCode >= 300) {
      throw HttpException(
        'تعذر التنزيل (رمز الحالة ${response.statusCode})',
      );
    }
    await destination.writeAsBytes(response.bodyBytes, flush: true);
  }
}

final cloudStorageServiceProvider = Provider<CloudStorageService>((ref) {
  return CloudStorageService(ref.watch(firebaseStorageProvider));
});

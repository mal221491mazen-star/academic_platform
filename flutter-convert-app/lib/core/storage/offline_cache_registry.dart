import 'dart:convert';
import 'dart:io';

import 'package:crypto/crypto.dart';

import 'storage_path_resolver.dart';

/// Single source of truth for deterministic local cache paths used by downloaded
/// regulations, task attachments, and post attachments.
class OfflineCacheRegistry {
  static const String regulationsSubdir = 'regulations';
  static const String attachmentsSubdir = 'attachments';

  static String sanitizeRegulationFileName(String raw, String fallbackCode) {
    final initial = raw.trim().isEmpty
        ? '${fallbackCode.toLowerCase()}.pdf'
        : raw.trim();
    final base = initial.replaceAll(RegExp(r'[^a-zA-Z0-9._\-]'), '_');
    return base.toLowerCase().endsWith('.pdf') ? base : '$base.pdf';
  }

  static File regulationCacheFile({
    required Directory cacheRootDir,
    required String regulationId,
    required String fileName,
    required String documentCode,
  }) {
    final safeName = sanitizeRegulationFileName(fileName, documentCode);
    return File(
      '${cacheRootDir.path}${Platform.pathSeparator}$regulationsSubdir${Platform.pathSeparator}${regulationId}_$safeName',
    );
  }

  static File attachmentCacheFile({
    required Directory cacheRootDir,
    required String fileName,
    required String mimeType,
    required String urlOrReference,
  }) {
    final ref = urlOrReference.trim();
    final digest = sha256.convert(utf8.encode(ref)).toString().substring(0, 12);
    final safeName = StoragePathResolver.sanitizeAttachmentFileName(
      rawFileName: fileName,
      mimeType: mimeType,
      uniqueSeed: digest,
    );
    return File(
      '${cacheRootDir.path}${Platform.pathSeparator}$attachmentsSubdir${Platform.pathSeparator}$safeName',
    );
  }

  static bool isCachedNonEmpty(File file) {
    return file.existsSync() && file.lengthSync() > 0;
  }

  static bool isRegulationCached({
    required Directory cacheRootDir,
    required String regulationId,
    required String fileName,
    required String documentCode,
  }) {
    return isCachedNonEmpty(
      regulationCacheFile(
        cacheRootDir: cacheRootDir,
        regulationId: regulationId,
        fileName: fileName,
        documentCode: documentCode,
      ),
    );
  }

  static bool isAttachmentCached({
    required Directory cacheRootDir,
    required String fileName,
    required String mimeType,
    required String urlOrReference,
  }) {
    if (urlOrReference.trim().isEmpty) return false;
    return isCachedNonEmpty(
      attachmentCacheFile(
        cacheRootDir: cacheRootDir,
        fileName: fileName,
        mimeType: mimeType,
        urlOrReference: urlOrReference,
      ),
    );
  }
}

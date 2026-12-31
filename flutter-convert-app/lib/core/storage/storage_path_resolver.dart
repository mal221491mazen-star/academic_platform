import '../models/academic_enums.dart';

/// Deterministic Firebase Cloud Storage path & filename sanitizer matching `storage.rules`.
class StoragePathResolver {
  static final RegExp _validIdRegex = RegExp(r'^[a-zA-Z0-9_\-]{1,128}$');
  static final RegExp _validPdfNameRegex =
      RegExp(r'^[a-zA-Z0-9._\-]{1,176}\.[pP][dD][fF]$');
  static final RegExp _validAttachmentNameRegex =
      RegExp(r'^[a-zA-Z0-9._\-]{3,180}$');
  static final RegExp _firebasestorageAppHostRegex = RegExp(
    r'^https://[^/]+\.firebasestorage\.app(/|\?|$)',
    caseSensitive: false,
  );

  static bool isValidStorageId(String id) => _validIdRegex.hasMatch(id);

  static String sanitizePdfFileName(String rawFileName, String uniqueSeed) {
    final withoutExt =
        rawFileName.trim().replaceAll(RegExp(r'\.[pP][dD][fF]$'), '');
    var asciiStem = withoutExt
        .replaceAll(RegExp(r'[^a-zA-Z0-9._\-]'), '_')
        .replaceAll(RegExp(r'_+'), '_')
        .replaceAll(RegExp(r'^[._\-]+|[._\-]+$'), '');
    if (asciiStem.isEmpty) asciiStem = 'reg';
    final cleanSeed = _sanitizeSeed(uniqueSeed);
    final suffix = '_$cleanSeed.pdf';
    final maxStemLen = (180 - suffix.length).clamp(1, 180);
    final trimmedStem =
        asciiStem.length > maxStemLen ? asciiStem.substring(0, maxStemLen) : asciiStem;
    final finalName = '$trimmedStem$suffix';
    if (!_validPdfNameRegex.hasMatch(finalName) ||
        finalName.length < 5 ||
        finalName.length > 180) {
      throw ArgumentError('Invalid sanitized PDF file name: $finalName');
    }
    return finalName;
  }

  static String sanitizeAttachmentFileName({
    required String rawFileName,
    required String mimeType,
    required String uniqueSeed,
  }) {
    final trimmed = rawFileName.trim();
    final lastDot = trimmed.lastIndexOf('.');
    String rawExt = '';
    if (lastDot > 0 && lastDot < trimmed.length - 1) {
      rawExt = trimmed
          .substring(lastDot + 1)
          .toLowerCase()
          .replaceAll(RegExp(r'[^a-z0-9]'), '');
    }
    final ext = (rawExt.isNotEmpty && rawExt.length <= 8)
        ? rawExt
        : _extensionForMimeType(mimeType);
    final rawStem = lastDot > 0 ? trimmed.substring(0, lastDot) : trimmed;
    var asciiStem = rawStem
        .replaceAll(RegExp(r'[^a-zA-Z0-9_\-]'), '_')
        .replaceAll(RegExp(r'_+'), '_')
        .replaceAll(RegExp(r'^[._\-]+|[._\-]+$'), '');
    if (asciiStem.isEmpty) asciiStem = 'att';
    final cleanSeed = _sanitizeSeed(uniqueSeed);
    final suffix = '_$cleanSeed.$ext';
    final maxStemLen = (180 - suffix.length).clamp(1, 180);
    final trimmedStem =
        asciiStem.length > maxStemLen ? asciiStem.substring(0, maxStemLen) : asciiStem;
    final finalName = '$trimmedStem$suffix';
    if (!_validAttachmentNameRegex.hasMatch(finalName)) {
      throw ArgumentError('Invalid sanitized attachment file name: $finalName');
    }
    return finalName;
  }

  static String regulationStoragePath({
    required RegulationScope scope,
    required String departmentId,
    required String regulationId,
    required String sanitizedFileName,
  }) {
    if (!_validIdRegex.hasMatch(regulationId)) {
      throw ArgumentError('Invalid regulationId: $regulationId');
    }
    if (!_validPdfNameRegex.hasMatch(sanitizedFileName)) {
      throw ArgumentError('Invalid PDF file name: $sanitizedFileName');
    }
    switch (scope) {
      case RegulationScope.university:
        return 'regulations/university/$regulationId/$sanitizedFileName';
      case RegulationScope.department:
        if (!_validIdRegex.hasMatch(departmentId)) {
          throw ArgumentError('Invalid departmentId: $departmentId');
        }
        return 'regulations/departments/$departmentId/$regulationId/$sanitizedFileName';
    }
  }

  static String postAttachmentStoragePath({
    required AcademicPostScope scope,
    required String departmentId,
    required String postId,
    required String sanitizedFileName,
  }) {
    if (!_validIdRegex.hasMatch(postId)) {
      throw ArgumentError('Invalid postId: $postId');
    }
    if (!_validAttachmentNameRegex.hasMatch(sanitizedFileName)) {
      throw ArgumentError('Invalid attachment file name: $sanitizedFileName');
    }
    switch (scope) {
      case AcademicPostScope.university:
        return 'posts/university/$postId/$sanitizedFileName';
      case AcademicPostScope.department:
        if (!_validIdRegex.hasMatch(departmentId)) {
          throw ArgumentError('Invalid departmentId: $departmentId');
        }
        return 'posts/$departmentId/$postId/$sanitizedFileName';
    }
  }

  static String taskAttachmentStoragePath({
    required String departmentId,
    required String taskId,
    required String sanitizedFileName,
  }) {
    if (!_validIdRegex.hasMatch(departmentId)) {
      throw ArgumentError('Invalid departmentId: $departmentId');
    }
    if (!_validIdRegex.hasMatch(taskId)) {
      throw ArgumentError('Invalid taskId: $taskId');
    }
    if (!_validAttachmentNameRegex.hasMatch(sanitizedFileName)) {
      throw ArgumentError('Invalid attachment file name: $sanitizedFileName');
    }
    return 'tasks/$departmentId/$taskId/$sanitizedFileName';
  }

  static bool isFirebaseStorageUrl(String urlOrRef) {
    final trimmed = urlOrRef.trim();
    if (trimmed.isEmpty) return false;
    final lower = trimmed.toLowerCase();
    return lower.startsWith('gs://') ||
        lower.startsWith('https://firebasestorage.googleapis.com/') ||
        _firebasestorageAppHostRegex.hasMatch(trimmed);
  }

  static String _sanitizeSeed(String seed) {
    final clean = seed
        .replaceAll(RegExp(r'[^a-zA-Z0-9_\-]'), '')
        .replaceAll(RegExp(r'^[_\-]+|[_\-]+$'), '');
    final clipped = clean.length > 24 ? clean.substring(0, 24) : clean;
    return clipped.isEmpty ? '01' : clipped;
  }

  static String _extensionForMimeType(String mimeType) {
    final lower = mimeType.trim().toLowerCase();
    switch (lower) {
      case 'application/pdf':
        return 'pdf';
      case 'image/png':
        return 'png';
      case 'image/jpeg':
      case 'image/jpg':
        return 'jpg';
      case 'image/webp':
        return 'webp';
      case 'application/msword':
        return 'doc';
      case 'application/vnd.openxmlformats-officedocument.wordprocessingml.document':
        return 'docx';
      case 'application/vnd.ms-excel':
        return 'xls';
      case 'application/vnd.openxmlformats-officedocument.spreadsheetml.sheet':
        return 'xlsx';
      case 'text/plain':
        return 'txt';
      default:
        if (lower.startsWith('image/')) {
          final sub = lower
              .substring('image/'.length)
              .split(';')
              .first
              .replaceAll(RegExp(r'[^a-z0-9]'), '');
          if (sub.isNotEmpty) {
            return sub.length > 6 ? sub.substring(0, 6) : sub;
          }
          return 'img';
        }
        return 'bin';
    }
  }
}

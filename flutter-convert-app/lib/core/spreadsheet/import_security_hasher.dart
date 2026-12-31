import 'dart:convert';

import 'package:crypto/crypto.dart';

/// Matches Android `ImportSecurityHasher.kt` and Cloud Function `claimStudentRosterEnrollment`.
class ImportSecurityHasher {
  static String sha256Hex(String raw) {
    return sha256.convert(utf8.encode(raw)).toString();
  }

  static String buildActivationTicketKey(
    String studentNumber,
    String activationCode,
  ) {
    return sha256Hex(
      '${normalizeStudentNumber(studentNumber)}:${activationCode.trim()}',
    );
  }

  static String hashActivationCode(String activationCode) {
    final clean = activationCode.trim();
    return clean.isEmpty ? '' : sha256Hex(clean);
  }

  static String normalizeStudentNumber(String raw) {
    return normalizeDigits(raw).trim().toUpperCase();
  }

  static String normalizeDigits(String raw) {
    final sb = StringBuffer();
    for (final rune in raw.runes) {
      if (rune >= 0x0660 && rune <= 0x0669) {
        sb.writeCharCode(0x30 + (rune - 0x0660));
      } else if (rune >= 0x06F0 && rune <= 0x06F9) {
        sb.writeCharCode(0x30 + (rune - 0x06F0));
      } else {
        sb.writeCharCode(rune);
      }
    }
    return sb.toString();
  }
}

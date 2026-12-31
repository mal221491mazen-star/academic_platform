import 'dart:convert';
import 'dart:typed_data';

import 'package:csv/csv.dart';
import 'package:excel/excel.dart';

class ParsedSpreadsheetRow {
  const ParsedSpreadsheetRow({
    required this.rowNumber,
    required this.cells,
  });

  final int rowNumber;
  final List<String> cells;
}

class ParsedSpreadsheet {
  const ParsedSpreadsheet({
    required this.fileName,
    required this.formatLabel,
    required this.headers,
    required this.rows,
  });

  final String fileName;
  final String formatLabel; // "CSV" | "XLSX"
  final List<String> headers;
  final List<ParsedSpreadsheetRow> rows;
}

/// Parses `.csv` (including UTF-8 BOM) and `.xlsx` spreadsheets while rejecting
/// legacy `.xls` OLE binaries and files exceeding 5 MB.
class SpreadsheetParser {
  static const int maxFileSizeBytes = 5 * 1024 * 1024;

  static ParsedSpreadsheet parse(String fileName, Uint8List bytes) {
    if (bytes.isEmpty) {
      throw const FormatException('الملف فارغ.');
    }
    if (bytes.length > maxFileSizeBytes) {
      throw const FormatException('حجم الملف يتجاوز الحد الأقصى المسموح (5 م.ب).');
    }
    // Reject legacy OLE2 binary (.xls) magic bytes: D0 CF 11 E0
    if (bytes.length >= 4 &&
        bytes[0] == 0xD0 &&
        bytes[1] == 0xCF &&
        bytes[2] == 0x11 &&
        bytes[3] == 0xE0) {
      throw const FormatException(
        'ملفات Excel القديمة (.xls) غير مدعومة. يرجى حفظ الملف بصيغة .xlsx أو .csv.',
      );
    }

    final lower = fileName.trim().toLowerCase();
    final isZip = bytes.length >= 2 && bytes[0] == 0x50 && bytes[1] == 0x4B;

    if (lower.endsWith('.xlsx') || isZip) {
      return _parseXlsx(fileName, bytes);
    }
    if (lower.endsWith('.csv') || lower.endsWith('.txt')) {
      return _parseCsv(fileName, bytes);
    }
    throw const FormatException('صيغة الملف غير مدعومة. استخدم .xlsx أو .csv.');
  }

  static ParsedSpreadsheet _parseCsv(String fileName, Uint8List bytes) {
    var text = utf8.decode(bytes, allowMalformed: true);
    if (text.startsWith('\uFEFF')) {
      text = text.substring(1);
    }
    final normalized = text.replaceAll('\r\n', '\n').replaceAll('\r', '\n');
    final converter = const CsvToListConverter(
      eol: '\n',
      shouldParseNumbers: false,
    );
    final rawRows = converter.convert(normalized);
    if (rawRows.isEmpty) {
      throw const FormatException('ملف CSV لا يحتوي على بيانات.');
    }
    final headers = rawRows.first.map((c) => c.toString().trim()).toList();
    final dataRows = <ParsedSpreadsheetRow>[];
    for (var i = 1; i < rawRows.length; i++) {
      final cells = rawRows[i].map((c) => c.toString().trim()).toList();
      if (cells.every((c) => c.isEmpty)) continue;
      while (cells.length < headers.length) {
        cells.add('');
      }
      dataRows.add(ParsedSpreadsheetRow(rowNumber: i + 1, cells: cells));
    }
    return ParsedSpreadsheet(
      fileName: fileName,
      formatLabel: 'CSV',
      headers: headers,
      rows: dataRows,
    );
  }

  static ParsedSpreadsheet _parseXlsx(String fileName, Uint8List bytes) {
    final excel = Excel.decodeBytes(bytes);
    if (excel.tables.isEmpty) {
      throw const FormatException('ملف Excel لا يحتوي على أوراق عمل.');
    }
    final sheet = excel.tables.values.first;
    final rawRows = sheet.rows;
    if (rawRows.isEmpty) {
      throw const FormatException('ورقة العمل فارغة.');
    }
    final headers = rawRows.first.map(_formatExcelCell).toList();
    final dataRows = <ParsedSpreadsheetRow>[];
    for (var i = 1; i < rawRows.length; i++) {
      final cells = rawRows[i].map(_formatExcelCell).toList();
      if (cells.every((c) => c.isEmpty)) continue;
      while (cells.length < headers.length) {
        cells.add('');
      }
      dataRows.add(ParsedSpreadsheetRow(rowNumber: i + 1, cells: cells));
    }
    return ParsedSpreadsheet(
      fileName: fileName,
      formatLabel: 'XLSX',
      headers: headers,
      rows: dataRows,
    );
  }

  static String _formatExcelCell(Data? cell) {
    final v = cell?.value;
    if (v == null) return '';
    if (v is DoubleCellValue) {
      final d = v.value;
      // Excel stores time-of-day as fraction of 24h (0.0 .. <1.0)
      if (d > 0 && d < 1.0) {
        final totalMinutes = (d * 24 * 60).round();
        final hh = (totalMinutes ~/ 60) % 24;
        final mm = totalMinutes % 60;
        return '${hh.toString().padLeft(2, '0')}:${mm.toString().padLeft(2, '0')}';
      }
      if (d == d.truncateToDouble()) return d.toInt().toString();
      return d.toString();
    }
    if (v is TimeCellValue) {
      return '${v.hour.toString().padLeft(2, '0')}:${v.minute.toString().padLeft(2, '0')}';
    }
    return v.toString().trim();
  }
}

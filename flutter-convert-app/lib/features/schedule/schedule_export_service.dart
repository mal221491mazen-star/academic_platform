import 'dart:io';

import 'package:intl/intl.dart';
import 'package:path_provider/path_provider.dart';
import 'package:pdf/pdf.dart';
import 'package:pdf/widgets.dart' as pw;
import 'package:share_plus/share_plus.dart';

import '../../core/models/academic_enums.dart';
import 'schedule_calendar_exporter.dart';
import 'schedule_models.dart';

class ExportedScheduleFile {
  const ExportedScheduleFile({
    required this.fileName,
    required this.file,
    required this.locationLabel,
  });

  final String fileName;
  final File file;
  final String locationLabel;
}

class ScheduleExportService {
  static String _stamp() => DateFormat('yyyyMMdd_HHmm').format(DateTime.now());

  static Future<Directory> _exportDir() async {
    final base = await getApplicationDocumentsDirectory();
    final dir = Directory('${base.path}${Platform.pathSeparator}schedule_exports');
    await dir.create(recursive: true);
    return dir;
  }

  static Future<ExportedScheduleFile> exportScheduleIcs({
    required String title,
    required List<CourseScheduleEntry> entries,
    required List<ScheduleException> exceptions,
  }) async {
    final dir = await _exportDir();
    final fileName = 'schedule_${_stamp()}.ics';
    final file = File('${dir.path}${Platform.pathSeparator}$fileName');
    final content = ScheduleCalendarExporter.buildCalendarIcs(
      entries: entries,
      exceptions: exceptions,
      calendarName: title,
    );
    await file.writeAsString(content, flush: true);
    return ExportedScheduleFile(
      fileName: fileName,
      file: file,
      locationLabel: 'AcademicPortal',
    );
  }

  static Future<ExportedScheduleFile> exportSchedulePdf({
    required String title,
    required String subtitle,
    required List<CourseScheduleEntry> entries,
    required List<ScheduleException> exceptions,
  }) async {
    final dir = await _exportDir();
    final fileName = 'schedule_${_stamp()}.pdf';
    final file = File('${dir.path}${Platform.pathSeparator}$fileName');

    final doc = pw.Document();
    final byDay = <WeekdayArabic, List<CourseScheduleEntry>>{};
    for (final e in entries) {
      byDay.putIfAbsent(e.dayOfWeek, () => []).add(e);
    }
    final sortedDays = byDay.keys.toList()
      ..sort((a, b) => a.sortOrder.compareTo(b.sortOrder));

    final visibleExceptions = exceptions
        .where(
          (e) =>
              e.status == ScheduleChangeStatus.published ||
              e.status == ScheduleChangeStatus.cancelled,
        )
        .toList()
      ..sort((a, b) => a.eventDateMillis.compareTo(b.eventDateMillis));

    doc.addPage(
      pw.MultiPage(
        pageFormat: PdfPageFormat.a4,
        textDirection: pw.TextDirection.rtl,
        build: (context) => [
          pw.Container(
            padding: const pw.EdgeInsets.all(14),
            decoration: pw.BoxDecoration(
              color: PdfColor.fromHex('#0D4051'),
              borderRadius: pw.BorderRadius.circular(8),
            ),
            child: pw.Column(
              crossAxisAlignment: pw.CrossAxisAlignment.start,
              children: [
                pw.Text(
                  title,
                  style: pw.TextStyle(
                    color: PdfColors.white,
                    fontSize: 16,
                    fontWeight: pw.FontWeight.bold,
                  ),
                ),
                if (subtitle.trim().isNotEmpty)
                  pw.Padding(
                    padding: const pw.EdgeInsets.only(top: 4),
                    child: pw.Text(
                      subtitle,
                      style: const pw.TextStyle(
                        color: PdfColors.grey200,
                        fontSize: 10,
                      ),
                    ),
                  ),
              ],
            ),
          ),
          pw.SizedBox(height: 12),
          for (final day in sortedDays) ...[
            pw.Text(
              '${day.arabicLabel} (${byDay[day]!.length})',
              style: pw.TextStyle(
                fontSize: 13,
                fontWeight: pw.FontWeight.bold,
                color: PdfColor.fromHex('#0D4051'),
              ),
            ),
            pw.Divider(),
            for (final e in (byDay[day]!
              ..sort((a, b) => a.startTime.compareTo(b.startTime))))
              pw.Container(
                margin: const pw.EdgeInsets.only(bottom: 6),
                padding: const pw.EdgeInsets.all(8),
                decoration: pw.BoxDecoration(
                  color: PdfColor.fromHex('#F4F7FB'),
                  borderRadius: pw.BorderRadius.circular(6),
                ),
                child: pw.Column(
                  crossAxisAlignment: pw.CrossAxisAlignment.start,
                  children: [
                    pw.Text(
                      '${e.courseName} (${e.courseCode}) — ${e.sessionType.arabicLabel}',
                      style: pw.TextStyle(fontWeight: pw.FontWeight.bold),
                    ),
                    pw.Text(
                      '${e.startTime} - ${e.endTime}  •  ${e.room}  •  ${e.instructorName}',
                      style: const pw.TextStyle(fontSize: 9.5),
                    ),
                  ],
                ),
              ),
            pw.SizedBox(height: 8),
          ],
          if (visibleExceptions.isNotEmpty) ...[
            pw.Text(
              'محاضرات تعويضية وتغييرات مؤقتة (${visibleExceptions.length})',
              style: pw.TextStyle(
                fontSize: 13,
                fontWeight: pw.FontWeight.bold,
                color: PdfColor.fromHex('#9A5B00'),
              ),
            ),
            pw.Divider(),
            for (final ex in visibleExceptions)
              pw.Container(
                margin: const pw.EdgeInsets.only(bottom: 6),
                padding: const pw.EdgeInsets.all(8),
                decoration: pw.BoxDecoration(
                  color: PdfColor.fromHex('#FFF8E1'),
                  borderRadius: pw.BorderRadius.circular(6),
                ),
                child: pw.Column(
                  crossAxisAlignment: pw.CrossAxisAlignment.start,
                  children: [
                    pw.Text(
                      '${ex.changeType.arabicLabel}: ${ex.courseName} (${ex.courseCode}) — ${ex.eventDateLabel}',
                      style: pw.TextStyle(fontWeight: pw.FontWeight.bold),
                    ),
                    pw.Text(
                      '${ex.newStartTime} - ${ex.newEndTime}  •  ${ex.deliveryMode == ScheduleDeliveryMode.online ? ex.onlineMeetingUrl : ex.newRoom}',
                      style: const pw.TextStyle(fontSize: 9.5),
                    ),
                  ],
                ),
              ),
          ],
        ],
      ),
    );

    await file.writeAsBytes(await doc.save(), flush: true);
    return ExportedScheduleFile(
      fileName: fileName,
      file: file,
      locationLabel: 'AcademicPortal',
    );
  }

  static Future<void> shareExportedFile(
    ExportedScheduleFile exported, {
    required String shareTitle,
  }) async {
    await Share.shareXFiles(
      [XFile(exported.file.path)],
      subject: shareTitle,
      text: exported.fileName,
    );
  }
}

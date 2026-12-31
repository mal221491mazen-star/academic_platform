import '../../core/models/academic_enums.dart';
import '../../core/spreadsheet/import_security_hasher.dart';
import 'schedule_models.dart';

/// Pure-Dart RFC 5545 (.ics) calendar exporter mirroring Android `ScheduleCalendarExporter`.
class ScheduleCalendarExporter {
  static const int defaultWeeklyCount = 16;

  static String escapeIcsText(String raw) => raw
      .replaceAll('\\', '\\\\')
      .replaceAll('\r\n', '\\n')
      .replaceAll('\n', '\\n')
      .replaceAll('\r', '\\n')
      .replaceAll(',', '\\,')
      .replaceAll(';', '\\;');

  static (int, int)? parseHourMinute(String raw) {
    final normalized = ImportSecurityHasher.normalizeDigits(raw.trim())
        .replaceAll('ص', 'AM')
        .replaceAll('م', 'PM');
    final match = RegExp(
      r'(\d{1,2})\s*:\s*(\d{2})\s*(AM|PM)?',
      caseSensitive: false,
    ).firstMatch(normalized);
    if (match == null) return null;
    var hour = int.tryParse(match.group(1) ?? '');
    final minute = int.tryParse(match.group(2) ?? '');
    final amPm = (match.group(3) ?? '').toUpperCase();
    if (hour == null || minute == null || minute < 0 || minute > 59) {
      return null;
    }
    if (amPm == 'PM' && hour >= 1 && hour <= 11) hour += 12;
    if (amPm == 'AM' && hour == 12) hour = 0;
    if (hour < 0 || hour > 23) return null;
    return (hour, minute);
  }

  static String _formatLocal(DateTime dt) {
    String p2(int n) => n.toString().padLeft(2, '0');
    return '${dt.year.toString().padLeft(4, '0')}${p2(dt.month)}${p2(dt.day)}T${p2(dt.hour)}${p2(dt.minute)}00';
  }

  static String _formatUtc(DateTime dt) {
    final u = dt.toUtc();
    String p2(int n) => n.toString().padLeft(2, '0');
    return '${u.year.toString().padLeft(4, '0')}${p2(u.month)}${p2(u.day)}T${p2(u.hour)}${p2(u.minute)}${p2(u.second)}Z';
  }

  static DateTime _nextOccurrence(
    DateTime reference,
    WeekdayArabic targetDay,
    int hour,
    int minute,
  ) {
    var delta = targetDay.dartWeekday - reference.weekday;
    if (delta < 0) delta += 7;
    final day = reference.add(Duration(days: delta));
    return DateTime(day.year, day.month, day.day, hour, minute);
  }

  static String buildCalendarIcs({
    required List<CourseScheduleEntry> entries,
    required List<ScheduleException> exceptions,
    required String calendarName,
    DateTime? referenceTime,
    int weeklyRepeatCount = defaultWeeklyCount,
  }) {
    final ref = referenceTime ?? DateTime.now();
    final dtStamp = _formatUtc(ref);
    final lines = <String>[
      'BEGIN:VCALENDAR',
      'VERSION:2.0',
      'PRODID:-//Academic Department Portal//Schedule Exporter//AR',
      'CALSCALE:GREGORIAN',
      'METHOD:PUBLISH',
      'X-WR-CALNAME:${escapeIcsText(calendarName.trim().isEmpty ? 'جدول المحاضرات' : calendarName.trim())}',
    ];

    final sortedEntries = [...entries]
      ..sort((a, b) {
        final d = a.dayOfWeek.sortOrder.compareTo(b.dayOfWeek.sortOrder);
        if (d != 0) return d;
        final t = a.startTime.compareTo(b.startTime);
        return t != 0 ? t : a.courseCode.compareTo(b.courseCode);
      });

    for (final entry in sortedEntries) {
      final start = parseHourMinute(entry.startTime) ?? (8, 0);
      final end = parseHourMinute(entry.endTime) ??
          ((start.$1 + 1).clamp(0, 23), start.$2);
      final startDt = _nextOccurrence(ref, entry.dayOfWeek, start.$1, start.$2);
      var endDt = DateTime(
        startDt.year,
        startDt.month,
        startDt.day,
        end.$1,
        end.$2,
      );
      if (!endDt.isAfter(startDt)) {
        endDt = startDt.add(const Duration(hours: 1));
      }

      final summary = StringBuffer(entry.courseName);
      if (entry.courseCode.trim().isNotEmpty) {
        summary.write(' (${entry.courseCode})');
      }
      summary.write(' - ${entry.sessionType.arabicLabel}');

      final descParts = <String>[
        if (entry.instructorName.trim().isNotEmpty)
          'الأستاذ: ${entry.instructorName}',
        if (entry.academicTerm.trim().isNotEmpty)
          'الفصل: ${entry.academicTerm}',
        if (entry.notes.trim().isNotEmpty) 'ملاحظات: ${entry.notes}',
      ];

      final uidPart = entry.id.trim().isEmpty
          ? '${entry.courseCode}_${entry.dayOfWeek.raw}'
          : entry.id;

      lines
        ..add('BEGIN:VEVENT')
        ..add('UID:sched-$uidPart@academic-dept.local')
        ..add('DTSTAMP:$dtStamp')
        ..add('DTSTART:${_formatLocal(startDt)}')
        ..add('DTEND:${_formatLocal(endDt)}')
        ..add(
          'RRULE:FREQ=WEEKLY;COUNT=$weeklyRepeatCount;BYDAY=${entry.dayOfWeek.icsByDay}',
        )
        ..add('SUMMARY:${escapeIcsText(summary.toString())}');
      if (entry.room.trim().isNotEmpty) {
        lines.add('LOCATION:${escapeIcsText(entry.room)}');
      }
      if (descParts.isNotEmpty) {
        lines.add('DESCRIPTION:${escapeIcsText(descParts.join('\n'))}');
      }
      lines.add('END:VEVENT');
    }

    final visibleExceptions = exceptions
        .where(
          (e) =>
              e.status == ScheduleChangeStatus.published ||
              e.status == ScheduleChangeStatus.cancelled,
        )
        .toList()
      ..sort((a, b) => a.eventDateMillis.compareTo(b.eventDateMillis));

    for (final ex in visibleExceptions) {
      final origParts = ex.originalTimeRange.split('-');
      final start = parseHourMinute(ex.newStartTime) ??
          (origParts.isNotEmpty ? parseHourMinute(origParts.first) : null) ??
          (8, 0);
      final end = parseHourMinute(ex.newEndTime) ??
          (origParts.length > 1 ? parseHourMinute(origParts[1]) : null) ??
          ((start.$1 + 1).clamp(0, 23), start.$2);

      final baseDate = ex.eventDateMillis > 0
          ? DateTime.fromMillisecondsSinceEpoch(ex.eventDateMillis)
          : ref;
      final startDt = DateTime(
        baseDate.year,
        baseDate.month,
        baseDate.day,
        start.$1,
        start.$2,
      );
      var endDt = DateTime(
        baseDate.year,
        baseDate.month,
        baseDate.day,
        end.$1,
        end.$2,
      );
      if (!endDt.isAfter(startDt)) {
        endDt = startDt.add(const Duration(hours: 1));
      }

      final isCancelled = ex.changeType == ScheduleChangeType.cancellation ||
          ex.status == ScheduleChangeStatus.cancelled;
      final prefix = isCancelled ? '[ملغاة] ' : '[${ex.changeType.arabicLabel}] ';
      final summary = StringBuffer(prefix)..write(ex.courseName);
      if (ex.courseCode.trim().isNotEmpty) {
        summary.write(' (${ex.courseCode})');
      }

      final location = (ex.deliveryMode == ScheduleDeliveryMode.online &&
              ex.onlineMeetingUrl.trim().isNotEmpty)
          ? ex.onlineMeetingUrl.trim()
          : (ex.newRoom.trim().isNotEmpty
              ? ex.newRoom.trim()
              : ex.originalRoom.trim());

      final descParts = <String>[
        if (ex.instructorName.trim().isNotEmpty)
          'الأستاذ: ${ex.instructorName}',
        'نوع التغيير: ${ex.changeType.arabicLabel}',
        if (ex.deliveryMode == ScheduleDeliveryMode.online &&
            ex.onlineMeetingUrl.trim().isNotEmpty)
          'رابط المحاضرة: ${ex.onlineMeetingUrl.trim()}',
        if (ex.reason.trim().isNotEmpty) 'السبب: ${ex.reason}',
      ];

      final uidPart = ex.id.trim().isEmpty
          ? '${ex.courseCode}_${ex.eventDateMillis}'
          : ex.id;

      lines
        ..add('BEGIN:VEVENT')
        ..add('UID:exc-$uidPart@academic-dept.local')
        ..add('DTSTAMP:$dtStamp')
        ..add('DTSTART:${_formatLocal(startDt)}')
        ..add('DTEND:${_formatLocal(endDt)}')
        ..add('STATUS:${isCancelled ? 'CANCELLED' : 'CONFIRMED'}')
        ..add('SUMMARY:${escapeIcsText(summary.toString())}');
      if (location.isNotEmpty) {
        lines.add('LOCATION:${escapeIcsText(location)}');
      }
      if (ex.deliveryMode == ScheduleDeliveryMode.online &&
          ex.onlineMeetingUrl.toLowerCase().startsWith('http')) {
        lines.add('URL:${ex.onlineMeetingUrl.trim()}');
      }
      if (descParts.isNotEmpty) {
        lines.add('DESCRIPTION:${escapeIcsText(descParts.join('\n'))}');
      }
      lines.add('END:VEVENT');
    }

    lines.add('END:VCALENDAR');
    return '${lines.join('\r\n')}\r\n';
  }
}

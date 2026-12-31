import 'package:collection/collection.dart';

import '../../core/models/academic_catalog_models.dart';
import '../../core/models/academic_enums.dart';
import '../../core/models/user_profile.dart';
import '../../core/spreadsheet/spreadsheet_parser.dart';
import 'schedule_models.dart';

enum ScheduleImportRowStatus { valid, conflict, error }

class ScheduleConflict {
  const ScheduleConflict({required this.typeLabel, required this.message});
  final String typeLabel;
  final String message;
}

class AnalyzedScheduleRow {
  const AnalyzedScheduleRow({
    required this.rowNumber,
    required this.status,
    this.resolvedEntry,
    this.errorMessage = '',
    this.conflicts = const [],
  });

  final int rowNumber;
  final ScheduleImportRowStatus status;
  final CourseScheduleEntry? resolvedEntry;
  final String errorMessage;
  final List<ScheduleConflict> conflicts;
}

class ScheduleImportAnalysis {
  const ScheduleImportAnalysis({
    required this.rows,
    required this.missingRequiredColumns,
  });

  final List<AnalyzedScheduleRow> rows;
  final List<String> missingRequiredColumns;

  int get totalRows => rows.length;
  int get newCount =>
      rows.where((r) => r.status == ScheduleImportRowStatus.valid).length;
  int get conflictCount =>
      rows.where((r) => r.status == ScheduleImportRowStatus.conflict).length;
  int get errorCount =>
      rows.where((r) => r.status == ScheduleImportRowStatus.error).length;
}

class ScheduleImportAnalyzer {
  static ScheduleImportAnalysis analyze({
    required ParsedSpreadsheet spreadsheet,
    required UserProfile actor,
    required String authorizedDepartmentId,
    required List<Department> departments,
    required List<Major> majors,
    required List<StudyGroup> groups,
    required List<CourseScheduleEntry> existingSchedules,
  }) {
    int colIndex(List<String> aliases) {
      for (var i = 0; i < spreadsheet.headers.length; i++) {
        final h = spreadsheet.headers[i].trim().toLowerCase();
        for (final a in aliases) {
          if (h == a.toLowerCase() || h.contains(a.toLowerCase())) return i;
        }
      }
      return -1;
    }

    final idxCode = colIndex(['رمز المقرر', 'course_code', 'code']);
    final idxName = colIndex(['اسم المقرر', 'course_name']);
    final idxDept = colIndex(['القسم', 'department']);
    final idxMajor = colIndex(['التخصص', 'major']);
    final idxGroup = colIndex(['المجموعة', 'group']);
    final idxYear = colIndex(['السنة الدراسية', 'السنة', 'year']);
    final idxDay = colIndex(['اليوم', 'day']);
    final idxStart = colIndex(['وقت البداية', 'بداية', 'start']);
    final idxEnd = colIndex(['وقت النهاية', 'نهاية', 'end']);
    final idxInstructor = colIndex(['اسم المدرس', 'المدرس', 'instructor']);
    final idxRoom = colIndex(['القاعة', 'room']);
    final idxType = colIndex(['نوع الجلسة', 'النوع', 'session']);

    final missing = <String>[];
    if (idxCode < 0) missing.add('رمز المقرر');
    if (idxName < 0) missing.add('اسم المقرر');
    if (idxDay < 0) missing.add('اليوم');
    if (idxStart < 0) missing.add('وقت البداية');
    if (idxEnd < 0) missing.add('وقت النهاية');
    if (missing.isNotEmpty) {
      return ScheduleImportAnalysis(
        rows: const [],
        missingRequiredColumns: missing,
      );
    }

    String cell(ParsedSpreadsheetRow r, int i) =>
        (i >= 0 && i < r.cells.length) ? r.cells[i].trim() : '';

    final deptByIdOrCode = {
      for (final d in departments) d.id.toLowerCase(): d,
      for (final d in departments) d.code.toLowerCase(): d,
      for (final d in departments) d.nameAr.toLowerCase(): d,
    };

    final parsedEntries = <int, CourseScheduleEntry>{};
    final errors = <int, String>{};

    for (final row in spreadsheet.rows) {
      final code = cell(row, idxCode).toUpperCase();
      final name = cell(row, idxName);
      final deptRaw = cell(row, idxDept);
      final resolvedDept = deptRaw.isEmpty
          ? departments.firstWhere((d) => d.id == authorizedDepartmentId)
          : deptByIdOrCode[deptRaw.toLowerCase()];
      if (resolvedDept == null ||
          resolvedDept.id != authorizedDepartmentId ||
          !actor.canManageDepartmentContentIn(resolvedDept.id)) {
        errors[row.rowNumber] = 'القسم غير مطابق أو غير مصرح به.';
        continue;
      }

      final startStr = cell(row, idxStart);
      final endStr = cell(row, idxEnd);
      final startMin = ScheduleExceptionPolicy.parseMinutes(startStr);
      final endMin = ScheduleExceptionPolicy.parseMinutes(endStr);
      if (code.isEmpty ||
          name.isEmpty ||
          startMin == null ||
          endMin == null ||
          endMin <= startMin) {
        errors[row.rowNumber] = 'بيانات المقرر أو أوقات البداية والنهاية غير صالحة.';
        continue;
      }

      final year = AcademicYear.parseFlexible(cell(row, idxYear)) ??
          AcademicYear.all;
      final majorRaw = cell(row, idxMajor);
      final majorId = (majorRaw.isEmpty || majorRaw == 'مشترك')
          ? ''
          : (majors
                  .where(
                    (m) =>
                        m.departmentId == resolvedDept.id &&
                        (m.nameAr == majorRaw || m.id == majorRaw),
                  )
                  .map((m) => m.id)
                  .firstOrNull ??
              '');
      final groupRaw = cell(row, idxGroup);
      final groupId = (groupRaw.isEmpty || groupRaw == 'مشترك')
          ? ''
          : (groups
                  .where(
                    (g) =>
                        g.departmentId == resolvedDept.id &&
                        (g.code.toLowerCase() == groupRaw.toLowerCase() ||
                            g.nameAr == groupRaw ||
                            g.id == groupRaw),
                  )
                  .map((g) => g.id)
                  .firstOrNull ??
              '');

      parsedEntries[row.rowNumber] = CourseScheduleEntry(
        id: 'imp_${row.rowNumber}_$code',
        collegeId: resolvedDept.collegeId,
        departmentId: resolvedDept.id,
        majorId: majorId,
        groupId: groupId,
        academicYear: year,
        dayOfWeek: WeekdayArabic.fromArabicOrRaw(cell(row, idxDay)),
        startTime: startStr,
        endTime: endStr,
        courseCode: code,
        courseName: name,
        instructorName: cell(row, idxInstructor),
        room: cell(row, idxRoom),
        sessionType: SessionType.parseFlexible(cell(row, idxType)),
      );
    }

    bool overlaps(CourseScheduleEntry a, CourseScheduleEntry b) {
      if (a.dayOfWeek != b.dayOfWeek) return false;
      final aS = ScheduleExceptionPolicy.parseMinutes(a.startTime) ?? 0;
      final aE = ScheduleExceptionPolicy.parseMinutes(a.endTime) ?? 0;
      final bS = ScheduleExceptionPolicy.parseMinutes(b.startTime) ?? 0;
      final bE = ScheduleExceptionPolicy.parseMinutes(b.endTime) ?? 0;
      return aS < bE && bS < aE;
    }

    final results = <AnalyzedScheduleRow>[];
    for (final row in spreadsheet.rows) {
      final err = errors[row.rowNumber];
      if (err != null) {
        results.add(
          AnalyzedScheduleRow(
            rowNumber: row.rowNumber,
            status: ScheduleImportRowStatus.error,
            errorMessage: err,
          ),
        );
        continue;
      }
      final entry = parsedEntries[row.rowNumber]!;
      final conflicts = <ScheduleConflict>[];

      final peers = [
        ...existingSchedules,
        ...parsedEntries.entries
            .where((e) => e.key != row.rowNumber)
            .map((e) => e.value),
      ];
      for (final other in peers) {
        if (!overlaps(entry, other)) continue;
        if (entry.room.isNotEmpty &&
            entry.room.toLowerCase() == other.room.toLowerCase()) {
          conflicts.add(
            ScheduleConflict(
              typeLabel: 'تعارض قاعة',
              message: 'القاعة ${entry.room} محجوزة مع ${other.courseCode}',
            ),
          );
        }
        if (entry.instructorName.isNotEmpty &&
            entry.instructorName.toLowerCase() ==
                other.instructorName.toLowerCase()) {
          conflicts.add(
            ScheduleConflict(
              typeLabel: 'تعارض مدرس',
              message: 'المدرس ${entry.instructorName} مرتبط بـ ${other.courseCode}',
            ),
          );
        }
        final sameGroup = entry.groupId.isEmpty ||
            other.groupId.isEmpty ||
            entry.groupId == other.groupId;
        final sameYear = entry.academicYear == AcademicYear.all ||
            other.academicYear == AcademicYear.all ||
            entry.academicYear == other.academicYear;
        if (entry.departmentId == other.departmentId && sameGroup && sameYear) {
          conflicts.add(
            ScheduleConflict(
              typeLabel: 'تعارض مجموعة',
              message: 'تعارض موعد لنفس المجموعة والسنة مع ${other.courseCode}',
            ),
          );
        }
      }

      results.add(
        AnalyzedScheduleRow(
          rowNumber: row.rowNumber,
          status: conflicts.isEmpty
              ? ScheduleImportRowStatus.valid
              : ScheduleImportRowStatus.conflict,
          resolvedEntry: entry,
          conflicts: conflicts,
        ),
      );
    }

    return ScheduleImportAnalysis(
      rows: results,
      missingRequiredColumns: const [],
    );
  }
}

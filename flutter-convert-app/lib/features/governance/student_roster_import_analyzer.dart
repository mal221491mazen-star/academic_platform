import 'package:collection/collection.dart';

import '../../core/models/academic_catalog_models.dart';
import '../../core/models/academic_enums.dart';
import '../../core/models/roster_and_audit_models.dart';
import '../../core/models/user_profile.dart';
import '../../core/spreadsheet/import_security_hasher.dart';
import '../../core/spreadsheet/spreadsheet_parser.dart';

enum StudentImportRowStatus {
  newEntry,
  updateEntry,
  duplicateInFile,
  boundConflict,
  error,
}

class AnalyzedStudentRosterRow {
  const AnalyzedStudentRosterRow({
    required this.rowNumber,
    required this.status,
    this.resolvedEntry,
    this.activationTicketKey = '',
    this.message = '',
  });

  final int rowNumber;
  final StudentImportRowStatus status;
  final StudentRosterEntry? resolvedEntry;
  final String activationTicketKey;
  final String message;
}

class StudentImportAnalysis {
  const StudentImportAnalysis({
    required this.rows,
    required this.missingRequiredColumns,
  });

  final List<AnalyzedStudentRosterRow> rows;
  final List<String> missingRequiredColumns;

  int get totalRows => rows.length;
  int get newCount =>
      rows.where((r) => r.status == StudentImportRowStatus.newEntry).length;
  int get updateCount =>
      rows.where((r) => r.status == StudentImportRowStatus.updateEntry).length;
  int get skippedCount => rows
      .where(
        (r) =>
            r.status == StudentImportRowStatus.duplicateInFile ||
            r.status == StudentImportRowStatus.boundConflict,
      )
      .length;
  int get errorCount =>
      rows.where((r) => r.status == StudentImportRowStatus.error).length;
  int get committableCount => newCount + updateCount;
}

class StudentRosterImportAnalyzer {
  static StudentImportAnalysis analyze({
    required ParsedSpreadsheet spreadsheet,
    required UserProfile actor,
    required String authorizedDepartmentId,
    required List<Department> departments,
    required List<Major> majors,
    required List<StudyGroup> groups,
    required Map<String, StudentRosterEntry> existingRosterByNumber,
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

    final idxNum = colIndex(['الرقم الجامعي', 'student_number', 'id']);
    final idxName = colIndex(['الاسم الكامل', 'الاسم', 'full_name', 'name']);
    final idxDept = colIndex(['القسم', 'department']);
    final idxMajor = colIndex(['التخصص', 'major']);
    final idxGroup = colIndex(['المجموعة', 'group']);
    final idxYear = colIndex(['السنة الدراسية', 'السنة', 'year']);
    final idxEmail = colIndex(['البريد الجامعي', 'البريد', 'email']);
    final idxCode = colIndex(['رمز التفعيل', 'activation_code', 'code']);

    final missing = <String>[];
    if (idxNum < 0) missing.add('الرقم الجامعي');
    if (idxName < 0) missing.add('الاسم الكامل');
    if (missing.isNotEmpty) {
      return StudentImportAnalysis(
        rows: const [],
        missingRequiredColumns: missing,
      );
    }

    String cell(ParsedSpreadsheetRow r, int i) =>
        (i >= 0 && i < r.cells.length) ? r.cells[i].trim() : '';

    final deptByLookup = <String, Department>{};
    for (final d in departments) {
      deptByLookup[d.id.toLowerCase()] = d;
      deptByLookup[d.code.toLowerCase()] = d;
      deptByLookup[d.nameAr.toLowerCase()] = d;
    }

    final seenNumbers = <String>{};
    final analyzed = <AnalyzedStudentRosterRow>[];

    for (final row in spreadsheet.rows) {
      final studentNum =
          ImportSecurityHasher.normalizeStudentNumber(cell(row, idxNum));
      final fullName = cell(row, idxName);

      if (studentNum.length < 4 || fullName.length < 3) {
        analyzed.add(
          AnalyzedStudentRosterRow(
            rowNumber: row.rowNumber,
            status: StudentImportRowStatus.error,
            message: 'الرقم الجامعي أو الاسم الكامل غير صالح.',
          ),
        );
        continue;
      }

      if (!seenNumbers.add(studentNum)) {
        analyzed.add(
          AnalyzedStudentRosterRow(
            rowNumber: row.rowNumber,
            status: StudentImportRowStatus.duplicateInFile,
            message: 'الرقم الجامعي $studentNum مكرر داخل نفس الملف.',
          ),
        );
        continue;
      }

      final deptRaw = cell(row, idxDept);
      final resolvedDept = deptRaw.isEmpty
          ? departments.where((d) => d.id == authorizedDepartmentId).firstOrNull
          : deptByLookup[deptRaw.toLowerCase()];

      if (resolvedDept == null ||
          resolvedDept.id != authorizedDepartmentId ||
          !actor.canApproveStudentsIn(resolvedDept.id)) {
        analyzed.add(
          AnalyzedStudentRosterRow(
            rowNumber: row.rowNumber,
            status: StudentImportRowStatus.error,
            message: 'القسم غير مطابق للقسم المصرح به أو غير معروف.',
          ),
        );
        continue;
      }

      final existing = existingRosterByNumber[studentNum];
      if (existing != null &&
          existing.boundUid.isNotEmpty &&
          existing.departmentId != resolvedDept.id) {
        analyzed.add(
          AnalyzedStudentRosterRow(
            rowNumber: row.rowNumber,
            status: StudentImportRowStatus.boundConflict,
            message:
                'الرقم $studentNum مرتبط مسبقًا بحساب طالب في قسم آخر (${existing.departmentId}).',
          ),
        );
        continue;
      }

      final year = AcademicYear.parseFlexible(cell(row, idxYear)) ??
          AcademicYear.year1;
      final majorRaw = cell(row, idxMajor);
      final resolvedMajorId = majorRaw.isEmpty
          ? (majors
                  .where((m) => m.departmentId == resolvedDept.id)
                  .map((m) => m.id)
                  .firstOrNull ??
              '')
          : (majors
                  .where(
                    (m) =>
                        m.departmentId == resolvedDept.id &&
                        (m.nameAr == majorRaw ||
                            m.id.toLowerCase() == majorRaw.toLowerCase()),
                  )
                  .map((m) => m.id)
                  .firstOrNull ??
              '');

      final groupRaw = cell(row, idxGroup);
      final resolvedGroupId = groupRaw.isEmpty
          ? ''
          : (groups
                  .where(
                    (g) =>
                        g.departmentId == resolvedDept.id &&
                        (g.code.toLowerCase() == groupRaw.toLowerCase() ||
                            g.nameAr == groupRaw ||
                            g.id.toLowerCase() == groupRaw.toLowerCase()),
                  )
                  .map((g) => g.id)
                  .firstOrNull ??
              '');

      final rawCode = cell(row, idxCode);
      final codeSha = ImportSecurityHasher.hashActivationCode(rawCode);
      final ticketKey = rawCode.isEmpty
          ? ''
          : ImportSecurityHasher.buildActivationTicketKey(studentNum, rawCode);

      final entry = StudentRosterEntry(
        studentNumber: studentNum,
        fullName: fullName,
        collegeId: resolvedDept.collegeId,
        departmentId: resolvedDept.id,
        majorId: resolvedMajorId,
        groupId: resolvedGroupId,
        academicYear: year,
        universityEmail: cell(row, idxEmail).toLowerCase(),
        activationCodeSha256: codeSha,
        boundUid: existing?.boundUid ?? '',
        verificationMethod: existing?.verificationMethod ??
            StudentVerificationMethod.none,
        active: true,
      );

      analyzed.add(
        AnalyzedStudentRosterRow(
          rowNumber: row.rowNumber,
          status: existing == null
              ? StudentImportRowStatus.newEntry
              : StudentImportRowStatus.updateEntry,
          resolvedEntry: entry,
          activationTicketKey: ticketKey,
          message: existing == null ? 'سجل جديد جاهز للاستيراد' : 'تحديث سجل قائم',
        ),
      );
    }

    return StudentImportAnalysis(
      rows: analyzed,
      missingRequiredColumns: const [],
    );
  }
}

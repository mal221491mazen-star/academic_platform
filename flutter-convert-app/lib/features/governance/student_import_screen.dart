import 'dart:io';

import 'package:file_picker/file_picker.dart';
import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';

import '../../core/models/academic_catalog_models.dart';
import '../../core/models/roster_and_audit_models.dart';
import '../../core/models/user_profile.dart';
import '../../core/spreadsheet/spreadsheet_parser.dart';
import '../../core/ui/shared_widgets.dart';
import 'governance_service.dart';
import 'student_roster_import_analyzer.dart';

class StudentImportScreen extends ConsumerStatefulWidget {
  const StudentImportScreen({
    super.key,
    required this.actor,
    required this.departmentId,
    required this.departments,
    required this.majors,
    required this.groups,
    required this.existingRoster,
  });

  final UserProfile actor;
  final String departmentId;
  final List<Department> departments;
  final List<Major> majors;
  final List<StudyGroup> groups;
  final List<StudentRosterEntry> existingRoster;

  @override
  ConsumerState<StudentImportScreen> createState() =>
      _StudentImportScreenState();
}

class _StudentImportScreenState extends ConsumerState<StudentImportScreen> {
  String? _fileName;
  StudentImportAnalysis? _analysis;
  String? _error;
  bool _committing = false;

  Future<void> _pickFile() async {
    setState(() => _error = null);
    final res = await FilePicker.platform.pickFiles(
      type: FileType.custom,
      allowedExtensions: const ['xlsx', 'csv'],
      withData: true,
    );
    if (res == null || res.files.isEmpty) return;

    final f = res.files.first;
    final bytes = f.bytes ??
        (f.path != null ? await File(f.path!).readAsBytes() : null);
    if (bytes == null) {
      setState(() => _error = 'تعذر قراءة محتوى الملف المختار.');
      return;
    }

    try {
      final parsed = SpreadsheetParser.parse(f.name, bytes);
      final byNum = {
        for (final r in widget.existingRoster) r.studentNumber: r,
      };
      final analysis = StudentRosterImportAnalyzer.analyze(
        spreadsheet: parsed,
        actor: widget.actor,
        authorizedDepartmentId: widget.departmentId,
        departments: widget.departments,
        majors: widget.majors,
        groups: widget.groups,
        existingRosterByNumber: byNum,
      );
      setState(() {
        _fileName = f.name;
        _analysis = analysis;
      });
    } catch (e) {
      setState(() => _error = e.toString());
    }
  }

  Future<void> _commit() async {
    final analysis = _analysis;
    if (analysis == null || analysis.committableCount == 0) return;
    setState(() => _committing = true);
    try {
      final count =
          await ref.read(governanceServiceProvider).commitStudentRosterImport(
                actor: widget.actor,
                departmentId: widget.departmentId,
                fileName: _fileName ?? 'roster.xlsx',
                analysis: analysis,
              );
      if (!mounted) return;
      ScaffoldMessenger.of(context).showSnackBar(
        SnackBar(content: Text('تم اعتماد وحفظ $count سجل طالب في الكشف الرسمي.')),
      );
      Navigator.of(context).pop();
    } catch (e) {
      if (mounted) setState(() => _error = 'تعذر حفظ الكشف: $e');
    } finally {
      if (mounted) setState(() => _committing = false);
    }
  }

  @override
  Widget build(BuildContext context) {
    final scheme = Theme.of(context).colorScheme;
    final analysis = _analysis;

    return Scaffold(
      appBar: AppBar(title: const Text('استيراد كشف الطلبة (Excel / CSV)')),
      body: ListView(
        padding: const EdgeInsets.all(16),
        children: [
          Card(
            child: Padding(
              padding: const EdgeInsets.all(14),
              child: Column(
                crossAxisAlignment: CrossAxisAlignment.start,
                children: [
                  Text(
                    'الأعمدة المطلوبة في كشف القسم:',
                    style: Theme.of(context)
                        .textTheme
                        .titleSmall
                        ?.copyWith(fontWeight: FontWeight.bold),
                  ),
                  const SizedBox(height: 6),
                  const Text(
                    'الرقم الجامعي، الاسم الكامل (واختيارياً: القسم، التخصص، المجموعة، السنة الدراسية، البريد الجامعي، رمز التفعيل). يتم تشفير رموز التفعيل تلقائياً بـ SHA-256.',
                  ),
                  const SizedBox(height: 12),
                  FilledButton.icon(
                    key: const ValueKey<String>('roster_import_pick_button'),
                    onPressed: _committing ? null : _pickFile,
                    icon: const Icon(Icons.upload_file_rounded),
                    label: Text(
                      _fileName == null
                          ? 'اختيار ملف .xlsx أو .csv'
                          : 'تغيير الملف ($_fileName)',
                    ),
                  ),
                ],
              ),
            ),
          ),
          if (_error != null) ...[
            const SizedBox(height: 12),
            Card(
              color: scheme.errorContainer,
              child: Padding(
                padding: const EdgeInsets.all(12),
                child: Text(
                  _error!,
                  style: TextStyle(color: scheme.onErrorContainer),
                ),
              ),
            ),
          ],
          if (analysis != null) ...[
            const SizedBox(height: 14),
            if (analysis.missingRequiredColumns.isNotEmpty)
              Card(
                color: scheme.errorContainer,
                child: Padding(
                  padding: const EdgeInsets.all(12),
                  child: Text(
                    'أعمدة مطلوبة مفقودة: ${analysis.missingRequiredColumns.join('، ')}',
                    style: TextStyle(color: scheme.onErrorContainer),
                  ),
                ),
              )
            else ...[
              Wrap(
                spacing: 8,
                runSpacing: 8,
                children: [
                  StatusChip(
                    label: 'جديد: ${analysis.newCount}',
                    backgroundColor: scheme.primaryContainer,
                    foregroundColor: scheme.onPrimaryContainer,
                  ),
                  StatusChip(
                    label: 'تحديث: ${analysis.updateCount}',
                    backgroundColor: scheme.secondaryContainer,
                    foregroundColor: scheme.onSecondaryContainer,
                  ),
                  StatusChip(
                    label: 'متجاوز: ${analysis.skippedCount}',
                    backgroundColor: scheme.tertiaryContainer,
                    foregroundColor: scheme.onTertiaryContainer,
                  ),
                  StatusChip(
                    label: 'أخطاء: ${analysis.errorCount}',
                    backgroundColor: scheme.errorContainer,
                    foregroundColor: scheme.onErrorContainer,
                  ),
                ],
              ),
              const SizedBox(height: 12),
              FilledButton.icon(
                key: const ValueKey<String>('roster_import_commit_button'),
                onPressed: _committing || analysis.committableCount == 0
                    ? null
                    : _commit,
                icon: _committing
                    ? const SizedBox(
                        width: 18,
                        height: 18,
                        child: CircularProgressIndicator(strokeWidth: 2),
                      )
                    : const Icon(Icons.cloud_upload_rounded),
                label: Text(
                  'اعتماد وحفظ السجلات الصالحة (${analysis.committableCount})',
                ),
              ),
              const SizedBox(height: 12),
              for (final row in analysis.rows)
                Card(
                  margin: const EdgeInsets.only(bottom: 8),
                  child: ListTile(
                    title: Text(
                      row.resolvedEntry != null
                          ? 'صف ${row.rowNumber}: ${row.resolvedEntry!.fullName} (${row.resolvedEntry!.studentNumber})'
                          : 'صف ${row.rowNumber}',
                    ),
                    subtitle: Text(row.message),
                    trailing: Icon(
                      row.status == StudentImportRowStatus.newEntry ||
                              row.status == StudentImportRowStatus.updateEntry
                          ? Icons.check_circle_rounded
                          : row.status == StudentImportRowStatus.error
                              ? Icons.error_outline_rounded
                              : Icons.warning_amber_rounded,
                      color: row.status == StudentImportRowStatus.newEntry ||
                              row.status == StudentImportRowStatus.updateEntry
                          ? scheme.primary
                          : row.status == StudentImportRowStatus.error
                              ? scheme.error
                              : scheme.tertiary,
                    ),
                  ),
                ),
            ],
          ],
        ],
      ),
    );
  }
}

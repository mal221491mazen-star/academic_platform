import 'dart:io';

import 'package:file_picker/file_picker.dart';
import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';

import '../../core/models/academic_catalog_models.dart';
import '../../core/models/user_profile.dart';
import '../../core/spreadsheet/spreadsheet_parser.dart';
import '../../core/ui/shared_widgets.dart';
import 'schedule_import_analyzer.dart';
import 'schedule_models.dart';
import 'schedule_service.dart';

class ScheduleImportScreen extends ConsumerStatefulWidget {
  const ScheduleImportScreen({
    super.key,
    required this.actor,
    required this.departmentId,
    required this.departments,
    required this.majors,
    required this.groups,
    required this.existingSchedules,
  });

  final UserProfile actor;
  final String departmentId;
  final List<Department> departments;
  final List<Major> majors;
  final List<StudyGroup> groups;
  final List<CourseScheduleEntry> existingSchedules;

  @override
  ConsumerState<ScheduleImportScreen> createState() =>
      _ScheduleImportScreenState();
}

class _ScheduleImportScreenState extends ConsumerState<ScheduleImportScreen> {
  String? _fileName;
  ScheduleImportAnalysis? _analysis;
  String? _error;
  bool _committing = false;

  Future<void> _pickFile() async {
    setState(() => _error = null);
    final result = await FilePicker.platform.pickFiles(
      type: FileType.custom,
      allowedExtensions: const ['xlsx', 'csv'],
      withData: true,
    );
    if (result == null || result.files.isEmpty) return;

    final file = result.files.first;
    final bytes = file.bytes ??
        (file.path != null ? await File(file.path!).readAsBytes() : null);
    if (bytes == null) {
      setState(() => _error = 'تعذر قراءة محتوى الملف المختار.');
      return;
    }

    try {
      final parsed = SpreadsheetParser.parse(file.name, bytes);
      final analysis = ScheduleImportAnalyzer.analyze(
        spreadsheet: parsed,
        actor: widget.actor,
        authorizedDepartmentId: widget.departmentId,
        departments: widget.departments,
        majors: widget.majors,
        groups: widget.groups,
        existingSchedules: widget.existingSchedules,
      );
      setState(() {
        _fileName = file.name;
        _analysis = analysis;
      });
    } catch (e) {
      setState(() => _error = e.toString());
    }
  }

  Future<void> _commitValidRows() async {
    final analysis = _analysis;
    if (analysis == null) return;
    final validRows = analysis.rows
        .where(
          (r) =>
              r.status == ScheduleImportRowStatus.valid &&
              r.resolvedEntry != null,
        )
        .toList();
    if (validRows.isEmpty) return;

    setState(() => _committing = true);
    var savedCount = 0;
    try {
      final service = ref.read(scheduleServiceProvider);
      for (final row in validRows) {
        await service.saveScheduleEntry(
          actor: widget.actor,
          entry: row.resolvedEntry!,
        );
        savedCount++;
      }
      if (!mounted) return;
      ScaffoldMessenger.of(context).showSnackBar(
        SnackBar(content: Text('تم استيراد $savedCount محاضرة بنجاح.')),
      );
      Navigator.of(context).pop();
    } catch (e) {
      if (mounted) {
        setState(() => _error = 'تعذر حفظ بعض الصفوف ($savedCount حُفظت): $e');
      }
    } finally {
      if (mounted) setState(() => _committing = false);
    }
  }

  @override
  Widget build(BuildContext context) {
    final scheme = Theme.of(context).colorScheme;
    final analysis = _analysis;

    return Scaffold(
      appBar: AppBar(title: const Text('استيراد جدول المحاضرات (Excel / CSV)')),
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
                    'الأعمدة المطلوبة في الملف:',
                    style: Theme.of(context)
                        .textTheme
                        .titleSmall
                        ?.copyWith(fontWeight: FontWeight.bold),
                  ),
                  const SizedBox(height: 6),
                  const Text(
                    'رمز المقرر، اسم المقرر، اليوم، وقت البداية، وقت النهاية (واختيارياً: القاعة، المدرس، السنة، التخصص، المجموعة، نوع الجلسة).',
                  ),
                  const SizedBox(height: 12),
                  FilledButton.icon(
                    key: const ValueKey<String>('schedule_import_pick_button'),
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
                    label: 'إجمالي: ${analysis.totalRows}',
                    backgroundColor: scheme.surfaceContainerHighest,
                    foregroundColor: scheme.onSurface,
                  ),
                  StatusChip(
                    label: 'صالح: ${analysis.newCount}',
                    backgroundColor: scheme.primaryContainer,
                    foregroundColor: scheme.onPrimaryContainer,
                  ),
                  StatusChip(
                    label: 'تعارض: ${analysis.conflictCount}',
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
                key: const ValueKey<String>('schedule_import_commit_button'),
                onPressed: _committing || analysis.newCount == 0
                    ? null
                    : _commitValidRows,
                icon: _committing
                    ? const SizedBox(
                        width: 18,
                        height: 18,
                        child: CircularProgressIndicator(strokeWidth: 2),
                      )
                    : const Icon(Icons.check_circle_outline_rounded),
                label: Text('اعتماد وحفظ الصفوف الصالحة (${analysis.newCount})'),
              ),
              const SizedBox(height: 12),
              for (final row in analysis.rows)
                Card(
                  margin: const EdgeInsets.only(bottom: 8),
                  child: ListTile(
                    title: Text(
                      row.resolvedEntry != null
                          ? 'صف ${row.rowNumber}: ${row.resolvedEntry!.courseCode} — ${row.resolvedEntry!.courseName}'
                          : 'صف ${row.rowNumber}: خطأ في البيانات',
                    ),
                    subtitle: Text(
                      row.status == ScheduleImportRowStatus.valid
                          ? '${row.resolvedEntry!.dayOfWeek.arabicLabel} • ${row.resolvedEntry!.startTime}-${row.resolvedEntry!.endTime} • ${row.resolvedEntry!.room}'
                          : row.status == ScheduleImportRowStatus.conflict
                              ? row.conflicts
                                  .map((c) => '${c.typeLabel}: ${c.message}')
                                  .join('\n')
                              : row.errorMessage,
                    ),
                    trailing: Icon(
                      row.status == ScheduleImportRowStatus.valid
                          ? Icons.check_circle_rounded
                          : row.status == ScheduleImportRowStatus.conflict
                              ? Icons.warning_amber_rounded
                              : Icons.error_outline_rounded,
                      color: row.status == ScheduleImportRowStatus.valid
                          ? scheme.primary
                          : row.status == ScheduleImportRowStatus.conflict
                              ? scheme.tertiary
                              : scheme.error,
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

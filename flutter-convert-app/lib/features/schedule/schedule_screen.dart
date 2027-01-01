import 'package:collection/collection.dart';
import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:intl/intl.dart';
import 'package:url_launcher/url_launcher.dart';

import '../../core/l10n/app_strings.dart';
import '../../core/models/academic_catalog_models.dart';
import '../../core/models/academic_enums.dart';
import '../../core/models/user_profile.dart';
import '../../core/theme/app_colors.dart';
import '../../core/ui/shared_widgets.dart';
import 'schedule_export_service.dart';
import 'schedule_import_screen.dart';
import 'schedule_models.dart';
import 'schedule_service.dart';

enum _ScheduleViewMode { cards, table, matrix }

class ScheduleScreen extends ConsumerStatefulWidget {
  const ScheduleScreen({
    super.key,
    required this.profile,
    required this.activeDepartmentId,
    required this.schedules,
    required this.exceptions,
    required this.departments,
    required this.majors,
    required this.groups,
  });

  final UserProfile profile;
  final String activeDepartmentId;
  final List<CourseScheduleEntry> schedules;
  final List<ScheduleException> exceptions;
  final List<Department> departments;
  final List<Major> majors;
  final List<StudyGroup> groups;

  @override
  ConsumerState<ScheduleScreen> createState() => _ScheduleScreenState();
}

class _ScheduleScreenState extends ConsumerState<ScheduleScreen> {
  _ScheduleViewMode _viewMode = _ScheduleViewMode.table;
  WeekdayArabic? _selectedDay;
  AcademicYear _selectedYear = AcademicYear.all;
  String _selectedMajorId = '';
  String _selectedGroupId = '';
  String _searchQuery = '';
  bool _myScheduleOnly = true;
  bool _showFiltersPanel = false;
  bool _exporting = false;

  bool get _canViewManagementScope =>
      widget.profile.isStaff || widget.profile.isFacultyMember;

  bool get _canManageDepartment =>
      widget.profile.canManageDepartment(widget.activeDepartmentId);

  bool get _canManageAnyCourse =>
      widget.profile.canCreateAnyCourseContent(widget.activeDepartmentId);

  @override
  void initState() {
    super.initState();
    _myScheduleOnly = !_canViewManagementScope;
    if (!_canViewManagementScope) {
      _selectedYear = widget.profile.academicYear;
      _selectedMajorId = widget.profile.majorId;
      _selectedGroupId = widget.profile.groupId;
    }
  }

  List<CourseScheduleEntry> get _filteredByCriteria {
    final q = _searchQuery.trim().toLowerCase();
    return widget.schedules.where((entry) {
      if (widget.activeDepartmentId.isNotEmpty &&
          entry.departmentId != widget.activeDepartmentId) {
        return false;
      }
      if (!_canViewManagementScope && _myScheduleOnly) {
        if (entry.majorId.isNotEmpty &&
            widget.profile.majorId.isNotEmpty &&
            entry.majorId != widget.profile.majorId) {
          return false;
        }
        if (entry.groupId.isNotEmpty &&
            widget.profile.groupId.isNotEmpty &&
            entry.groupId != widget.profile.groupId) {
          return false;
        }
        if (entry.academicYear != AcademicYear.all &&
            widget.profile.academicYear != AcademicYear.all &&
            entry.academicYear != widget.profile.academicYear) {
          return false;
        }
      } else {
        if (_selectedYear != AcademicYear.all &&
            entry.academicYear != AcademicYear.all &&
            entry.academicYear != _selectedYear) {
          return false;
        }
        if (_selectedMajorId.isNotEmpty &&
            entry.majorId.isNotEmpty &&
            entry.majorId != _selectedMajorId) {
          return false;
        }
        if (_selectedGroupId.isNotEmpty &&
            entry.groupId.isNotEmpty &&
            entry.groupId != _selectedGroupId) {
          return false;
        }
      }
      if (q.isNotEmpty) {
        final ok = entry.courseName.toLowerCase().contains(q) ||
            entry.courseCode.toLowerCase().contains(q) ||
            entry.instructorName.toLowerCase().contains(q) ||
            entry.room.toLowerCase().contains(q) ||
            entry.dayOfWeek.arabicLabel.contains(q);
        if (!ok) return false;
      }
      return true;
    }).toList()
      ..sort((a, b) {
        final dayCmp = a.dayOfWeek.sortOrder.compareTo(b.dayOfWeek.sortOrder);
        return dayCmp != 0 ? dayCmp : a.startTime.compareTo(b.startTime);
      });
  }

  List<CourseScheduleEntry> get _filteredSchedules {
    final base = _filteredByCriteria;
    if (_selectedDay == null) return base;
    return base.where((e) => e.dayOfWeek == _selectedDay).toList();
  }

  List<ScheduleException> get _filteredExceptions {
    return widget.exceptions.where((ex) {
      if (widget.activeDepartmentId.isNotEmpty &&
          ex.departmentId != widget.activeDepartmentId) {
        return false;
      }
      if (!_canViewManagementScope &&
          ex.status != ScheduleChangeStatus.published) {
        return false;
      }
      return true;
    }).toList()
      ..sort((a, b) => a.eventDateMillis.compareTo(b.eventDateMillis));
  }

  Future<void> _exportPdf() async {
    final visible = _filteredSchedules;
    if (visible.isEmpty) {
      _showSnack(AppStrings.scheduleExportEmpty);
      return;
    }
    setState(() => _exporting = true);
    try {
      final deptName = widget.departments
              .where((d) => d.id == widget.activeDepartmentId)
              .map((d) => d.nameAr)
              .firstOrNull ??
          AppStrings.appName;
      final exported = await ScheduleExportService.exportSchedulePdf(
        title: 'جدول المحاضرات الأسبوعي — $deptName',
        subtitle: widget.profile.displayName,
        entries: visible,
        exceptions: _filteredExceptions,
      );
      if (!mounted) return;
      _showSnack(
        AppStrings.scheduleExportPdfSuccess(
          exported.fileName,
          exported.locationLabel,
        ),
        actionLabel: 'مشاركة',
        onAction: () => ScheduleExportService.shareExportedFile(
          exported,
          shareTitle: AppStrings.scheduleExportShareTitle,
        ),
      );
    } catch (_) {
      if (mounted) _showSnack(AppStrings.scheduleExportPdfError);
    } finally {
      if (mounted) setState(() => _exporting = false);
    }
  }

  Future<void> _exportIcs() async {
    final visible = _filteredSchedules;
    if (visible.isEmpty) {
      _showSnack(AppStrings.scheduleExportEmpty);
      return;
    }
    setState(() => _exporting = true);
    try {
      final deptName = widget.departments
              .where((d) => d.id == widget.activeDepartmentId)
              .map((d) => d.nameAr)
              .firstOrNull ??
          AppStrings.appName;
      final exported = await ScheduleExportService.exportScheduleIcs(
        title: 'جدول المحاضرات — $deptName',
        entries: visible,
        exceptions: _filteredExceptions,
      );
      if (!mounted) return;
      _showSnack(
        AppStrings.scheduleExportIcsSuccess(
          exported.fileName,
          exported.locationLabel,
        ),
        actionLabel: 'مشاركة',
        onAction: () => ScheduleExportService.shareExportedFile(
          exported,
          shareTitle: AppStrings.scheduleExportShareTitle,
        ),
      );
    } catch (_) {
      if (mounted) _showSnack(AppStrings.scheduleExportIcsError);
    } finally {
      if (mounted) setState(() => _exporting = false);
    }
  }

  void _showSnack(
    String msg, {
    String? actionLabel,
    VoidCallback? onAction,
  }) {
    ScaffoldMessenger.of(context).showSnackBar(
      SnackBar(
        content: Text(msg),
        action: actionLabel != null && onAction != null
            ? SnackBarAction(label: actionLabel, onPressed: onAction)
            : null,
      ),
    );
  }

  @override
  Widget build(BuildContext context) {
    final allMatched = _filteredByCriteria;
    final visible = _filteredSchedules;
    final exceptions = _filteredExceptions;
    final scheme = Theme.of(context).colorScheme;
    final todayDay = WeekdayArabic.todayOrSaturday();
    final deptName = widget.departments
            .firstWhereOrNull((d) => d.id == widget.activeDepartmentId)
            ?.nameAr ??
        'القسم الأكاديمي';
    final todayCount = allMatched.where((e) => e.dayOfWeek == todayDay).length;
    final deptMajors = widget.majors
        .where((m) => m.departmentId == widget.activeDepartmentId)
        .toList();
    final deptGroups = widget.groups
        .where((g) => g.departmentId == widget.activeDepartmentId)
        .toList();
    final hasCustomFilters = _searchQuery.trim().isNotEmpty ||
        _selectedYear != AcademicYear.all ||
        _selectedMajorId.isNotEmpty ||
        _selectedGroupId.isNotEmpty ||
        _selectedDay != null;

    return Align(
      alignment: Alignment.topCenter,
      child: ConstrainedBox(
        constraints: const BoxConstraints(maxWidth: 820),
        child: RefreshIndicator(
          onRefresh: () async {},
          child: ListView(
            padding: const EdgeInsets.fromLTRB(16, 12, 16, 96),
            children: [
              // Teal Gradient Summary Header matching Kotlin ScheduleSummaryHeaderCard
              Container(
                decoration: BoxDecoration(
                  borderRadius: BorderRadius.circular(22),
                  gradient: LinearGradient(
                    colors: AppColors.heroGradient(Theme.of(context).brightness),
                    begin: AlignmentDirectional.centerStart,
                    end: AlignmentDirectional.centerEnd,
                  ),
                ),
                padding: const EdgeInsets.all(18),
                child: Column(
                  crossAxisAlignment: CrossAxisAlignment.stretch,
                  children: [
                    Row(
                      children: [
                        Expanded(
                          child: Column(
                            crossAxisAlignment: CrossAxisAlignment.start,
                            children: [
                              Text(
                                'جدول المحاضرات الأسبوعي',
                                style: Theme.of(context)
                                    .textTheme
                                    .titleLarge
                                    ?.copyWith(
                                      color: Colors.white,
                                      fontWeight: FontWeight.w700,
                                    ),
                              ),
                              const SizedBox(height: 2),
                              Text(
                                '$deptName • ${allMatched.length} حصة دراسية',
                                style: Theme.of(context)
                                    .textTheme
                                    .bodySmall
                                    ?.copyWith(
                                      color:
                                          Colors.white.withValues(alpha: 0.9),
                                    ),
                              ),
                            ],
                          ),
                        ),
                        Material(
                          color: scheme.secondary,
                          borderRadius: BorderRadius.circular(14),
                          child: InkWell(
                            onTap: () => setState(
                              () => _selectedDay =
                                  _selectedDay == todayDay ? null : todayDay,
                            ),
                            borderRadius: BorderRadius.circular(14),
                            child: Padding(
                              padding: const EdgeInsets.symmetric(
                                horizontal: 12,
                                vertical: 6,
                              ),
                              child: Column(
                                children: [
                                  Text(
                                    'اليوم (${todayDay.arabicLabel})',
                                    style: Theme.of(context)
                                        .textTheme
                                        .labelSmall
                                        ?.copyWith(color: scheme.onSecondary),
                                  ),
                                  Text(
                                    '$todayCount حصص',
                                    style: Theme.of(context)
                                        .textTheme
                                        .labelLarge
                                        ?.copyWith(
                                          color: scheme.onSecondary,
                                          fontWeight: FontWeight.w700,
                                        ),
                                  ),
                                ],
                              ),
                            ),
                          ),
                        ),
                      ],
                    ),
                    if (!_canViewManagementScope) ...[
                      const SizedBox(height: 12),
                      Wrap(
                        spacing: 8,
                        children: [
                          _ScheduleHeroPill(
                            label: 'جدولي المخصص',
                            selected: _myScheduleOnly,
                            onTap: () => setState(() {
                              _myScheduleOnly = true;
                              _selectedYear = widget.profile.academicYear;
                              _selectedMajorId = widget.profile.majorId;
                              _selectedGroupId = widget.profile.groupId;
                            }),
                          ),
                          _ScheduleHeroPill(
                            label: 'كل جدول القسم',
                            selected: !_myScheduleOnly,
                            onTap: () => setState(() {
                              _myScheduleOnly = false;
                              _selectedYear = AcademicYear.all;
                              _selectedMajorId = '';
                              _selectedGroupId = '';
                            }),
                          ),
                        ],
                      ),
                    ],
                  ],
                ),
              ),
              const SizedBox(height: 12),

              // Pill Search Bar matching Kotlin
              FlutterPillSearchBar(
                query: _searchQuery,
                onQueryChange: (v) => setState(() => _searchQuery = v),
                placeholderText: 'ابحث باسم المادة، الرمز، القاعة، أو المحاضر...',
                resultCountLabel:
                    _searchQuery.trim().isNotEmpty ? '${visible.length}' : null,
                testKey: 'schedule_search_input',
              ),
              const SizedBox(height: 10),

              // Expandable Year / Major / Group Filter Card
              Card(
                child: Padding(
                  padding:
                      const EdgeInsets.symmetric(horizontal: 14, vertical: 10),
                  child: Column(
                    children: [
                      InkWell(
                        onTap: () => setState(
                          () => _showFiltersPanel = !_showFiltersPanel,
                        ),
                        borderRadius: BorderRadius.circular(10),
                        child: Padding(
                          padding: const EdgeInsets.symmetric(vertical: 4),
                          child: Row(
                            children: [
                              Icon(
                                Icons.filter_list_rounded,
                                size: 20,
                                color: scheme.primary,
                              ),
                              const SizedBox(width: 8),
                              Expanded(
                                child: Text(
                                  'تصفية حسب السنة والتخصص والمجموعة',
                                  style: Theme.of(context).textTheme.titleSmall,
                                ),
                              ),
                              if (hasCustomFilters)
                                TextButton.icon(
                                  onPressed: () => setState(() {
                                    _myScheduleOnly = false;
                                    _searchQuery = '';
                                    _selectedYear = AcademicYear.all;
                                    _selectedMajorId = '';
                                    _selectedGroupId = '';
                                    _selectedDay = null;
                                  }),
                                  icon: const Icon(Icons.clear_rounded, size: 16),
                                  label: const Text('مسح'),
                                ),
                              Icon(
                                _showFiltersPanel
                                    ? Icons.expand_less_rounded
                                    : Icons.expand_more_rounded,
                                color: scheme.onSurfaceVariant,
                              ),
                            ],
                          ),
                        ),
                      ),
                      if (_showFiltersPanel) ...[
                        const SizedBox(height: 8),
                        SingleChildScrollView(
                          scrollDirection: Axis.horizontal,
                          child: Row(
                            children: AcademicYear.values
                                .map(
                                  (y) => Padding(
                                    padding:
                                        const EdgeInsetsDirectional.only(end: 8),
                                    child: FilterChip(
                                      label: Text(y.arabicLabel),
                                      selected: _selectedYear == y,
                                      onSelected: (_) => setState(() {
                                        _myScheduleOnly = false;
                                        _selectedYear = y;
                                      }),
                                    ),
                                  ),
                                )
                                .toList(),
                          ),
                        ),
                        if (deptMajors.isNotEmpty) ...[
                          const SizedBox(height: 8),
                          SingleChildScrollView(
                            scrollDirection: Axis.horizontal,
                            child: Row(
                              children: [
                                FilterChip(
                                  label: const Text('كل التخصصات'),
                                  selected: _selectedMajorId.isEmpty,
                                  onSelected: (_) => setState(() {
                                    _myScheduleOnly = false;
                                    _selectedMajorId = '';
                                  }),
                                ),
                                const SizedBox(width: 8),
                                ...deptMajors.map(
                                  (m) => Padding(
                                    padding:
                                        const EdgeInsetsDirectional.only(end: 8),
                                    child: FilterChip(
                                      label: Text(m.nameAr),
                                      selected: _selectedMajorId == m.id,
                                      onSelected: (_) => setState(() {
                                        _myScheduleOnly = false;
                                        _selectedMajorId = m.id;
                                      }),
                                    ),
                                  ),
                                ),
                              ],
                            ),
                          ),
                        ],
                        if (deptGroups.isNotEmpty) ...[
                          const SizedBox(height: 8),
                          SingleChildScrollView(
                            scrollDirection: Axis.horizontal,
                            child: Row(
                              children: [
                                FilterChip(
                                  label: const Text('كل المجموعات'),
                                  selected: _selectedGroupId.isEmpty,
                                  onSelected: (_) => setState(() {
                                    _myScheduleOnly = false;
                                    _selectedGroupId = '';
                                  }),
                                ),
                                const SizedBox(width: 8),
                                ...deptGroups.map(
                                  (g) => Padding(
                                    padding:
                                        const EdgeInsetsDirectional.only(end: 8),
                                    child: FilterChip(
                                      label: Text(g.nameAr),
                                      selected: _selectedGroupId == g.id,
                                      onSelected: (_) => setState(() {
                                        _myScheduleOnly = false;
                                        _selectedGroupId = g.id;
                                      }),
                                    ),
                                  ),
                                ),
                              ],
                            ),
                          ),
                        ],
                      ],
                    ],
                  ),
                ),
              ),
              const SizedBox(height: 12),

              // View mode switcher: Table / Matrix / Cards
              SegmentedButton<_ScheduleViewMode>(
                key: const ValueKey<String>('schedule_view_mode_switcher'),
                segments: const [
                  ButtonSegment(
                    value: _ScheduleViewMode.table,
                    label: Text('جدول منظم'),
                    icon: Icon(Icons.table_rows_rounded, size: 18),
                  ),
                  ButtonSegment(
                    value: _ScheduleViewMode.matrix,
                    label: Text('شبكة الأسبوع'),
                    icon: Icon(Icons.grid_view_rounded, size: 18),
                  ),
                  ButtonSegment(
                    value: _ScheduleViewMode.cards,
                    label: Text('بطاقات'),
                    icon: Icon(Icons.view_agenda_rounded, size: 18),
                  ),
                ],
                selected: {_viewMode},
                onSelectionChanged: (s) => setState(() => _viewMode = s.first),
              ),
              const SizedBox(height: 10),

              // Export PDF & ICS (available to all users) + Admin Actions
              Wrap(
                spacing: 8,
                runSpacing: 8,
                alignment: WrapAlignment.spaceBetween,
                children: [
                  Wrap(
                    spacing: 8,
                    runSpacing: 8,
                    children: [
                      Semantics(
                        label: AppStrings.scheduleExportPdfCd,
                        child: OutlinedButton.icon(
                          key: const ValueKey<String>(
                            'schedule_export_pdf_button',
                          ),
                          onPressed: _exporting ? null : _exportPdf,
                          icon:
                              const Icon(Icons.picture_as_pdf_rounded, size: 18),
                          label: const Text(AppStrings.scheduleExportPdf),
                        ),
                      ),
                      Semantics(
                        label: AppStrings.scheduleExportIcsCd,
                        child: OutlinedButton.icon(
                          key: const ValueKey<String>(
                            'schedule_export_ics_button',
                          ),
                          onPressed: _exporting ? null : _exportIcs,
                          icon: const Icon(Icons.event_rounded, size: 18),
                          label: const Text(AppStrings.scheduleExportIcs),
                        ),
                      ),
                    ],
                  ),
                  if (_canManageDepartment)
                    Wrap(
                      spacing: 8,
                      runSpacing: 8,
                      children: [
                        FilledButton.icon(
                          key: const ValueKey<String>('btn_add_schedule_top'),
                          onPressed: () => _openAddScheduleDialog(context),
                          icon: const Icon(Icons.add_rounded, size: 18),
                          label: const Text('إضافة مقرر للجدول'),
                        ),
                        OutlinedButton.icon(
                          key:
                              const ValueKey<String>('btn_import_schedule_excel'),
                          onPressed: () {
                            Navigator.of(context).push(
                              MaterialPageRoute<void>(
                                builder: (_) => ScheduleImportScreen(
                                  actor: widget.profile,
                                  departmentId: widget.activeDepartmentId,
                                  departments: widget.departments,
                                  majors: widget.majors,
                                  groups: widget.groups,
                                  existingSchedules: widget.schedules,
                                ),
                              ),
                            );
                          },
                          icon: const Icon(Icons.upload_file_rounded, size: 18),
                          label: const Text('استيراد من Excel'),
                        ),
                      ],
                    ),
                ],
              ),
              const SizedBox(height: 12),

              // Weekday filter strip with counts
              SingleChildScrollView(
                scrollDirection: Axis.horizontal,
                child: Row(
                  children: [
                    FilterChip(
                      label: Text('كل الأسبوع (${allMatched.length})'),
                      selected: _selectedDay == null,
                      onSelected: (_) => setState(() => _selectedDay = null),
                    ),
                    const SizedBox(width: 6),
                    for (final day in WeekdayArabic.values) ...[
                      FilterChip(
                        label: Text(
                          '${day.arabicLabel} (${allMatched.where((e) => e.dayOfWeek == day).length})',
                        ),
                        selected: _selectedDay == day,
                        onSelected: (_) => setState(
                          () => _selectedDay = _selectedDay == day ? null : day,
                        ),
                      ),
                      const SizedBox(width: 6),
                    ],
                  ],
                ),
              ),
              const SizedBox(height: 14),

              // Main Schedule View
              if (visible.isEmpty)
            const EmptyAcademicState(
              icon: Icons.calendar_today_rounded,
              title: 'لا توجد محاضرات مسجلة',
              subtitle:
                  'لم يتم إضافة محاضرات لهذا الفلتر بعد. جرّب تغيير اليوم أو انتظر نشر الجدول من رئيس القسم.',
            )
          else if (_viewMode == _ScheduleViewMode.cards)
            _buildCardsView(context, visible)
          else if (_viewMode == _ScheduleViewMode.table)
            _buildTableView(context, visible)
          else
            _buildMatrixView(context, visible),

          const SizedBox(height: 22),

          // Schedule Exceptions & Makeup Lectures Section
          Row(
            children: [
              Icon(Icons.event_note_rounded, color: scheme.secondary),
              const SizedBox(width: 8),
              Expanded(
                child: Text(
                  'المحاضرات التعويضية والتغييرات المؤقتة (${exceptions.length})',
                  style: Theme.of(context).textTheme.titleMedium?.copyWith(
                        fontWeight: FontWeight.bold,
                      ),
                ),
              ),
              if (_canManageAnyCourse)
                TextButton.icon(
                  key: const ValueKey<String>('btn_add_schedule_exception'),
                  onPressed: () => _openAddExceptionDialog(context),
                  icon: const Icon(Icons.add_alert_rounded, size: 18),
                  label: const Text('تسجيل تغيير'),
                ),
            ],
          ),
          const SizedBox(height: 8),
          if (exceptions.isEmpty)
            Card(
              child: Padding(
                padding: const EdgeInsets.all(14),
                child: Text(
                  'لا توجد محاضرات تعويضية أو تغييرات مؤقتة مسجلة حاليًا.',
                  style: Theme.of(context)
                      .textTheme
                      .bodyMedium
                      ?.copyWith(color: scheme.onSurfaceVariant),
                ),
              ),
            )
          else
            for (final ex in exceptions) _ExceptionCard(exception: ex),
        ],
      ),
        ),
      ),
    );
  }

  Widget _buildCardsView(
    BuildContext context,
    List<CourseScheduleEntry> entries,
  ) {
    final scheme = Theme.of(context).colorScheme;
    return Column(
      children: [
        for (final entry in entries)
          Card(
            margin: const EdgeInsets.only(bottom: 10),
            child: Padding(
              padding: const EdgeInsets.all(14),
              child: Column(
                crossAxisAlignment: CrossAxisAlignment.start,
                children: [
                  Row(
                    children: [
                      StatusChip(
                        label: entry.dayOfWeek.arabicLabel,
                        backgroundColor: scheme.primaryContainer,
                        foregroundColor: scheme.onPrimaryContainer,
                      ),
                      const SizedBox(width: 8),
                      StatusChip(
                        label: entry.sessionType.arabicLabel,
                        backgroundColor: scheme.secondaryContainer,
                        foregroundColor: scheme.onSecondaryContainer,
                      ),
                      const Spacer(),
                      Text(
                        '${entry.startTime} - ${entry.endTime}',
                        style: Theme.of(context).textTheme.labelLarge?.copyWith(
                              fontWeight: FontWeight.bold,
                              color: scheme.primary,
                            ),
                      ),
                    ],
                  ),
                  const SizedBox(height: 10),
                  Text(
                    '${entry.courseName} (${entry.courseCode})',
                    style: Theme.of(context).textTheme.titleMedium?.copyWith(
                          fontWeight: FontWeight.bold,
                        ),
                  ),
                  const SizedBox(height: 6),
                  Wrap(
                    spacing: 14,
                    runSpacing: 6,
                    children: [
                      _MetaInfo(
                        icon: Icons.person_outline_rounded,
                        text: entry.instructorName,
                      ),
                      _MetaInfo(
                        icon: Icons.meeting_room_outlined,
                        text: entry.room,
                      ),
                      _MetaInfo(
                        icon: Icons.school_outlined,
                        text: entry.academicYear.arabicLabel,
                      ),
                    ],
                  ),
                  if (entry.notes.trim().isNotEmpty) ...[
                    const SizedBox(height: 8),
                    Text(
                      entry.notes,
                      style: Theme.of(context)
                          .textTheme
                          .bodySmall
                          ?.copyWith(color: scheme.onSurfaceVariant),
                    ),
                  ],
                ],
              ),
            ),
          ),
      ],
    );
  }

  Widget _buildTableView(
    BuildContext context,
    List<CourseScheduleEntry> entries,
  ) {
    return Card(
      child: SingleChildScrollView(
        scrollDirection: Axis.horizontal,
        child: DataTable(
          columns: const [
            DataColumn(label: Text('اليوم')),
            DataColumn(label: Text('الوقت')),
            DataColumn(label: Text('المقرر')),
            DataColumn(label: Text('القاعة')),
            DataColumn(label: Text('المدرس')),
            DataColumn(label: Text('النوع')),
          ],
          rows: [
            for (final e in entries)
              DataRow(
                cells: [
                  DataCell(Text(e.dayOfWeek.arabicLabel)),
                  DataCell(Text('${e.startTime} - ${e.endTime}')),
                  DataCell(Text('${e.courseCode} • ${e.courseName}')),
                  DataCell(Text(e.room)),
                  DataCell(Text(e.instructorName)),
                  DataCell(Text(e.sessionType.arabicLabel)),
                ],
              ),
          ],
        ),
      ),
    );
  }

  Widget _buildMatrixView(
    BuildContext context,
    List<CourseScheduleEntry> entries,
  ) {
    final scheme = Theme.of(context).colorScheme;
    final byDay = <WeekdayArabic, List<CourseScheduleEntry>>{};
    for (final e in entries) {
      byDay.putIfAbsent(e.dayOfWeek, () => []).add(e);
    }
    return SingleChildScrollView(
      scrollDirection: Axis.horizontal,
      child: Row(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          for (final day in WeekdayArabic.values)
            if (byDay.containsKey(day))
              Container(
                width: 220,
                margin: const EdgeInsetsDirectional.only(end: 10),
                child: Card(
                  child: Padding(
                    padding: const EdgeInsets.all(10),
                    child: Column(
                      crossAxisAlignment: CrossAxisAlignment.start,
                      children: [
                        Text(
                          day.arabicLabel,
                          style:
                              Theme.of(context).textTheme.titleSmall?.copyWith(
                                    fontWeight: FontWeight.bold,
                                    color: scheme.primary,
                                  ),
                        ),
                        const Divider(),
                        for (final e in byDay[day]!)
                          Container(
                            width: double.infinity,
                            margin: const EdgeInsets.only(bottom: 8),
                            padding: const EdgeInsets.all(8),
                            decoration: BoxDecoration(
                              color: scheme.surfaceContainerHighest
                                  .withValues(alpha: 0.45),
                              borderRadius: BorderRadius.circular(10),
                            ),
                            child: Column(
                              crossAxisAlignment: CrossAxisAlignment.start,
                              children: [
                                Text(
                                  '${e.startTime} - ${e.endTime}',
                                  style: Theme.of(context)
                                      .textTheme
                                      .labelSmall
                                      ?.copyWith(
                                        color: scheme.primary,
                                        fontWeight: FontWeight.bold,
                                      ),
                                ),
                                Text(
                                  e.courseName,
                                  style: Theme.of(context)
                                      .textTheme
                                      .bodyMedium
                                      ?.copyWith(fontWeight: FontWeight.w600),
                                ),
                                Text(
                                  '${e.room} • ${e.instructorName}',
                                  style: Theme.of(context).textTheme.bodySmall,
                                ),
                              ],
                            ),
                          ),
                      ],
                    ),
                  ),
                ),
              ),
        ],
      ),
    );
  }

  Future<void> _openAddScheduleDialog(BuildContext context) async {
    final codeCtrl = TextEditingController();
    final nameCtrl = TextEditingController();
    final instructorCtrl = TextEditingController();
    final roomCtrl = TextEditingController();
    final startCtrl = TextEditingController(text: '08:00');
    final endCtrl = TextEditingController(text: '10:00');
    var day = WeekdayArabic.sunday;
    var year = AcademicYear.year1;
    var sessionType = SessionType.lecture;

    final dept = widget.departments
        .where((d) => d.id == widget.activeDepartmentId)
        .firstOrNull;

    final saved = await showDialog<bool>(
      context: context,
      builder: (ctx) => StatefulBuilder(
        builder: (ctx, setModalState) => AlertDialog(
          title: const Text('إضافة محاضرة للجدول'),
          content: SingleChildScrollView(
            child: Column(
              mainAxisSize: MainAxisSize.min,
              children: [
                TextField(
                  controller: codeCtrl,
                  decoration: const InputDecoration(labelText: 'رمز المقرر'),
                ),
                const SizedBox(height: 8),
                TextField(
                  controller: nameCtrl,
                  decoration: const InputDecoration(labelText: 'اسم المقرر'),
                ),
                const SizedBox(height: 8),
                TextField(
                  controller: instructorCtrl,
                  decoration: const InputDecoration(labelText: 'اسم المدرس'),
                ),
                const SizedBox(height: 8),
                TextField(
                  controller: roomCtrl,
                  decoration: const InputDecoration(labelText: 'القاعة / المعمل'),
                ),
                const SizedBox(height: 8),
                Row(
                  children: [
                    Expanded(
                      child: TextField(
                        controller: startCtrl,
                        decoration:
                            const InputDecoration(labelText: 'البداية (HH:mm)'),
                      ),
                    ),
                    const SizedBox(width: 8),
                    Expanded(
                      child: TextField(
                        controller: endCtrl,
                        decoration:
                            const InputDecoration(labelText: 'النهاية (HH:mm)'),
                      ),
                    ),
                  ],
                ),
                const SizedBox(height: 8),
                DropdownButtonFormField<WeekdayArabic>(
                  value: day,
                  decoration: const InputDecoration(labelText: 'اليوم'),
                  items: [
                    for (final d in WeekdayArabic.values)
                      DropdownMenuItem(value: d, child: Text(d.arabicLabel)),
                  ],
                  onChanged: (v) {
                    if (v != null) setModalState(() => day = v);
                  },
                ),
                const SizedBox(height: 8),
                DropdownButtonFormField<AcademicYear>(
                  value: year,
                  decoration: const InputDecoration(labelText: 'السنة الدراسية'),
                  items: [
                    for (final y in AcademicYear.values)
                      DropdownMenuItem(value: y, child: Text(y.arabicLabel)),
                  ],
                  onChanged: (v) {
                    if (v != null) setModalState(() => year = v);
                  },
                ),
                const SizedBox(height: 8),
                DropdownButtonFormField<SessionType>(
                  value: sessionType,
                  decoration: const InputDecoration(labelText: 'نوع الجلسة'),
                  items: [
                    for (final s in SessionType.values)
                      DropdownMenuItem(value: s, child: Text(s.arabicLabel)),
                  ],
                  onChanged: (v) {
                    if (v != null) setModalState(() => sessionType = v);
                  },
                ),
              ],
            ),
          ),
          actions: [
            TextButton(
              onPressed: () => Navigator.pop(ctx, false),
              child: const Text(AppStrings.actionCancel),
            ),
            FilledButton(
              onPressed: () => Navigator.pop(ctx, true),
              child: const Text(AppStrings.actionSave),
            ),
          ],
        ),
      ),
    );

    if (saved != true || !mounted) return;
    if (codeCtrl.text.trim().isEmpty || nameCtrl.text.trim().isEmpty) {
      _showSnack('يرجى إدخال رمز واسم المقرر.');
      return;
    }

    try {
      await ref.read(scheduleServiceProvider).saveScheduleEntry(
            actor: widget.profile,
            entry: CourseScheduleEntry(
              id: '',
              collegeId: dept?.collegeId ?? widget.profile.collegeId,
              departmentId: widget.activeDepartmentId,
              majorId: '',
              groupId: '',
              academicYear: year,
              dayOfWeek: day,
              startTime: startCtrl.text.trim(),
              endTime: endCtrl.text.trim(),
              courseCode: codeCtrl.text.trim().toUpperCase(),
              courseName: nameCtrl.text.trim(),
              instructorName: instructorCtrl.text.trim(),
              room: roomCtrl.text.trim(),
              sessionType: sessionType,
            ),
          );
      if (mounted) _showSnack('تم حفظ المحاضرة في الجدول بنجاح.');
    } catch (e) {
      if (mounted) _showSnack('تعذر حفظ المحاضرة: $e');
    }
  }

  Future<void> _openAddExceptionDialog(BuildContext context) async {
    final codeCtrl = TextEditingController(
      text: widget.profile.assignedCourseCodes.isNotEmpty
          ? widget.profile.assignedCourseCodes.first
          : '',
    );
    final nameCtrl = TextEditingController();
    final instructorCtrl = TextEditingController(text: widget.profile.displayName);
    final roomCtrl = TextEditingController();
    final urlCtrl = TextEditingController();
    final startCtrl = TextEditingController(text: '10:00');
    final endCtrl = TextEditingController(text: '12:00');
    final reasonCtrl = TextEditingController();
    var changeType = ScheduleChangeType.makeupLecture;
    var deliveryMode = ScheduleDeliveryMode.inPerson;
    var selectedDate = DateTime.now().add(const Duration(days: 1));
    final dept = widget.departments
        .where((d) => d.id == widget.activeDepartmentId)
        .firstOrNull;

    final saved = await showDialog<bool>(
      context: context,
      builder: (ctx) => StatefulBuilder(
        builder: (ctx, setModalState) => AlertDialog(
          title: const Text('تسجيل محاضرة تعويضية / تغيير مؤقت'),
          content: SingleChildScrollView(
            child: Column(
              mainAxisSize: MainAxisSize.min,
              children: [
                DropdownButtonFormField<ScheduleChangeType>(
                  value: changeType,
                  decoration: const InputDecoration(labelText: 'نوع التغيير'),
                  items: [
                    for (final t in ScheduleChangeType.values)
                      DropdownMenuItem(value: t, child: Text(t.arabicLabel)),
                  ],
                  onChanged: (v) {
                    if (v != null) setModalState(() => changeType = v);
                  },
                ),
                const SizedBox(height: 8),
                TextField(
                  controller: codeCtrl,
                  decoration: const InputDecoration(labelText: 'رمز المقرر'),
                ),
                const SizedBox(height: 8),
                TextField(
                  controller: nameCtrl,
                  decoration: const InputDecoration(labelText: 'اسم المقرر'),
                ),
                const SizedBox(height: 8),
                TextField(
                  controller: instructorCtrl,
                  decoration: const InputDecoration(labelText: 'اسم المدرس'),
                ),
                const SizedBox(height: 8),
                ListTile(
                  contentPadding: EdgeInsets.zero,
                  title: const Text('تاريخ الحدث'),
                  subtitle: Text(DateFormat('yyyy-MM-dd').format(selectedDate)),
                  trailing: const Icon(Icons.date_range_rounded),
                  onTap: () async {
                    final picked = await showDatePicker(
                      context: ctx,
                      initialDate: selectedDate,
                      firstDate: DateTime.now().subtract(const Duration(days: 1)),
                      lastDate: DateTime.now().add(const Duration(days: 180)),
                    );
                    if (picked != null) {
                      setModalState(() => selectedDate = picked);
                    }
                  },
                ),
                DropdownButtonFormField<ScheduleDeliveryMode>(
                  value: deliveryMode,
                  decoration: const InputDecoration(labelText: 'نمط الانعقاد'),
                  items: [
                    for (final m in ScheduleDeliveryMode.values)
                      DropdownMenuItem(value: m, child: Text(m.arabicLabel)),
                  ],
                  onChanged: (v) {
                    if (v != null) setModalState(() => deliveryMode = v);
                  },
                ),
                const SizedBox(height: 8),
                if (deliveryMode == ScheduleDeliveryMode.inPerson)
                  TextField(
                    controller: roomCtrl,
                    decoration: const InputDecoration(labelText: 'القاعة البديلة'),
                  )
                else
                  TextField(
                    controller: urlCtrl,
                    decoration: const InputDecoration(
                      labelText: 'رابط المحاضرة (https://...)',
                    ),
                  ),
                const SizedBox(height: 8),
                Row(
                  children: [
                    Expanded(
                      child: TextField(
                        controller: startCtrl,
                        decoration:
                            const InputDecoration(labelText: 'من (HH:mm)'),
                      ),
                    ),
                    const SizedBox(width: 8),
                    Expanded(
                      child: TextField(
                        controller: endCtrl,
                        decoration:
                            const InputDecoration(labelText: 'إلى (HH:mm)'),
                      ),
                    ),
                  ],
                ),
                const SizedBox(height: 8),
                TextField(
                  controller: reasonCtrl,
                  decoration: const InputDecoration(labelText: 'سبب التغيير'),
                  maxLines: 2,
                ),
              ],
            ),
          ),
          actions: [
            TextButton(
              onPressed: () => Navigator.pop(ctx, false),
              child: const Text(AppStrings.actionCancel),
            ),
            FilledButton(
              onPressed: () => Navigator.pop(ctx, true),
              child: const Text('نشر التغيير'),
            ),
          ],
        ),
      ),
    );

    if (saved != true || !mounted) return;
    try {
      final dateLabel = DateFormat('yyyy-MM-dd').format(selectedDate);
      final dayEnum = WeekdayArabic.values.firstWhere(
        (d) => d.dartWeekday == selectedDate.weekday,
        orElse: () => WeekdayArabic.sunday,
      );
      final validated = ScheduleExceptionPolicy.validateAndBuildEntry(
        actor: widget.profile,
        collegeId: dept?.collegeId ?? widget.profile.collegeId,
        departmentId: widget.activeDepartmentId,
        majorId: '',
        academicYear: AcademicYear.all,
        courseCode: codeCtrl.text,
        courseName: nameCtrl.text,
        instructorName: instructorCtrl.text,
        changeType: changeType,
        deliveryMode: deliveryMode,
        onlineMeetingUrl: urlCtrl.text,
        eventDateMillis: selectedDate.millisecondsSinceEpoch,
        eventDateLabel: dateLabel,
        dayOfWeek: dayEnum,
        newStartTime: startCtrl.text,
        newEndTime: endCtrl.text,
        newRoom: roomCtrl.text,
        reason: reasonCtrl.text,
        requireReasonByPolicy: dept?.requireScheduleChangeReason ?? false,
      );
      await ref.read(scheduleServiceProvider).saveScheduleException(
            actor: widget.profile,
            entry: validated,
          );
      if (mounted) _showSnack('تم تسجيل ونشر التغيير المؤقت بنجاح.');
    } catch (e) {
      if (mounted) _showSnack('$e');
    }
  }
}

class _MetaInfo extends StatelessWidget {
  const _MetaInfo({required this.icon, required this.text});

  final IconData icon;
  final String text;

  @override
  Widget build(BuildContext context) {
    final scheme = Theme.of(context).colorScheme;
    return Row(
      mainAxisSize: MainAxisSize.min,
      children: [
        Icon(icon, size: 16, color: scheme.onSurfaceVariant),
        const SizedBox(width: 4),
        Text(
          text.isEmpty ? '—' : text,
          style: Theme.of(context)
              .textTheme
              .bodySmall
              ?.copyWith(color: scheme.onSurfaceVariant),
        ),
      ],
    );
  }
}

class _ExceptionCard extends StatelessWidget {
  const _ExceptionCard({required this.exception});

  final ScheduleException exception;

  @override
  Widget build(BuildContext context) {
    final scheme = Theme.of(context).colorScheme;
    return Card(
      margin: const EdgeInsets.only(bottom: 10),
      color: scheme.secondaryContainer.withValues(alpha: 0.35),
      child: Padding(
        padding: const EdgeInsets.all(14),
        child: Column(
          crossAxisAlignment: CrossAxisAlignment.start,
          children: [
            Row(
              children: [
                StatusChip(
                  label: exception.changeType.arabicLabel,
                  backgroundColor: scheme.secondaryContainer,
                  foregroundColor: scheme.onSecondaryContainer,
                ),
                const SizedBox(width: 8),
                Text(
                  exception.eventDateLabel,
                  style: Theme.of(context).textTheme.labelMedium?.copyWith(
                        fontWeight: FontWeight.bold,
                      ),
                ),
                const Spacer(),
                StatusChip(
                  label: exception.status.arabicLabel,
                  backgroundColor: scheme.surface,
                  foregroundColor: scheme.onSurface,
                ),
              ],
            ),
            const SizedBox(height: 8),
            Text(
              '${exception.courseName} (${exception.courseCode})',
              style: Theme.of(context)
                  .textTheme
                  .titleSmall
                  ?.copyWith(fontWeight: FontWeight.bold),
            ),
            const SizedBox(height: 4),
            Text(
              '${exception.newStartTime} - ${exception.newEndTime} • ${exception.deliveryMode == ScheduleDeliveryMode.online ? 'عن بُعد' : exception.newRoom}',
              style: Theme.of(context).textTheme.bodySmall,
            ),
            if (exception.reason.trim().isNotEmpty) ...[
              const SizedBox(height: 4),
              Text(
                'السبب: ${exception.reason}',
                style: Theme.of(context)
                    .textTheme
                    .bodySmall
                    ?.copyWith(color: scheme.onSurfaceVariant),
              ),
            ],
            if (exception.deliveryMode == ScheduleDeliveryMode.online &&
                exception.onlineMeetingUrl.isNotEmpty) ...[
              const SizedBox(height: 6),
              Align(
                alignment: AlignmentDirectional.centerStart,
                child: TextButton.icon(
                  onPressed: () async {
                    final uri = Uri.tryParse(exception.onlineMeetingUrl);
                    if (uri != null) {
                      await launchUrl(uri, mode: LaunchMode.externalApplication);
                    }
                  },
                  icon: const Icon(Icons.video_call_rounded, size: 18),
                  label: const Text('فتح رابط المحاضرة'),
                ),
              ),
            ],
          ],
        ),
      ),
    );
  }
}

class _ScheduleHeroPill extends StatelessWidget {
  const _ScheduleHeroPill({
    required this.label,
    required this.selected,
    required this.onTap,
  });

  final String label;
  final bool selected;
  final VoidCallback onTap;

  @override
  Widget build(BuildContext context) {
    return Material(
      color: selected ? Colors.white : Colors.white.withValues(alpha: 0.16),
      borderRadius: BorderRadius.circular(999),
      child: InkWell(
        onTap: onTap,
        borderRadius: BorderRadius.circular(999),
        child: Padding(
          padding: const EdgeInsets.symmetric(horizontal: 12, vertical: 7),
          child: Row(
            mainAxisSize: MainAxisSize.min,
            children: [
              if (selected) ...[
                const Icon(
                  Icons.check_rounded,
                  size: 16,
                  color: AppColors.deepAcademicTeal,
                ),
                const SizedBox(width: 6),
              ],
              Text(
                label,
                style: Theme.of(context).textTheme.labelMedium?.copyWith(
                      color:
                          selected ? AppColors.deepAcademicTeal : Colors.white,
                      fontWeight: FontWeight.w600,
                    ),
              ),
            ],
          ),
        ),
      ),
    );
  }
}


import 'dart:io';

import 'package:collection/collection.dart';
import 'package:file_picker/file_picker.dart';
import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:intl/intl.dart';
import 'package:path_provider/path_provider.dart';

import '../../core/l10n/app_strings.dart';
import '../../core/models/academic_catalog_models.dart';
import '../../core/models/academic_enums.dart';
import '../../core/models/academic_post.dart';
import '../../core/models/user_profile.dart';
import '../../core/storage/cloud_storage_service.dart';
import '../../core/storage/offline_cache_registry.dart';
import '../../core/theme/app_colors.dart';
import '../../core/ui/shared_widgets.dart';
import 'task_models.dart';
import 'tasks_service.dart';

class TasksScreen extends ConsumerStatefulWidget {
  const TasksScreen({
    super.key,
    required this.profile,
    required this.activeDepartmentId,
    required this.tasks,
    required this.completedTaskIds,
    required this.departments,
    this.cacheRootOverride,
  });

  final UserProfile profile;
  final String activeDepartmentId;
  final List<AcademicTask> tasks;
  final Set<String> completedTaskIds;
  final List<Department> departments;
  final Directory? cacheRootOverride;

  @override
  ConsumerState<TasksScreen> createState() => _TasksScreenState();
}

enum _TaskStatusFilter {
  all('الكل'),
  pending('قيد التنفيذ'),
  urgent('عاجلة'),
  completed('مكتملة'),
  overdue('متأخرة');

  const _TaskStatusFilter(this.arabicLabel);
  final String arabicLabel;
}

class _TasksScreenState extends ConsumerState<TasksScreen> {
  _TaskStatusFilter _statusFilter = _TaskStatusFilter.all;
  AcademicTaskType? _selectedType;
  String _searchQuery = '';
  bool _showFiltersPanel = false;
  Directory? _cacheRoot;
  UploadProgressState _uploadState = const UploadProgressState();

  @override
  void initState() {
    super.initState();
    _initCacheRoot();
  }

  Future<void> _initCacheRoot() async {
    if (widget.cacheRootOverride != null) {
      _cacheRoot = widget.cacheRootOverride;
      return;
    }
    try {
      final dir = await getTemporaryDirectory();
      if (mounted) setState(() => _cacheRoot = dir);
    } catch (_) {}
  }

  bool get _canCreateTasks =>
      widget.profile.canCreateAnyCourseContent(widget.activeDepartmentId);

  List<AcademicTask> get _scopedTasks {
    return widget.tasks.where((t) {
      if (widget.activeDepartmentId.isNotEmpty &&
          t.departmentId != widget.activeDepartmentId) {
        return false;
      }
      return true;
    }).toList()
      ..sort((a, b) => a.dueAtMillis.compareTo(b.dueAtMillis));
  }

  bool _isOverdue(AcademicTask t, int now) =>
      !widget.completedTaskIds.contains(t.id) &&
      t.dueAtMillis > 0 &&
      t.dueAtMillis < now;

  bool _isUrgent(AcademicTask t, int now) =>
      !widget.completedTaskIds.contains(t.id) &&
      !_isOverdue(t, now) &&
      t.dueAtMillis > 0 &&
      (t.dueAtMillis - now) <= const Duration(hours: 48).inMilliseconds;

  List<AcademicTask> _applyFilters(List<AcademicTask> scoped, int now) {
    final q = _searchQuery.trim().toLowerCase();
    return scoped.where((t) {
      final done = widget.completedTaskIds.contains(t.id);
      final statusOk = switch (_statusFilter) {
        _TaskStatusFilter.all => true,
        _TaskStatusFilter.pending => !done,
        _TaskStatusFilter.urgent => _isUrgent(t, now),
        _TaskStatusFilter.completed => done,
        _TaskStatusFilter.overdue => _isOverdue(t, now),
      };
      if (!statusOk) return false;
      if (_selectedType != null && t.taskType != _selectedType) return false;
      if (q.isEmpty) return true;
      return t.title.toLowerCase().contains(q) ||
          t.description.toLowerCase().contains(q) ||
          t.courseName.toLowerCase().contains(q) ||
          t.courseCode.toLowerCase().contains(q);
    }).toList();
  }

  @override
  Widget build(BuildContext context) {
    final scheme = Theme.of(context).colorScheme;
    final now = DateTime.now().millisecondsSinceEpoch;
    final scoped = _scopedTasks;
    final totalCount = scoped.length;
    final completedCount =
        scoped.where((t) => widget.completedTaskIds.contains(t.id)).length;
    final pendingCount = totalCount - completedCount;
    final urgentCount = scoped.where((t) => _isUrgent(t, now)).length;
    final overdueCount = scoped.where((t) => _isOverdue(t, now)).length;
    final progress = totalCount > 0 ? completedCount / totalCount : 0.0;
    final percent = (progress * 100).round();
    final deptName = widget.departments
            .firstWhereOrNull((d) => d.id == widget.activeDepartmentId)
            ?.nameAr ??
        'القسم الأكاديمي';

    final tasks = _applyFilters(scoped, now);
    final urgentOrOverdue = tasks
        .where(
          (t) =>
              !widget.completedTaskIds.contains(t.id) &&
              (_isOverdue(t, now) || _isUrgent(t, now)),
        )
        .toList();
    final upcoming = tasks
        .where(
          (t) =>
              !widget.completedTaskIds.contains(t.id) &&
              !_isOverdue(t, now) &&
              !_isUrgent(t, now),
        )
        .toList();
    final completedList =
        tasks.where((t) => widget.completedTaskIds.contains(t.id)).toList();

    final hasCustomFilters = _searchQuery.trim().isNotEmpty ||
        _statusFilter != _TaskStatusFilter.all ||
        _selectedType != null;

    return Scaffold(
      backgroundColor: Colors.transparent,
      floatingActionButton: _canCreateTasks
          ? FloatingActionButton.extended(
              key: const ValueKey<String>('tasks_create_fab'),
              onPressed: () => _openCreateTaskDialog(context),
              icon: const Icon(Icons.add_task_rounded),
              label: const Text('إضافة مهمة جديدة'),
            )
          : null,
      body: Align(
        alignment: Alignment.topCenter,
        child: ConstrainedBox(
          constraints: const BoxConstraints(maxWidth: 820),
          child: ListView(
            padding: const EdgeInsets.fromLTRB(16, 12, 16, 96),
            children: [
              UploadProgressCard(state: _uploadState),
              // Teal Gradient Tasks Summary Header Card matching Kotlin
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
                                'المهام والمواعيد الأكاديمية',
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
                                '$deptName • مكتملة $completedCount من $totalCount',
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
                              () => _statusFilter =
                                  _statusFilter == _TaskStatusFilter.urgent
                                      ? _TaskStatusFilter.all
                                      : _TaskStatusFilter.urgent,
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
                                    'عاجلة 48س',
                                    style: Theme.of(context)
                                        .textTheme
                                        .labelSmall
                                        ?.copyWith(color: scheme.onSecondary),
                                  ),
                                  Text(
                                    '$urgentCount مهام',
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
                    const SizedBox(height: 12),
                    Row(
                      mainAxisAlignment: MainAxisAlignment.spaceBetween,
                      children: [
                        Text(
                          'نسبة الإنجاز',
                          style: Theme.of(context)
                              .textTheme
                              .labelSmall
                              ?.copyWith(
                                color: Colors.white.withValues(alpha: 0.88),
                              ),
                        ),
                        Text(
                          '$percent%',
                          style:
                              Theme.of(context).textTheme.labelSmall?.copyWith(
                                    color: Colors.white,
                                    fontWeight: FontWeight.w700,
                                  ),
                        ),
                      ],
                    ),
                    const SizedBox(height: 4),
                    ClipRRect(
                      borderRadius: BorderRadius.circular(999),
                      child: LinearProgressIndicator(
                        value: progress,
                        minHeight: 7,
                        color: Colors.white,
                        backgroundColor: Colors.white.withValues(alpha: 0.25),
                      ),
                    ),
                    const SizedBox(height: 12),
                    Wrap(
                      spacing: 8,
                      children: [
                        _TaskHeroPresetPill(
                          label: 'قيد التنفيذ ($pendingCount)',
                          selected: _statusFilter == _TaskStatusFilter.pending,
                          onTap: () => setState(
                            () => _statusFilter =
                                _statusFilter == _TaskStatusFilter.pending
                                    ? _TaskStatusFilter.all
                                    : _TaskStatusFilter.pending,
                          ),
                        ),
                        _TaskHeroPresetPill(
                          label: 'المكتملة ($completedCount)',
                          selected:
                              _statusFilter == _TaskStatusFilter.completed,
                          onTap: () => setState(
                            () => _statusFilter =
                                _statusFilter == _TaskStatusFilter.completed
                                    ? _TaskStatusFilter.all
                                    : _TaskStatusFilter.completed,
                          ),
                        ),
                      ],
                    ),
                  ],
                ),
              ),
              const SizedBox(height: 12),

              FlutterPillSearchBar(
                query: _searchQuery,
                onQueryChange: (v) => setState(() => _searchQuery = v),
                placeholderText: 'ابحث في المهام، المقررات، أو المحاضرين...',
                resultCountLabel:
                    _searchQuery.trim().isNotEmpty ? '${tasks.length}' : null,
                testKey: 'tasks_search_input',
              ),
              const SizedBox(height: 10),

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
                                  'تصفية حسب الحالة ونوع المهمة',
                                  style: Theme.of(context).textTheme.titleSmall,
                                ),
                              ),
                              if (hasCustomFilters)
                                TextButton.icon(
                                  onPressed: () => setState(() {
                                    _searchQuery = '';
                                    _statusFilter = _TaskStatusFilter.all;
                                    _selectedType = null;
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
                            children: _TaskStatusFilter.values.map((mode) {
                              final count = switch (mode) {
                                _TaskStatusFilter.all => totalCount,
                                _TaskStatusFilter.pending => pendingCount,
                                _TaskStatusFilter.urgent => urgentCount,
                                _TaskStatusFilter.completed => completedCount,
                                _TaskStatusFilter.overdue => overdueCount,
                              };
                              return Padding(
                                padding:
                                    const EdgeInsetsDirectional.only(end: 8),
                                child: FilterChip(
                                  label: Text('${mode.arabicLabel} ($count)'),
                                  selected: _statusFilter == mode,
                                  onSelected: (_) =>
                                      setState(() => _statusFilter = mode),
                                ),
                              );
                            }).toList(),
                          ),
                        ),
                        const SizedBox(height: 8),
                        SingleChildScrollView(
                          scrollDirection: Axis.horizontal,
                          child: Row(
                            children: AcademicTaskType.values
                                .map(
                                  (t) => Padding(
                                    padding:
                                        const EdgeInsetsDirectional.only(end: 8),
                                    child: FilterChip(
                                      label: Text(t.arabicLabel),
                                      selected: _selectedType == t,
                                      selectedColor: scheme.secondaryContainer,
                                      onSelected: (_) => setState(
                                        () => _selectedType =
                                            _selectedType == t ? null : t,
                                      ),
                                    ),
                                  ),
                                )
                                .toList(),
                          ),
                        ),
                      ],
                    ],
                  ),
                ),
              ),
              const SizedBox(height: 12),

              if (tasks.isEmpty)
                EmptyAcademicState(
                  icon: Icons.event_available_rounded,
                  title: 'لا توجد مهام مطابقة حاليًا',
                  subtitle: scoped.isEmpty
                      ? 'ستظهر هنا الواجبات والمشاريع والمواعيد الأكاديمية الموجهة لمجموعتك.'
                      : 'جرّب تغيير التصفية أو مسح البحث لعرض جميع المهام.',
                  action: hasCustomFilters
                      ? OutlinedButton(
                          onPressed: () => setState(() {
                            _searchQuery = '';
                            _statusFilter = _TaskStatusFilter.all;
                            _selectedType = null;
                          }),
                          child: const Text('عرض كل المهام'),
                        )
                      : null,
                )
              else ...[
                if (urgentOrOverdue.isNotEmpty) ...[
                  _TaskSectionHeader(
                    title: 'مواعيد عاجلة ومتأخرة',
                    count: urgentOrOverdue.length,
                  ),
                  const SizedBox(height: 6),
                  for (final task in urgentOrOverdue)
                    _buildTaskCard(context, task, scheme, now),
                ],
                if (upcoming.isNotEmpty) ...[
                  _TaskSectionHeader(
                    title: 'المهام والواجبات القادمة',
                    count: upcoming.length,
                  ),
                  const SizedBox(height: 6),
                  for (final task in upcoming)
                    _buildTaskCard(context, task, scheme, now),
                ],
                if (completedList.isNotEmpty) ...[
                  _TaskSectionHeader(
                    title: 'المهام المكتملة',
                    count: completedList.length,
                  ),
                  const SizedBox(height: 6),
                  for (final task in completedList)
                    _buildTaskCard(context, task, scheme, now),
                ],
              ],
            ],
          ),
        ),
      ),
    );
  }

  Widget _buildTaskCard(
    BuildContext context,
    AcademicTask task,
    ColorScheme scheme,
    int nowMillis,
  ) {
    final done = widget.completedTaskIds.contains(task.id);
    final isOverdue = !done && task.dueAtMillis > 0 && task.dueAtMillis < nowMillis;
    final isUrgent = !done &&
        !isOverdue &&
        task.dueAtMillis > 0 &&
        (task.dueAtMillis - nowMillis) <= const Duration(hours: 48).inMilliseconds;
    final dueLabel = task.dueAtMillis > 0
        ? DateFormat('yyyy/MM/dd – HH:mm').format(
            DateTime.fromMillisecondsSinceEpoch(task.dueAtMillis),
          )
        : 'غير محدد';

    return Card(
      margin: const EdgeInsets.only(bottom: 10),
      child: InkWell(
        borderRadius: BorderRadius.circular(18),
        onTap: () => _openTaskDetails(context, task),
        child: Padding(
          padding: const EdgeInsets.all(14),
          child: Column(
            crossAxisAlignment: CrossAxisAlignment.start,
            children: [
              Row(
                crossAxisAlignment: CrossAxisAlignment.start,
                children: [
                  SizedBox(
                    width: 48,
                    height: 48,
                    child: Checkbox(
                      key: ValueKey<String>('task_checkbox_${task.id}'),
                      value: done,
                      onChanged: (v) async {
                        await ref.read(tasksServiceProvider).toggleTaskCompleted(
                              uid: widget.profile.uid,
                              task: task,
                              completed: v ?? false,
                            );
                      },
                    ),
                  ),
                  Expanded(
                    child: Column(
                      crossAxisAlignment: CrossAxisAlignment.start,
                      children: [
                        Wrap(
                          spacing: 6,
                          runSpacing: 6,
                          children: [
                            StatusChip(
                              label: task.taskType.arabicLabel,
                              backgroundColor: scheme.primaryContainer,
                              foregroundColor: scheme.onPrimaryContainer,
                            ),
                            if (isOverdue)
                              StatusChip(
                                label: 'متأخرة',
                                backgroundColor: scheme.errorContainer,
                                foregroundColor: scheme.onErrorContainer,
                              )
                            else if (isUrgent)
                              StatusChip(
                                label: 'قريبة الموعد',
                                backgroundColor: scheme.tertiaryContainer,
                                foregroundColor: scheme.onTertiaryContainer,
                              ),
                          ],
                        ),
                        const SizedBox(height: 6),
                        Text(
                          task.title,
                          style:
                              Theme.of(context).textTheme.titleMedium?.copyWith(
                                    fontWeight: FontWeight.bold,
                                    decoration: done
                                        ? TextDecoration.lineThrough
                                        : null,
                                  ),
                        ),
                        const SizedBox(height: 4),
                        Text(
                          '${task.courseName} (${task.courseCode}) • التسليم: $dueLabel',
                          style: Theme.of(context)
                              .textTheme
                              .bodySmall
                              ?.copyWith(color: scheme.onSurfaceVariant),
                        ),
                      ],
                    ),
                  ),
                ],
              ),
              if (task.attachments.isNotEmpty) ...[
                const SizedBox(height: 8),
                Row(
                  children: [
                    Icon(
                      Icons.attach_file_rounded,
                      size: 16,
                      color: scheme.primary,
                    ),
                    const SizedBox(width: 4),
                    Text(
                      AppStrings.taskAttachmentsTitle(task.attachments.length),
                      style: Theme.of(context).textTheme.labelMedium?.copyWith(
                            color: scheme.primary,
                            fontWeight: FontWeight.w600,
                          ),
                    ),
                  ],
                ),
              ],
            ],
          ),
        ),
      ),
    );
  }

  Future<void> _openTaskDetails(BuildContext context, AcademicTask task) async {
    final root = _cacheRoot;
    await showModalBottomSheet<void>(
      context: context,
      isScrollControlled: true,
      showDragHandle: true,
      builder: (ctx) => StatefulBuilder(
        builder: (ctx, setSheetState) => SafeArea(
          child: Padding(
            padding: const EdgeInsets.fromLTRB(20, 8, 20, 24),
            child: SingleChildScrollView(
              child: Column(
                crossAxisAlignment: CrossAxisAlignment.start,
                mainAxisSize: MainAxisSize.min,
                children: [
                  Text(
                    task.title,
                    style: Theme.of(ctx)
                        .textTheme
                        .titleLarge
                        ?.copyWith(fontWeight: FontWeight.bold),
                  ),
                  const SizedBox(height: 6),
                  Text('${task.courseName} (${task.courseCode})'),
                  const SizedBox(height: 12),
                  Text(task.description),
                  if (task.submissionInstructions.trim().isNotEmpty) ...[
                    const SizedBox(height: 12),
                    Text(
                      'تعليمات التسليم:',
                      style: Theme.of(ctx)
                          .textTheme
                          .titleSmall
                          ?.copyWith(fontWeight: FontWeight.bold),
                    ),
                    const SizedBox(height: 4),
                    Text(task.submissionInstructions),
                  ],
                  if (task.attachments.isNotEmpty) ...[
                    const SizedBox(height: 16),
                    Text(
                      AppStrings.taskAttachmentsTitle(task.attachments.length),
                      style: Theme.of(ctx)
                          .textTheme
                          .titleSmall
                          ?.copyWith(fontWeight: FontWeight.bold),
                    ),
                    const SizedBox(height: 8),
                    for (var i = 0; i < task.attachments.length; i++)
                      _buildAttachmentTile(
                        ctx,
                        task.attachments[i],
                        'task_${task.id}_$i',
                        root,
                        () => setSheetState(() {}),
                      ),
                  ],
                ],
              ),
            ),
          ),
        ),
      ),
    );
  }

  Widget _buildAttachmentTile(
    BuildContext ctx,
    PostAttachment att,
    String tagSuffix,
    Directory? cacheRoot,
    VoidCallback onDownloaded,
  ) {
    final isCached = cacheRoot != null &&
        OfflineCacheRegistry.isAttachmentCached(
          cacheRootDir: cacheRoot,
          fileName: att.fileName,
          mimeType: att.mimeType,
          urlOrReference: att.urlOrReference,
        );
    return Card(
      margin: const EdgeInsets.only(bottom: 8),
      child: ListTile(
        leading: const Icon(Icons.insert_drive_file_outlined),
        title: Text(att.fileName),
        subtitle: Wrap(
          spacing: 8,
          crossAxisAlignment: WrapCrossAlignment.center,
          children: [
            Text(att.formattedSize),
            if (isCached) OfflineAvailableBadge(tagSuffix: tagSuffix),
          ],
        ),
        trailing: IconButton(
          tooltip: isCached ? 'فتح الملف' : 'تنزيل وفتح',
          icon: Icon(
            isCached ? Icons.open_in_new_rounded : Icons.download_rounded,
          ),
          onPressed: () async {
            if (att.urlOrReference.trim().isEmpty) {
              ScaffoldMessenger.of(context).showSnackBar(
                const SnackBar(content: Text(AppStrings.taskAttachmentInvalidLink)),
              );
              return;
            }
            try {
              final storage = ref.read(cloudStorageServiceProvider);
              final file = await storage.downloadAttachment(
                fileName: att.fileName,
                mimeType: att.mimeType,
                urlOrReference: att.urlOrReference,
              );
              onDownloaded();
              await storage.openLocalFile(file);
            } catch (_) {
              if (mounted) {
                ScaffoldMessenger.of(context).showSnackBar(
                  const SnackBar(
                    content: Text(AppStrings.taskAttachmentDownloadError),
                  ),
                );
              }
            }
          },
        ),
      ),
    );
  }

  Future<void> _openCreateTaskDialog(BuildContext context) async {
    final titleCtrl = TextEditingController();
    final descCtrl = TextEditingController();
    final codeCtrl = TextEditingController(
      text: widget.profile.assignedCourseCodes.isNotEmpty
          ? widget.profile.assignedCourseCodes.first
          : '',
    );
    final courseNameCtrl = TextEditingController();
    final instrCtrl = TextEditingController();
    var taskType = AcademicTaskType.assignment;
    var priority = TaskPriority.medium;
    var year = AcademicYear.all;
    var dueDate = DateTime.now().add(const Duration(days: 7));
    final pendingFiles = <PendingTaskAttachment>[];
    String? pickerErr;

    final dept = widget.departments
        .where((d) => d.id == widget.activeDepartmentId)
        .firstOrNull;

    final confirmed = await showDialog<bool>(
      context: context,
      builder: (ctx) => StatefulBuilder(
        builder: (ctx, setModalState) => AlertDialog(
          title: const Text('إضافة مهمة / تكليف جديد'),
          content: SingleChildScrollView(
            child: Column(
              mainAxisSize: MainAxisSize.min,
              crossAxisAlignment: CrossAxisAlignment.start,
              children: [
                TextField(
                  controller: titleCtrl,
                  decoration: const InputDecoration(labelText: 'عنوان المهمة'),
                ),
                const SizedBox(height: 8),
                TextField(
                  controller: codeCtrl,
                  decoration: const InputDecoration(labelText: 'رمز المقرر'),
                ),
                const SizedBox(height: 8),
                TextField(
                  controller: courseNameCtrl,
                  decoration: const InputDecoration(labelText: 'اسم المقرر'),
                ),
                const SizedBox(height: 8),
                TextField(
                  controller: descCtrl,
                  decoration: const InputDecoration(labelText: 'وصف المهمة'),
                  maxLines: 3,
                ),
                const SizedBox(height: 8),
                TextField(
                  controller: instrCtrl,
                  decoration:
                      const InputDecoration(labelText: 'تعليمات التسليم (اختياري)'),
                ),
                const SizedBox(height: 8),
                DropdownButtonFormField<AcademicTaskType>(
                  value: taskType,
                  decoration: const InputDecoration(labelText: 'نوع المهمة'),
                  items: [
                    for (final t in AcademicTaskType.values)
                      DropdownMenuItem(value: t, child: Text(t.arabicLabel)),
                  ],
                  onChanged: (v) {
                    if (v != null) setModalState(() => taskType = v);
                  },
                ),
                const SizedBox(height: 8),
                DropdownButtonFormField<TaskPriority>(
                  value: priority,
                  decoration: const InputDecoration(labelText: 'الأولوية'),
                  items: [
                    for (final p in TaskPriority.values)
                      DropdownMenuItem(value: p, child: Text(p.arabicLabel)),
                  ],
                  onChanged: (v) {
                    if (v != null) setModalState(() => priority = v);
                  },
                ),
                const SizedBox(height: 8),
                DropdownButtonFormField<AcademicYear>(
                  value: year,
                  decoration: const InputDecoration(labelText: 'السنة المستهدفة'),
                  items: [
                    for (final y in AcademicYear.values)
                      DropdownMenuItem(value: y, child: Text(y.arabicLabel)),
                  ],
                  onChanged: (v) {
                    if (v != null) setModalState(() => year = v);
                  },
                ),
                ListTile(
                  contentPadding: EdgeInsets.zero,
                  title: const Text('موعد التسليم'),
                  subtitle: Text(DateFormat('yyyy-MM-dd').format(dueDate)),
                  trailing: const Icon(Icons.event_rounded),
                  onTap: () async {
                    final picked = await showDatePicker(
                      context: ctx,
                      initialDate: dueDate,
                      firstDate: DateTime.now(),
                      lastDate: DateTime.now().add(const Duration(days: 365)),
                    );
                    if (picked != null) setModalState(() => dueDate = picked);
                  },
                ),
                const Divider(),
                Text(
                  AppStrings.taskAttachmentsHelper,
                  style: Theme.of(ctx).textTheme.bodySmall,
                ),
                const SizedBox(height: 6),
                OutlinedButton.icon(
                  onPressed: () async {
                    final res = await FilePicker.platform.pickFiles();
                    if (res == null || res.files.isEmpty) return;
                    final f = res.files.first;
                    if (f.path == null) return;
                    final localFile = File(f.path!);
                    final mime = TaskAttachmentPolicy.inferMimeType(f.name);
                    final err = TaskAttachmentPolicy.validateCandidate(
                      currentCount: pendingFiles.length,
                      fileName: f.name,
                      mimeType: mime,
                      fileSizeBytes: f.size,
                    );
                    if (err != null) {
                      setModalState(() => pickerErr = err);
                      return;
                    }
                    setModalState(() {
                      pickerErr = null;
                      pendingFiles.add(
                        PendingTaskAttachment(
                          file: localFile,
                          fileName: f.name,
                          mimeType: mime,
                          fileSizeBytes: f.size,
                        ),
                      );
                    });
                  },
                  icon: const Icon(Icons.attach_file_rounded),
                  label: const Text(AppStrings.taskAttachFileButton),
                ),
                if (pickerErr != null)
                  Padding(
                    padding: const EdgeInsets.only(top: 6),
                    child: Text(
                      pickerErr!,
                      style: TextStyle(color: Theme.of(ctx).colorScheme.error),
                    ),
                  ),
                for (var i = 0; i < pendingFiles.length; i++)
                  ListTile(
                    dense: true,
                    contentPadding: EdgeInsets.zero,
                    title: Text(pendingFiles[i].fileName),
                    subtitle: const Text(AppStrings.taskAttachmentPendingUpload),
                    trailing: IconButton(
                      icon: const Icon(Icons.close_rounded),
                      onPressed: () =>
                          setModalState(() => pendingFiles.removeAt(i)),
                    ),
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
              child: const Text('نشر المهمة'),
            ),
          ],
        ),
      ),
    );

    if (confirmed != true || !mounted) return;
    if (titleCtrl.text.trim().isEmpty || codeCtrl.text.trim().isEmpty) {
      ScaffoldMessenger.of(context).showSnackBar(
        const SnackBar(content: Text('يرجى إدخال عنوان المهمة ورمز المقرر.')),
      );
      return;
    }

    try {
      await ref.read(tasksServiceProvider).createTask(
            actor: widget.profile,
            collegeId: dept?.collegeId ?? widget.profile.collegeId,
            departmentId: widget.activeDepartmentId,
            majorId: '',
            groupId: '',
            academicYear: year,
            courseCode: codeCtrl.text,
            courseName: courseNameCtrl.text.trim().isEmpty
                ? codeCtrl.text.trim()
                : courseNameCtrl.text.trim(),
            title: titleCtrl.text,
            description: descCtrl.text,
            taskType: taskType,
            priority: priority,
            dueAtMillis: dueDate.millisecondsSinceEpoch,
            submissionInstructions: instrCtrl.text,
            pendingAttachments: pendingFiles,
            onProgress: (st) {
              if (mounted) setState(() => _uploadState = st);
            },
          );
      if (mounted) {
        ScaffoldMessenger.of(context).showSnackBar(
          const SnackBar(content: Text('تم نشر المهمة بنجاح.')),
        );
      }
    } catch (e) {
      if (mounted) {
        setState(() => _uploadState = const UploadProgressState());
        ScaffoldMessenger.of(context).showSnackBar(
          SnackBar(content: Text('تعذر نشر المهمة: $e')),
        );
      }
    }
  }
}

class _TaskHeroPresetPill extends StatelessWidget {
  const _TaskHeroPresetPill({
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

class _TaskSectionHeader extends StatelessWidget {
  const _TaskSectionHeader({required this.title, required this.count});

  final String title;
  final int count;

  @override
  Widget build(BuildContext context) {
    final scheme = Theme.of(context).colorScheme;
    return Padding(
      padding: const EdgeInsets.only(top: 6),
      child: Row(
        mainAxisAlignment: MainAxisAlignment.spaceBetween,
        children: [
          Text(
            title,
            style: Theme.of(context).textTheme.titleMedium?.copyWith(
                  color: scheme.primary,
                  fontWeight: FontWeight.w700,
                ),
          ),
          Text(
            '$count مهمة',
            style: Theme.of(context)
                .textTheme
                .labelMedium
                ?.copyWith(color: scheme.onSurfaceVariant),
          ),
        ],
      ),
    );
  }
}


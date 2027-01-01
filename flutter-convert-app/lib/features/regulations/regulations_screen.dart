import 'dart:io';

import 'package:file_picker/file_picker.dart';
import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:path_provider/path_provider.dart';

import '../../core/l10n/app_strings.dart';
import '../../core/models/academic_enums.dart';
import '../../core/models/academic_post.dart';
import '../../core/models/user_profile.dart';
import '../../core/services/user_preferences_service.dart';
import '../../core/storage/cloud_storage_service.dart';
import '../../core/storage/offline_cache_registry.dart';
import '../../core/theme/app_colors.dart';
import '../../core/ui/shared_widgets.dart';
import 'regulation_document.dart';
import 'regulations_service.dart';

class RegulationsScreen extends ConsumerStatefulWidget {
  const RegulationsScreen({
    super.key,
    required this.profile,
    required this.activeDepartmentId,
    required this.regulations,
    this.initialSavedOnly = false,
    this.cacheRootOverride,
  });

  final UserProfile profile;
  final String activeDepartmentId;
  final List<RegulationDocument> regulations;
  final bool initialSavedOnly;

  /// Optional override allowing widget tests to verify deterministic offline cache
  /// badges without requiring platform channel mocking for `path_provider`.
  final Directory? cacheRootOverride;

  @override
  ConsumerState<RegulationsScreen> createState() => _RegulationsScreenState();
}

class _RegulationsScreenState extends ConsumerState<RegulationsScreen> {
  RegulationScope? _scopeFilter;
  String _query = '';
  late bool _showSavedOnly;
  Directory? _cacheRoot;
  final Set<String> _downloadingIds = {};
  UploadProgressState _uploadState = const UploadProgressState();

  @override
  void initState() {
    super.initState();
    _showSavedOnly = widget.initialSavedOnly;
    _initCacheRoot();
  }

  @override
  void didUpdateWidget(covariant RegulationsScreen oldWidget) {
    super.didUpdateWidget(oldWidget);
    if (widget.initialSavedOnly != oldWidget.initialSavedOnly) {
      _showSavedOnly = widget.initialSavedOnly;
    }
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

  bool get _canUpload =>
      widget.profile.isSystemAdmin ||
      widget.profile.canManageDepartmentContentIn(widget.activeDepartmentId);

  List<RegulationDocument> _filtered(Set<String> bookmarkedIds) {
    final q = _query.trim().toLowerCase();
    return widget.regulations.where((doc) {
      if (_scopeFilter != null && doc.scope != _scopeFilter) return false;
      if (_showSavedOnly && !bookmarkedIds.contains(doc.id)) return false;
      if (q.isEmpty) return true;
      return doc.title.toLowerCase().contains(q) ||
          doc.summary.toLowerCase().contains(q) ||
          doc.documentCode.toLowerCase().contains(q) ||
          doc.searchableText.toLowerCase().contains(q);
    }).toList();
  }

  Future<void> _toggleBookmark(RegulationDocument doc) async {
    final added = await ref
        .read(userPreferencesProvider.notifier)
        .toggleRegulationBookmark(widget.profile.uid, doc.id);
    if (mounted) {
      ScaffoldMessenger.of(context).showSnackBar(
        SnackBar(
          content: Text(
            added
                ? AppStrings.bookmarkAddedFeedback
                : AppStrings.bookmarkRemovedFeedback,
          ),
        ),
      );
    }
  }

  Future<void> _downloadOrOpen(RegulationDocument doc) async {
    if (doc.pdfUrl.trim().isEmpty) {
      ScaffoldMessenger.of(context).showSnackBar(
        const SnackBar(content: Text('لا يوجد ملف PDF مرفق لهذه اللائحة.')),
      );
      return;
    }
    setState(() => _downloadingIds.add(doc.id));
    try {
      final storage = ref.read(cloudStorageServiceProvider);
      final file = await storage.downloadRegulationPdf(
        regulationId: doc.id,
        fileName: doc.fileName,
        documentCode: doc.documentCode,
        pdfUrl: doc.pdfUrl,
      );
      if (mounted) setState(() {});
      await storage.openLocalFile(file);
    } catch (e) {
      if (mounted) {
        ScaffoldMessenger.of(context).showSnackBar(
          SnackBar(content: Text('تعذر تنزيل أو فتح اللائحة: $e')),
        );
      }
    } finally {
      if (mounted) setState(() => _downloadingIds.remove(doc.id));
    }
  }

  @override
  Widget build(BuildContext context) {
    final prefs = ref.watch(userPreferencesProvider);
    final bookmarkedIds = prefs.bookmarkedRegulationIds;
    final docs = _filtered(bookmarkedIds);
    final scheme = Theme.of(context).colorScheme;
    final brightness = Theme.of(context).brightness;
    final cacheRoot = widget.cacheRootOverride ?? _cacheRoot;
    final totalCount = widget.regulations.length;
    final savedCount = widget.regulations
        .where((r) => bookmarkedIds.contains(r.id))
        .length;
    final universityCount = widget.regulations
        .where((r) => r.scope == RegulationScope.university)
        .length;
    final departmentCount = widget.regulations
        .where((r) => r.scope == RegulationScope.department)
        .length;

    return Scaffold(
      backgroundColor: Colors.transparent,
      floatingActionButton: _canUpload
          ? FloatingActionButton.extended(
              key: const ValueKey<String>('regulations_upload_fab'),
              onPressed: () => _openUploadDialog(context),
              icon: const Icon(Icons.upload_file_rounded),
              label: Text(
                widget.profile.isSystemAdmin
                    ? 'إضافة لائحة PDF جديدة'
                    : 'إضافة لائحة قسم PDF',
              ),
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
              // Teal Gradient Summary Header matching Kotlin RegulationsSummaryHeaderCard
              Container(
                decoration: BoxDecoration(
                  borderRadius: BorderRadius.circular(22),
                  gradient: LinearGradient(
                    colors: AppColors.heroGradient(brightness),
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
                                'اللوائح والأنظمة الأكاديمية',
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
                                '$universityCount لائحة جامعة • $departmentCount لائحة قسم',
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
                        Container(
                          padding: const EdgeInsets.symmetric(
                            horizontal: 12,
                            vertical: 6,
                          ),
                          decoration: BoxDecoration(
                            color: scheme.secondary,
                            borderRadius: BorderRadius.circular(14),
                          ),
                          child: Column(
                            children: [
                              Text(
                                (!widget.profile.isStaff &&
                                        !widget.profile.isFacultyMember)
                                    ? widget.profile.academicYear.arabicLabel
                                    : 'ملفات PDF',
                                style: Theme.of(context)
                                    .textTheme
                                    .labelSmall
                                    ?.copyWith(color: scheme.onSecondary),
                              ),
                              Text(
                                '$totalCount وثيقة',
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
                      ],
                    ),
                    const SizedBox(height: 12),
                    SingleChildScrollView(
                      scrollDirection: Axis.horizontal,
                      child: Row(
                        children: [
                          _RegScopePill(
                            label: 'الكل ($totalCount)',
                            selected: _scopeFilter == null,
                            onTap: () => setState(() => _scopeFilter = null),
                          ),
                          const SizedBox(width: 8),
                          _RegScopePill(
                            label: 'لوائح الجامعة ($universityCount)',
                            selected:
                                _scopeFilter == RegulationScope.university,
                            onTap: () => setState(
                              () => _scopeFilter = RegulationScope.university,
                            ),
                          ),
                          const SizedBox(width: 8),
                          _RegScopePill(
                            label: 'لوائح القسم ($departmentCount)',
                            selected:
                                _scopeFilter == RegulationScope.department,
                            onTap: () => setState(
                              () => _scopeFilter = RegulationScope.department,
                            ),
                          ),
                        ],
                      ),
                    ),
                  ],
                ),
              ),
              const SizedBox(height: 12),

              FlutterPillSearchBar(
                query: _query,
                onQueryChange: (v) => setState(() => _query = v),
                placeholderText: 'ابحث بالعنوان أو رمز اللائحة...',
                resultCountLabel:
                    _query.trim().isNotEmpty ? '${docs.length}' : null,
                testKey: 'reg_search_input',
              ),
              const SizedBox(height: 10),

              Row(
                children: [
                  FilterChip(
                    key: const ValueKey<String>('reg_filter_saved'),
                    selected: _showSavedOnly,
                    selectedColor: scheme.secondaryContainer,
                    avatar: Icon(
                      _showSavedOnly
                          ? Icons.bookmark_rounded
                          : Icons.bookmark_border_rounded,
                      size: 16,
                      color: _showSavedOnly
                          ? scheme.onSecondaryContainer
                          : scheme.onSurfaceVariant,
                    ),
                    label: Text('${AppStrings.filterSavedChip} ($savedCount)'),
                    onSelected: (_) =>
                        setState(() => _showSavedOnly = !_showSavedOnly),
                  ),
                ],
              ),
              const SizedBox(height: 10),

              if (docs.isEmpty)
                EmptyAcademicState(
                  icon: _showSavedOnly
                      ? Icons.bookmark_border_rounded
                      : Icons.picture_as_pdf_rounded,
                  title: _showSavedOnly
                      ? AppStrings.emptySavedRegulationsTitle
                      : 'لا توجد لوائح PDF مطابقة للتصفية',
                  subtitle: _showSavedOnly
                      ? AppStrings.emptySavedRegulationsSubtitle
                      : widget.regulations.isEmpty
                          ? 'لم تُضف لوائح الجامعة أو القسم بعد.'
                          : 'جرّب تغيير البحث أو مسح التصفية لعرض جميع اللوائح.',
                  action: (_scopeFilter != null ||
                          _query.trim().isNotEmpty ||
                          _showSavedOnly)
                      ? OutlinedButton(
                          onPressed: () => setState(() {
                            _scopeFilter = null;
                            _query = '';
                            _showSavedOnly = false;
                          }),
                          child: const Text('عرض كل اللوائح'),
                        )
                      : null,
                )
              else
                for (final doc in docs)
                  _buildRegulationCard(
                    context,
                    doc,
                    scheme,
                    cacheRoot,
                    isBookmarked: bookmarkedIds.contains(doc.id),
                  ),
            ],
          ),
        ),
      ),
    );
  }

  Widget _buildRegulationCard(
    BuildContext context,
    RegulationDocument doc,
    ColorScheme scheme,
    Directory? cacheRoot, {
    required bool isBookmarked,
  }) {
    final isCached = cacheRoot != null &&
        OfflineCacheRegistry.isRegulationCached(
          cacheRootDir: cacheRoot,
          regulationId: doc.id,
          fileName: doc.fileName,
          documentCode: doc.documentCode,
        );
    final isDownloading = _downloadingIds.contains(doc.id);
    final isUniversity = doc.scope == RegulationScope.university;
    final accentColor = isUniversity ? scheme.primary : scheme.secondary;
    final scopeBg =
        isUniversity ? scheme.primaryContainer : scheme.secondaryContainer;
    final scopeFg =
        isUniversity ? scheme.onPrimaryContainer : scheme.onSecondaryContainer;

    return Card(
      key: ValueKey<String>('regulation_card_${doc.id}'),
      margin: const EdgeInsets.only(bottom: 12),
      clipBehavior: Clip.antiAlias,
      child: InkWell(
        onTap: isDownloading ? null : () => _downloadOrOpen(doc),
        child: IntrinsicHeight(
          child: Row(
            crossAxisAlignment: CrossAxisAlignment.stretch,
            children: [
              Container(width: 6, color: accentColor),
              Expanded(
                child: Padding(
                  padding: const EdgeInsets.all(14),
                  child: Column(
                    crossAxisAlignment: CrossAxisAlignment.start,
                    children: [
                      Row(
                        children: [
                          Expanded(
                            child: Wrap(
                              spacing: 6,
                              runSpacing: 6,
                              crossAxisAlignment: WrapCrossAlignment.center,
                              children: [
                                Container(
                                  padding: const EdgeInsets.symmetric(
                                    horizontal: 8,
                                    vertical: 4,
                                  ),
                                  decoration: BoxDecoration(
                                    color: scopeBg,
                                    borderRadius: BorderRadius.circular(8),
                                  ),
                                  child: Row(
                                    mainAxisSize: MainAxisSize.min,
                                    children: [
                                      Icon(
                                        isUniversity
                                            ? Icons.account_balance_rounded
                                            : Icons.gavel_rounded,
                                        size: 14,
                                        color: scopeFg,
                                      ),
                                      const SizedBox(width: 4),
                                      Text(
                                        doc.scope.arabicLabel,
                                        style: Theme.of(context)
                                            .textTheme
                                            .labelSmall
                                            ?.copyWith(
                                              color: scopeFg,
                                              fontWeight: FontWeight.w700,
                                            ),
                                      ),
                                    ],
                                  ),
                                ),
                                if (isCached)
                                  OfflineAvailableBadge(
                                    tagSuffix: 'reg_${doc.id}',
                                  ),
                              ],
                            ),
                          ),
                          const SizedBox(width: 6),
                          Container(
                            padding: const EdgeInsets.symmetric(
                              horizontal: 8,
                              vertical: 4,
                            ),
                            decoration: BoxDecoration(
                              color: scheme.surfaceContainerHighest,
                              borderRadius: BorderRadius.circular(8),
                            ),
                            child: Text(
                              doc.documentCode,
                              style: Theme.of(context)
                                  .textTheme
                                  .labelMedium
                                  ?.copyWith(
                                    color: scheme.onSurfaceVariant,
                                    fontWeight: FontWeight.w700,
                                  ),
                            ),
                          ),
                        ],
                      ),
                      const SizedBox(height: 8),
                      Text(
                        doc.title,
                        style: Theme.of(context)
                            .textTheme
                            .titleMedium
                            ?.copyWith(fontWeight: FontWeight.w700),
                      ),
                      if (doc.summary.trim().isNotEmpty) ...[
                        const SizedBox(height: 6),
                        Text(
                          doc.summary,
                          style: Theme.of(context)
                              .textTheme
                              .bodyMedium
                              ?.copyWith(color: scheme.onSurfaceVariant),
                          maxLines: 3,
                          overflow: TextOverflow.ellipsis,
                        ),
                      ],
                      const SizedBox(height: 8),
                      Row(
                        children: [
                          Icon(
                            Icons.picture_as_pdf_rounded,
                            size: 16,
                            color: scheme.tertiary,
                          ),
                          const SizedBox(width: 6),
                          Expanded(
                            child: Text(
                              '${doc.fileName} • ${doc.fileSizeLabel.isEmpty ? 'PDF' : doc.fileSizeLabel} • v${doc.version}',
                              style: Theme.of(context).textTheme.labelSmall,
                              maxLines: 1,
                              overflow: TextOverflow.ellipsis,
                            ),
                          ),
                        ],
                      ),
                      const SizedBox(height: 10),
                      Divider(
                        height: 1,
                        color: scheme.outline.withValues(alpha: 0.2),
                      ),
                      const SizedBox(height: 10),
                      Row(
                        children: [
                          Expanded(
                            child: FilledButton.icon(
                              key: ValueKey<String>('regulation_open_${doc.id}'),
                              onPressed: isDownloading
                                  ? null
                                  : () => _downloadOrOpen(doc),
                              icon: isDownloading
                                  ? const SizedBox(
                                      width: 16,
                                      height: 16,
                                      child: CircularProgressIndicator(
                                        strokeWidth: 2,
                                        color: Colors.white,
                                      ),
                                    )
                                  : Icon(
                                      isCached
                                          ? Icons.visibility_rounded
                                          : Icons.download_rounded,
                                      size: 18,
                                    ),
                                label: Text(
                                  isDownloading
                                      ? AppStrings.regulationDownloading
                                      : isCached
                                          ? AppStrings.regulationViewPdf
                                          : AppStrings.regulationDownload,
                                ),
                              ),
                            ),
                            const SizedBox(width: 8),
                            IconButton(
                              key: ValueKey<String>(
                                'bookmark_regulation_${doc.id}',
                              ),
                              tooltip: isBookmarked
                                  ? AppStrings.bookmarkRemoveCd
                                  : AppStrings.bookmarkAddCd,
                              onPressed: () => _toggleBookmark(doc),
                              icon: Icon(
                                isBookmarked
                                    ? Icons.bookmark_rounded
                                    : Icons.bookmark_border_rounded,
                                color: isBookmarked
                                    ? scheme.secondary
                                    : scheme.onSurfaceVariant,
                              ),
                            ),
                          ],
                        ),
                    ],
                  ),
                ),
              ),
            ],
          ),
        ),
      ),
    );
  }

  Future<void> _openUploadDialog(BuildContext context) async {
    final codeCtrl = TextEditingController();
    final titleCtrl = TextEditingController();
    final summaryCtrl = TextEditingController();
    final versionCtrl = TextEditingController(text: '1.0');
    final dateCtrl = TextEditingController(text: '2026');
    var scope = widget.profile.isSystemAdmin
        ? RegulationScope.university
        : RegulationScope.department;
    File? pickedFile;
    String pickedName = '';
    int pickedSize = 0;

    final confirmed = await showDialog<bool>(
      context: context,
      builder: (ctx) => StatefulBuilder(
        builder: (ctx, setModalState) => AlertDialog(
          title: const Text('رفع لائحة أكاديمية (PDF)'),
          content: SingleChildScrollView(
            child: Column(
              mainAxisSize: MainAxisSize.min,
              children: [
                if (widget.profile.isSystemAdmin)
                  DropdownButtonFormField<RegulationScope>(
                    value: scope,
                    decoration: const InputDecoration(labelText: 'نطاق اللائحة'),
                    items: [
                      for (final s in RegulationScope.values)
                        DropdownMenuItem(value: s, child: Text(s.arabicLabel)),
                    ],
                    onChanged: (v) {
                      if (v != null) setModalState(() => scope = v);
                    },
                  ),
                const SizedBox(height: 8),
                TextField(
                  controller: codeCtrl,
                  decoration:
                      const InputDecoration(labelText: 'رمز الوثيقة (مثل REG-101)'),
                ),
                const SizedBox(height: 8),
                TextField(
                  controller: titleCtrl,
                  decoration: const InputDecoration(labelText: 'عنوان اللائحة'),
                ),
                const SizedBox(height: 8),
                TextField(
                  controller: summaryCtrl,
                  decoration: const InputDecoration(labelText: 'ملخص اللائحة'),
                  maxLines: 2,
                ),
                const SizedBox(height: 8),
                Row(
                  children: [
                    Expanded(
                      child: TextField(
                        controller: versionCtrl,
                        decoration: const InputDecoration(labelText: 'الإصدار'),
                      ),
                    ),
                    const SizedBox(width: 8),
                    Expanded(
                      child: TextField(
                        controller: dateCtrl,
                        decoration: const InputDecoration(labelText: 'تاريخ السريان'),
                      ),
                    ),
                  ],
                ),
                const SizedBox(height: 12),
                OutlinedButton.icon(
                  onPressed: () async {
                    final res = await FilePicker.platform.pickFiles(
                      type: FileType.custom,
                      allowedExtensions: const ['pdf'],
                    );
                    if (res == null || res.files.isEmpty) return;
                    final f = res.files.first;
                    if (f.path == null) return;
                    setModalState(() {
                      pickedFile = File(f.path!);
                      pickedName = f.name;
                      pickedSize = f.size;
                    });
                  },
                  icon: const Icon(Icons.picture_as_pdf_rounded),
                  label: Text(
                    pickedName.isEmpty ? 'اختيار ملف PDF' : pickedName,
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
              child: const Text('رفع وحفظ'),
            ),
          ],
        ),
      ),
    );

    if (confirmed != true || !mounted) return;
    if (pickedFile == null || titleCtrl.text.trim().isEmpty) {
      ScaffoldMessenger.of(context).showSnackBar(
        const SnackBar(content: Text('يرجى إدخال العنوان واختيار ملف PDF.')),
      );
      return;
    }

    try {
      await ref.read(regulationsServiceProvider).uploadAndSaveRegulation(
            actor: widget.profile,
            documentCode: codeCtrl.text.trim().isEmpty ? 'REG' : codeCtrl.text,
            title: titleCtrl.text,
            summary: summaryCtrl.text,
            version: versionCtrl.text,
            effectiveDateLabel: dateCtrl.text,
            scope: scope,
            departmentId: widget.activeDepartmentId,
            categoryLabel: scope.arabicLabel,
            pdfFile: pickedFile!,
            originalFileName: pickedName,
            fileSizeBytes: pickedSize,
            onProgress: (st) {
              if (mounted) setState(() => _uploadState = st);
            },
          );
      if (mounted) {
        ScaffoldMessenger.of(context).showSnackBar(
          const SnackBar(content: Text('تم رفع ونشر اللائحة بنجاح.')),
        );
      }
    } catch (e) {
      if (mounted) {
        setState(() => _uploadState = const UploadProgressState());
        ScaffoldMessenger.of(context).showSnackBar(
          SnackBar(content: Text('تعذر رفع اللائحة: $e')),
        );
      }
    }
  }
}

class _RegScopePill extends StatelessWidget {
  const _RegScopePill({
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
                  size: 15,
                  color: AppColors.deepAcademicTeal,
                ),
                const SizedBox(width: 5),
              ],
              Text(
                label,
                style: Theme.of(context).textTheme.labelMedium?.copyWith(
                      color: selected
                          ? AppColors.deepAcademicTeal
                          : Colors.white,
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


import 'package:collection/collection.dart';
import 'package:flutter/material.dart';
import 'package:intl/intl.dart';

import '../l10n/app_strings.dart';
import '../models/academic_catalog_models.dart';
import '../models/academic_enums.dart';
import '../models/academic_post.dart';
import '../theme/app_colors.dart';

enum PortalTab {
  feed('إعلانات القسم', Icons.campaign_rounded),
  schedule('الجدول', Icons.calendar_month_rounded),
  tasks('المهام', Icons.checklist_rounded),
  regulations('اللوائح', Icons.menu_book_rounded),
  notifications('التنبيهات', Icons.notifications_rounded),
  admin('الإدارة', Icons.admin_panel_settings_rounded),
  profile('الملف', Icons.person_rounded);

  const PortalTab(this.arabicLabel, this.icon);
  final String arabicLabel;
  final IconData icon;
}

class ArabicDateTimeFormatter {
  static String formatDate(int? millis) {
    if (millis == null || millis <= 0) return '—';
    try {
      return DateFormat('d MMM yyyy', 'ar').format(
        DateTime.fromMillisecondsSinceEpoch(millis),
      );
    } catch (_) {
      return DateFormat('yyyy/MM/dd').format(
        DateTime.fromMillisecondsSinceEpoch(millis),
      );
    }
  }

  static String formatDateTime(int? millis) {
    if (millis == null || millis <= 0) return 'الآن';
    try {
      return DateFormat('d MMM yyyy • h:mm a', 'ar').format(
        DateTime.fromMillisecondsSinceEpoch(millis),
      );
    } catch (_) {
      return DateFormat('yyyy/MM/dd HH:mm').format(
        DateTime.fromMillisecondsSinceEpoch(millis),
      );
    }
  }
}

class OfflineAvailableBadge extends StatelessWidget {
  const OfflineAvailableBadge({super.key, this.tagSuffix = ''});

  final String tagSuffix;

  @override
  Widget build(BuildContext context) {
    final scheme = Theme.of(context).colorScheme;
    final keyStr = tagSuffix.trim().isEmpty
        ? 'offline_available_badge'
        : 'offline_available_badge_$tagSuffix';
    return Semantics(
      label: AppStrings.offlineAvailableBadgeCd,
      child: Container(
        key: ValueKey<String>(keyStr),
        padding: const EdgeInsets.symmetric(horizontal: 8, vertical: 4),
        decoration: BoxDecoration(
          color: scheme.secondaryContainer,
          borderRadius: BorderRadius.circular(8),
        ),
        child: Row(
          mainAxisSize: MainAxisSize.min,
          children: [
            Icon(
              Icons.offline_pin_rounded,
              size: 14,
              color: scheme.onSecondaryContainer,
            ),
            const SizedBox(width: 4),
            Text(
              AppStrings.offlineAvailableBadge,
              style: Theme.of(context).textTheme.labelSmall?.copyWith(
                    fontWeight: FontWeight.w600,
                    color: scheme.onSecondaryContainer,
                  ),
            ),
          ],
        ),
      ),
    );
  }
}

class OfflineBanner extends StatelessWidget {
  const OfflineBanner({super.key});

  @override
  Widget build(BuildContext context) {
    final scheme = Theme.of(context).colorScheme;
    return Material(
      key: const ValueKey<String>('offline_connectivity_banner'),
      color: scheme.tertiaryContainer,
      child: Padding(
        padding: const EdgeInsets.symmetric(horizontal: 14, vertical: 10),
        child: Row(
          children: [
            Icon(
              Icons.cloud_off_rounded,
              size: 18,
              color: scheme.onTertiaryContainer,
              semanticLabel: AppStrings.offlineBannerIconCd,
            ),
            const SizedBox(width: 10),
            Expanded(
              child: Text(
                AppStrings.offlineBannerMessage,
                style: Theme.of(context).textTheme.bodySmall?.copyWith(
                      color: scheme.onTertiaryContainer,
                      fontWeight: FontWeight.w600,
                    ),
              ),
            ),
          ],
        ),
      ),
    );
  }
}

class CategoryBadge extends StatelessWidget {
  const CategoryBadge({super.key, required this.category});

  final PostCategory category;

  @override
  Widget build(BuildContext context) {
    final scheme = Theme.of(context).colorScheme;
    final isDark = Theme.of(context).brightness == Brightness.dark;
    final (IconData icon, Color bg, Color fg) = switch (category) {
      PostCategory.announcement => (
          Icons.campaign_rounded,
          scheme.primaryContainer,
          scheme.onPrimaryContainer,
        ),
      PostCategory.schedule => (
          Icons.calendar_month_rounded,
          scheme.secondaryContainer,
          scheme.onSecondaryContainer,
        ),
      PostCategory.regulation => (
          Icons.gavel_rounded,
          scheme.tertiaryContainer,
          scheme.onTertiaryContainer,
        ),
      PostCategory.document => (
          Icons.description_rounded,
          scheme.primaryContainer.withValues(alpha: 0.7),
          scheme.onPrimaryContainer,
        ),
      PostCategory.task => (
          Icons.assignment_turned_in_rounded,
          isDark ? AppColors.darkStatusPendingBg : AppColors.statusPendingBg,
          isDark ? AppColors.darkStatusPendingFg : AppColors.statusPendingFg,
        ),
    };

    return Container(
      padding: const EdgeInsets.symmetric(horizontal: 8, vertical: 4),
      decoration: BoxDecoration(
        color: bg,
        borderRadius: BorderRadius.circular(8),
      ),
      child: Row(
        mainAxisSize: MainAxisSize.min,
        children: [
          Icon(icon, size: 14, color: fg),
          const SizedBox(width: 4),
          Text(
            category.arabicLabel,
            style: Theme.of(context).textTheme.labelSmall?.copyWith(
                  color: fg,
                  fontWeight: FontWeight.w600,
                ),
          ),
        ],
      ),
    );
  }
}

class AnnouncementTypeBadge extends StatelessWidget {
  const AnnouncementTypeBadge({super.key, required this.type});

  final AnnouncementType type;

  @override
  Widget build(BuildContext context) {
    final scheme = Theme.of(context).colorScheme;
    final isDark = Theme.of(context).brightness == Brightness.dark;
    final (IconData icon, Color bg, Color fg) = switch (type) {
      AnnouncementType.generalNews => (
          Icons.newspaper_rounded,
          scheme.primaryContainer,
          scheme.onPrimaryContainer,
        ),
      AnnouncementType.academicUpdate => (
          Icons.campaign_rounded,
          scheme.secondaryContainer,
          scheme.onSecondaryContainer,
        ),
      AnnouncementType.urgent => (
          Icons.priority_high_rounded,
          isDark ? AppColors.darkStatusRejectedBg : AppColors.statusRejectedBg,
          isDark ? AppColors.darkStatusRejectedFg : AppColors.statusRejectedFg,
        ),
      AnnouncementType.examNotice => (
          Icons.assignment_rounded,
          isDark ? AppColors.darkStatusPendingBg : AppColors.statusPendingBg,
          isDark ? AppColors.darkStatusPendingFg : AppColors.statusPendingFg,
        ),
      AnnouncementType.event => (
          Icons.event_rounded,
          scheme.tertiaryContainer,
          scheme.onTertiaryContainer,
        ),
    };

    return Container(
      padding: const EdgeInsets.symmetric(horizontal: 8, vertical: 4),
      decoration: BoxDecoration(
        color: bg,
        borderRadius: BorderRadius.circular(8),
      ),
      child: Row(
        mainAxisSize: MainAxisSize.min,
        children: [
          Icon(icon, size: 14, color: fg),
          const SizedBox(width: 4),
          Text(
            type.arabicLabel,
            style: Theme.of(context).textTheme.labelSmall?.copyWith(
                  color: fg,
                  fontWeight: FontWeight.w700,
                ),
          ),
        ],
      ),
    );
  }
}

class PinnedAnnouncementBadge extends StatelessWidget {
  const PinnedAnnouncementBadge({super.key});

  @override
  Widget build(BuildContext context) {
    final scheme = Theme.of(context).colorScheme;
    return Container(
      padding: const EdgeInsets.symmetric(horizontal: 8, vertical: 4),
      decoration: BoxDecoration(
        color: scheme.secondaryContainer,
        borderRadius: BorderRadius.circular(8),
      ),
      child: Row(
        mainAxisSize: MainAxisSize.min,
        children: [
          Icon(Icons.push_pin_rounded, size: 13, color: scheme.secondary),
          const SizedBox(width: 4),
          Text(
            'مثبّت',
            style: Theme.of(context).textTheme.labelSmall?.copyWith(
                  color: scheme.onSecondaryContainer,
                  fontWeight: FontWeight.w700,
                ),
          ),
        ],
      ),
    );
  }
}

class StatusPill extends StatelessWidget {
  const StatusPill({
    super.key,
    required this.text,
    required this.bg,
    required this.fg,
  });

  final String text;
  final Color bg;
  final Color fg;

  @override
  Widget build(BuildContext context) {
    return Container(
      padding: const EdgeInsets.symmetric(horizontal: 10, vertical: 4),
      decoration: BoxDecoration(
        color: bg,
        borderRadius: BorderRadius.circular(999),
      ),
      child: Row(
        mainAxisSize: MainAxisSize.min,
        children: [
          Container(
            width: 6,
            height: 6,
            decoration: BoxDecoration(color: fg, shape: BoxShape.circle),
          ),
          const SizedBox(width: 5),
          Text(
            text,
            style: Theme.of(context).textTheme.labelSmall?.copyWith(
                  color: fg,
                  fontWeight: FontWeight.w600,
                ),
          ),
        ],
      ),
    );
  }
}

class VerificationStatusChip extends StatelessWidget {
  const VerificationStatusChip({super.key, required this.status});

  final VerificationStatus status;

  @override
  Widget build(BuildContext context) {
    final isDark = Theme.of(context).brightness == Brightness.dark;
    final (Color bg, Color fg) = switch (status) {
      VerificationStatus.approved => (
          isDark ? AppColors.darkStatusApprovedBg : AppColors.statusApprovedBg,
          isDark ? AppColors.darkStatusApprovedFg : AppColors.statusApprovedFg,
        ),
      VerificationStatus.pending => (
          isDark ? AppColors.darkStatusPendingBg : AppColors.statusPendingBg,
          isDark ? AppColors.darkStatusPendingFg : AppColors.statusPendingFg,
        ),
      VerificationStatus.rejected => (
          isDark ? AppColors.darkStatusRejectedBg : AppColors.statusRejectedBg,
          isDark ? AppColors.darkStatusRejectedFg : AppColors.statusRejectedFg,
        ),
      VerificationStatus.suspended => (
          isDark ? AppColors.darkStatusSuspendedBg : AppColors.statusSuspendedBg,
          isDark ? AppColors.darkStatusSuspendedFg : AppColors.statusSuspendedFg,
        ),
    };
    return StatusPill(text: status.arabicLabel, bg: bg, fg: fg);
  }
}

class PostStatusChip extends StatelessWidget {
  const PostStatusChip({super.key, required this.status});

  final PostStatus status;

  @override
  Widget build(BuildContext context) {
    final isDark = Theme.of(context).brightness == Brightness.dark;
    final (Color bg, Color fg) = switch (status) {
      PostStatus.published => (
          isDark ? AppColors.darkStatusApprovedBg : AppColors.statusApprovedBg,
          isDark ? AppColors.darkStatusApprovedFg : AppColors.statusApprovedFg,
        ),
      PostStatus.draft => (
          isDark ? AppColors.darkStatusPendingBg : AppColors.statusPendingBg,
          isDark ? AppColors.darkStatusPendingFg : AppColors.statusPendingFg,
        ),
      PostStatus.archived => (
          isDark ? AppColors.darkStatusSuspendedBg : AppColors.statusSuspendedBg,
          isDark ? AppColors.darkStatusSuspendedFg : AppColors.statusSuspendedFg,
        ),
      PostStatus.withdrawn => (
          isDark ? AppColors.darkStatusRejectedBg : AppColors.statusRejectedBg,
          isDark ? AppColors.darkStatusRejectedFg : AppColors.statusRejectedFg,
        ),
    };
    return StatusPill(text: status.arabicLabel, bg: bg, fg: fg);
  }
}

class StatusChip extends StatelessWidget {
  const StatusChip({
    super.key,
    required this.label,
    required this.backgroundColor,
    required this.foregroundColor,
  });

  final String label;
  final Color backgroundColor;
  final Color foregroundColor;

  @override
  Widget build(BuildContext context) {
    return StatusPill(text: label, bg: backgroundColor, fg: foregroundColor);
  }
}

class InteractiveQuickStatPill extends StatelessWidget {
  const InteractiveQuickStatPill({
    super.key,
    required this.icon,
    required this.value,
    required this.label,
    this.highlighted = false,
    required this.onTap,
    this.testKey,
  });

  final IconData icon;
  final String value;
  final String label;
  final bool highlighted;
  final VoidCallback onTap;
  final String? testKey;

  @override
  Widget build(BuildContext context) {
    final scheme = Theme.of(context).colorScheme;
    final containerColor =
        highlighted ? scheme.secondaryContainer : scheme.surface;
    final borderColor = highlighted
        ? scheme.secondary.withValues(alpha: 0.65)
        : scheme.outline.withValues(alpha: 0.55);
    final iconBg = highlighted
        ? scheme.secondary.withValues(alpha: 0.18)
        : scheme.primaryContainer.withValues(alpha: 0.65);
    final iconTint = highlighted ? scheme.secondary : scheme.primary;

    return Material(
      key: testKey == null ? null : ValueKey<String>(testKey!),
      color: containerColor,
      elevation: 1.5,
      shadowColor: Colors.black.withValues(alpha: 0.08),
      shape: RoundedRectangleBorder(
        borderRadius: BorderRadius.circular(16),
        side: BorderSide(color: borderColor),
      ),
      child: InkWell(
        onTap: onTap,
        borderRadius: BorderRadius.circular(16),
        child: Padding(
          padding: const EdgeInsets.symmetric(horizontal: 12, vertical: 10),
          child: Row(
            mainAxisSize: MainAxisSize.min,
            children: [
              Container(
                width: 34,
                height: 34,
                decoration: BoxDecoration(
                  color: iconBg,
                  shape: BoxShape.circle,
                ),
                child: Icon(icon, size: 18, color: iconTint),
              ),
              const SizedBox(width: 10),
              Column(
                crossAxisAlignment: CrossAxisAlignment.start,
                mainAxisSize: MainAxisSize.min,
                children: [
                  Text(
                    value,
                    style: Theme.of(context).textTheme.titleSmall?.copyWith(
                          fontWeight: FontWeight.w700,
                          color: highlighted
                              ? scheme.onSecondaryContainer
                              : scheme.onSurface,
                        ),
                  ),
                  Text(
                    label,
                    style: Theme.of(context).textTheme.labelSmall?.copyWith(
                          color: highlighted
                              ? scheme.onSecondaryContainer
                                  .withValues(alpha: 0.85)
                              : scheme.onSurfaceVariant,
                        ),
                  ),
                ],
              ),
            ],
          ),
        ),
      ),
    );
  }
}

class FlutterPillSearchBar extends StatefulWidget {
  const FlutterPillSearchBar({
    super.key,
    required this.query,
    required this.onQueryChange,
    required this.placeholderText,
    this.resultCountLabel,
    this.testKey,
  });

  final String query;
  final ValueChanged<String> onQueryChange;
  final String placeholderText;
  final String? resultCountLabel;
  final String? testKey;

  @override
  State<FlutterPillSearchBar> createState() => _FlutterPillSearchBarState();
}

class _FlutterPillSearchBarState extends State<FlutterPillSearchBar> {
  late final TextEditingController _controller;

  @override
  void initState() {
    super.initState();
    _controller = TextEditingController(text: widget.query);
  }

  @override
  void didUpdateWidget(covariant FlutterPillSearchBar oldWidget) {
    super.didUpdateWidget(oldWidget);
    if (widget.query != _controller.text) {
      _controller.value = TextEditingValue(
        text: widget.query,
        selection: TextSelection.collapsed(offset: widget.query.length),
      );
    }
  }

  @override
  void dispose() {
    _controller.dispose();
    super.dispose();
  }

  @override
  Widget build(BuildContext context) {
    final scheme = Theme.of(context).colorScheme;
    final hasQuery = widget.query.trim().isNotEmpty;
    return Material(
      color: scheme.surface,
      elevation: 2,
      shadowColor: Colors.black.withValues(alpha: 0.08),
      shape: RoundedRectangleBorder(
        borderRadius: BorderRadius.circular(28),
        side: BorderSide(
          color: hasQuery
              ? scheme.primary.withValues(alpha: 0.7)
              : scheme.outline.withValues(alpha: 0.55),
          width: hasQuery ? 1.5 : 1,
        ),
      ),
      child: ConstrainedBox(
        constraints: const BoxConstraints(minHeight: 52),
        child: Padding(
          padding: const EdgeInsets.symmetric(horizontal: 14, vertical: 2),
          child: Row(
            children: [
              Icon(
                Icons.search_rounded,
                size: 20,
                color: hasQuery ? scheme.primary : scheme.onSurfaceVariant,
              ),
              const SizedBox(width: 8),
              Expanded(
                child: TextField(
                  key: widget.testKey == null
                      ? null
                      : ValueKey<String>(widget.testKey!),
                  controller: _controller,
                  onChanged: widget.onQueryChange,
                  textInputAction: TextInputAction.search,
                  decoration: InputDecoration(
                    hintText: widget.placeholderText,
                    hintStyle: Theme.of(context).textTheme.bodyMedium?.copyWith(
                          color: scheme.onSurfaceVariant,
                        ),
                    border: InputBorder.none,
                    enabledBorder: InputBorder.none,
                    focusedBorder: InputBorder.none,
                    filled: false,
                    isDense: true,
                    contentPadding: const EdgeInsets.symmetric(vertical: 12),
                  ),
                ),
              ),
              if (widget.resultCountLabel != null &&
                  widget.resultCountLabel!.isNotEmpty)
                Container(
                  margin: const EdgeInsetsDirectional.only(end: 4),
                  padding:
                      const EdgeInsets.symmetric(horizontal: 8, vertical: 3),
                  decoration: BoxDecoration(
                    color: scheme.primaryContainer,
                    borderRadius: BorderRadius.circular(999),
                  ),
                  child: Text(
                    widget.resultCountLabel!,
                    style: Theme.of(context).textTheme.labelSmall?.copyWith(
                          color: scheme.onPrimaryContainer,
                          fontWeight: FontWeight.w700,
                        ),
                  ),
                ),
              if (widget.query.isNotEmpty)
                IconButton(
                  onPressed: () => widget.onQueryChange(''),
                  icon: Icon(
                    Icons.clear_rounded,
                    size: 18,
                    color: scheme.onSurfaceVariant,
                  ),
                  tooltip: 'مسح البحث',
                ),
            ],
          ),
        ),
      ),
    );
  }
}

class AcademicSearchBar extends StatelessWidget {
  const AcademicSearchBar({
    super.key,
    required this.value,
    required this.hintText,
    required this.onChanged,
    this.resultCountLabel,
    this.testKey,
  });

  final String value;
  final String hintText;
  final ValueChanged<String> onChanged;
  final String? resultCountLabel;
  final String? testKey;

  @override
  Widget build(BuildContext context) {
    return FlutterPillSearchBar(
      query: value,
      onQueryChange: onChanged,
      placeholderText: hintText,
      resultCountLabel: resultCountLabel,
      testKey: testKey,
    );
  }
}

class AcademicPostCard extends StatelessWidget {
  const AcademicPostCard({
    super.key,
    required this.post,
    required this.departments,
    this.majors = const [],
    this.showStatusChip = false,
    required this.onTap,
  });

  final AcademicPost post;
  final List<Department> departments;
  final List<Major> majors;
  final bool showStatusChip;
  final VoidCallback onTap;

  @override
  Widget build(BuildContext context) {
    final scheme = Theme.of(context).colorScheme;
    final isDark = Theme.of(context).brightness == Brightness.dark;
    final pendingBg =
        isDark ? AppColors.darkStatusPendingBg : AppColors.statusPendingBg;
    final pendingFg =
        isDark ? AppColors.darkStatusPendingFg : AppColors.statusPendingFg;
    final accentColor = switch (post.category) {
      PostCategory.announcement => scheme.primary,
      PostCategory.schedule => scheme.secondary,
      PostCategory.regulation => scheme.tertiary,
      PostCategory.document => scheme.primary.withValues(alpha: 0.75),
      PostCategory.task => pendingFg,
    };

    final deptName =
        departments.firstWhereOrNull((d) => d.id == post.departmentId)?.nameAr ??
            'القسم';
    final majorName = post.majorId.isEmpty
        ? 'كل التخصصات'
        : majors.firstWhereOrNull((m) => m.id == post.majorId)?.nameAr ??
            'تخصص محدد';
    final audienceText = post.scope == AcademicPostScope.university
        ? 'على مستوى الجامعة'
        : '$deptName • $majorName • ${post.academicYear.arabicLabel}';

    return Card(
      key: ValueKey<String>('post_card_${post.id}'),
      clipBehavior: Clip.antiAlias,
      child: InkWell(
        onTap: onTap,
        child: IntrinsicHeight(
          child: Row(
            crossAxisAlignment: CrossAxisAlignment.stretch,
            children: [
              Container(width: 5, color: accentColor),
              Expanded(
                child: Padding(
                  padding: const EdgeInsets.all(14),
                  child: Column(
                    crossAxisAlignment: CrossAxisAlignment.start,
                    children: [
                      Row(
                        children: [
                          CategoryBadge(category: post.category),
                          if (post.pinned) ...[
                            const SizedBox(width: 6),
                            const PinnedAnnouncementBadge(),
                          ],
                          const Spacer(),
                          if (showStatusChip) PostStatusChip(status: post.status),
                        ],
                      ),
                      const SizedBox(height: 8),
                      Text(
                        post.title,
                        style: Theme.of(context).textTheme.titleMedium?.copyWith(
                              fontWeight: FontWeight.w700,
                            ),
                        maxLines: 2,
                        overflow: TextOverflow.ellipsis,
                      ),
                      const SizedBox(height: 6),
                      Text(
                        post.content,
                        style: Theme.of(context).textTheme.bodyMedium?.copyWith(
                              color: scheme.onSurfaceVariant,
                            ),
                        maxLines: 3,
                        overflow: TextOverflow.ellipsis,
                      ),
                      if (post.dueAtMillis != null &&
                          post.dueAtMillis! > 0) ...[
                        const SizedBox(height: 8),
                        Container(
                          padding: const EdgeInsets.symmetric(
                            horizontal: 10,
                            vertical: 5,
                          ),
                          decoration: BoxDecoration(
                            color: pendingBg,
                            borderRadius: BorderRadius.circular(8),
                          ),
                          child: Row(
                            mainAxisSize: MainAxisSize.min,
                            children: [
                              Icon(
                                Icons.schedule_rounded,
                                size: 15,
                                color: pendingFg,
                              ),
                              const SizedBox(width: 6),
                              Text(
                                'آخر موعد: ${ArabicDateTimeFormatter.formatDateTime(post.dueAtMillis)}',
                                style: Theme.of(context)
                                    .textTheme
                                    .labelSmall
                                    ?.copyWith(
                                      color: pendingFg,
                                      fontWeight: FontWeight.w700,
                                    ),
                              ),
                            ],
                          ),
                        ),
                      ],
                      const SizedBox(height: 10),
                      Divider(color: scheme.outline.withValues(alpha: 0.25)),
                      const SizedBox(height: 6),
                      Row(
                        children: [
                          Expanded(
                            child: Column(
                              crossAxisAlignment: CrossAxisAlignment.start,
                              children: [
                                Text(
                                  audienceText,
                                  style: Theme.of(context)
                                      .textTheme
                                      .labelSmall
                                      ?.copyWith(
                                        color: scheme.onSurfaceVariant,
                                      ),
                                  maxLines: 1,
                                  overflow: TextOverflow.ellipsis,
                                ),
                                const SizedBox(height: 2),
                                Text(
                                  '${post.createdByName} • ${ArabicDateTimeFormatter.formatDateTime(post.publishedAtMillis ?? post.updatedAtMillis)}',
                                  style: Theme.of(context)
                                      .textTheme
                                      .labelSmall
                                      ?.copyWith(
                                        color: scheme.onSurfaceVariant
                                            .withValues(alpha: 0.8),
                                      ),
                                  maxLines: 1,
                                  overflow: TextOverflow.ellipsis,
                                ),
                              ],
                            ),
                          ),
                          if (post.attachments.isNotEmpty)
                            Container(
                              padding: const EdgeInsets.symmetric(
                                horizontal: 8,
                                vertical: 4,
                              ),
                              decoration: BoxDecoration(
                                color: scheme.surfaceContainerHighest,
                                borderRadius: BorderRadius.circular(8),
                              ),
                              child: Row(
                                mainAxisSize: MainAxisSize.min,
                                children: [
                                  Icon(
                                    Icons.attach_file_rounded,
                                    size: 14,
                                    color: scheme.primary,
                                  ),
                                  const SizedBox(width: 4),
                                  Text(
                                    '${post.attachments.length} مرفق',
                                    style: Theme.of(context)
                                        .textTheme
                                        .labelSmall
                                        ?.copyWith(
                                          color: scheme.primary,
                                          fontWeight: FontWeight.w600,
                                        ),
                                  ),
                                ],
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
}

class StatTile extends StatelessWidget {
  const StatTile({
    super.key,
    required this.title,
    required this.value,
    this.accentColor,
    this.onTap,
  });

  final String title;
  final String value;
  final Color? accentColor;
  final VoidCallback? onTap;

  @override
  Widget build(BuildContext context) {
    final scheme = Theme.of(context).colorScheme;
    final tint = accentColor ?? scheme.primary;
    return Card(
      clipBehavior: Clip.antiAlias,
      child: InkWell(
        onTap: onTap,
        child: Padding(
          padding: const EdgeInsets.all(14),
          child: Column(
            crossAxisAlignment: CrossAxisAlignment.start,
            children: [
              Text(
                value,
                style: Theme.of(context).textTheme.headlineMedium?.copyWith(
                      color: tint,
                      fontWeight: FontWeight.w700,
                    ),
              ),
              const SizedBox(height: 4),
              Text(
                title,
                style: Theme.of(context).textTheme.bodySmall?.copyWith(
                      color: scheme.onSurfaceVariant,
                    ),
                maxLines: 1,
                overflow: TextOverflow.ellipsis,
              ),
            ],
          ),
        ),
      ),
    );
  }
}

class EmptyAcademicState extends StatelessWidget {
  const EmptyAcademicState({
    super.key,
    required this.icon,
    required this.title,
    required this.subtitle,
    this.action,
  });

  final IconData icon;
  final String title;
  final String subtitle;
  final Widget? action;

  @override
  Widget build(BuildContext context) {
    final scheme = Theme.of(context).colorScheme;
    return Center(
      child: Padding(
        padding: const EdgeInsets.symmetric(horizontal: 28, vertical: 40),
        child: Column(
          mainAxisSize: MainAxisSize.min,
          children: [
            Container(
              width: 72,
              height: 72,
              decoration: BoxDecoration(
                color: scheme.primaryContainer.withValues(alpha: 0.65),
                shape: BoxShape.circle,
              ),
              child: Icon(icon, size: 34, color: scheme.primary),
            ),
            const SizedBox(height: 14),
            Text(
              title,
              style: Theme.of(context).textTheme.titleMedium?.copyWith(
                    fontWeight: FontWeight.w700,
                  ),
              textAlign: TextAlign.center,
            ),
            const SizedBox(height: 6),
            Text(
              subtitle,
              style: Theme.of(context).textTheme.bodyMedium?.copyWith(
                    color: scheme.onSurfaceVariant,
                  ),
              textAlign: TextAlign.center,
            ),
            if (action != null) ...[
              const SizedBox(height: 16),
              action!,
            ],
          ],
        ),
      ),
    );
  }
}

class UploadProgressCard extends StatelessWidget {
  const UploadProgressCard({super.key, required this.state});

  final UploadProgressState state;

  @override
  Widget build(BuildContext context) {
    if (!state.isUploading) return const SizedBox.shrink();
    final scheme = Theme.of(context).colorScheme;
    final clamped = state.progress.clamp(0.0, 1.0);
    final percent = (clamped * 100).round();
    return Container(
      key: const ValueKey<String>('upload_progress_card'),
      margin: const EdgeInsets.only(bottom: 10),
      padding: const EdgeInsets.all(12),
      decoration: BoxDecoration(
        color: scheme.primaryContainer.withValues(alpha: 0.55),
        borderRadius: BorderRadius.circular(14),
      ),
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          Row(
            children: [
              Icon(Icons.cloud_upload_rounded, size: 18, color: scheme.primary),
              const SizedBox(width: 8),
              Expanded(
                child: Text(
                  state.statusLabel.isEmpty
                      ? 'جارٍ رفع الملفات...'
                      : state.statusLabel,
                  style: Theme.of(context).textTheme.labelMedium?.copyWith(
                        color: scheme.onPrimaryContainer,
                        fontWeight: FontWeight.w700,
                      ),
                  maxLines: 1,
                  overflow: TextOverflow.ellipsis,
                ),
              ),
              Text(
                '$percent%',
                style: Theme.of(context).textTheme.labelMedium?.copyWith(
                      color: scheme.primary,
                      fontWeight: FontWeight.w700,
                    ),
              ),
            ],
          ),
          const SizedBox(height: 8),
          ClipRRect(
            borderRadius: BorderRadius.circular(999),
            child: LinearProgressIndicator(
              value: clamped,
              minHeight: 7,
              backgroundColor: scheme.surface.withValues(alpha: 0.7),
            ),
          ),
        ],
      ),
    );
  }
}

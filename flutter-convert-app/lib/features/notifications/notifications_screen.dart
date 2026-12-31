import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';

import '../../core/models/academic_enums.dart';
import '../../core/models/roster_and_audit_models.dart';
import '../../core/models/user_profile.dart';
import '../../core/ui/shared_widgets.dart';
import 'notifications_service.dart';

class NotificationsScreen extends ConsumerStatefulWidget {
  const NotificationsScreen({
    super.key,
    required this.profile,
    required this.notifications,
    required this.readIds,
    required this.onNavigateToTab,
  });

  final UserProfile profile;
  final List<TargetedNotification> notifications;
  final Set<String> readIds;
  final ValueChanged<PortalTab> onNavigateToTab;

  @override
  ConsumerState<NotificationsScreen> createState() =>
      _NotificationsScreenState();
}

class _NotificationsScreenState extends ConsumerState<NotificationsScreen> {
  bool _unreadOnly = false;

  PortalTab _tabForCategory(PostCategory category) {
    switch (category) {
      case PostCategory.schedule:
        return PortalTab.schedule;
      case PostCategory.task:
        return PortalTab.tasks;
      case PostCategory.regulation:
        return PortalTab.regulations;
      case PostCategory.announcement:
      case PostCategory.document:
        return PortalTab.feed;
    }
  }

  @override
  Widget build(BuildContext context) {
    final scheme = Theme.of(context).colorScheme;
    final all = widget.notifications;
    final unreadIds = all
        .where((n) => !widget.readIds.contains(n.id))
        .map((n) => n.id)
        .toList();
    final displayed = _unreadOnly
        ? all.where((n) => !widget.readIds.contains(n.id)).toList()
        : all;

    return Align(
      alignment: Alignment.topCenter,
      child: ConstrainedBox(
        constraints: const BoxConstraints(maxWidth: 780),
        child: ListView(
          padding: const EdgeInsets.fromLTRB(16, 12, 16, 80),
          children: [
            if (all.isNotEmpty) ...[
              Row(
                children: [
                  Expanded(
                    child: Wrap(
                      spacing: 8,
                      children: [
                        FilterChip(
                          selected: !_unreadOnly,
                          onSelected: (_) =>
                              setState(() => _unreadOnly = false),
                          label: Text('الكل (${all.length})'),
                        ),
                        FilterChip(
                          selected: _unreadOnly,
                          onSelected: (_) => setState(() => _unreadOnly = true),
                          label: Text('غير المقروءة (${unreadIds.length})'),
                        ),
                      ],
                    ),
                  ),
                  if (unreadIds.isNotEmpty)
                    TextButton.icon(
                      key: const ValueKey<String>(
                        'notifications_mark_all_read',
                      ),
                      onPressed: () => ref
                          .read(notificationsServiceProvider)
                          .markAllAsRead(
                            uid: widget.profile.uid,
                            notificationIds: unreadIds,
                          ),
                      icon: const Icon(Icons.done_all_rounded, size: 18),
                      label: const Text('قراءة الكل'),
                    ),
                ],
              ),
              const SizedBox(height: 12),
            ],
            if (displayed.isEmpty)
              EmptyAcademicState(
                icon: Icons.notifications_none_rounded,
                title: _unreadOnly
                    ? 'لا توجد تنبيهات غير مقروءة'
                    : 'لا توجد تنبيهات حاليًا',
                subtitle:
                    'عندما ينشر رئيس القسم إعلانًا أو مهمة مع تفعيل التنبيه سيظهر هنا فورًا.',
              )
            else
              for (final item in displayed) ...[
                Builder(
                  builder: (context) {
                    final isRead = widget.readIds.contains(item.id);
                    return Card(
                      key: ValueKey<String>('notification_card_${item.id}'),
                      margin: const EdgeInsets.only(bottom: 10),
                      color: isRead
                          ? scheme.surface
                          : scheme.primaryContainer.withValues(alpha: 0.35),
                      shape: RoundedRectangleBorder(
                        borderRadius: BorderRadius.circular(16),
                        side: BorderSide(
                          color: isRead
                              ? scheme.outline.withValues(alpha: 0.4)
                              : scheme.primary.withValues(alpha: 0.35),
                        ),
                      ),
                      clipBehavior: Clip.antiAlias,
                      child: InkWell(
                        onTap: () async {
                          if (!isRead) {
                            await ref
                                .read(notificationsServiceProvider)
                                .markAsRead(
                                  uid: widget.profile.uid,
                                  notificationId: item.id,
                                );
                          }
                          widget
                              .onNavigateToTab(_tabForCategory(item.category));
                        },
                        child: Padding(
                          padding: const EdgeInsets.all(16),
                          child: Column(
                            crossAxisAlignment: CrossAxisAlignment.start,
                            children: [
                              Row(
                                mainAxisAlignment:
                                    MainAxisAlignment.spaceBetween,
                                children: [
                                  Row(
                                    mainAxisSize: MainAxisSize.min,
                                    children: [
                                      if (!isRead) ...[
                                        Container(
                                          width: 9,
                                          height: 9,
                                          decoration: BoxDecoration(
                                            color: scheme.primary,
                                            shape: BoxShape.circle,
                                          ),
                                        ),
                                        const SizedBox(width: 8),
                                      ],
                                      CategoryBadge(category: item.category),
                                    ],
                                  ),
                                  Text(
                                    ArabicDateTimeFormatter.formatDateTime(
                                      item.createdAtMillis,
                                    ),
                                    style:
                                        Theme.of(context).textTheme.labelSmall,
                                  ),
                                ],
                              ),
                              const SizedBox(height: 8),
                              Text(
                                item.title,
                                style: Theme.of(context)
                                    .textTheme
                                    .titleSmall
                                    ?.copyWith(
                                      fontWeight: isRead
                                          ? FontWeight.w500
                                          : FontWeight.w700,
                                    ),
                              ),
                              if (item.body.trim().isNotEmpty) ...[
                                const SizedBox(height: 4),
                                Text(
                                  item.body,
                                  style: Theme.of(context).textTheme.bodySmall,
                                ),
                              ],
                            ],
                          ),
                        ),
                      ),
                    );
                  },
                ),
              ],
          ],
        ),
      ),
    );
  }
}

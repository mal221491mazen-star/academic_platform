import 'package:collection/collection.dart';
import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';

import '../../core/models/academic_catalog_models.dart';
import '../../core/models/academic_enums.dart';
import '../../core/models/user_profile.dart';
import '../../core/services/catalog_service.dart';
import '../../core/ui/shared_widgets.dart';
import '../auth/auth_service.dart';
import 'enrollment_onboarding_screen.dart';

class VerificationPendingScreen extends ConsumerStatefulWidget {
  const VerificationPendingScreen({
    super.key,
    required this.profile,
    this.onEditAffiliation,
  });

  final UserProfile profile;
  final VoidCallback? onEditAffiliation;

  @override
  ConsumerState<VerificationPendingScreen> createState() =>
      _VerificationPendingScreenState();
}

class _VerificationPendingScreenState
    extends ConsumerState<VerificationPendingScreen> {
  bool _editingAffiliation = false;

  @override
  Widget build(BuildContext context) {
    final profile = widget.profile;
    if (_editingAffiliation) {
      return EnrollmentOnboardingScreen(
        existingProfile: profile,
        showCancelButton: true,
        onCancel: () => setState(() => _editingAffiliation = false),
      );
    }

    final scheme = Theme.of(context).colorScheme;
    final colleges =
        ref.watch(collegesProvider).valueOrNull ?? DefaultAcademicCatalog.colleges;
    final departments = ref.watch(departmentsProvider).valueOrNull ??
        DefaultAcademicCatalog.departments;
    final majors =
        ref.watch(majorsProvider).valueOrNull ?? DefaultAcademicCatalog.majors;
    final groups = ref.watch(studyGroupsProvider).valueOrNull ??
        DefaultAcademicCatalog.studyGroups;

    final collegeName =
        colleges.firstWhereOrNull((c) => c.id == profile.collegeId)?.nameAr ??
            profile.collegeId;
    final deptName =
        departments.firstWhereOrNull((d) => d.id == profile.departmentId)?.nameAr ??
            profile.departmentId;
    final majorName =
        majors.firstWhereOrNull((m) => m.id == profile.majorId)?.nameAr ??
            profile.majorId;
    final groupName =
        groups.firstWhereOrNull((g) => g.id == profile.groupId)?.nameAr ??
            (profile.groupId.isEmpty ? 'غير محدد' : profile.groupId);

    final (IconData icon, String headline, String description) =
        switch (profile.verificationStatus) {
      VerificationStatus.pending => (
          Icons.hourglass_top_rounded,
          'طلب الانتساب قيد المراجعة',
          'تم استلام بياناتك الأكاديمية بنجاح. المحتوى الرسمي والمرفقات المقيدة بالقسم محجوبة مؤقتًا لحين اعتماد حسابك من رئيس القسم.',
        ),
      VerificationStatus.rejected => (
          Icons.block_rounded,
          'تم رفض طلب الانتساب',
          'يرجى مراجعة بيانات الكلية أو القسم أو الرقم الجامعي وتحديثها لإعادة إرسال الطلب للمراجعة.',
        ),
      VerificationStatus.suspended => (
          Icons.lock_rounded,
          'الحساب الأكاديمي موقوف',
          'تم إيقاف الوصول إلى محتوى القسم مؤقتًا. يرجى التواصل مع رئاسة القسم أو مشرف النظام.',
        ),
      VerificationStatus.approved => (
          Icons.hourglass_top_rounded,
          'حساب معتمد',
          '',
        ),
    };

    return Scaffold(
      appBar: AppBar(
        backgroundColor: Theme.of(context).scaffoldBackgroundColor,
        title: const Text('حالة التحقق الأكاديمي'),
        actions: [
          IconButton(
            key: const ValueKey<String>('pending_sign_out_button'),
            onPressed: () => ref.read(authServiceProvider).signOut(),
            icon: const Icon(Icons.logout_rounded),
            tooltip: 'تسجيل الخروج',
          ),
        ],
      ),
      body: SafeArea(
        child: Align(
          alignment: Alignment.topCenter,
          child: ConstrainedBox(
            constraints: const BoxConstraints(maxWidth: 560),
            child: SingleChildScrollView(
              padding: const EdgeInsets.all(20),
              child: Column(
                crossAxisAlignment: CrossAxisAlignment.stretch,
                children: [
                  const SizedBox(height: 8),
                  Center(
                    child: Container(
                      width: 88,
                      height: 88,
                      decoration: BoxDecoration(
                        color: scheme.secondaryContainer,
                        shape: BoxShape.circle,
                      ),
                      child: Icon(
                        icon,
                        size: 44,
                        color: scheme.onSecondaryContainer,
                      ),
                    ),
                  ),
                  const SizedBox(height: 16),
                  Center(
                    child: VerificationStatusChip(
                      status: profile.verificationStatus,
                    ),
                  ),
                  const SizedBox(height: 12),
                  Text(
                    headline,
                    style: Theme.of(context).textTheme.headlineSmall,
                    textAlign: TextAlign.center,
                  ),
                  const SizedBox(height: 8),
                  Text(
                    description,
                    style: Theme.of(context)
                        .textTheme
                        .bodyMedium
                        ?.copyWith(color: scheme.onSurfaceVariant),
                    textAlign: TextAlign.center,
                  ),
                  if ((profile.verificationStatus ==
                              VerificationStatus.rejected ||
                          profile.verificationStatus ==
                              VerificationStatus.suspended) &&
                      profile.statusReason.trim().isNotEmpty) ...[
                    const SizedBox(height: 16),
                    Container(
                      key: const ValueKey<String>('verification_status_reason'),
                      padding: const EdgeInsets.all(16),
                      decoration: BoxDecoration(
                        color: scheme.errorContainer,
                        borderRadius: BorderRadius.circular(16),
                      ),
                      child: Column(
                        crossAxisAlignment: CrossAxisAlignment.start,
                        children: [
                          Text(
                            profile.verificationStatus ==
                                    VerificationStatus.rejected
                                ? 'سبب الرفض المسجل'
                                : 'سبب إيقاف الحساب',
                            style: Theme.of(context)
                                .textTheme
                                .titleSmall
                                ?.copyWith(color: scheme.onErrorContainer),
                          ),
                          const SizedBox(height: 6),
                          Text(
                            profile.statusReason,
                            style: Theme.of(context)
                                .textTheme
                                .bodyMedium
                                ?.copyWith(color: scheme.onErrorContainer),
                          ),
                        ],
                      ),
                    ),
                  ],
                  const SizedBox(height: 16),
                  Card(
                    shape: RoundedRectangleBorder(
                      borderRadius: BorderRadius.circular(20),
                      side: BorderSide(
                        color: scheme.outline.withValues(alpha: 0.45),
                      ),
                    ),
                    child: Padding(
                      padding: const EdgeInsets.all(18),
                      child: Column(
                        crossAxisAlignment: CrossAxisAlignment.stretch,
                        children: [
                          Text(
                            'بيانات الانتساب المسجلة',
                            style: Theme.of(context).textTheme.titleMedium,
                          ),
                          const SizedBox(height: 8),
                          const Divider(),
                          const SizedBox(height: 6),
                          _DetailRow('الاسم', profile.displayName),
                          _DetailRow(
                            'الرقم الجامعي',
                            profile.studentNumber.isEmpty
                                ? 'غير مدخل'
                                : profile.studentNumber,
                          ),
                          _DetailRow('الكلية', collegeName),
                          _DetailRow('القسم', deptName),
                          _DetailRow('التخصص', majorName),
                          _DetailRow('المجموعة الدراسية', groupName),
                          _DetailRow(
                            'السنة الدراسية',
                            profile.academicYear.arabicLabel,
                          ),
                        ],
                      ),
                    ),
                  ),
                  const SizedBox(height: 16),
                  if (profile.verificationStatus !=
                          VerificationStatus.suspended &&
                      !profile.isIdentityLockedForStudentEdit())
                    SizedBox(
                      height: 52,
                      child: FilledButton.icon(
                        key: const ValueKey<String>('edit_affiliation_button'),
                        onPressed: () {
                          if (widget.onEditAffiliation != null) {
                            widget.onEditAffiliation!();
                          } else {
                            setState(() => _editingAffiliation = true);
                          }
                        },
                        icon: const Icon(Icons.edit_rounded),
                        label: const Text(
                          'تعديل بيانات الانتساب أو التحقق برمز التفعيل',
                        ),
                      ),
                    )
                  else if (profile.isIdentityLockedForStudentEdit())
                    Container(
                      padding: const EdgeInsets.all(12),
                      decoration: BoxDecoration(
                        color: scheme.primaryContainer.withValues(alpha: 0.5),
                        borderRadius: BorderRadius.circular(14),
                      ),
                      child: Text(
                        'تم ربط الانتساب بالسجل المعتمد ولا يمكن تعديله مباشرة. تواصل مع رئيس القسم إذا احتجت لتغيير البيانات.',
                        style: Theme.of(context).textTheme.bodySmall?.copyWith(
                              color: scheme.onPrimaryContainer,
                            ),
                      ),
                    ),
                  const SizedBox(height: 12),
                  SizedBox(
                    height: 50,
                    child: OutlinedButton.icon(
                      onPressed: () => ref.read(authServiceProvider).signOut(),
                      icon: const Icon(Icons.logout_rounded),
                      label: const Text('تسجيل الخروج'),
                    ),
                  ),
                ],
              ),
            ),
          ),
        ),
      ),
    );
  }
}

class _DetailRow extends StatelessWidget {
  const _DetailRow(this.label, this.value);

  final String label;
  final String value;

  @override
  Widget build(BuildContext context) {
    final scheme = Theme.of(context).colorScheme;
    return Padding(
      padding: const EdgeInsets.symmetric(vertical: 5),
      child: Row(
        mainAxisAlignment: MainAxisAlignment.spaceBetween,
        children: [
          Text(
            label,
            style: Theme.of(context)
                .textTheme
                .bodyMedium
                ?.copyWith(color: scheme.onSurfaceVariant),
          ),
          const SizedBox(width: 12),
          Flexible(
            child: Text(
              value,
              style: Theme.of(context).textTheme.titleSmall,
              textAlign: TextAlign.end,
            ),
          ),
        ],
      ),
    );
  }
}

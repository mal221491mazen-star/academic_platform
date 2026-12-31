import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';

import '../../core/models/academic_catalog_models.dart';
import '../../core/models/academic_enums.dart';
import '../../core/models/user_profile.dart';
import '../../core/services/catalog_service.dart';
import '../auth/auth_service.dart';
import 'onboarding_service.dart';

class EnrollmentOnboardingScreen extends ConsumerStatefulWidget {
  const EnrollmentOnboardingScreen({
    super.key,
    this.existingProfile,
    this.showCancelButton = false,
    this.onCancel,
  });

  final UserProfile? existingProfile;
  final bool showCancelButton;
  final VoidCallback? onCancel;

  @override
  ConsumerState<EnrollmentOnboardingScreen> createState() =>
      _EnrollmentOnboardingScreenState();
}

class _EnrollmentOnboardingScreenState
    extends ConsumerState<EnrollmentOnboardingScreen> {
  final _nameCtrl = TextEditingController();
  final _studentNumCtrl = TextEditingController();
  final _activationCodeCtrl = TextEditingController();

  String _collegeId = DefaultAcademicCatalog.colleges.first.id;
  String _deptId = DefaultAcademicCatalog.departments.first.id;
  String _majorId = DefaultAcademicCatalog.majors.first.id;
  String _groupId = '';
  AcademicYear _year = AcademicYear.year1;
  bool _isClaimingRoster = false;
  bool _isSubmitting = false;
  String? _claimMessage;
  String? _errorMessage;

  @override
  void initState() {
    super.initState();
    final p = widget.existingProfile;
    if (p != null) {
      _nameCtrl.text = p.displayName;
      _studentNumCtrl.text = p.studentNumber;
      if (p.collegeId.isNotEmpty) _collegeId = p.collegeId;
      if (p.departmentId.isNotEmpty) _deptId = p.departmentId;
      if (p.majorId.isNotEmpty) _majorId = p.majorId;
      _groupId = p.groupId;
      if (p.academicYear != AcademicYear.all) _year = p.academicYear;
    }
  }

  @override
  void dispose() {
    _nameCtrl.dispose();
    _studentNumCtrl.dispose();
    _activationCodeCtrl.dispose();
    super.dispose();
  }

  Future<void> _submit({required bool asAutoClaim}) async {
    if (_studentNumCtrl.text.trim().isEmpty) {
      setState(() => _errorMessage = 'يرجى إدخال الرقم الجامعي أولاً.');
      return;
    }
    setState(() {
      if (asAutoClaim) {
        _isClaimingRoster = true;
      } else {
        _isSubmitting = true;
      }
      _errorMessage = null;
      _claimMessage = null;
    });
    try {
      final outcome = await ref
          .read(onboardingServiceProvider)
          .claimOrSubmitEnrollment(
            displayName: _nameCtrl.text.trim().isEmpty
                ? 'طالب جامعي'
                : _nameCtrl.text,
            studentNumberRaw: _studentNumCtrl.text,
            activationCode: _activationCodeCtrl.text,
            collegeId: _collegeId,
            departmentId: _deptId,
            majorId: _majorId,
            groupId: _groupId,
            academicYear: _year,
          );
      if (!mounted) return;
      switch (outcome) {
        case RosterClaimBound(:final method):
          setState(
            () => _claimMessage =
                'تم توثيق انتسابك وربط حسابك تلقائيًا بنجاح (${method.arabicLabel}).',
          );
        case RosterClaimPendingManualReview(:final message):
          setState(() => _claimMessage = message);
        case RosterClaimConflictBlocked(:final message):
          setState(() => _errorMessage = message);
      }
    } catch (e) {
      if (!mounted) return;
      setState(() => _errorMessage = e.toString().replaceFirst('Bad state: ', ''));
    } finally {
      if (mounted) {
        setState(() {
          _isClaimingRoster = false;
          _isSubmitting = false;
        });
      }
    }
  }

  @override
  Widget build(BuildContext context) {
    final scheme = Theme.of(context).colorScheme;
    final colleges =
        ref.watch(collegesProvider).valueOrNull ?? DefaultAcademicCatalog.colleges;
    final departments = (ref.watch(departmentsProvider).valueOrNull ??
            DefaultAcademicCatalog.departments)
        .where((d) => d.collegeId == _collegeId)
        .toList();
    if (departments.isNotEmpty && !departments.any((d) => d.id == _deptId)) {
      _deptId = departments.first.id;
    }
    final majors = (ref.watch(majorsProvider).valueOrNull ??
            DefaultAcademicCatalog.majors)
        .where((m) => m.departmentId == _deptId)
        .toList();
    if (majors.isNotEmpty && !majors.any((m) => m.id == _majorId)) {
      _majorId = majors.first.id;
    }
    final groups = (ref.watch(studyGroupsProvider).valueOrNull ??
            DefaultAcademicCatalog.studyGroups)
        .where(
          (g) =>
              g.departmentId == _deptId &&
              (g.majorId.isEmpty || g.majorId == _majorId),
        )
        .toList();

    return Scaffold(
      appBar: AppBar(
        backgroundColor: Theme.of(context).scaffoldBackgroundColor,
        title: const Text('استكمال الانتساب الأكاديمي'),
        actions: [
          IconButton(
            key: const ValueKey<String>('onboarding_sign_out_button'),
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
            constraints: const BoxConstraints(maxWidth: 600),
            child: SingleChildScrollView(
              padding: const EdgeInsets.fromLTRB(16, 8, 16, 24),
              child: Column(
                crossAxisAlignment: CrossAxisAlignment.stretch,
                children: [
                  // Info banner matching Kotlin
                  Container(
                    padding: const EdgeInsets.all(14),
                    decoration: BoxDecoration(
                      color: scheme.primaryContainer.withValues(alpha: 0.6),
                      borderRadius: BorderRadius.circular(16),
                    ),
                    child: Row(
                      crossAxisAlignment: CrossAxisAlignment.start,
                      children: [
                        Icon(Icons.info_rounded, color: scheme.primary),
                        const SizedBox(width: 12),
                        Expanded(
                          child: Text(
                            'أدخل رقمك الجامعي وتحقق عبر رمز التفعيل أو بريدك الجامعي الموثق لربط حسابك تلقائيًا بالقسم والتخصص والمجموعة، أو أرسل طلبًا للمراجعة الإدارية.',
                            style: Theme.of(context)
                                .textTheme
                                .bodyMedium
                                ?.copyWith(color: scheme.onPrimaryContainer),
                          ),
                        ),
                      ],
                    ),
                  ),
                  const SizedBox(height: 14),
                  // Card 1: Automatic Roster Verification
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
                          Row(
                            children: [
                              Icon(
                                Icons.verified_user_rounded,
                                color: scheme.primary,
                              ),
                              const SizedBox(width: 8),
                              Expanded(
                                child: Text(
                                  'التحقق التلقائي وربط السجل الأكاديمي',
                                  style: Theme.of(context)
                                      .textTheme
                                      .titleMedium
                                      ?.copyWith(fontWeight: FontWeight.w700),
                                ),
                              ),
                            ],
                          ),
                          const SizedBox(height: 6),
                          Text(
                            'لا يكفي الرقم الجامعي وحده؛ يلزم رمز التفعيل المرسل من القسم أو مطابقة بريد Google الجامعي المسجل في الكشف.',
                            style: Theme.of(context)
                                .textTheme
                                .bodySmall
                                ?.copyWith(color: scheme.onSurfaceVariant),
                          ),
                          const SizedBox(height: 12),
                          TextField(
                            key: const ValueKey<String>(
                              'onboarding_student_number_field',
                            ),
                            controller: _studentNumCtrl,
                            keyboardType: TextInputType.number,
                            decoration: const InputDecoration(
                              labelText: 'الرقم الجامعي',
                              prefixIcon: Icon(Icons.badge_rounded),
                            ),
                          ),
                          const SizedBox(height: 12),
                          TextField(
                            key: const ValueKey<String>(
                              'onboarding_activation_code_field',
                            ),
                            controller: _activationCodeCtrl,
                            decoration: const InputDecoration(
                              labelText:
                                  'رمز التفعيل لمرة واحدة (اختياري عند مطابقة البريد الجامعي)',
                              prefixIcon: Icon(Icons.vpn_key_rounded),
                            ),
                          ),
                          const SizedBox(height: 12),
                          OutlinedButton.icon(
                            key: const ValueKey<String>('claim_roster_button'),
                            onPressed: (_isClaimingRoster || _isSubmitting)
                                ? null
                                : () => _submit(asAutoClaim: true),
                            icon: _isClaimingRoster
                                ? const SizedBox(
                                    width: 18,
                                    height: 18,
                                    child: CircularProgressIndicator(
                                      strokeWidth: 2,
                                    ),
                                  )
                                : const Icon(Icons.verified_user_rounded),
                            label: const Text('تحقق وربط الحساب تلقائيًا'),
                          ),
                          if (_claimMessage != null) ...[
                            const SizedBox(height: 12),
                            Container(
                              padding: const EdgeInsets.all(12),
                              decoration: BoxDecoration(
                                color: scheme.secondaryContainer
                                    .withValues(alpha: 0.7),
                                borderRadius: BorderRadius.circular(12),
                              ),
                              child: Text(
                                _claimMessage!,
                                style: Theme.of(context)
                                    .textTheme
                                    .bodySmall
                                    ?.copyWith(
                                      color: scheme.onSecondaryContainer,
                                      fontWeight: FontWeight.w600,
                                    ),
                              ),
                            ),
                          ],
                        ],
                      ),
                    ),
                  ),
                  const SizedBox(height: 14),
                  // Card 2: Manual Review Enrollment Data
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
                            'بيانات الانتساب للمراجعة الإدارية',
                            style: Theme.of(context)
                                .textTheme
                                .titleMedium
                                ?.copyWith(fontWeight: FontWeight.w700),
                          ),
                          const SizedBox(height: 8),
                          const Divider(),
                          const SizedBox(height: 10),
                          TextField(
                            key: const ValueKey<String>('onboarding_name_field'),
                            controller: _nameCtrl,
                            decoration: const InputDecoration(
                              labelText: 'الاسم الكامل',
                              prefixIcon: Icon(Icons.person_rounded),
                            ),
                          ),
                          const SizedBox(height: 12),
                          DropdownButtonFormField<String>(
                            value: colleges.any((c) => c.id == _collegeId)
                                ? _collegeId
                                : colleges.first.id,
                            decoration:
                                const InputDecoration(labelText: 'الكلية'),
                            items: colleges
                                .map(
                                  (c) => DropdownMenuItem(
                                    value: c.id,
                                    child: Text(c.nameAr),
                                  ),
                                )
                                .toList(),
                            onChanged: (v) {
                              if (v != null) setState(() => _collegeId = v);
                            },
                          ),
                          const SizedBox(height: 12),
                          DropdownButtonFormField<String>(
                            value: departments.any((d) => d.id == _deptId)
                                ? _deptId
                                : null,
                            decoration: const InputDecoration(
                              labelText: 'القسم الأكاديمي',
                            ),
                            items: departments
                                .map(
                                  (d) => DropdownMenuItem(
                                    value: d.id,
                                    child: Text(d.nameAr),
                                  ),
                                )
                                .toList(),
                            onChanged: (v) {
                              if (v != null) setState(() => _deptId = v);
                            },
                          ),
                          const SizedBox(height: 12),
                          DropdownButtonFormField<String>(
                            value: majors.any((m) => m.id == _majorId)
                                ? _majorId
                                : null,
                            decoration:
                                const InputDecoration(labelText: 'التخصص'),
                            items: majors
                                .map(
                                  (m) => DropdownMenuItem(
                                    value: m.id,
                                    child: Text(m.nameAr),
                                  ),
                                )
                                .toList(),
                            onChanged: (v) {
                              if (v != null) setState(() => _majorId = v);
                            },
                          ),
                          if (groups.isNotEmpty) ...[
                            const SizedBox(height: 12),
                            DropdownButtonFormField<String>(
                              value: groups.any((g) => g.id == _groupId)
                                  ? _groupId
                                  : '',
                              decoration: const InputDecoration(
                                labelText: 'المجموعة الدراسية',
                              ),
                              items: [
                                const DropdownMenuItem(
                                  value: '',
                                  child: Text('غير محددة'),
                                ),
                                ...groups.map(
                                  (g) => DropdownMenuItem(
                                    value: g.id,
                                    child: Text(g.nameAr),
                                  ),
                                ),
                              ],
                              onChanged: (v) =>
                                  setState(() => _groupId = v ?? ''),
                            ),
                          ],
                          const SizedBox(height: 12),
                          DropdownButtonFormField<AcademicYear>(
                            value: _year,
                            decoration: const InputDecoration(
                              labelText: 'السنة الدراسية',
                            ),
                            items: AcademicYear.selectableStudentYears
                                .map(
                                  (y) => DropdownMenuItem(
                                    value: y,
                                    child: Text(y.arabicLabel),
                                  ),
                                )
                                .toList(),
                            onChanged: (v) {
                              if (v != null) setState(() => _year = v);
                            },
                          ),
                          if (_errorMessage != null) ...[
                            const SizedBox(height: 14),
                            Container(
                              padding: const EdgeInsets.all(12),
                              decoration: BoxDecoration(
                                color: scheme.errorContainer,
                                borderRadius: BorderRadius.circular(12),
                              ),
                              child: Text(
                                _errorMessage!,
                                style: Theme.of(context)
                                    .textTheme
                                    .bodySmall
                                    ?.copyWith(
                                      color: scheme.onErrorContainer,
                                      fontWeight: FontWeight.w600,
                                    ),
                              ),
                            ),
                          ],
                          const SizedBox(height: 18),
                          Row(
                            children: [
                              if (widget.showCancelButton) ...[
                                Expanded(
                                  child: OutlinedButton(
                                    onPressed: widget.onCancel,
                                    child: const Text('إلغاء'),
                                  ),
                                ),
                                const SizedBox(width: 10),
                              ],
                              Expanded(
                                child: SizedBox(
                                  height: 52,
                                  child: FilledButton.icon(
                                    key: const ValueKey<String>(
                                      'onboarding_submit_button',
                                    ),
                                    onPressed:
                                        (_isSubmitting || _isClaimingRoster)
                                            ? null
                                            : () => _submit(asAutoClaim: false),
                                    icon: _isSubmitting
                                        ? const SizedBox(
                                            width: 18,
                                            height: 18,
                                            child: CircularProgressIndicator(
                                              strokeWidth: 2,
                                              color: Colors.white,
                                            ),
                                          )
                                        : const Icon(Icons.school_rounded),
                                    label: const Text('إرسال طلب الاعتماد'),
                                  ),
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
        ),
      ),
    );
  }
}

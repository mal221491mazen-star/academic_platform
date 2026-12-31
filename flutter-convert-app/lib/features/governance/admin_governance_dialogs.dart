import 'package:flutter/material.dart';

import '../../core/l10n/app_strings.dart';
import '../../core/models/academic_catalog_models.dart';
import '../../core/models/academic_enums.dart';
import '../../core/models/user_profile.dart';
import '../../core/theme/app_colors.dart';

class RoleAssignmentResult {
  const RoleAssignmentResult({
    required this.newRole,
    required this.assignedDepartmentIds,
    required this.assignedCourseCodes,
    required this.canManageDepartmentHeads,
    required this.canApproveStudents,
    required this.canManageContentAndSchedules,
    required this.delegationExpiresAtMillis,
  });

  final UserRole newRole;
  final List<String> assignedDepartmentIds;
  final List<String> assignedCourseCodes;
  final bool canManageDepartmentHeads;
  final bool canApproveStudents;
  final bool canManageContentAndSchedules;
  final int delegationExpiresAtMillis;
}

/// Role Assignment & Delegation Dialog mirroring Kotlin `RoleAssignmentDialog` 1:1.
Future<RoleAssignmentResult?> showRoleAssignmentDialog({
  required BuildContext context,
  required UserProfile actor,
  required UserProfile target,
  required List<Department> departments,
  required String activeDepartmentId,
}) async {
  final isActorSystemAdmin = actor.isSystemAdmin;
  final isActorDelegatedDean =
      actor.isDean && actor.canManageDepartmentHeadsIn(activeDepartmentId);

  final selectableRoles = <UserRole>[
    if (isActorSystemAdmin) ...[
      UserRole.student,
      UserRole.facultyMember,
      UserRole.departmentHead,
      UserRole.dean,
      UserRole.systemAdmin,
    ] else if (isActorDelegatedDean) ...[
      UserRole.student,
      UserRole.facultyMember,
      UserRole.departmentHead,
    ] else ...[
      // Department Head may only assign / revoke Faculty Member within own department
      UserRole.student,
      UserRole.facultyMember,
    ],
  ];

  var selectedRole = selectableRoles.contains(target.role)
      ? target.role
      : selectableRoles.first;

  final scopeDepts = isActorSystemAdmin
      ? departments
      : departments
          .where((d) => actor.assignedDepartmentIds.contains(d.id))
          .toList();

  final selectedDepts = <String>{
    if (target.assignedDepartmentIds.isNotEmpty)
      ...target.assignedDepartmentIds
          .where((id) => scopeDepts.any((d) => d.id == id))
    else if (activeDepartmentId.isNotEmpty &&
        scopeDepts.any((d) => d.id == activeDepartmentId))
      activeDepartmentId
    else if (scopeDepts.isNotEmpty)
      scopeDepts.first.id,
  };

  final coursesCtrl = TextEditingController(
    text: target.assignedCourseCodes.join(', '),
  );
  var canManageHeads = target.canManageDepartmentHeads;
  var canApprove = target.canApproveStudents;
  var canManageContent = target.canManageContentAndSchedules;
  var expiryDays = 0; // 0 = دائم, 30, 90, 180

  const expiryOptions = <(int, String)>[
    (0, 'دائم'),
    (30, '30 يومًا'),
    (90, '90 يومًا'),
    (180, '180 يومًا'),
  ];

  final result = await showDialog<RoleAssignmentResult>(
    context: context,
    builder: (ctx) => StatefulBuilder(
      builder: (ctx, setModalState) {
        final scheme = Theme.of(ctx).colorScheme;
        final needsDepartments = selectedRole == UserRole.departmentHead ||
            selectedRole == UserRole.dean ||
            selectedRole == UserRole.facultyMember;
        final parsedCourses = coursesCtrl.text
            .split(RegExp(r'[,،\s]+'))
            .map((e) => e.trim().toUpperCase())
            .where((e) => e.isNotEmpty)
            .toSet()
            .toList();

        final canSubmit = !needsDepartments || selectedDepts.isNotEmpty;

        return AlertDialog(
          title: Text(
            'تكليف وتعديل دور ${target.displayName.isEmpty ? target.uid : target.displayName}',
          ),
          content: SizedBox(
            width: 440,
            child: SingleChildScrollView(
              child: Column(
                mainAxisSize: MainAxisSize.min,
                crossAxisAlignment: CrossAxisAlignment.start,
                children: [
                  Text(
                    'الدور الحالي: ${target.role.arabicLabel}',
                    style: Theme.of(ctx).textTheme.bodySmall?.copyWith(
                          color: scheme.onSurfaceVariant,
                        ),
                  ),
                  const SizedBox(height: 10),
                  if (target.role != UserRole.student &&
                      !target.isSystemAdmin) ...[
                    SizedBox(
                      width: double.infinity,
                      child: OutlinedButton.icon(
                        key: const ValueKey<String>('revoke_role_to_student_btn'),
                        style: OutlinedButton.styleFrom(
                          foregroundColor: scheme.error,
                          side: BorderSide(
                            color: scheme.error.withValues(alpha: 0.55),
                          ),
                        ),
                        onPressed: () {
                          Navigator.of(ctx).pop(
                            const RoleAssignmentResult(
                              newRole: UserRole.student,
                              assignedDepartmentIds: [],
                              assignedCourseCodes: [],
                              canManageDepartmentHeads: false,
                              canApproveStudents: false,
                              canManageContentAndSchedules: false,
                              delegationExpiresAtMillis: 0,
                            ),
                          );
                        },
                        icon: const Icon(Icons.person_remove_outlined, size: 18),
                        label: const Text('إلغاء التكليف وإرجاع إلى طالب'),
                      ),
                    ),
                    const SizedBox(height: 12),
                  ],
                  Text(
                    'اختر الدور الأكاديمي:',
                    style: Theme.of(ctx).textTheme.labelLarge?.copyWith(
                          fontWeight: FontWeight.w700,
                        ),
                  ),
                  const SizedBox(height: 8),
                  Wrap(
                    spacing: 8,
                    runSpacing: 8,
                    children: [
                      for (final role in selectableRoles)
                        ChoiceChip(
                          key: ValueKey<String>('role_choice_${role.raw}'),
                          label: Text(role.arabicLabel),
                          selected: selectedRole == role,
                          onSelected: (_) {
                            setModalState(() {
                              selectedRole = role;
                              if (selectedDepts.isEmpty &&
                                  activeDepartmentId.isNotEmpty) {
                                selectedDepts.add(activeDepartmentId);
                              }
                            });
                          },
                        ),
                    ],
                  ),
                  if (selectedRole == UserRole.facultyMember) ...[
                    const SizedBox(height: 14),
                    TextField(
                      key: const ValueKey<String>('faculty_courses_input'),
                      controller: coursesCtrl,
                      onChanged: (_) => setModalState(() {}),
                      decoration: const InputDecoration(
                        labelText: 'رموز المقررات المسندة (اختياري)',
                        hintText: 'مثال: CS101, CS204, SE301',
                        helperText:
                            'عضو هيئة التدريس ينشر ويعدّل مهام وإعلانات هذه المقررات فقط.',
                      ),
                    ),
                  ],
                  if (selectedRole == UserRole.dean && isActorSystemAdmin) ...[
                    const SizedBox(height: 14),
                    const Divider(),
                    const SizedBox(height: 6),
                    Row(
                      children: [
                        Icon(
                          Icons.shield_outlined,
                          size: 18,
                          color: scheme.primary,
                        ),
                        const SizedBox(width: 6),
                        Text(
                          'تفويض صلاحيات العميد (اختياري)',
                          style: Theme.of(ctx).textTheme.titleSmall?.copyWith(
                                fontWeight: FontWeight.w700,
                              ),
                        ),
                      ],
                    ),
                    const SizedBox(height: 4),
                    Text(
                      'بشكل افتراضي يعمل العميد بوضع الإشراف والقراءة والتقارير فقط ما لم يتم تفويضه أدناه.',
                      style: Theme.of(ctx).textTheme.bodySmall?.copyWith(
                            color: scheme.onSurfaceVariant,
                          ),
                    ),
                    const SizedBox(height: 8),
                    SwitchListTile.adaptive(
                      dense: true,
                      contentPadding: EdgeInsets.zero,
                      title: const Text('إدارة رؤساء الأقسام والكادر'),
                      value: canManageHeads,
                      onChanged: (v) =>
                          setModalState(() => canManageHeads = v),
                    ),
                    SwitchListTile.adaptive(
                      dense: true,
                      contentPadding: EdgeInsets.zero,
                      title: const Text('اعتماد ومراجعة الطلبة'),
                      value: canApprove,
                      onChanged: (v) => setModalState(() => canApprove = v),
                    ),
                    SwitchListTile.adaptive(
                      dense: true,
                      contentPadding: EdgeInsets.zero,
                      title: const Text('إدارة المحتوى والجداول واللوائح'),
                      value: canManageContent,
                      onChanged: (v) =>
                          setModalState(() => canManageContent = v),
                    ),
                    if (canManageHeads || canApprove || canManageContent) ...[
                      const SizedBox(height: 8),
                      Text(
                        'مدة صلاحية التفويض:',
                        style: Theme.of(ctx).textTheme.labelMedium?.copyWith(
                              fontWeight: FontWeight.w700,
                            ),
                      ),
                      const SizedBox(height: 6),
                      Wrap(
                        spacing: 6,
                        runSpacing: 6,
                        children: [
                          for (final opt in expiryOptions)
                            ChoiceChip(
                              label: Text(opt.$2),
                              selected: expiryDays == opt.$1,
                              onSelected: (_) =>
                                  setModalState(() => expiryDays = opt.$1),
                            ),
                        ],
                      ),
                    ],
                  ],
                  if (needsDepartments) ...[
                    const SizedBox(height: 14),
                    const Divider(),
                    const SizedBox(height: 6),
                    Text(
                      'الأقسام المكلّف بها:',
                      style: Theme.of(ctx).textTheme.labelLarge?.copyWith(
                            fontWeight: FontWeight.w700,
                          ),
                    ),
                    const SizedBox(height: 4),
                    if (scopeDepts.isEmpty)
                      Text(
                        'لا توجد أقسام متاحة ضمن نطاقك الإداري.',
                        style: Theme.of(ctx).textTheme.bodySmall?.copyWith(
                              color: scheme.error,
                            ),
                      )
                    else
                      for (final dept in scopeDepts)
                        CheckboxListTile(
                          dense: true,
                          contentPadding: EdgeInsets.zero,
                          controlAffinity: ListTileControlAffinity.leading,
                          title: Text(dept.nameAr),
                          subtitle: dept.code.isNotEmpty
                              ? Text(dept.code)
                              : null,
                          value: selectedDepts.contains(dept.id),
                          onChanged: (checked) {
                            setModalState(() {
                              if (checked == true) {
                                selectedDepts.add(dept.id);
                              } else {
                                selectedDepts.remove(dept.id);
                              }
                            });
                          },
                        ),
                  ],
                ],
              ),
            ),
          ),
          actions: [
            TextButton(
              onPressed: () => Navigator.of(ctx).pop(),
              child: const Text(AppStrings.actionCancel),
            ),
            FilledButton(
              key: const ValueKey<String>('role_assignment_save_btn'),
              onPressed: canSubmit
                  ? () {
                      final expiresAt = selectedRole == UserRole.dean &&
                              expiryDays > 0 &&
                              (canManageHeads ||
                                  canApprove ||
                                  canManageContent)
                          ? DateTime.now()
                              .add(Duration(days: expiryDays))
                              .millisecondsSinceEpoch
                          : 0;
                      Navigator.of(ctx).pop(
                        RoleAssignmentResult(
                          newRole: selectedRole,
                          assignedDepartmentIds: needsDepartments
                              ? selectedDepts.toList()
                              : const [],
                          assignedCourseCodes:
                              selectedRole == UserRole.facultyMember
                                  ? parsedCourses
                                  : const [],
                          canManageDepartmentHeads:
                              selectedRole == UserRole.dean && canManageHeads,
                          canApproveStudents:
                              selectedRole == UserRole.dean && canApprove,
                          canManageContentAndSchedules:
                              selectedRole == UserRole.dean && canManageContent,
                          delegationExpiresAtMillis: expiresAt,
                        ),
                      );
                    }
                  : null,
              child: const Text('حفظ التكليف'),
            ),
          ],
        );
      },
    ),
  );

  coursesCtrl.dispose();
  return result;
}

/// Mandatory Reason Dialog (5..400 chars) for Rejecting / Suspending a student or affiliation request.
Future<String?> showStudentStatusReasonDialog({
  required BuildContext context,
  required String title,
  required String subtitle,
  String confirmLabel = 'تأكيد القرار',
}) async {
  final ctrl = TextEditingController();
  String? errorText;

  final reason = await showDialog<String>(
    context: context,
    builder: (ctx) => StatefulBuilder(
      builder: (ctx, setModalState) => AlertDialog(
        title: Text(title),
        content: Column(
          mainAxisSize: MainAxisSize.min,
          crossAxisAlignment: CrossAxisAlignment.start,
          children: [
            Text(
              subtitle,
              style: Theme.of(ctx).textTheme.bodySmall?.copyWith(
                    color: Theme.of(ctx).colorScheme.onSurfaceVariant,
                  ),
            ),
            const SizedBox(height: 12),
            TextField(
              key: const ValueKey<String>('status_reason_input'),
              controller: ctrl,
              maxLines: 3,
              maxLength: 400,
              onChanged: (_) {
                if (errorText != null) {
                  setModalState(() => errorText = null);
                }
              },
              decoration: InputDecoration(
                labelText: 'السبب الرسمي (إلزامي 5–400 حرف)',
                errorText: errorText,
              ),
            ),
          ],
        ),
        actions: [
          TextButton(
            onPressed: () => Navigator.of(ctx).pop(),
            child: const Text(AppStrings.actionCancel),
          ),
          FilledButton(
            key: const ValueKey<String>('status_reason_confirm_btn'),
            style: FilledButton.styleFrom(
              backgroundColor: AppColors.academicTerracotta,
            ),
            onPressed: () {
              final clean = ctrl.text.trim();
              if (clean.length < 5) {
                setModalState(
                  () => errorText = 'يرجى كتابة سبب واضح لا يقل عن 5 أحرف.',
                );
                return;
              }
              Navigator.of(ctx).pop(clean);
            },
            child: Text(confirmLabel),
          ),
        ],
      ),
    ),
  );

  ctrl.dispose();
  return reason;
}

/// Dialog for System Admin to create a new Academic Department.
Future<Department?> showAddDepartmentDialog({
  required BuildContext context,
  required List<College> colleges,
}) async {
  final nameArCtrl = TextEditingController();
  final nameEnCtrl = TextEditingController();
  final codeCtrl = TextEditingController();
  var selectedCollegeId = colleges.isNotEmpty ? colleges.first.id : '';

  final dept = await showDialog<Department>(
    context: context,
    builder: (ctx) => StatefulBuilder(
      builder: (ctx, setModalState) => AlertDialog(
        title: const Text('إضافة قسم أكاديمي جديد'),
        content: SingleChildScrollView(
          child: Column(
            mainAxisSize: MainAxisSize.min,
            children: [
              DropdownButtonFormField<String>(
                value: colleges.any((c) => c.id == selectedCollegeId)
                    ? selectedCollegeId
                    : null,
                decoration: const InputDecoration(labelText: 'الكلية التابعة لها'),
                items: [
                  for (final c in colleges)
                    DropdownMenuItem(value: c.id, child: Text(c.nameAr)),
                ],
                onChanged: (v) {
                  if (v != null) setModalState(() => selectedCollegeId = v);
                },
              ),
              const SizedBox(height: 10),
              TextField(
                controller: nameArCtrl,
                decoration: const InputDecoration(
                  labelText: 'اسم القسم (بالعربية) *',
                  hintText: 'مثال: قسم الأمن السيبراني',
                ),
              ),
              const SizedBox(height: 10),
              TextField(
                controller: nameEnCtrl,
                decoration: const InputDecoration(
                  labelText: 'اسم القسم (بالإنجليزية)',
                  hintText: 'Cybersecurity Department',
                ),
              ),
              const SizedBox(height: 10),
              TextField(
                controller: codeCtrl,
                decoration: const InputDecoration(
                  labelText: 'رمز القسم المختصر *',
                  hintText: 'CYB',
                ),
              ),
            ],
          ),
        ),
        actions: [
          TextButton(
            onPressed: () => Navigator.of(ctx).pop(),
            child: const Text(AppStrings.actionCancel),
          ),
          FilledButton(
            onPressed: () {
              final ar = nameArCtrl.text.trim();
              final code = codeCtrl.text.trim().toUpperCase();
              if (ar.isEmpty || code.isEmpty || selectedCollegeId.isEmpty) {
                return;
              }
              final slug = code.toLowerCase().replaceAll(RegExp(r'[^a-z0-9]'), '');
              Navigator.of(ctx).pop(
                Department(
                  id: 'dept_${slug.isEmpty ? DateTime.now().millisecondsSinceEpoch : slug}',
                  collegeId: selectedCollegeId,
                  nameAr: ar,
                  nameEn: nameEnCtrl.text.trim(),
                  code: code,
                ),
              );
            },
            child: const Text(AppStrings.actionSave),
          ),
        ],
      ),
    ),
  );

  nameArCtrl.dispose();
  nameEnCtrl.dispose();
  codeCtrl.dispose();
  return dept;
}

/// Dialog for creating a new Major inside the active department.
Future<Major?> showAddMajorDialog({
  required BuildContext context,
  required Department department,
}) async {
  final nameArCtrl = TextEditingController();
  final nameEnCtrl = TextEditingController();

  final major = await showDialog<Major>(
    context: context,
    builder: (ctx) => AlertDialog(
      title: Text('إضافة تخصص في ${department.nameAr}'),
      content: Column(
        mainAxisSize: MainAxisSize.min,
        children: [
          TextField(
            controller: nameArCtrl,
            decoration: const InputDecoration(
              labelText: 'اسم التخصص (بالعربية) *',
              hintText: 'مثال: علوم البيانات',
            ),
          ),
          const SizedBox(height: 10),
          TextField(
            controller: nameEnCtrl,
            decoration: const InputDecoration(
              labelText: 'اسم التخصص (بالإنجليزية)',
              hintText: 'Data Science',
            ),
          ),
        ],
      ),
      actions: [
        TextButton(
          onPressed: () => Navigator.of(ctx).pop(),
          child: const Text(AppStrings.actionCancel),
        ),
        FilledButton(
          onPressed: () {
            final ar = nameArCtrl.text.trim();
            if (ar.isEmpty) return;
            Navigator.of(ctx).pop(
              Major(
                id: '',
                collegeId: department.collegeId,
                departmentId: department.id,
                nameAr: ar,
                nameEn: nameEnCtrl.text.trim(),
              ),
            );
          },
          child: const Text(AppStrings.actionSave),
        ),
      ],
    ),
  );

  nameArCtrl.dispose();
  nameEnCtrl.dispose();
  return major;
}

/// Dialog for creating a new Study Group (A/B/C) inside the active department.
Future<StudyGroup?> showAddStudyGroupDialog({
  required BuildContext context,
  required Department department,
  required List<Major> departmentMajors,
}) async {
  final nameArCtrl = TextEditingController();
  final codeCtrl = TextEditingController();
  var selectedMajorId = '';

  final group = await showDialog<StudyGroup>(
    context: context,
    builder: (ctx) => StatefulBuilder(
      builder: (ctx, setModalState) => AlertDialog(
        title: Text('إضافة مجموعة دراسية في ${department.nameAr}'),
        content: SingleChildScrollView(
          child: Column(
            mainAxisSize: MainAxisSize.min,
            children: [
              TextField(
                controller: nameArCtrl,
                decoration: const InputDecoration(
                  labelText: 'اسم المجموعة *',
                  hintText: 'مثال: المجموعة C',
                ),
              ),
              const SizedBox(height: 10),
              TextField(
                controller: codeCtrl,
                decoration: const InputDecoration(
                  labelText: 'رمز المجموعة *',
                  hintText: 'C',
                ),
              ),
              if (departmentMajors.isNotEmpty) ...[
                const SizedBox(height: 10),
                DropdownButtonFormField<String>(
                  value: selectedMajorId,
                  decoration: const InputDecoration(
                    labelText: 'التخصص (اختياري — عام لكل القسم)',
                  ),
                  items: [
                    const DropdownMenuItem(
                      value: '',
                      child: Text('عام لجميع التخصصات'),
                    ),
                    for (final m in departmentMajors)
                      DropdownMenuItem(value: m.id, child: Text(m.nameAr)),
                  ],
                  onChanged: (v) =>
                      setModalState(() => selectedMajorId = v ?? ''),
                ),
              ],
            ],
          ),
        ),
        actions: [
          TextButton(
            onPressed: () => Navigator.of(ctx).pop(),
            child: const Text(AppStrings.actionCancel),
          ),
          FilledButton(
            onPressed: () {
              final ar = nameArCtrl.text.trim();
              final code = codeCtrl.text.trim().toUpperCase();
              if (ar.isEmpty || code.isEmpty) return;
              Navigator.of(ctx).pop(
                StudyGroup(
                  id: '',
                  collegeId: department.collegeId,
                  departmentId: department.id,
                  majorId: selectedMajorId,
                  nameAr: ar,
                  code: code,
                ),
              );
            },
            child: const Text(AppStrings.actionSave),
          ),
        ],
      ),
    ),
  );

  nameArCtrl.dispose();
  codeCtrl.dispose();
  return group;
}

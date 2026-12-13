package com.example.presentation.main

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.domain.model.College
import com.example.domain.model.Department
import com.example.domain.model.Major
import com.example.domain.model.UserProfile
import com.example.domain.model.UserRole
import com.example.domain.model.VerificationStatus

@Composable
internal fun RoleAssignmentDialog(
    actor: UserProfile,
    targetUser: UserProfile,
    departments: List<Department>,
    onDismiss: () -> Unit,
    onConfirm: (
        UserRole,
        VerificationStatus,
        List<String>,
        Boolean,
        List<String>,
        Boolean,
        Boolean,
        Long
    ) -> Unit
) {
    val allowedRoles = remember(actor) {
        when {
            actor.isSystemAdmin -> listOf(
                UserRole.STUDENT,
                UserRole.FACULTY_MEMBER,
                UserRole.DEPARTMENT_HEAD,
                UserRole.DEAN
            )
            actor.isDean && actor.canManageDepartmentHeads -> listOf(
                UserRole.STUDENT,
                UserRole.FACULTY_MEMBER,
                UserRole.DEPARTMENT_HEAD
            )
            actor.isDepartmentHead -> listOf(
                UserRole.STUDENT,
                UserRole.FACULTY_MEMBER
            )
            else -> listOf(UserRole.STUDENT)
        }
    }
    val assignableDepartments = remember(departments, actor) {
        if (actor.isSystemAdmin) departments
        else departments.filter { it.id in actor.assignedDepartmentIds }
    }

    var selectedRole by remember {
        mutableStateOf(
            when {
                targetUser.role in allowedRoles -> targetUser.role
                UserRole.FACULTY_MEMBER in allowedRoles && targetUser.role == UserRole.STUDENT -> UserRole.FACULTY_MEMBER
                else -> allowedRoles.first()
            }
        )
    }
    val selectedDepts = remember {
        mutableStateListOf<String>().apply {
            val existing = targetUser.assignedDepartmentIds.filter { deptId ->
                assignableDepartments.any { it.id == deptId }
            }
            if (existing.isNotEmpty()) {
                addAll(existing)
            } else if (targetUser.departmentId.isNotBlank() &&
                assignableDepartments.any { it.id == targetUser.departmentId }
            ) {
                add(targetUser.departmentId)
            }
        }
    }
    var courseCodesText by remember {
        mutableStateOf(targetUser.assignedCourseCodes.joinToString(", "))
    }
    var canManageHeads by remember { mutableStateOf(targetUser.canManageDepartmentHeads) }
    var canApproveStudents by remember { mutableStateOf(targetUser.canApproveStudents) }
    var canManageContentAndSchedules by remember { mutableStateOf(targetUser.canManageContentAndSchedules) }
    var delegationExpiryDays by remember {
        mutableStateOf(
            if (targetUser.delegationExpiresAtMillis <= 0L) 0
            else {
                val remDays = ((targetUser.delegationExpiresAtMillis - System.currentTimeMillis()) / 86_400_000L).toInt()
                when {
                    remDays <= 35 -> 30
                    remDays <= 100 -> 90
                    else -> 180
                }
            }
        )
    }

    val parsedCourseCodes = remember(courseCodesText) {
        courseCodesText
            .split(',', '،', ';', '\n', ' ')
            .map { it.trim().uppercase() }
            .filter { it.isNotBlank() }
            .distinct()
    }
    val isFormValid = when (selectedRole) {
        UserRole.STUDENT -> true
        UserRole.FACULTY_MEMBER -> selectedDepts.isNotEmpty() && parsedCourseCodes.isNotEmpty()
        UserRole.DEPARTMENT_HEAD, UserRole.DEAN -> selectedDepts.isNotEmpty()
        UserRole.SYSTEM_ADMIN -> false
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("اعتماد الصلاحية: ${targetUser.displayName}") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                allowedRoles.forEach { role ->
                    FilterChip(
                        selected = selectedRole == role,
                        onClick = {
                            selectedRole = role
                            if (role != UserRole.STUDENT &&
                                selectedDepts.isEmpty() &&
                                targetUser.departmentId.isNotBlank() &&
                                assignableDepartments.any { it.id == targetUser.departmentId }
                            ) {
                                selectedDepts.add(targetUser.departmentId)
                            }
                            if (role != UserRole.DEAN) {
                                canManageHeads = false
                                canApproveStudents = false
                                canManageContentAndSchedules = false
                                delegationExpiryDays = 0
                            }
                        },
                        label = { Text(role.arabicLabel) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("role_option_${role.name.lowercase()}")
                    )
                }

                if (targetUser.role != UserRole.STUDENT && UserRole.STUDENT in allowedRoles) {
                    androidx.compose.material3.OutlinedButton(
                        onClick = {
                            onConfirm(
                                UserRole.STUDENT,
                                VerificationStatus.APPROVED,
                                emptyList(),
                                false,
                                emptyList(),
                                false,
                                false,
                                0L
                            )
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("revoke_role_to_student_button")
                    ) {
                        Text("إلغاء التكليف وإرجاع إلى طالب")
                    }
                }

                if (selectedRole == UserRole.FACULTY_MEMBER) {
                    OutlinedTextField(
                        value = courseCodesText,
                        onValueChange = { courseCodesText = it },
                        label = { Text("رموز المقررات المسندة (مثال: CS101, IT204)") },
                        supportingText = {
                            Text("افصل بين رموز المقررات بفاصلة أو مسافة")
                        },
                        singleLine = false,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("faculty_course_codes_input")
                    )
                    if (parsedCourseCodes.isEmpty()) {
                        Text(
                            text = "يرجى إدخال رمز مقرر واحد على الأقل لعضو هيئة التدريس.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }

                if (selectedRole == UserRole.DEAN && actor.isSystemAdmin) {
                    Surface(
                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.6f),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "الوضع الافتراضي للعميد هو الإشراف والقراءة فقط؛ اختر التفويضات الاختيارية ومُدّتها:",
                                style = MaterialTheme.typography.bodySmall
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "تفويض إدارة رؤساء الأقسام وأعضاء التدريس",
                                    style = MaterialTheme.typography.labelLarge,
                                    modifier = Modifier.weight(1f)
                                )
                                Switch(
                                    checked = canManageHeads,
                                    onCheckedChange = { canManageHeads = it },
                                    modifier = Modifier.testTag("dean_delegate_heads_switch")
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "تفويض اعتماد وقبول الطلاب",
                                    style = MaterialTheme.typography.labelLarge,
                                    modifier = Modifier.weight(1f)
                                )
                                Switch(
                                    checked = canApproveStudents,
                                    onCheckedChange = { canApproveStudents = it },
                                    modifier = Modifier.testTag("dean_delegate_approve_students_switch")
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "تفويض إدارة المحتوى والجداول واللوائح",
                                    style = MaterialTheme.typography.labelLarge,
                                    modifier = Modifier.weight(1f)
                                )
                                Switch(
                                    checked = canManageContentAndSchedules,
                                    onCheckedChange = { canManageContentAndSchedules = it },
                                    modifier = Modifier.testTag("dean_delegate_content_switch")
                                )
                            }

                            Text("مدة صلاحية التفويض:", style = MaterialTheme.typography.labelMedium)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                listOf(0 to "بدون انتهاء", 30 to "30 يوم", 90 to "90 يوم", 180 to "180 يوم").forEach { (days, label) ->
                                    FilterChip(
                                        selected = delegationExpiryDays == days,
                                        onClick = { delegationExpiryDays = days },
                                        label = { Text(label, style = MaterialTheme.typography.labelSmall) },
                                        modifier = Modifier.testTag("dean_expiry_$days")
                                    )
                                }
                            }
                        }
                    }
                }

                if (selectedRole == UserRole.FACULTY_MEMBER ||
                    selectedRole == UserRole.DEPARTMENT_HEAD ||
                    selectedRole == UserRole.DEAN
                ) {
                    Text("الأقسام المسندة:", style = MaterialTheme.typography.labelLarge)
                    assignableDepartments.forEach { dept ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(
                                checked = dept.id in selectedDepts,
                                onCheckedChange = { checked ->
                                    if (checked) {
                                        if (dept.id !in selectedDepts) selectedDepts.add(dept.id)
                                    } else {
                                        selectedDepts.remove(dept.id)
                                    }
                                }
                            )
                            Text(dept.nameAr, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                    if (selectedDepts.isEmpty()) {
                        Text(
                            text = "يرجى تحديد قسم واحد على الأقل لهذه الصلاحية.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                } else {
                    Text(
                        text = "ملاحظة: ترقية مسؤول النظام تتم عبر الخادم الموثوق فقط (Admin SDK).",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = isFormValid,
                onClick = {
                    val isDeanGrant = selectedRole == UserRole.DEAN && actor.isSystemAdmin
                    val hasAnyDeanFlag = isDeanGrant && (canManageHeads || canApproveStudents || canManageContentAndSchedules)
                    val expiresAtMillis = if (hasAnyDeanFlag && delegationExpiryDays > 0) {
                        System.currentTimeMillis() + delegationExpiryDays.toLong() * 86_400_000L
                    } else 0L
                    onConfirm(
                        selectedRole,
                        VerificationStatus.APPROVED,
                        if (selectedRole == UserRole.STUDENT) emptyList() else selectedDepts.toList(),
                        isDeanGrant && canManageHeads,
                        if (selectedRole == UserRole.FACULTY_MEMBER) parsedCourseCodes else emptyList(),
                        isDeanGrant && canApproveStudents,
                        isDeanGrant && canManageContentAndSchedules,
                        expiresAtMillis
                    )
                },
                modifier = Modifier.testTag("confirm_role_assignment_button")
            ) { Text("اعتماد وحفظ") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("إلغاء") }
        }
    )
}

@Composable
internal fun AddDepartmentDialog(
    colleges: List<College>,
    onDismiss: () -> Unit,
    onConfirm: (String, String, String) -> Unit
) {
    var selectedCollegeId by remember { mutableStateOf(colleges.firstOrNull()?.id.orEmpty()) }
    var nameAr by remember { mutableStateOf("") }
    var code by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("إضافة قسم أكاديمي جديد") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                colleges.forEach { col ->
                    FilterChip(
                        selected = selectedCollegeId == col.id,
                        onClick = { selectedCollegeId = col.id },
                        label = { Text(col.nameAr) },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                OutlinedTextField(
                    value = nameAr,
                    onValueChange = { nameAr = it },
                    label = { Text("اسم القسم بالعربية") },
                    singleLine = true
                )
                OutlinedTextField(
                    value = code,
                    onValueChange = { code = it },
                    label = { Text("رمز القسم (مثال: CS)") },
                    singleLine = true
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(selectedCollegeId, nameAr, code) }) { Text("إضافة") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("إلغاء") }
        }
    )
}

@Composable
internal fun AddMajorDialog(
    departments: List<Department>,
    onDismiss: () -> Unit,
    onConfirm: (Department, String) -> Unit
) {
    var selectedDept by remember { mutableStateOf(departments.firstOrNull()) }
    var nameAr by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("إضافة تخصص جديد") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                departments.forEach { dept ->
                    FilterChip(
                        selected = selectedDept?.id == dept.id,
                        onClick = { selectedDept = dept },
                        label = { Text(dept.nameAr) },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                OutlinedTextField(
                    value = nameAr,
                    onValueChange = { nameAr = it },
                    label = { Text("اسم التخصص بالعربية") },
                    singleLine = true
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = { selectedDept?.let { onConfirm(it, nameAr) } }
            ) { Text("إضافة") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("إلغاء") }
        }
    )
}

@Composable
internal fun AddStudyGroupDialog(
    departments: List<Department>,
    majors: List<Major>,
    defaultDepartmentId: String,
    onDismiss: () -> Unit,
    onConfirm: (collegeId: String, departmentId: String, majorId: String, nameAr: String, code: String) -> Unit
) {
    var selectedDept by remember {
        mutableStateOf(
            departments.firstOrNull { it.id == defaultDepartmentId } ?: departments.firstOrNull()
        )
    }
    val deptMajors = remember(selectedDept, majors) {
        majors.filter { it.departmentId == selectedDept?.id }
    }
    var selectedMajorId by remember(selectedDept) { mutableStateOf("") }
    var nameAr by remember { mutableStateOf("") }
    var code by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("إضافة مجموعة دراسية (مثل A أو B)") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                departments.forEach { dept ->
                    FilterChip(
                        selected = selectedDept?.id == dept.id,
                        onClick = { selectedDept = dept },
                        label = { Text(dept.nameAr) },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                FilterChip(
                    selected = selectedMajorId.isBlank(),
                    onClick = { selectedMajorId = "" },
                    label = { Text("مجموعة عامة لجميع تخصصات القسم") },
                    modifier = Modifier.fillMaxWidth()
                )
                deptMajors.forEach { maj ->
                    FilterChip(
                        selected = selectedMajorId == maj.id,
                        onClick = { selectedMajorId = maj.id },
                        label = { Text(maj.nameAr) },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                OutlinedTextField(
                    value = nameAr,
                    onValueChange = { nameAr = it },
                    label = { Text("اسم المجموعة (مثال: المجموعة A)") },
                    singleLine = true
                )
                OutlinedTextField(
                    value = code,
                    onValueChange = { code = it },
                    label = { Text("رمز المجموعة (مثال: A)") },
                    singleLine = true
                )
            }
        },
        confirmButton = {
            TextButton(
                enabled = selectedDept != null && nameAr.trim().isNotEmpty(),
                onClick = {
                    val dept = selectedDept ?: return@TextButton
                    onConfirm(dept.collegeId, dept.id, selectedMajorId, nameAr, code)
                },
                modifier = Modifier.testTag("confirm_add_group_button")
            ) { Text("إضافة") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("إلغاء") }
        }
    )
}

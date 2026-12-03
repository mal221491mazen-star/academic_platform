package com.example.presentation.onboarding

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.School
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.domain.model.AcademicYear

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EnrollmentOnboardingScreen(
    data: EnrollmentCatalogData,
    viewModel: OnboardingViewModel,
    showCancelButton: Boolean = false,
    onCancel: () -> Unit = {}
) {
    val formState by viewModel.formState.collectAsStateWithLifecycle()

    LaunchedEffect(data) {
        viewModel.prefillFromExisting(data.profile, data.colleges, data.departments, data.majors)
    }

    val filteredDepartments = remember(data.departments, formState.selectedCollegeId) {
        data.departments.filter { it.collegeId == formState.selectedCollegeId }
    }
    val filteredMajors = remember(data.majors, formState.selectedDepartmentId) {
        data.majors.filter { it.departmentId == formState.selectedDepartmentId }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("استكمال الانتساب الأكاديمي", style = MaterialTheme.typography.titleLarge) },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                ),
                actions = {
                    IconButton(
                        onClick = { viewModel.signOut() },
                        modifier = Modifier.testTag("onboarding_sign_out_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Logout,
                            contentDescription = "تسجيل الخروج"
                        )
                    }
                }
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .navigationBarsPadding(),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 600.dp)
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Info,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "اختر كليتك وقسمك وتخصصك من القوائم المعتمدة. سيبقى المحتوى المقيد محجوبًا حتى يراجع رئيس القسم طلبك ويعتمد انتسابك.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }

                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = RoundedCornerShape(20.dp),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        OutlinedTextField(
                            value = formState.displayName,
                            onValueChange = viewModel::onDisplayNameChanged,
                            label = { Text("الاسم الكامل") },
                            leadingIcon = { Icon(Icons.Rounded.Person, contentDescription = null) },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("enrollment_name_input")
                        )

                        OutlinedTextField(
                            value = formState.studentNumber,
                            onValueChange = viewModel::onStudentNumberChanged,
                            label = { Text("الرقم الجامعي") },
                            leadingIcon = { Icon(Icons.Rounded.Badge, contentDescription = null) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("enrollment_student_number_input")
                        )

                        AcademicDropdownField(
                            label = "الكلية",
                            selectedLabel = data.colleges.firstOrNull { it.id == formState.selectedCollegeId }?.nameAr.orEmpty(),
                            options = data.colleges.map { it.id to it.nameAr },
                            onOptionSelected = { id ->
                                viewModel.onCollegeSelected(id, data.departments, data.majors)
                            },
                            testTag = "college_dropdown"
                        )

                        AcademicDropdownField(
                            label = "القسم الأكاديمي",
                            selectedLabel = filteredDepartments.firstOrNull { it.id == formState.selectedDepartmentId }?.nameAr.orEmpty(),
                            options = filteredDepartments.map { it.id to it.nameAr },
                            onOptionSelected = { id ->
                                viewModel.onDepartmentSelected(id, data.majors)
                            },
                            testTag = "department_dropdown"
                        )

                        AcademicDropdownField(
                            label = "التخصص",
                            selectedLabel = filteredMajors.firstOrNull { it.id == formState.selectedMajorId }?.nameAr.orEmpty(),
                            options = filteredMajors.map { it.id to it.nameAr },
                            onOptionSelected = { id -> viewModel.onMajorSelected(id) },
                            testTag = "major_dropdown"
                        )

                        AcademicDropdownField(
                            label = "السنة الدراسية",
                            selectedLabel = formState.selectedAcademicYear.arabicLabel,
                            options = AcademicYear.selectableStudentYears.map { it.name to it.arabicLabel },
                            onOptionSelected = { raw ->
                                viewModel.onAcademicYearSelected(AcademicYear.fromRaw(raw))
                            },
                            testTag = "year_dropdown"
                        )

                        if (!formState.errorMessage.isNullOrBlank()) {
                            Surface(
                                color = MaterialTheme.colorScheme.errorContainer,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = formState.errorMessage!!,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    modifier = Modifier.padding(12.dp)
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            if (showCancelButton) {
                                OutlinedButton(
                                    onClick = onCancel,
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(52.dp)
                                ) {
                                    Text("إلغاء")
                                }
                            }
                            Button(
                                onClick = { viewModel.submitEnrollment() },
                                enabled = !formState.isSubmitting,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(52.dp)
                                    .testTag("submit_enrollment_button")
                            ) {
                                if (formState.isSubmitting) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(20.dp),
                                        color = MaterialTheme.colorScheme.onPrimary,
                                        strokeWidth = 2.dp
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                } else {
                                    Icon(Icons.Rounded.School, contentDescription = null)
                                    Spacer(modifier = Modifier.width(8.dp))
                                }
                                Text("إرسال طلب الاعتماد")
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AcademicDropdownField(
    label: String,
    selectedLabel: String,
    options: List<Pair<String, String>>,
    onOptionSelected: (String) -> Unit,
    testTag: String,
    modifier: Modifier = Modifier
) {
    var expanded by remember { mutableStateOf(false) }

    ExposedDropdownMenuBox(
        expanded = expanded,
        onExpandedChange = { if (options.isNotEmpty()) expanded = !expanded },
        modifier = modifier.fillMaxWidth()
    ) {
        OutlinedTextField(
            value = selectedLabel.ifBlank { "اختر من القائمة" },
            onValueChange = {},
            readOnly = true,
            label = { Text(label) },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
            colors = ExposedDropdownMenuDefaults.outlinedTextFieldColors(),
            modifier = Modifier
                .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                .fillMaxWidth()
                .testTag(testTag)
        )
        ExposedDropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false }
        ) {
            options.forEach { (id, title) ->
                DropdownMenuItem(
                    text = { Text(title, style = MaterialTheme.typography.bodyLarge) },
                    onClick = {
                        onOptionSelected(id)
                        expanded = false
                    }
                )
            }
        }
    }
}

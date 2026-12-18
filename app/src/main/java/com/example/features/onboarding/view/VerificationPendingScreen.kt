package com.example.features.onboarding.view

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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.HourglassTop
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.core.model.UserProfile
import com.example.core.model.VerificationStatus
import com.example.core.ui.VerificationStatusChip
import com.example.features.onboarding.model.EnrollmentCatalogData

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VerificationPendingScreen(
    profile: UserProfile,
    catalogData: EnrollmentCatalogData,
    onEditAffiliation: () -> Unit,
    onSignOut: () -> Unit
) {
    val collegeName = catalogData.colleges.firstOrNull { it.id == profile.collegeId }?.nameAr ?: profile.collegeId
    val deptName = catalogData.departments.firstOrNull { it.id == profile.departmentId }?.nameAr ?: profile.departmentId
    val majorName = catalogData.majors.firstOrNull { it.id == profile.majorId }?.nameAr ?: profile.majorId
    val groupName = catalogData.studyGroups.firstOrNull { it.id == profile.groupId }?.nameAr
        ?: profile.groupId.ifBlank { "غير محدد" }

    val (icon, headline, description) = when (profile.verificationStatus) {
        VerificationStatus.PENDING -> Triple(
            Icons.Rounded.HourglassTop,
            "طلب الانتساب قيد المراجعة",
            "تم استلام بياناتك الأكاديمية بنجاح. المحتوى الرسمي والمرفقات المقيدة بالقسم محجوبة مؤقتًا لحين اعتماد حسابك من رئيس القسم."
        )
        VerificationStatus.REJECTED -> Triple(
            Icons.Rounded.Block,
            "تم رفض طلب الانتساب",
            "يرجى مراجعة بيانات الكلية أو القسم أو الرقم الجامعي وتحديثها لإعادة إرسال الطلب للمراجعة."
        )
        VerificationStatus.SUSPENDED -> Triple(
            Icons.Rounded.Lock,
            "الحساب الأكاديمي موقوف",
            "تم إيقاف الوصول إلى محتوى القسم مؤقتًا. يرجى التواصل مع رئاسة القسم أو مشرف النظام."
        )
        VerificationStatus.APPROVED -> Triple(
            Icons.Rounded.HourglassTop,
            "حساب معتمد",
            ""
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("حالة التحقق الأكاديمي") },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                ),
                actions = {
                    IconButton(
                        onClick = onSignOut,
                        modifier = Modifier.testTag("pending_sign_out_button")
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = "تسجيل الخروج")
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
                    .widthIn(max = 560.dp)
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Spacer(modifier = Modifier.height(8.dp))
                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    shape = CircleShape,
                    modifier = Modifier.size(88.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.size(44.dp)
                        )
                    }
                }

                VerificationStatusChip(status = profile.verificationStatus)

                Text(
                    text = headline,
                    style = MaterialTheme.typography.headlineSmall,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )

                if ((profile.verificationStatus == VerificationStatus.REJECTED ||
                        profile.verificationStatus == VerificationStatus.SUSPENDED) &&
                    profile.statusReason.isNotBlank()
                ) {
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.errorContainer
                        ),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("status_reason_card")
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = if (profile.verificationStatus == VerificationStatus.REJECTED) {
                                    "سبب الرفض المسجل"
                                } else {
                                    "سبب إيقاف الحساب"
                                },
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                            Text(
                                text = profile.statusReason,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                        }
                    }
                }

                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "بيانات الانتساب المسجلة",
                            style = MaterialTheme.typography.titleMedium
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
                        ProfileDetailRow("الاسم", profile.displayName)
                        ProfileDetailRow("الرقم الجامعي", profile.studentNumber.ifBlank { "غير مدخل" })
                        ProfileDetailRow("الكلية", collegeName)
                        ProfileDetailRow("القسم", deptName)
                        ProfileDetailRow("التخصص", majorName)
                        ProfileDetailRow("المجموعة الدراسية", groupName)
                        ProfileDetailRow("السنة الدراسية", profile.academicYear.arabicLabel)
                    }
                }

                if (profile.verificationStatus != VerificationStatus.SUSPENDED && !profile.isIdentityLockedForStudentEdit()) {
                    Button(
                        onClick = onEditAffiliation,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("edit_affiliation_button")
                    ) {
                        Icon(Icons.Rounded.Edit, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("تعديل بيانات الانتساب أو التحقق برمز التفعيل")
                    }
                } else if (profile.isIdentityLockedForStudentEdit()) {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "تم ربط الانتساب بالسجل المعتمد ولا يمكن تعديله مباشرة. تواصل مع رئيس القسم إذا احتجت لتغيير البيانات.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }

                OutlinedButton(
                    onClick = onSignOut,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                ) {
                    Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("تسجيل الخروج")
                }
            }
        }
    }
}

@Composable
private fun ProfileDetailRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

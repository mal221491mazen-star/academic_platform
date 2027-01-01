package com.example.features.schedule.view

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.EventAvailable
import androidx.compose.material.icons.rounded.EventBusy
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Tag
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.model.AcademicPost
import com.example.core.model.AcademicPostScope
import com.example.core.model.AcademicYear
import com.example.features.schedule.model.CourseScheduleEntry
import com.example.core.model.Department
import com.example.core.model.Major
import com.example.features.schedule.model.MakeupRelationType
import com.example.features.schedule.model.ScheduleChangeStatus
import com.example.features.schedule.model.ScheduleChangeType
import com.example.features.schedule.model.ScheduleDeliveryMode
import com.example.features.schedule.model.ScheduleException
import com.example.features.schedule.model.SessionType
import com.example.core.model.StudyGroup
import com.example.core.model.UserProfile
import com.example.core.model.WeekdayArabic
import com.example.core.ui.StatusPill
import com.example.core.mvc.UiState
import com.example.core.ui.AcademicDropdownField
import com.example.core.ui.theme.DarkLabBg
import com.example.core.ui.theme.DarkLabFg
import com.example.core.ui.theme.DarkLectureBg
import com.example.core.ui.theme.DarkLectureFg
import com.example.core.ui.theme.DarkStatusApprovedBg
import com.example.core.ui.theme.DarkStatusApprovedFg
import com.example.core.ui.theme.DarkStatusNeutralBg
import com.example.core.ui.theme.DarkStatusNeutralFg
import com.example.core.ui.theme.DarkStatusPendingBg
import com.example.core.ui.theme.DarkStatusPendingFg
import com.example.core.ui.theme.DarkStatusRejectedBg
import com.example.core.ui.theme.DarkStatusRejectedFg
import com.example.core.ui.theme.DarkTutorialBg
import com.example.core.ui.theme.DarkTutorialFg
import com.example.core.ui.theme.LabBg
import com.example.core.ui.theme.LabFg
import com.example.core.ui.theme.LectureBg
import com.example.core.ui.theme.LectureFg
import com.example.core.ui.theme.LocalIsDarkTheme
import com.example.core.ui.theme.StatusApprovedBg
import com.example.core.ui.theme.StatusApprovedFg
import com.example.core.ui.theme.StatusNeutralBg
import com.example.core.ui.theme.StatusNeutralFg
import com.example.core.ui.theme.StatusPendingBg
import com.example.core.ui.theme.StatusPendingFg
import com.example.core.ui.theme.StatusRejectedBg
import com.example.core.ui.theme.StatusRejectedFg
import com.example.core.ui.theme.TutorialBg
import com.example.core.ui.theme.TutorialFg
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

internal fun ScheduleChangeType.shortCalendarTag(): String = when (this) {
    ScheduleChangeType.MAKEUP_LECTURE -> "تعويضية"
    ScheduleChangeType.TIME_CHANGE -> "تغيير وقت"
    ScheduleChangeType.ROOM_CHANGE -> "تغيير قاعة"
    ScheduleChangeType.CANCELLATION -> "ملغاة مؤقتاً"
}

@Composable
internal fun ScheduleChangeType.badgeColors(): Pair<Color, Color> {
    val isDark = LocalIsDarkTheme.current
    return when (this) {
        ScheduleChangeType.MAKEUP_LECTURE -> if (isDark) DarkTutorialBg to DarkTutorialFg else TutorialBg to TutorialFg
        ScheduleChangeType.TIME_CHANGE -> if (isDark) DarkLectureBg to DarkLectureFg else LectureBg to LectureFg
        ScheduleChangeType.ROOM_CHANGE -> if (isDark) DarkLabBg to DarkLabFg else LabBg to LabFg
        ScheduleChangeType.CANCELLATION -> if (isDark) DarkStatusRejectedBg to DarkStatusRejectedFg else StatusRejectedBg to StatusRejectedFg
    }
}

@Composable
internal fun ScheduleChangeStatus.badgeColors(): Pair<Color, Color> {
    val isDark = LocalIsDarkTheme.current
    return when (this) {
        ScheduleChangeStatus.DRAFT -> if (isDark) DarkStatusPendingBg to DarkStatusPendingFg else StatusPendingBg to StatusPendingFg
        ScheduleChangeStatus.PUBLISHED -> if (isDark) DarkStatusApprovedBg to DarkStatusApprovedFg else StatusApprovedBg to StatusApprovedFg
        ScheduleChangeStatus.CANCELLED -> if (isDark) DarkStatusRejectedBg to DarkStatusRejectedFg else StatusRejectedBg to StatusRejectedFg
        ScheduleChangeStatus.COMPLETED -> if (isDark) DarkStatusNeutralBg to DarkStatusNeutralFg else StatusNeutralBg to StatusNeutralFg
    }
}

private data class ResolvedDateSelection(
    val utcMidnightMillis: Long,
    val dateLabel: String,
    val weekday: WeekdayArabic,
    val isFriday: Boolean
)

private fun resolveDateSelectionFromLocalOffset(daysFromToday: Int): ResolvedDateSelection {
    val localCal = Calendar.getInstance()
    localCal.add(Calendar.DAY_OF_YEAR, daysFromToday)
    val year = localCal.get(Calendar.YEAR)
    val month = localCal.get(Calendar.MONTH)
    val day = localCal.get(Calendar.DAY_OF_MONTH)
    val utcCal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
        clear()
        set(year, month, day, 0, 0, 0)
        set(Calendar.MILLISECOND, 0)
    }
    return resolveDateSelectionFromUtcMillis(utcCal.timeInMillis)
}

private fun resolveDateSelectionFromUtcMillis(utcMillis: Long): ResolvedDateSelection {
    val utcCal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
        timeInMillis = utcMillis
    }
    val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
        timeZone = TimeZone.getTimeZone("UTC")
    }
    val dateLabel = sdf.format(Date(utcMillis))
    val dayOfWeekInt = utcCal.get(Calendar.DAY_OF_WEEK)
    val isFriday = dayOfWeekInt == Calendar.FRIDAY
    val weekday = when (dayOfWeekInt) {
        Calendar.SATURDAY -> WeekdayArabic.SATURDAY
        Calendar.SUNDAY -> WeekdayArabic.SUNDAY
        Calendar.MONDAY -> WeekdayArabic.MONDAY
        Calendar.TUESDAY -> WeekdayArabic.TUESDAY
        Calendar.WEDNESDAY -> WeekdayArabic.WEDNESDAY
        Calendar.THURSDAY -> WeekdayArabic.THURSDAY
        else -> WeekdayArabic.SATURDAY
    }
    return ResolvedDateSelection(
        utcMidnightMillis = utcCal.timeInMillis,
        dateLabel = dateLabel,
        weekday = weekday,
        isFriday = isFriday
    )
}

@Composable
fun ScheduleExceptionsSection(
    profile: UserProfile,
    activeDept: Department?,
    majors: List<Major>,
    studyGroups: List<StudyGroup>,
    exceptionsState: UiState<List<ScheduleException>>,
    filteredExceptions: List<ScheduleException>,
    statusFilter: ScheduleChangeStatus?,
    isBusy: Boolean,
    onSelectStatusFilter: (ScheduleChangeStatus?) -> Unit,
    onAddClick: () -> Unit,
    onToggleDeptReasonPolicy: (Boolean) -> Unit,
    onClickException: (ScheduleException) -> Unit
) {
    val activeDeptId = activeDept?.id.orEmpty()
    val canCreate = profile.canCreateAnyCourseContent(activeDeptId)

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.4f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("schedule_exceptions_section")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.size(38.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.EventAvailable,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    Column {
                        Text(
                            text = "محاضرات تعويضية وتغييرات مؤقتة",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "تظهر في يومها المحدد بالتقويم دون تعديل الجدول الأسبوعي الدائم",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    shape = RoundedCornerShape(50)
                ) {
                    Text(
                        text = "${filteredExceptions.size}",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            if (activeDept != null && profile.canManageDepartment(activeDept.id)) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "إلزام ذكر سبب التغيير في القسم",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = if (activeDept.requireScheduleChangeReason) {
                                    "إلزامي عند إنشاء محاضرة تعويضية أو تغيير مؤقت"
                                } else {
                                    "اختياري حاليًا لمدرس المقرر ورئيس القسم"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = activeDept.requireScheduleChangeReason,
                            onCheckedChange = onToggleDeptReasonPolicy,
                            enabled = !isBusy,
                            modifier = Modifier.testTag("switch_dept_reason_policy")
                        )
                    }
                }
            }

            if (canCreate) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Button(
                        onClick = onAddClick,
                        enabled = !isBusy,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.secondary,
                            contentColor = MaterialTheme.colorScheme.onSecondary
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("btn_add_schedule_exception")
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("إضافة محاضرة تعويضية / تغيير مؤقت", fontWeight = FontWeight.Bold)
                    }
                }

                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    item {
                        FilterChip(
                            selected = statusFilter == null,
                            onClick = { onSelectStatusFilter(null) },
                            label = { Text("الكل") }
                        )
                    }
                    items(ScheduleChangeStatus.entries) { status ->
                        FilterChip(
                            selected = statusFilter == status,
                            onClick = { onSelectStatusFilter(status) },
                            label = { Text(status.arabicLabel) }
                        )
                    }
                }
            }

            when (exceptionsState) {
                is UiState.Loading -> {
                    Text(
                        text = "جارٍ تحميل المحاضرات التعويضية والتغييرات المؤقتة...",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                is UiState.Error -> {
                    Text(
                        text = exceptionsState.message,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
                is UiState.Success -> {
                    if (filteredExceptions.isEmpty()) {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "لا توجد محاضرات تعويضية أو تغييرات مؤقتة مطابقة للتصفية الحالية.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(14.dp)
                            )
                        }
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            filteredExceptions.forEach { exception ->
                                ScheduleExceptionCard(
                                    exception = exception,
                                    majors = majors,
                                    studyGroups = studyGroups,
                                    showStatusChip = canCreate,
                                    onClick = { onClickException(exception) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ScheduleExceptionCard(
    exception: ScheduleException,
    majors: List<Major>,
    studyGroups: List<StudyGroup>,
    showStatusChip: Boolean,
    onClick: () -> Unit
) {
    val uriHandler = LocalUriHandler.current
    val (typeBg, typeFg) = exception.changeType.badgeColors()
    val groupLabel = studyGroups.firstOrNull { it.id == exception.groupId }?.nameAr
        ?: if (exception.groupId.isBlank()) "جميع المجموعات" else "مجموعة ${exception.groupId}"
    val majorLabel = majors.firstOrNull { it.id == exception.majorId }?.nameAr
        ?: "جميع التخصصات"

    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, typeFg.copy(alpha = 0.35f)),
        shadowElevation = 1.dp,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .testTag("schedule_exception_card_${exception.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min)
        ) {
            Box(
                modifier = Modifier
                    .width(5.dp)
                    .fillMaxHeight()
                    .background(typeFg)
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(color = typeBg, shape = RoundedCornerShape(8.dp)) {
                            Text(
                                text = exception.changeType.shortCalendarTag(),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = typeFg,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                        if (exception.changeType == ScheduleChangeType.MAKEUP_LECTURE) {
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text(
                                    text = exception.makeupRelation.arabicLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                                )
                            }
                        }
                    }

                    if (showStatusChip) {
                        val (stBg, stFg) = exception.status.badgeColors()
                        StatusPill(
                            label = exception.status.arabicLabel,
                            bg = stBg,
                            fg = stFg
                        )
                    } else {
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                text = exception.courseCode,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                }

                Text(
                    text = "${exception.courseName} (${exception.courseCode})",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CalendarMonth,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = "${exception.dayOfWeek.arabicLabel} • ${exception.eventDateLabel}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    if (exception.newStartTime.isNotBlank() && exception.newEndTime.isNotBlank()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Schedule,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = "${exception.newStartTime} - ${exception.newEndTime}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Person,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = exception.instructorName.ifBlank { "غير محدد" },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    if (exception.changeType != ScheduleChangeType.CANCELLATION) {
                        if (exception.deliveryMode == ScheduleDeliveryMode.ONLINE) {
                            Surface(
                                onClick = {
                                    if (exception.onlineMeetingUrl.isNotBlank()) {
                                        runCatching { uriHandler.openUri(exception.onlineMeetingUrl) }
                                    }
                                },
                                color = MaterialTheme.colorScheme.primaryContainer,
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Videocam,
                                        contentDescription = "فتح رابط المحاضرة عن بُعد",
                                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text(
                                        text = "عن بُعد (فتح الرابط)",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        } else if (exception.newRoom.isNotBlank()) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.LocationOn,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = exception.newRoom,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }
                    }
                }

                if (exception.reason.isNotBlank()) {
                    Text(
                        text = "السبب: ${exception.reason}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Text(
                    text = "المستهدفون: $groupLabel • $majorLabel • ${exception.academicYear.arabicLabel}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
fun ScheduleCalendarExceptionCard(
    exception: ScheduleException,
    onClick: () -> Unit
) {
    val (typeBg, typeFg) = exception.changeType.badgeColors()
    Surface(
        onClick = onClick,
        color = typeBg.copy(alpha = 0.45f),
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.2.dp, typeFg.copy(alpha = 0.45f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("calendar_exception_${exception.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(color = typeFg, shape = RoundedCornerShape(6.dp)) {
                        Text(
                            text = exception.changeType.shortCalendarTag(),
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                        )
                    }
                    Text(
                        text = "${exception.eventDateLabel} • ${exception.courseCode}",
                        style = MaterialTheme.typography.labelSmall,
                        color = typeFg,
                        fontWeight = FontWeight.Bold
                    )
                }
                Text(
                    text = exception.courseName,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val locationLabel = when {
                    exception.changeType == ScheduleChangeType.CANCELLATION -> "الحصة ملغاة مؤقتاً"
                    exception.deliveryMode == ScheduleDeliveryMode.ONLINE -> "عن بُعد (رابط مرفق)"
                    else -> exception.newRoom
                }
                val timePart = if (exception.newStartTime.isNotBlank() && exception.newEndTime.isNotBlank()) {
                    "${exception.newStartTime} - ${exception.newEndTime} • "
                } else ""
                Text(
                    text = "$timePart$locationLabel",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = "التفاصيل",
                style = MaterialTheme.typography.labelSmall,
                color = typeFg,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScheduleExceptionDetailSheet(
    exception: ScheduleException,
    profile: UserProfile,
    departments: List<Department>,
    majors: List<Major>,
    studyGroups: List<StudyGroup>,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onEdit: (ScheduleException) -> Unit,
    onUpdateStatus: (ScheduleException, ScheduleChangeStatus, Boolean) -> Unit
) {
    val uriHandler = LocalUriHandler.current
    val (typeBg, typeFg) = exception.changeType.badgeColors()
    val (stBg, stFg) = exception.status.badgeColors()
    val deptName = departments.firstOrNull { it.id == exception.departmentId }?.nameAr ?: "القسم"
    val majorName = majors.firstOrNull { it.id == exception.majorId }?.nameAr ?: "جميع تخصصات القسم"
    val groupName = studyGroups.firstOrNull { it.id == exception.groupId }?.nameAr
        ?: if (exception.groupId.isBlank()) "جميع المجموعات" else "مجموعة ${exception.groupId}"
    val canManage = profile.canManageCourse(exception.departmentId, exception.courseCode)
    var notifyOnStatusChange by remember { mutableStateOf(true) }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(color = typeBg, shape = RoundedCornerShape(10.dp)) {
                    Text(
                        text = exception.changeType.shortCalendarTag(),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = typeFg,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                    )
                }
                StatusPill(label = exception.status.arabicLabel, bg = stBg, fg = stFg)
            }

            Text(
                text = "${exception.courseName} (${exception.courseCode})",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )

            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ExceptionDetailRow("نوع التغيير", exception.changeType.arabicLabel)
                    if (exception.changeType == ScheduleChangeType.MAKEUP_LECTURE) {
                        ExceptionDetailRow("العلاقة بالجدول", exception.makeupRelation.arabicLabel)
                    }
                    ExceptionDetailRow("التاريخ واليوم", "${exception.dayOfWeek.arabicLabel} • ${exception.eventDateLabel}")
                    if (exception.newStartTime.isNotBlank() && exception.newEndTime.isNotBlank()) {
                        ExceptionDetailRow("الوقت الجديد", "${exception.newStartTime} - ${exception.newEndTime}")
                    }
                    ExceptionDetailRow("المدرّس", exception.instructorName.ifBlank { "غير محدد" })
                    ExceptionDetailRow("طريقة الحضور", exception.deliveryMode.arabicLabel)
                    if (exception.deliveryMode == ScheduleDeliveryMode.IN_PERSON && exception.newRoom.isNotBlank()) {
                        ExceptionDetailRow("القاعة / المعمل", exception.newRoom)
                    }
                    if (exception.originalTimeRange.isNotBlank() || exception.originalRoom.isNotBlank()) {
                        ExceptionDetailRow(
                            "الحصة الأصلية المرتبطة",
                            listOf(exception.originalTimeRange, exception.originalRoom)
                                .filter { it.isNotBlank() }
                                .joinToString(" • ")
                        )
                    }
                    ExceptionDetailRow("القسم", deptName)
                    ExceptionDetailRow("البرنامج", majorName)
                    ExceptionDetailRow("الشعبة / المجموعة", groupName)
                    ExceptionDetailRow("السنة الدراسية", exception.academicYear.arabicLabel)
                }
            }

            if (exception.deliveryMode == ScheduleDeliveryMode.ONLINE && exception.onlineMeetingUrl.isNotBlank()) {
                Button(
                    onClick = { runCatching { uriHandler.openUri(exception.onlineMeetingUrl) } },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                ) {
                    Icon(Icons.Rounded.Link, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("فتح رابط المحاضرة عن بُعد", fontWeight = FontWeight.Bold)
                }
            }

            if (exception.reason.isNotBlank()) {
                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.6f),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "سبب التغيير: ${exception.reason}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            if (canManage) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "إرسال تنبيه للطلاب عند النشر أو الإلغاء",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Switch(
                        checked = notifyOnStatusChange,
                        onCheckedChange = { notifyOnStatusChange = it },
                        enabled = !isBusy
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = { onEdit(exception) },
                        enabled = !isBusy,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                    ) {
                        Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("تعديل")
                    }

                    if (exception.status != ScheduleChangeStatus.PUBLISHED) {
                        Button(
                            onClick = {
                                onUpdateStatus(exception, ScheduleChangeStatus.PUBLISHED, notifyOnStatusChange)
                            },
                            enabled = !isBusy,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                        ) {
                            Text("نشر للطلاب")
                        }
                    } else {
                        Button(
                            onClick = {
                                onUpdateStatus(exception, ScheduleChangeStatus.COMPLETED, false)
                            },
                            enabled = !isBusy,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                        ) {
                            Text("تعيين كمنتهية")
                        }
                    }
                }

                if (exception.status != ScheduleChangeStatus.CANCELLED) {
                    OutlinedButton(
                        onClick = {
                            onUpdateStatus(exception, ScheduleChangeStatus.CANCELLED, notifyOnStatusChange)
                        },
                        enabled = !isBusy,
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = MaterialTheme.colorScheme.error
                        ),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.5f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                    ) {
                        Icon(Icons.Rounded.EventBusy, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("إلغاء المحاضرة التعويضية / التغيير")
                    }
                }
            }
        }
    }
}

@Composable
private fun ExceptionDetailRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(end = 10.dp)
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurface,
            fontWeight = FontWeight.SemiBold
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScheduleExceptionEditorDialog(
    existing: ScheduleException?,
    prefillFromSchedule: CourseScheduleEntry?,
    profile: UserProfile,
    departments: List<Department>,
    majors: List<Major>,
    studyGroups: List<StudyGroup>,
    availableSchedules: List<CourseScheduleEntry>,
    defaultDepartmentId: String,
    isBusy: Boolean,
    estimateAudienceCount: (
        scope: AcademicPostScope,
        departmentId: String,
        majorId: String,
        groupId: String,
        academicYear: AcademicYear,
        isSharedCourse: Boolean
    ) -> Int,
    onDismiss: () -> Unit,
    onSave: (
        existingId: String?,
        collegeId: String,
        departmentId: String,
        majorId: String,
        groupId: String,
        academicYear: AcademicYear,
        linkedScheduleId: String,
        courseCode: String,
        courseName: String,
        instructorName: String,
        changeType: ScheduleChangeType,
        status: ScheduleChangeStatus,
        deliveryMode: ScheduleDeliveryMode,
        onlineMeetingUrl: String,
        makeupRelation: MakeupRelationType,
        eventDateMillis: Long,
        eventDateLabel: String,
        dayOfWeek: WeekdayArabic,
        originalTimeRange: String,
        originalRoom: String,
        newStartTime: String,
        newEndTime: String,
        newRoom: String,
        sessionType: SessionType,
        reason: String,
        notifyAudience: Boolean
    ) -> Unit
) {
    val allowedDepts = remember(departments, profile) {
        if (profile.isSystemAdmin) departments
        else departments.filter { it.id in profile.assignedDepartmentIds }
    }
    var deptId by remember {
        mutableStateOf(
            existing?.departmentId
                ?: prefillFromSchedule?.departmentId
                ?: defaultDepartmentId.ifBlank { allowedDepts.firstOrNull()?.id.orEmpty() }
        )
    }
    val deptObj = departments.firstOrNull { it.id == deptId }
    val collegeId = existing?.collegeId
        ?: prefillFromSchedule?.collegeId
        ?: deptObj?.collegeId
        ?: profile.collegeId.ifBlank { "col_eng" }
    val requireReasonByPolicy = deptObj?.requireScheduleChangeReason == true

    val deptMajors = remember(majors, deptId) { majors.filter { it.departmentId == deptId } }
    var majorId by remember { mutableStateOf(existing?.majorId ?: prefillFromSchedule?.majorId.orEmpty()) }
    var groupId by remember { mutableStateOf(existing?.groupId ?: prefillFromSchedule?.groupId.orEmpty()) }
    val deptGroups = remember(studyGroups, deptId, majorId) {
        studyGroups.filter {
            it.departmentId == deptId && (it.majorId.isBlank() || majorId.isBlank() || it.majorId == majorId)
        }
    }
    var academicYear by remember {
        mutableStateOf(existing?.academicYear ?: prefillFromSchedule?.academicYear ?: AcademicYear.ALL)
    }

    val manageableSchedules = remember(availableSchedules, deptId, profile) {
        availableSchedules.filter { entry ->
            entry.departmentId == deptId && profile.canManageCourse(entry.departmentId, entry.courseCode)
        }
    }

    var linkedScheduleId by remember {
        mutableStateOf(existing?.linkedScheduleId ?: prefillFromSchedule?.id.orEmpty())
    }
    var changeType by remember {
        mutableStateOf(existing?.changeType ?: ScheduleChangeType.MAKEUP_LECTURE)
    }
    var makeupRelation by remember {
        mutableStateOf(existing?.makeupRelation ?: MakeupRelationType.ADDITIONAL)
    }
    var status by remember {
        mutableStateOf(existing?.status ?: ScheduleChangeStatus.PUBLISHED)
    }
    var deliveryMode by remember {
        mutableStateOf(existing?.deliveryMode ?: ScheduleDeliveryMode.IN_PERSON)
    }
    var onlineMeetingUrl by remember { mutableStateOf(existing?.onlineMeetingUrl.orEmpty()) }

    val defaultCourseCode = remember(profile) {
        if (profile.isFacultyMember) profile.assignedCourseCodes.firstOrNull().orEmpty() else ""
    }
    var courseCode by remember {
        mutableStateOf(existing?.courseCode ?: prefillFromSchedule?.courseCode ?: defaultCourseCode)
    }
    var courseName by remember {
        mutableStateOf(existing?.courseName ?: prefillFromSchedule?.courseName.orEmpty())
    }
    var instructorName by remember {
        mutableStateOf(
            existing?.instructorName
                ?: prefillFromSchedule?.instructorName?.ifBlank { profile.displayName }
                ?: profile.displayName
        )
    }
    var sessionType by remember {
        mutableStateOf(existing?.sessionType ?: prefillFromSchedule?.sessionType ?: SessionType.LECTURE)
    }

    val initialDateSelection = remember(existing) {
        if (existing != null && existing.eventDateMillis > 0L) {
            resolveDateSelectionFromUtcMillis(existing.eventDateMillis)
        } else {
            resolveDateSelectionFromLocalOffset(1)
        }
    }
    var eventDateMillis by remember { mutableLongStateOf(initialDateSelection.utcMidnightMillis) }
    var eventDateLabel by remember { mutableStateOf(existing?.eventDateLabel ?: initialDateSelection.dateLabel) }
    var dayOfWeek by remember { mutableStateOf(existing?.dayOfWeek ?: initialDateSelection.weekday) }
    var isFridaySelected by remember { mutableStateOf(initialDateSelection.isFriday) }
    var showDatePicker by remember { mutableStateOf(false) }

    var originalTimeRange by remember {
        mutableStateOf(
            existing?.originalTimeRange
                ?: prefillFromSchedule?.let { "${it.startTime} - ${it.endTime}" }.orEmpty()
        )
    }
    var originalRoom by remember {
        mutableStateOf(existing?.originalRoom ?: prefillFromSchedule?.room.orEmpty())
    }
    var newStartTime by remember {
        mutableStateOf(existing?.newStartTime ?: prefillFromSchedule?.startTime ?: "10:00")
    }
    var newEndTime by remember {
        mutableStateOf(existing?.newEndTime ?: prefillFromSchedule?.endTime ?: "11:30")
    }
    var newRoom by remember {
        mutableStateOf(existing?.newRoom ?: prefillFromSchedule?.room.orEmpty())
    }
    var reason by remember { mutableStateOf(existing?.reason.orEmpty()) }
    var notifyAudience by remember { mutableStateOf(existing?.notifyAudience ?: true) }
    var localError by remember { mutableStateOf<String?>(null) }

    val estimatedStudents = remember(deptId, majorId, groupId, academicYear) {
        estimateAudienceCount(
            AcademicPostScope.DEPARTMENT,
            deptId,
            majorId,
            groupId,
            academicYear,
            majorId.isBlank()
        )
    }

    val timePresets = remember {
        listOf(
            "08:00" to "09:30",
            "09:30" to "11:00",
            "11:00" to "12:30",
            "12:30" to "14:00",
            "14:00" to "15:30"
        )
    }
    val selectableStatuses = remember(existing) {
        if (existing == null) {
            listOf(ScheduleChangeStatus.PUBLISHED, ScheduleChangeStatus.DRAFT)
        } else {
            ScheduleChangeStatus.entries
        }
    }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        dragHandle = null,
        containerColor = MaterialTheme.colorScheme.background,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 700.dp)
                .navigationBarsPadding()
                .imePadding()
        ) {
            // Header
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(
                                MaterialTheme.colorScheme.secondary,
                                MaterialTheme.colorScheme.primary
                            )
                        )
                    )
                    .padding(horizontal = 20.dp, vertical = 16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (existing == null) "إضافة محاضرة تعويضية أو تغيير مؤقت" else "تعديل المحاضرة التعويضية",
                            style = MaterialTheme.typography.titleLarge,
                            color = Color.White,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "${deptObj?.nameAr ?: "القسم"} • لا يُغيّر الجدول الأسبوعي الدائم",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.9f)
                        )
                    }
                    Surface(color = Color.White.copy(alpha = 0.16f), shape = CircleShape) {
                        IconButton(onClick = onDismiss, enabled = !isBusy) {
                            Icon(Icons.Rounded.Close, contentDescription = "إغلاق", tint = Color.White)
                        }
                    }
                }
            }

            Column(
                modifier = Modifier
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (localError != null) {
                    Surface(
                        color = StatusRejectedBg,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, StatusRejectedFg.copy(alpha = 0.4f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = localError.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = StatusRejectedFg,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }

                // 1. Change type & Makeup relation
                ScheduleExceptionFormCard(title = "نوع التغيير والعلاقة بالجدول") {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(ScheduleChangeType.entries) { type ->
                            FilterChip(
                                selected = changeType == type,
                                onClick = { changeType = type },
                                label = { Text(type.arabicLabel) }
                            )
                        }
                    }

                    AnimatedVisibility(visible = changeType == ScheduleChangeType.MAKEUP_LECTURE) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = "هل المحاضرة التعويضية:",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                MakeupRelationType.entries.forEach { rel ->
                                    val selected = makeupRelation == rel
                                    Surface(
                                        onClick = { makeupRelation = rel },
                                        color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                                        shape = RoundedCornerShape(12.dp),
                                        border = BorderStroke(
                                            width = if (selected) 1.5.dp else 1.dp,
                                            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)
                                        ),
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("makeup_relation_${rel.name.lowercase()}")
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.SwapHoriz,
                                                contentDescription = null,
                                                tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.size(17.dp)
                                            )
                                            Text(
                                                text = rel.arabicLabel,
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                                color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    if (manageableSchedules.isNotEmpty()) {
                        val selectedLinked = manageableSchedules.firstOrNull { it.id == linkedScheduleId }
                        AcademicDropdownField(
                            label = "ربط بحصة في الجدول الأسبوعي (اختياري)",
                            selectedLabel = selectedLinked?.let {
                                "${it.courseName} (${it.courseCode}) • ${it.dayOfWeek.arabicLabel} ${it.startTime}"
                            } ?: "بدون ربط بحصة محددة",
                            options = listOf("" to "بدون ربط بحصة محددة") + manageableSchedules.map {
                                it.id to "${it.courseName} (${it.courseCode}) • ${it.dayOfWeek.arabicLabel} ${it.startTime}"
                            },
                            onOptionSelected = { pickedId ->
                                linkedScheduleId = pickedId
                                val picked = manageableSchedules.firstOrNull { it.id == pickedId }
                                if (picked != null) {
                                    courseCode = picked.courseCode
                                    courseName = picked.courseName
                                    if (picked.instructorName.isNotBlank()) instructorName = picked.instructorName
                                    majorId = picked.majorId
                                    groupId = picked.groupId
                                    academicYear = picked.academicYear
                                    sessionType = picked.sessionType
                                    originalTimeRange = "${picked.startTime} - ${picked.endTime}"
                                    originalRoom = picked.room
                                    if (newRoom.isBlank()) newRoom = picked.room
                                }
                            },
                            testTag = "exception_linked_schedule_dropdown"
                        )
                    }
                }

                // 2. Course, Instructor & Session type
                ScheduleExceptionFormCard(title = "المقرر والمدرّس") {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = courseCode,
                            onValueChange = { courseCode = it },
                            label = { Text("رمز المقرر *") },
                            placeholder = { Text("CS201") },
                            leadingIcon = { Icon(Icons.Rounded.Tag, contentDescription = null, modifier = Modifier.size(18.dp)) },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(0.42f)
                                .testTag("exception_course_code_input")
                        )
                        OutlinedTextField(
                            value = courseName,
                            onValueChange = { courseName = it },
                            label = { Text("اسم المقرر *") },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(0.58f)
                                .testTag("exception_course_name_input")
                        )
                    }

                    OutlinedTextField(
                        value = instructorName,
                        onValueChange = { instructorName = it },
                        label = { Text("المدرّس *") },
                        leadingIcon = { Icon(Icons.Rounded.Person, contentDescription = null, modifier = Modifier.size(18.dp)) },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("exception_instructor_input")
                    )

                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(SessionType.entries) { type ->
                            FilterChip(
                                selected = sessionType == type,
                                onClick = { sessionType = type },
                                label = { Text(type.arabicLabel) }
                            )
                        }
                    }
                }

                // 3. Target Audience (Section / Group A or B, Major, Year)
                ScheduleExceptionFormCard(
                    title = "الطلاب المستهدفون والشعبة / المجموعة",
                    badgeText = if (estimatedStudents > 0) "$estimatedStudents طالب مستهدف" else null
                ) {
                    if (existing == null && allowedDepts.size > 1) {
                        AcademicDropdownField(
                            label = "القسم",
                            selectedLabel = deptObj?.nameAr ?: "اختر القسم",
                            options = allowedDepts.map { it.id to it.nameAr },
                            onOptionSelected = { id ->
                                deptId = id
                                majorId = ""
                                groupId = ""
                            },
                            testTag = "exception_dept_dropdown"
                        )
                    }

                    Text(
                        text = "الشعبة / المجموعة (مثل A أو B)",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        item {
                            FilterChip(
                                selected = groupId.isBlank(),
                                onClick = { groupId = "" },
                                label = { Text("جميع المجموعات") }
                            )
                        }
                        if (deptGroups.isNotEmpty()) {
                            items(deptGroups, key = { it.id }) { grp ->
                                FilterChip(
                                    selected = groupId == grp.id,
                                    onClick = { groupId = grp.id },
                                    label = { Text(grp.nameAr) },
                                    leadingIcon = { Icon(Icons.Rounded.Groups, contentDescription = null, modifier = Modifier.size(16.dp)) }
                                )
                            }
                        } else {
                            items(listOf("A" to "المجموعة A", "B" to "المجموعة B")) { (code, label) ->
                                FilterChip(
                                    selected = groupId.equals(code, ignoreCase = true),
                                    onClick = { groupId = code },
                                    label = { Text(label) }
                                )
                            }
                        }
                    }

                    AcademicDropdownField(
                        label = "البرنامج / التخصص",
                        selectedLabel = deptMajors.firstOrNull { it.id == majorId }?.nameAr ?: "جميع تخصصات القسم",
                        options = listOf("" to "جميع تخصصات القسم") + deptMajors.map { it.id to it.nameAr },
                        onOptionSelected = { majorId = it },
                        testTag = "exception_major_dropdown"
                    )

                    Text(
                        text = "السنة الدراسية المستهدفة",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(AcademicYear.entries) { yr ->
                            FilterChip(
                                selected = academicYear == yr,
                                onClick = { academicYear = yr },
                                label = { Text(yr.arabicLabel) }
                            )
                        }
                    }
                }

                // 4. New Date & Time
                ScheduleExceptionFormCard(title = "التاريخ والوقت الجديدان") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedButton(
                            onClick = { showDatePicker = true },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("exception_pick_date_button")
                        ) {
                            Icon(Icons.Rounded.CalendarMonth, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("${dayOfWeek.arabicLabel} • $eventDateLabel", fontWeight = FontWeight.SemiBold)
                        }
                    }

                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        item {
                            FilterChip(
                                selected = false,
                                onClick = {
                                    val resolved = resolveDateSelectionFromLocalOffset(0)
                                    eventDateMillis = resolved.utcMidnightMillis
                                    eventDateLabel = resolved.dateLabel
                                    dayOfWeek = resolved.weekday
                                    isFridaySelected = resolved.isFriday
                                },
                                label = { Text("اليوم") }
                            )
                        }
                        item {
                            FilterChip(
                                selected = false,
                                onClick = {
                                    val resolved = resolveDateSelectionFromLocalOffset(1)
                                    eventDateMillis = resolved.utcMidnightMillis
                                    eventDateLabel = resolved.dateLabel
                                    dayOfWeek = resolved.weekday
                                    isFridaySelected = resolved.isFriday
                                },
                                label = { Text("غدًا") }
                            )
                        }
                        item {
                            FilterChip(
                                selected = false,
                                onClick = {
                                    val resolved = resolveDateSelectionFromLocalOffset(7)
                                    eventDateMillis = resolved.utcMidnightMillis
                                    eventDateLabel = resolved.dateLabel
                                    dayOfWeek = resolved.weekday
                                    isFridaySelected = resolved.isFriday
                                },
                                label = { Text("بعد أسبوع") }
                            )
                        }
                    }

                    if (isFridaySelected) {
                        Surface(
                            color = StatusPendingBg,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Rounded.WarningAmber, contentDescription = null, tint = StatusPendingFg)
                                Text(
                                    text = "التاريخ المختار يوافق يوم الجمعة (عطلة أسبوعية). تم ربطه بيوم السبت في العرض الأسبوعي أو يُنصح باختيار يوم دراسي.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = StatusPendingFg
                                )
                            }
                        }
                    }

                    if (changeType != ScheduleChangeType.CANCELLATION) {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(timePresets) { (presetStart, presetEnd) ->
                                FilterChip(
                                    selected = newStartTime == presetStart && newEndTime == presetEnd,
                                    onClick = {
                                        newStartTime = presetStart
                                        newEndTime = presetEnd
                                    },
                                    label = { Text("$presetStart - $presetEnd") }
                                )
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = newStartTime,
                                onValueChange = { newStartTime = it },
                                label = { Text("من *") },
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("exception_start_time_input")
                            )
                            OutlinedTextField(
                                value = newEndTime,
                                onValueChange = { newEndTime = it },
                                label = { Text("إلى *") },
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("exception_end_time_input")
                            )
                        }
                    }
                }

                // 5. Location: Room or Remote Link
                if (changeType != ScheduleChangeType.CANCELLATION) {
                    ScheduleExceptionFormCard(title = "القاعة أو رابط المحاضرة عن بُعد") {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            ScheduleDeliveryMode.entries.forEach { mode ->
                                val selected = deliveryMode == mode
                                FilterChip(
                                    selected = selected,
                                    onClick = { deliveryMode = mode },
                                    label = { Text(mode.arabicLabel) },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = if (mode == ScheduleDeliveryMode.ONLINE) Icons.Rounded.Videocam else Icons.Rounded.LocationOn,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    },
                                    modifier = Modifier.testTag("delivery_mode_${mode.name.lowercase()}")
                                )
                            }
                        }

                        if (deliveryMode == ScheduleDeliveryMode.IN_PERSON) {
                            OutlinedTextField(
                                value = newRoom,
                                onValueChange = { newRoom = it },
                                label = { Text("القاعة / المعمل *") },
                                placeholder = { Text("مثال: مدرج B2 أو معمل 3") },
                                leadingIcon = { Icon(Icons.Rounded.LocationOn, contentDescription = null, modifier = Modifier.size(18.dp)) },
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("exception_room_input")
                            )
                        } else {
                            OutlinedTextField(
                                value = onlineMeetingUrl,
                                onValueChange = { onlineMeetingUrl = it },
                                label = { Text("رابط المحاضرة عن بُعد *") },
                                placeholder = { Text("https://meet.google.com/...") },
                                leadingIcon = { Icon(Icons.Rounded.Link, contentDescription = null, modifier = Modifier.size(18.dp)) },
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("exception_online_url_input")
                            )
                        }
                    }
                }

                // 6. Reason & Lifecycle Status & Notification
                ScheduleExceptionFormCard(title = "سبب التغيير وحالة المحاضرة") {
                    OutlinedTextField(
                        value = reason,
                        onValueChange = { reason = it },
                        label = {
                            Text(
                                if (requireReasonByPolicy) {
                                    "سبب التغيير (إلزامي حسب سياسة القسم) *"
                                } else {
                                    "سبب التغيير (اختياري)"
                                }
                            )
                        },
                        placeholder = { Text("مثال: تعويض عن محاضرة الأسبوع الماضي أو مؤتمر علمي...") },
                        maxLines = 3,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("exception_reason_input")
                    )

                    Text(
                        text = "حالة المحاضرة",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(selectableStatuses) { st ->
                            FilterChip(
                                selected = status == st,
                                onClick = { status = st },
                                label = { Text(st.arabicLabel) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                                ),
                                modifier = Modifier.testTag("exception_status_${st.name.lowercase()}")
                            )
                        }
                    }

                    if (status == ScheduleChangeStatus.PUBLISHED) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.NotificationsActive,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = "إرسال تنبيه فوري للطلاب المستهدفين عند النشر",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            Switch(
                                checked = notifyAudience,
                                onCheckedChange = { notifyAudience = it },
                                enabled = !isBusy
                            )
                        }
                    }
                }
            }

            // Bottom Action Bar
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shadowElevation = 8.dp,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        enabled = !isBusy,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(0.35f)
                            .height(48.dp)
                    ) {
                        Text("إلغاء")
                    }
                    Button(
                        onClick = {
                            localError = null
                            if (courseCode.trim().isBlank() || courseName.trim().length < 2) {
                                localError = "يرجى إدخال رمز واسم المقرر الدراسي."
                                return@Button
                            }
                            if (instructorName.trim().length < 2) {
                                localError = "يرجى إدخال اسم المدرّس."
                                return@Button
                            }
                            if (requireReasonByPolicy && reason.trim().length < 5) {
                                localError = "سياسة القسم تُلزم بذكر سبب التغيير (5 أحرف على الأقل)."
                                return@Button
                            }
                            onSave(
                                existing?.id,
                                collegeId,
                                deptId,
                                majorId,
                                groupId,
                                academicYear,
                                linkedScheduleId,
                                courseCode,
                                courseName,
                                instructorName,
                                changeType,
                                status,
                                deliveryMode,
                                onlineMeetingUrl,
                                makeupRelation,
                                eventDateMillis,
                                eventDateLabel,
                                dayOfWeek,
                                originalTimeRange,
                                originalRoom,
                                newStartTime,
                                newEndTime,
                                newRoom,
                                sessionType,
                                reason,
                                notifyAudience
                            )
                        },
                        enabled = !isBusy,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(0.65f)
                            .height(48.dp)
                            .testTag("exception_submit_button")
                    ) {
                        Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = when (status) {
                                ScheduleChangeStatus.DRAFT -> "حفظ كمسودة"
                                ScheduleChangeStatus.PUBLISHED -> "حفظ ونشر للطلاب"
                                else -> "حفظ التحديث"
                            },
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }

    if (showDatePicker) {
        val datePickerState = rememberDatePickerState(initialSelectedDateMillis = eventDateMillis)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        val picked = datePickerState.selectedDateMillis
                        if (picked != null) {
                            val resolved = resolveDateSelectionFromUtcMillis(picked)
                            eventDateMillis = resolved.utcMidnightMillis
                            eventDateLabel = resolved.dateLabel
                            dayOfWeek = resolved.weekday
                            isFridaySelected = resolved.isFriday
                        }
                        showDatePicker = false
                    }
                ) {
                    Text("تأكيد")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text("إلغاء")
                }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }
}

@Composable
private fun ScheduleExceptionFormCard(
    title: String,
    badgeText: String? = null,
    content: @Composable () -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.5.dp),
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold
                )
                if (!badgeText.isNullOrBlank()) {
                    Surface(
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        shape = RoundedCornerShape(50)
                    ) {
                        Text(
                            text = badgeText,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }
            }
            content()
        }
    }
}

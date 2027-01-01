package com.example.core.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Assignment
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Event
import androidx.compose.material.icons.rounded.Gavel
import androidx.compose.material.icons.rounded.Newspaper
import androidx.compose.material.icons.rounded.PriorityHigh
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Quiz
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.model.AnnouncementType
import com.example.core.model.PostCategory
import com.example.core.model.PostStatus
import com.example.core.model.VerificationStatus
import com.example.core.ui.theme.DarkStatusApprovedBg
import com.example.core.ui.theme.DarkStatusApprovedFg
import com.example.core.ui.theme.DarkStatusNeutralBg
import com.example.core.ui.theme.DarkStatusNeutralFg
import com.example.core.ui.theme.DarkStatusPendingBg
import com.example.core.ui.theme.DarkStatusPendingFg
import com.example.core.ui.theme.DarkStatusRejectedBg
import com.example.core.ui.theme.DarkStatusRejectedFg
import com.example.core.ui.theme.LocalIsDarkTheme
import com.example.core.ui.theme.StatusApprovedBg
import com.example.core.ui.theme.StatusApprovedFg
import com.example.core.ui.theme.StatusNeutralBg
import com.example.core.ui.theme.StatusNeutralFg
import com.example.core.ui.theme.StatusPendingBg
import com.example.core.ui.theme.StatusPendingFg
import com.example.core.ui.theme.StatusRejectedBg
import com.example.core.ui.theme.StatusRejectedFg
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.ceil

object ArabicDateTimeFormatter {
    private val dateTimeFormat by lazy {
        SimpleDateFormat("d MMM yyyy • h:mm a", Locale.forLanguageTag("ar"))
    }
    private val dateOnlyFormat by lazy {
        SimpleDateFormat("EEEE d MMMM yyyy", Locale.forLanguageTag("ar"))
    }

    fun formatDateTime(millis: Long): String {
        if (millis <= 0L) return "الآن"
        return dateTimeFormat.format(Date(millis))
    }

    fun formatDate(millis: Long): String {
        if (millis <= 0L) return "غير محدد"
        return dateOnlyFormat.format(Date(millis))
    }

    fun formatRelativeDue(dueMillis: Long): String {
        if (dueMillis <= 0L) return "بدون موعد"
        val diff = dueMillis - System.currentTimeMillis()
        if (diff < 0) return "متأخر"
        val hours = diff / (3600_000L)
        return when {
            hours < 24 -> "اليوم"
            hours < 48 -> "غدًا"
            else -> {
                val days = ceil(diff / 86_400_000.0).toInt()
                "متبقي $days أيام"
            }
        }
    }
}

fun PostCategory.icon(): ImageVector = when (this) {
    PostCategory.ANNOUNCEMENT -> Icons.Rounded.Campaign
    PostCategory.SCHEDULE -> Icons.Rounded.CalendarMonth
    PostCategory.REGULATION -> Icons.Rounded.Gavel
    PostCategory.DOCUMENT -> Icons.Rounded.Description
    PostCategory.TASK -> Icons.AutoMirrored.Rounded.Assignment
}

@Composable
fun PostCategory.accentColor(): Color {
    val isDark = LocalIsDarkTheme.current
    return when (this) {
        PostCategory.ANNOUNCEMENT -> MaterialTheme.colorScheme.primary
        PostCategory.SCHEDULE -> MaterialTheme.colorScheme.secondary
        PostCategory.REGULATION -> if (isDark) DarkStatusNeutralFg else StatusNeutralFg
        PostCategory.DOCUMENT -> if (isDark) DarkStatusApprovedFg else StatusApprovedFg
        PostCategory.TASK -> MaterialTheme.colorScheme.tertiary
    }
}

@Composable
fun CategoryBadge(category: PostCategory, modifier: Modifier = Modifier) {
    val isDark = LocalIsDarkTheme.current
    val (bg, fg) = when (category) {
        PostCategory.ANNOUNCEMENT -> MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.onPrimaryContainer
        PostCategory.SCHEDULE -> MaterialTheme.colorScheme.secondaryContainer to MaterialTheme.colorScheme.onSecondaryContainer
        PostCategory.REGULATION -> if (isDark) DarkStatusNeutralBg to DarkStatusNeutralFg else StatusNeutralBg to StatusNeutralFg
        PostCategory.DOCUMENT -> if (isDark) DarkStatusApprovedBg to DarkStatusApprovedFg else StatusApprovedBg to StatusApprovedFg
        PostCategory.TASK -> MaterialTheme.colorScheme.tertiaryContainer to MaterialTheme.colorScheme.onTertiaryContainer
    }
    Surface(
        color = bg,
        shape = RoundedCornerShape(10.dp),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(
                imageVector = category.icon(),
                contentDescription = category.arabicLabel,
                tint = fg,
                modifier = Modifier.size(15.dp)
            )
            Text(
                text = category.arabicLabel,
                style = MaterialTheme.typography.labelMedium,
                color = fg,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

fun AnnouncementType.icon(): ImageVector = when (this) {
    AnnouncementType.GENERAL_NEWS -> Icons.Rounded.Newspaper
    AnnouncementType.ACADEMIC_UPDATE -> Icons.Rounded.Sync
    AnnouncementType.URGENT -> Icons.Rounded.PriorityHigh
    AnnouncementType.EXAM_NOTICE -> Icons.Rounded.Quiz
    AnnouncementType.EVENT -> Icons.Rounded.Event
}

@Composable
fun AnnouncementTypeBadge(type: AnnouncementType, modifier: Modifier = Modifier) {
    val isDark = LocalIsDarkTheme.current
    val (bg, fg) = when (type) {
        AnnouncementType.GENERAL_NEWS -> MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.onPrimaryContainer
        AnnouncementType.ACADEMIC_UPDATE -> if (isDark) DarkStatusApprovedBg to DarkStatusApprovedFg else StatusApprovedBg to StatusApprovedFg
        AnnouncementType.URGENT -> if (isDark) DarkStatusRejectedBg to DarkStatusRejectedFg else StatusRejectedBg to StatusRejectedFg
        AnnouncementType.EXAM_NOTICE -> MaterialTheme.colorScheme.tertiaryContainer to MaterialTheme.colorScheme.onTertiaryContainer
        AnnouncementType.EVENT -> MaterialTheme.colorScheme.secondaryContainer to MaterialTheme.colorScheme.onSecondaryContainer
    }
    Surface(
        color = bg,
        shape = RoundedCornerShape(10.dp),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = type.icon(),
                contentDescription = type.arabicLabel,
                tint = fg,
                modifier = Modifier.size(14.dp)
            )
            Text(
                text = type.arabicLabel,
                style = MaterialTheme.typography.labelSmall,
                color = fg,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
fun PinnedAnnouncementBadge(modifier: Modifier = Modifier) {
    Surface(
        color = MaterialTheme.colorScheme.secondaryContainer,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.45f)),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.PushPin,
                contentDescription = "إعلان مثبت",
                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                modifier = Modifier.size(13.dp)
            )
            Text(
                text = "مثبت",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
fun VerificationStatusChip(status: VerificationStatus, modifier: Modifier = Modifier) {
    val isDark = LocalIsDarkTheme.current
    val (bg, fg) = when (status) {
        VerificationStatus.APPROVED -> if (isDark) DarkStatusApprovedBg to DarkStatusApprovedFg else StatusApprovedBg to StatusApprovedFg
        VerificationStatus.PENDING -> if (isDark) DarkStatusPendingBg to DarkStatusPendingFg else StatusPendingBg to StatusPendingFg
        VerificationStatus.REJECTED, VerificationStatus.SUSPENDED -> if (isDark) DarkStatusRejectedBg to DarkStatusRejectedFg else StatusRejectedBg to StatusRejectedFg
    }
    StatusPill(label = status.arabicLabel, bg = bg, fg = fg, modifier = modifier)
}

@Composable
fun PostStatusChip(status: PostStatus, modifier: Modifier = Modifier) {
    val isDark = LocalIsDarkTheme.current
    val (bg, fg) = when (status) {
        PostStatus.PUBLISHED -> if (isDark) DarkStatusApprovedBg to DarkStatusApprovedFg else StatusApprovedBg to StatusApprovedFg
        PostStatus.DRAFT -> if (isDark) DarkStatusPendingBg to DarkStatusPendingFg else StatusPendingBg to StatusPendingFg
        PostStatus.ARCHIVED -> if (isDark) DarkStatusNeutralBg to DarkStatusNeutralFg else StatusNeutralBg to StatusNeutralFg
        PostStatus.WITHDRAWN -> if (isDark) DarkStatusRejectedBg to DarkStatusRejectedFg else StatusRejectedBg to StatusRejectedFg
    }
    StatusPill(label = status.arabicLabel, bg = bg, fg = fg, modifier = modifier)
}

@Composable
fun StatusPill(label: String, bg: Color, fg: Color, modifier: Modifier = Modifier) {
    Surface(
        color = bg,
        shape = RoundedCornerShape(50),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(fg)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = fg,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

@Composable
fun InteractiveQuickStatPill(
    icon: ImageVector,
    label: String,
    countText: String,
    containerColor: Color,
    contentColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        color = containerColor,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, contentColor.copy(alpha = 0.14f)),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Surface(
                color = contentColor.copy(alpha = 0.14f),
                shape = CircleShape,
                modifier = Modifier.size(32.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = contentColor,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            Column {
                Text(
                    text = countText,
                    style = MaterialTheme.typography.titleMedium,
                    color = contentColor,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = contentColor.copy(alpha = 0.85f)
                )
            }
        }
    }
}

@Composable
fun EmptyAcademicState(
    icon: ImageVector,
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    actionContent: (@Composable () -> Unit)? = null
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 36.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Surface(
            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f),
            shape = CircleShape,
            modifier = Modifier.size(72.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(34.dp)
                )
            }
        }
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        if (actionContent != null) {
            Spacer(modifier = Modifier.height(16.dp))
            actionContent()
        }
    }
}

@Composable
fun FlutterPillSearchBar(
    query: String,
    onQueryChange: (String) -> Unit,
    placeholderText: String,
    modifier: Modifier = Modifier,
    resultCountLabel: String? = null,
    testTag: String = "flutter_search_bar"
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(28.dp),
        shadowElevation = 2.dp,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)),
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp)
        ) {
            TextField(
                value = query,
                onValueChange = onQueryChange,
                placeholder = {
                    Text(
                        text = placeholderText,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                },
                trailingIcon = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (!resultCountLabel.isNullOrBlank()) {
                            Surface(
                                color = MaterialTheme.colorScheme.primaryContainer,
                                shape = RoundedCornerShape(50),
                                modifier = Modifier.padding(end = 4.dp)
                            ) {
                                Text(
                                    text = resultCountLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                                )
                            }
                        }
                        if (query.isNotEmpty()) {
                            IconButton(onClick = { onQueryChange("") }) {
                                Icon(
                                    imageVector = Icons.Rounded.Clear,
                                    contentDescription = "مسح البحث",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                },
                singleLine = true,
                colors = TextFieldDefaults.colors(
                    focusedContainerColor = Color.Transparent,
                    unfocusedContainerColor = Color.Transparent,
                    disabledContainerColor = Color.Transparent,
                    focusedIndicatorColor = Color.Transparent,
                    unfocusedIndicatorColor = Color.Transparent,
                    disabledIndicatorColor = Color.Transparent
                ),
                modifier = Modifier
                    .weight(1f)
                    .testTag(testTag)
            )
        }
    }
}

@Composable
fun UploadProgressCard(
    progress: Float,
    statusLabel: String,
    completedFiles: Int,
    totalFiles: Int,
    modifier: Modifier = Modifier
) {
    val clampedProgress = progress.coerceIn(0f, 1f)
    val percent = (clampedProgress * 100f).toInt()
    Surface(
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.3f)),
        modifier = modifier
            .fillMaxWidth()
            .testTag("cloud_upload_progress_card")
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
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
                    Icon(
                        imageVector = Icons.Rounded.CloudUpload,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = statusLabel.ifBlank { "جارٍ رفع الملف إلى التخزين السحابي..." },
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                val countPrefix = if (totalFiles > 1) "$completedFiles/$totalFiles • " else ""
                Text(
                    text = "$countPrefix$percent%",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            LinearProgressIndicator(
                progress = { clampedProgress },
                strokeCap = StrokeCap.Round,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
            )
        }
    }
}

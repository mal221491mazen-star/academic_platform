package com.example.core.ui

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Assignment
import androidx.compose.material.icons.automirrored.rounded.Assignment
import androidx.compose.material.icons.outlined.AdminPanelSettings
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Campaign
import androidx.compose.material.icons.outlined.Gavel
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.Gavel
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Person
import androidx.compose.ui.graphics.vector.ImageVector

enum class PortalTab(
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    FEED("الإعلانات", Icons.Rounded.Campaign, Icons.Outlined.Campaign),
    SCHEDULE("الجدول", Icons.Rounded.CalendarMonth, Icons.Outlined.CalendarMonth),
    TASKS("المهام", Icons.AutoMirrored.Rounded.Assignment, Icons.AutoMirrored.Outlined.Assignment),
    REGULATIONS("اللوائح", Icons.Rounded.Gavel, Icons.Outlined.Gavel),
    NOTIFICATIONS("التنبيهات", Icons.Rounded.Notifications, Icons.Outlined.Notifications),
    ADMIN("الإدارة", Icons.Rounded.AdminPanelSettings, Icons.Outlined.AdminPanelSettings),
    PROFILE("حسابي", Icons.Rounded.Person, Icons.Outlined.Person)
}

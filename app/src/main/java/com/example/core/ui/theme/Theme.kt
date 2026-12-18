package com.example.core.ui.theme

import android.os.Build
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp

private val LightColorScheme = lightColorScheme(
    primary = DeepAcademicTeal,
    onPrimary = SandstoneSurface,
    primaryContainer = AcademicTealContainer,
    onPrimaryContainer = OnAcademicTealContainer,
    secondary = WarmGold,
    onSecondary = SandstoneSurface,
    secondaryContainer = WarmGoldSoft,
    onSecondaryContainer = OnWarmGoldContainer,
    tertiary = AcademicTerracotta,
    onTertiary = SandstoneSurface,
    tertiaryContainer = TerracottaContainer,
    onTertiaryContainer = OnTerracottaContainer,
    background = SandstoneBackground,
    onBackground = OnSandstone,
    surface = SandstoneSurface,
    onSurface = OnSandstone,
    surfaceVariant = SandstoneSurfaceVariant,
    onSurfaceVariant = OnSandstoneMuted,
    outline = OutlineSandstone
)

val AppShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun AcademicPlatformTheme(
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit
) {
    val colorScheme = if (dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        dynamicLightColorScheme(LocalContext.current)
    } else {
        LightColorScheme
    }

    // Enforce RTL direction for the Arabic-first experience (NFR-008)
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = AppTypography,
            shapes = AppShapes,
            content = content
        )
    }
}

import 'package:flutter/material.dart';

/// Deep Academic Teal, Warm Gold & Sandstone Surface Palette
/// Mirrored directly from Android `core/ui/theme/Color.kt`.
class AppColors {
  static const Color deepAcademicTeal = Color(0xFF0D4051);
  static const Color academicTealLight = Color(0xFF175D73);
  static const Color academicTealContainer = Color(0xFFCFEBF2);
  static const Color onAcademicTealContainer = Color(0xFF05242E);

  static const Color warmGold = Color(0xFFC4881A);
  static const Color warmGoldSoft = Color(0xFFFAEBCA);
  static const Color onWarmGoldContainer = Color(0xFF3E2900);

  static const Color academicTerracotta = Color(0xFFC84B31);
  static const Color terracottaContainer = Color(0xFFFCE6E1);
  static const Color onTerracottaContainer = Color(0xFF4F160A);

  static const Color sandstoneBackground = Color(0xFFF7F5F0);
  static const Color sandstoneSurface = Color(0xFFFFFFFF);
  static const Color sandstoneSurfaceVariant = Color(0xFFEDEAE2);
  static const Color onSandstone = Color(0xFF171D1F);
  static const Color onSandstoneMuted = Color(0xFF5A6569);
  static const Color outlineSandstone = Color(0xFFDDD6C9);

  // Dark mode (high-contrast Arabic readability — 1:1 with Kotlin Color.kt)
  static const Color darkBackground = Color(0xFF0B181D);
  static const Color darkSurface = Color(0xFF12232A);
  static const Color darkSurfaceVariant = Color(0xFF1A313B);
  static const Color darkPrimary = Color(0xFF6BC5DE);
  static const Color onDarkPrimary = Color(0xFF042530);
  static const Color darkPrimaryContainer = Color(0xFF124D61);
  static const Color onDarkPrimaryContainer = Color(0xFFD6F3FB);
  static const Color darkSecondary = Color(0xFFE7BA5C);
  static const Color onDarkSecondary = Color(0xFF332300);
  static const Color darkSecondaryContainer = Color(0xFF4F3809);
  static const Color onDarkSecondaryContainer = Color(0xFFFEECC8);
  static const Color darkTertiary = Color(0xFFFF9A84);
  static const Color onDarkTertiary = Color(0xFF4A1409);
  static const Color darkTertiaryContainer = Color(0xFF662415);
  static const Color onDarkTertiaryContainer = Color(0xFFFFDDD5);
  static const Color darkText = Color(0xFFF0F5F7);
  static const Color darkTextMuted = Color(0xFFB3C7CF);
  static const Color darkOutline = Color(0xFF365461);
  static const Color darkError = Color(0xFFFFB4AB);
  static const Color onDarkError = Color(0xFF690005);
  static const Color darkErrorContainer = Color(0xFF5C1612);
  static const Color onDarkErrorContainer = Color(0xFFFFDAD6);

  // Semantic status colors (light)
  static const Color statusApprovedBg = Color(0xFFE3F5EC);
  static const Color statusApprovedFg = Color(0xFF0F7B47);
  static const Color statusPendingBg = Color(0xFFFFF4DC);
  static const Color statusPendingFg = Color(0xFF9A5B00);
  static const Color statusRejectedBg = Color(0xFFFDE8E7);
  static const Color statusRejectedFg = Color(0xFFB42318);
  static const Color statusNeutralBg = Color(0xFFEDEAE2);
  static const Color statusNeutralFg = Color(0xFF4B565A);
  static const Color statusSuspendedBg = Color(0xFFEDEAE2);
  static const Color statusSuspendedFg = Color(0xFF4B565A);

  // Semantic status colors (dark — high contrast)
  static const Color darkStatusApprovedBg = Color(0xFF103B2A);
  static const Color darkStatusApprovedFg = Color(0xFF7BE3B0);
  static const Color darkStatusPendingBg = Color(0xFF3E2D0A);
  static const Color darkStatusPendingFg = Color(0xFFF6CA6D);
  static const Color darkStatusRejectedBg = Color(0xFF471816);
  static const Color darkStatusRejectedFg = Color(0xFFFFB4AB);
  static const Color darkStatusNeutralBg = Color(0xFF21343D);
  static const Color darkStatusNeutralFg = Color(0xFFCAD8DE);
  static const Color darkStatusSuspendedBg = Color(0xFF21343D);
  static const Color darkStatusSuspendedFg = Color(0xFFCAD8DE);

  // Schedule session colors (light)
  static const Color lectureBg = Color(0xFFD4ECF2);
  static const Color lectureFg = Color(0xFF0D4051);
  static const Color labBg = Color(0xFFDDF5EB);
  static const Color labFg = Color(0xFF0F7B47);
  static const Color tutorialBg = Color(0xFFFAEBCA);
  static const Color tutorialFg = Color(0xFF9A5B00);

  // Schedule session colors (dark — high contrast)
  static const Color darkLectureBg = Color(0xFF123A49);
  static const Color darkLectureFg = Color(0xFF9CE1F3);
  static const Color darkLabBg = Color(0xFF103B2A);
  static const Color darkLabFg = Color(0xFF7BE3B0);
  static const Color darkTutorialBg = Color(0xFF3E2D0A);
  static const Color darkTutorialFg = Color(0xFFF6CA6D);

  /// High-contrast academic hero banner gradient that keeps white text crisp
  /// in both light and dark themes.
  static List<Color> heroGradient(Brightness brightness) =>
      brightness == Brightness.dark
          ? const [darkPrimaryContainer, deepAcademicTeal]
          : const [deepAcademicTeal, academicTealLight];
}

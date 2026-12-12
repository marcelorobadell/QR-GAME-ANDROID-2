package com.example.ui.theme

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.domain.model.ThemeMode

@Immutable
data class QrCashExtendedColors(
  val isDark: Boolean,
  val voidBackground: Color,
  val deepSurface: Color,
  val glassSurface: Color,
  val glassBorder: Color,
  val goldPrimary: Color,
  val goldDeep: Color,
  val cyanNeon: Color,
  val emeraldCredit: Color,
  val cyberPurple: Color,
  val electricBlue: Color,
  val hyperPink: Color,
  val textPrimary: Color,
  val textSecondary: Color,
  val dangerCoral: Color,
)

val LocalQrCashColors = staticCompositionLocalOf {
  QrCashExtendedColors(
    isDark = true,
    voidBackground = ObsidianBlack,
    deepSurface = MidnightBlue,
    glassSurface = DeepSlateGlass.copy(alpha = 0.72f),
    glassBorder = CrystalWhite.copy(alpha = 0.14f),
    goldPrimary = RoyalGold,
    goldDeep = DeepAmberGold,
    cyanNeon = NeonCyan,
    emeraldCredit = EmeraldGreen,
    cyberPurple = CyberPurple,
    electricBlue = ElectricBlue,
    hyperPink = HyperPink,
    textPrimary = CrystalWhite,
    textSecondary = MutedSteel,
    dangerCoral = Color(0xFFFF5A79),
  )
}

val QrCashShapes = Shapes(
  small = RoundedCornerShape(12.dp),
  medium = RoundedCornerShape(20.dp),
  large = RoundedCornerShape(28.dp),
  extraLarge = RoundedCornerShape(36.dp),
)

@Composable
fun QrCashTheme(
  themeMode: ThemeMode = ThemeMode.DARK,
  activeThemeId: String? = null,
  content: @Composable () -> Unit,
) {
  val useDark = when (themeMode) {
    ThemeMode.DARK -> true
    ThemeMode.LIGHT -> false
    ThemeMode.SYSTEM -> isSystemInDarkTheme()
  }
  val obsidianGoldActive = activeThemeId == "str-1"

  val targetExtended = if (useDark) {
    QrCashExtendedColors(
      isDark = true,
      voidBackground = ObsidianBlack,
      deepSurface = MidnightBlue,
      glassSurface = DeepSlateGlass.copy(alpha = 0.76f),
      glassBorder = if (obsidianGoldActive) RoyalGold.copy(alpha = 0.30f) else CrystalWhite.copy(alpha = 0.14f),
      goldPrimary = RoyalGold,
      goldDeep = DeepAmberGold,
      cyanNeon = if (obsidianGoldActive) RoyalGold else NeonCyan,
      emeraldCredit = EmeraldGreen,
      cyberPurple = CyberPurple,
      electricBlue = if (obsidianGoldActive) DeepAmberGold else ElectricBlue,
      hyperPink = HyperPink,
      textPrimary = CrystalWhite,
      textSecondary = MutedSteel,
      dangerCoral = Color(0xFFFF5A79),
    )
  } else {
    QrCashExtendedColors(
      isDark = false,
      voidBackground = PearlMist,
      deepSurface = PurePearlSurface,
      glassSurface = SoftIceGlass.copy(alpha = 0.88f),
      glassBorder = if (obsidianGoldActive) SovereignGoldLight.copy(alpha = 0.34f) else ElectricBlueLight.copy(alpha = 0.16f),
      goldPrimary = SovereignGoldLight,
      goldDeep = Color(0xFF8C5A00),
      cyanNeon = if (obsidianGoldActive) SovereignGoldLight else TealCyanLight,
      emeraldCredit = EmeraldMintLight,
      cyberPurple = RoyalPurpleLight,
      electricBlue = if (obsidianGoldActive) Color(0xFF9A6400) else ElectricBlueLight,
      hyperPink = BerryPinkLight,
      textPrimary = DeepNavyText,
      textSecondary = SlateInkSecondary,
      dangerCoral = Color(0xFFD1294E),
    )
  }

  val animSpec = tween<Color>(durationMillis = 360)
  val animatedExtended = QrCashExtendedColors(
    isDark = useDark,
    voidBackground = animateColorAsState(targetExtended.voidBackground, animSpec, label = "bg").value,
    deepSurface = animateColorAsState(targetExtended.deepSurface, animSpec, label = "surface").value,
    glassSurface = animateColorAsState(targetExtended.glassSurface, animSpec, label = "glass").value,
    glassBorder = animateColorAsState(targetExtended.glassBorder, animSpec, label = "border").value,
    goldPrimary = animateColorAsState(targetExtended.goldPrimary, animSpec, label = "gold").value,
    goldDeep = animateColorAsState(targetExtended.goldDeep, animSpec, label = "goldDeep").value,
    cyanNeon = animateColorAsState(targetExtended.cyanNeon, animSpec, label = "cyan").value,
    emeraldCredit = animateColorAsState(targetExtended.emeraldCredit, animSpec, label = "emerald").value,
    cyberPurple = animateColorAsState(targetExtended.cyberPurple, animSpec, label = "purple").value,
    electricBlue = animateColorAsState(targetExtended.electricBlue, animSpec, label = "blue").value,
    hyperPink = animateColorAsState(targetExtended.hyperPink, animSpec, label = "pink").value,
    textPrimary = animateColorAsState(targetExtended.textPrimary, animSpec, label = "txt1").value,
    textSecondary = animateColorAsState(targetExtended.textSecondary, animSpec, label = "txt2").value,
    dangerCoral = animateColorAsState(targetExtended.dangerCoral, animSpec, label = "danger").value,
  )

  val colorScheme = if (useDark) {
    darkColorScheme(
      primary = animatedExtended.cyanNeon,
      onPrimary = ObsidianBlack,
      secondary = animatedExtended.cyberPurple,
      onSecondary = CrystalWhite,
      tertiary = animatedExtended.goldPrimary,
      onTertiary = ObsidianBlack,
      background = animatedExtended.voidBackground,
      onBackground = animatedExtended.textPrimary,
      surface = animatedExtended.deepSurface,
      onSurface = animatedExtended.textPrimary,
      surfaceVariant = DeepSlateGlass,
      onSurfaceVariant = animatedExtended.textSecondary,
      error = animatedExtended.dangerCoral,
      outline = animatedExtended.glassBorder,
    )
  } else {
    lightColorScheme(
      primary = animatedExtended.electricBlue,
      onPrimary = PurePearlSurface,
      secondary = animatedExtended.cyberPurple,
      onSecondary = PurePearlSurface,
      tertiary = animatedExtended.goldPrimary,
      onTertiary = PurePearlSurface,
      background = animatedExtended.voidBackground,
      onBackground = animatedExtended.textPrimary,
      surface = animatedExtended.deepSurface,
      onSurface = animatedExtended.textPrimary,
      surfaceVariant = SoftIceGlass,
      onSurfaceVariant = animatedExtended.textSecondary,
      error = animatedExtended.dangerCoral,
      outline = animatedExtended.glassBorder,
    )
  }

  CompositionLocalProvider(LocalQrCashColors provides animatedExtended) {
    MaterialTheme(
      colorScheme = colorScheme,
      typography = QrCashTypography,
      shapes = QrCashShapes,
      content = content,
    )
  }
}

object QrCashThemeTokens {
  val colors: QrCashExtendedColors
    @Composable get() = LocalQrCashColors.current
}

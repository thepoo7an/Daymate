package com.daymate.app.core.design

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
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.daymate.app.domain.model.FontScalePreset
import com.daymate.app.domain.model.ThemeMode

@Immutable
data class DayMateGlassTokens(
    val isDark: Boolean,
    val surfaceTop: Color,
    val surfaceBottom: Color,
    val surfaceStrongTop: Color,
    val surfaceStrongBottom: Color,
    val borderTop: Color,
    val borderBottom: Color,
    val borderActive: Color,
    val innerSheen: Color,
    val navBarTop: Color,
    val navBarBottom: Color,
    val navBarActiveBg: Color,
    val ambientPrimary: Color,
    val ambientSecondary: Color
)

private val DarkGlassTokens = DayMateGlassTokens(
    isDark = true,
    surfaceTop = Color(0xBF0E252E),
    surfaceBottom = Color(0xCC061015),
    surfaceStrongTop = Color(0xD9123440),
    surfaceStrongBottom = Color(0xE007161C),
    borderTop = GlassDarkBorderTop,
    borderBottom = GlassDarkBorderBottom,
    borderActive = TurquoisePrimary.copy(alpha = 0.65f),
    innerSheen = Color(0x1CFFFFFF),
    navBarTop = Color(0xD40A2029),
    navBarBottom = Color(0xEB040A0E),
    navBarActiveBg = TurquoisePrimary.copy(alpha = 0.16f),
    ambientPrimary = TurquoiseGlow.copy(alpha = 0.22f),
    ambientSecondary = GlacierBlue.copy(alpha = 0.16f)
)

private val LightGlassTokens = DayMateGlassTokens(
    isDark = false,
    surfaceTop = Color(0xD9FFFFFF),
    surfaceBottom = Color(0xB8EBF8FC),
    surfaceStrongTop = Color(0xEBFFFFFF),
    surfaceStrongBottom = Color(0xD9DDF3F9),
    borderTop = GlassLightBorderTop,
    borderBottom = GlassLightBorderBottom,
    borderActive = TurquoiseLightPrimary.copy(alpha = 0.60f),
    innerSheen = Color(0x66FFFFFF),
    navBarTop = Color(0xE0FFFFFF),
    navBarBottom = Color(0xE8E2F4F9),
    navBarActiveBg = TurquoiseLightPrimary.copy(alpha = 0.14f),
    ambientPrimary = Color(0xFF38BDF8).copy(alpha = 0.20f),
    ambientSecondary = Color(0xFF2DD4BF).copy(alpha = 0.18f)
)

val LocalDayMateGlass = staticCompositionLocalOf { DarkGlassTokens }

private val AmoledTurquoiseDarkColors = darkColorScheme(
    primary = TurquoisePrimary,
    onPrimary = Color(0xFF001C22),
    primaryContainer = TurquoiseDeep,
    onPrimaryContainer = TurquoiseSoft,
    secondary = GlacierBlue,
    onSecondary = Color(0xFF001B30),
    secondaryContainer = GlacierBlueContainer,
    onSecondaryContainer = Color(0xFFC8E9FF),
    tertiary = AquaMint,
    onTertiary = Color(0xFF002119),
    tertiaryContainer = AquaMintContainer,
    onTertiaryContainer = Color(0xFFB5FBE5),
    error = CoralRose,
    onError = Color(0xFF33000B),
    errorContainer = CoralContainer,
    onErrorContainer = Color(0xFFFFCFD7),
    background = AmoledBlack,
    onBackground = AmoledTextPrimary,
    surface = AmoledBlack,
    onSurface = AmoledTextPrimary,
    surfaceVariant = GlassDarkCard,
    onSurfaceVariant = AmoledTextMuted,
    surfaceContainerLowest = AmoledBlack,
    surfaceContainerLow = GlassDarkBase,
    surfaceContainer = GlassDarkCard,
    surfaceContainerHigh = GlassDarkElevated,
    surfaceContainerHighest = GlassDarkHighest,
    outline = AmoledBorder,
    outlineVariant = AmoledBorderSubtle
)

private val TurquoiseLightColors = lightColorScheme(
    primary = TurquoiseLightPrimary,
    onPrimary = Color.White,
    primaryContainer = TurquoiseLightContainer,
    onPrimaryContainer = Color(0xFF083344),
    secondary = OceanLightSecondary,
    onSecondary = Color.White,
    secondaryContainer = OceanLightContainer,
    onSecondaryContainer = Color(0xFF0C4A6E),
    tertiary = MintLightTertiary,
    onTertiary = Color.White,
    tertiaryContainer = MintLightContainer,
    onTertiaryContainer = Color(0xFF134E4A),
    error = RedLightError,
    onError = Color.White,
    errorContainer = RedLightContainer,
    onErrorContainer = Color(0xFF4C0519),
    background = IceMistBg,
    onBackground = InkText,
    surface = IceMistBg,
    onSurface = InkText,
    surfaceVariant = GlassLightCard,
    onSurfaceVariant = InkTextMuted,
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = GlassLightCard,
    surfaceContainer = GlassLightElevated,
    surfaceContainerHigh = GlassLightHighest,
    surfaceContainerHighest = Color(0xFFCAEAF2),
    outline = IceOutline,
    outlineVariant = Color(0xFFCDE5EC)
)

val DayMateShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun DayMateTheme(
    themeMode: ThemeMode = ThemeMode.DARK,
    fontScalePreset: FontScalePreset = FontScalePreset.LARGE,
    content: @Composable () -> Unit
) {
    val useDark = when (themeMode) {
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }
    val typography = buildDayMateTypography(fontScalePreset.multiplier)
    val glassTokens = if (useDark) DarkGlassTokens else LightGlassTokens

    CompositionLocalProvider(
        LocalLayoutDirection provides LayoutDirection.Rtl,
        LocalDayMateGlass provides glassTokens
    ) {
        MaterialTheme(
            colorScheme = if (useDark) AmoledTurquoiseDarkColors else TurquoiseLightColors,
            typography = typography,
            shapes = DayMateShapes,
            content = content
        )
    }
}

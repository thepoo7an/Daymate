package com.daymate.app.core.design

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.daymate.app.domain.model.FontScalePreset
import com.daymate.app.domain.model.ThemeMode

private val AmoledDarkColors = darkColorScheme(
    primary = ChampagneGold,
    onPrimary = Color(0xFF1A1200),
    primaryContainer = ChampagneContainer,
    onPrimaryContainer = ChampagneGoldSoft,
    secondary = IceTeal,
    onSecondary = Color(0xFF001C24),
    secondaryContainer = IceTealContainer,
    onSecondaryContainer = Color(0xFFBAEEFA),
    tertiary = EmeraldFresh,
    onTertiary = Color(0xFF002116),
    tertiaryContainer = EmeraldContainer,
    onTertiaryContainer = Color(0xFFA7F3D0),
    error = WarmCoral,
    onError = Color(0xFF33000B),
    errorContainer = CoralContainer,
    onErrorContainer = Color(0xFFFFCCD3),
    background = AmoledBlack,
    onBackground = AmoledTextPrimary,
    surface = AmoledBlack,
    onSurface = AmoledTextPrimary,
    surfaceVariant = AmoledCard,
    onSurfaceVariant = AmoledTextMuted,
    surfaceContainerLowest = AmoledBlack,
    surfaceContainerLow = AmoledCard,
    surfaceContainer = AmoledCardElevated,
    surfaceContainerHigh = AmoledCardHighest,
    surfaceContainerHighest = Color(0xFF232C3F),
    outline = AmoledBorder,
    outlineVariant = AmoledBorderSubtle
)

private val LightColors = lightColorScheme(
    primary = AmberLightPrimary,
    onPrimary = Color.White,
    primaryContainer = AmberLightContainer,
    onPrimaryContainer = Color(0xFF451A03),
    secondary = OceanLightSecondary,
    onSecondary = Color.White,
    secondaryContainer = OceanLightContainer,
    onSecondaryContainer = Color(0xFF082F49),
    tertiary = Color(0xFF047857),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFD1FAE5),
    onTertiaryContainer = Color(0xFF064E3B),
    error = RedLightError,
    onError = Color.White,
    errorContainer = RedLightContainer,
    onErrorContainer = Color(0xFF4C0519),
    background = IvoryBg,
    onBackground = InkText,
    surface = IvorySurface,
    onSurface = InkText,
    surfaceVariant = IvorySurfaceHigh,
    onSurfaceVariant = InkTextMuted,
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = IvorySurface,
    surfaceContainer = IvorySurfaceHigh,
    surfaceContainerHigh = IvorySurfaceHighest,
    surfaceContainerHighest = Color(0xFFD5DFEC),
    outline = IvoryOutline,
    outlineVariant = Color(0xFFE2E8F0)
)

val DayMateShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(30.dp)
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

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        MaterialTheme(
            colorScheme = if (useDark) AmoledDarkColors else LightColors,
            typography = typography,
            shapes = DayMateShapes,
            content = content
        )
    }
}

package com.example.ui.theme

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

@Immutable
data class SemanticColors(
    val queueUrgent: Color,
    val queueUrgentContainer: Color,
    val queueMatching: Color,
    val queueMatchingContainer: Color,
    val queueIngest: Color,
    val queueIngestContainer: Color,
    val warning: Color,
    val warningContainer: Color,
    val cacheHit: Color,
    val cacheHitContainer: Color,
    val cacheMiss: Color,
    val cacheMissContainer: Color,
    val heroScrimStart: Color,
    val heroScrimEnd: Color
)

private val LightSemanticColors = SemanticColors(
    queueUrgent = SignalEmerald,
    queueUrgentContainer = EmeraldContainerLight,
    queueMatching = CobaltMatching,
    queueMatchingContainer = CobaltContainerLight,
    queueIngest = SlateIngest,
    queueIngestContainer = SlateContainerLight,
    warning = AmberWarning,
    warningContainer = AmberContainerLight,
    cacheHit = SignalEmerald,
    cacheHitContainer = EmeraldContainerLight,
    cacheMiss = BrassGold,
    cacheMissContainer = BrassContainerLight,
    heroScrimStart = Color(0xF00F233F),
    heroScrimEnd = Color(0x450F233F)
)

private val DarkSemanticColors = SemanticColors(
    queueUrgent = SignalEmeraldBright,
    queueUrgentContainer = EmeraldContainerDark,
    queueMatching = Color(0xFF60A5FA),
    queueMatchingContainer = CobaltContainerDark,
    queueIngest = Color(0xFF94A3B8),
    queueIngestContainer = SlateContainerDark,
    warning = BrassGoldBright,
    warningContainer = AmberContainerDark,
    cacheHit = SignalEmeraldBright,
    cacheHitContainer = EmeraldContainerDark,
    cacheMiss = BrassGoldBright,
    cacheMissContainer = BrassContainerDark,
    heroScrimStart = Color(0xF20A1220),
    heroScrimEnd = Color(0x400A1220)
)

val LocalSemanticColors = staticCompositionLocalOf { LightSemanticColors }

private val LightColorScheme = lightColorScheme(
    primary = NavyDeep,
    onPrimary = Color.White,
    primaryContainer = NavyContainerLight,
    onPrimaryContainer = NavyOnContainerLight,
    secondary = BrassGold,
    onSecondary = Color.White,
    secondaryContainer = BrassContainerLight,
    onSecondaryContainer = BrassOnContainerLight,
    tertiary = SignalEmerald,
    onTertiary = Color.White,
    tertiaryContainer = EmeraldContainerLight,
    onTertiaryContainer = EmeraldOnContainerLight,
    background = IvoryBackground,
    onBackground = InkPrimaryLight,
    surface = IvoryBackground,
    onSurface = InkPrimaryLight,
    surfaceVariant = StoneSurfaceLow,
    onSurfaceVariant = InkSecondaryLight,
    surfaceContainerLowest = PureWhiteSurface,
    surfaceContainerLow = StoneSurfaceLow,
    surfaceContainer = StoneSurfaceContainer,
    surfaceContainerHigh = MistSurfaceHigh,
    surfaceContainerHighest = Color(0xFFD8D4CA),
    outline = InkOutline,
    outlineVariant = InkOutlineVariant,
    error = DocketError,
    onError = Color.White,
    errorContainer = DocketErrorContainerLight,
    onErrorContainer = DocketError
)

private val DarkColorScheme = darkColorScheme(
    primary = NavyLightAccent,
    onPrimary = Color(0xFF0A1A30),
    primaryContainer = NavyElevatedDark,
    onPrimaryContainer = InkPrimaryDark,
    secondary = BrassGoldBright,
    onSecondary = Color(0xFF2B1C00),
    secondaryContainer = BrassContainerDark,
    onSecondaryContainer = BrassContainerLight,
    tertiary = SignalEmeraldBright,
    onTertiary = Color(0xFF03271F),
    tertiaryContainer = EmeraldContainerDark,
    onTertiaryContainer = EmeraldContainerLight,
    background = NavyCanvasDark,
    onBackground = InkPrimaryDark,
    surface = NavyCanvasDark,
    onSurface = InkPrimaryDark,
    surfaceVariant = NavySurfaceDark,
    onSurfaceVariant = InkSecondaryDark,
    surfaceContainerLowest = Color(0xFF0E1728),
    surfaceContainerLow = NavySurfaceDark,
    surfaceContainer = Color(0xFF17253B),
    surfaceContainerHigh = NavyElevatedDark,
    surfaceContainerHighest = Color(0xFF243857),
    outline = OutlineDark,
    outlineVariant = OutlineVariantDark,
    error = DocketErrorBright,
    onError = Color(0xFF3E0A06),
    errorContainer = DocketErrorContainerDark,
    onErrorContainer = DocketErrorBright
)

val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(18.dp),
    extraLarge = RoundedCornerShape(24.dp)
)

@Composable
fun PoderLegalVirtualTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val semanticColors = if (darkTheme) DarkSemanticColors else LightSemanticColors

    CompositionLocalProvider(LocalSemanticColors provides semanticColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = AppTypography,
            shapes = AppShapes,
            content = content
        )
    }
}

object PoderTheme {
    val semantic: SemanticColors
        @Composable get() = LocalSemanticColors.current
}

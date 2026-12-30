package com.example.ui.theme

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

@Immutable
data class EditorialExtendedColors(
    val paperCanvas: Color,
    val paperCard: Color,
    val paperSubtle: Color,
    val paperTintTop: Color,
    val paperTintBottom: Color,
    val hairline: Color,
    val inkNavy: Color,
    val highlighter: Color,
    val highlighterSelected: Color,
    val isDark: Boolean
)

private val WarmBookPaperExtendedColors = EditorialExtendedColors(
    paperCanvas = BookPaperCanvas,
    paperCard = IvoryCard,
    paperSubtle = SoftParchment,
    paperTintTop = BookPaperTop,
    paperTintBottom = BookPaperBottom,
    hairline = BookHairline,
    inkNavy = DeepInkNavy,
    highlighter = HighlighterYellowLight,
    highlighterSelected = HighlighterSelectedLight,
    isDark = false
)

private val NightNavyExtendedColors = EditorialExtendedColors(
    paperCanvas = NightNavyBackground,
    paperCard = NightNavySurface,
    paperSubtle = NightNavySurfaceHigh,
    paperTintTop = NightNavyTop,
    paperTintBottom = NightNavyBottom,
    hairline = NightHairline,
    inkNavy = NightPrimary,
    highlighter = HighlighterYellowDark,
    highlighterSelected = HighlighterSelectedDark,
    isDark = true
)

val LocalEditorialColors = staticCompositionLocalOf { WarmBookPaperExtendedColors }
val LocalReadingScale = staticCompositionLocalOf { ReadingScale.STANDARD }

object EditorialTheme {
    val colors: EditorialExtendedColors
        @Composable
        @ReadOnlyComposable
        get() = LocalEditorialColors.current

    val readingScale: ReadingScale
        @Composable
        @ReadOnlyComposable
        get() = LocalReadingScale.current
}

private val WarmBookPaperLightColorScheme = lightColorScheme(
    primary = DeepInkNavy,
    onPrimary = IvoryCard,
    primaryContainer = DeepInkNavyContainer,
    onPrimaryContainer = OnDeepInkNavyContainer,
    secondary = SlateBlue,
    onSecondary = IvoryCard,
    secondaryContainer = SlateBlueContainer,
    onSecondaryContainer = OnSlateBlueContainer,
    tertiary = TerracottaOchre,
    onTertiary = IvoryCard,
    tertiaryContainer = TerracottaContainer,
    onTertiaryContainer = OnTerracottaContainer,
    background = BookPaperCanvas,
    onBackground = InkCharcoal,
    surface = IvoryCard,
    onSurface = InkCharcoal,
    surfaceVariant = SoftParchment,
    onSurfaceVariant = WarmMutedGray,
    surfaceContainerLowest = IvoryCard,
    surfaceContainerLow = BookPaperCanvas,
    surfaceContainer = SoftParchment,
    surfaceContainerHigh = WarmStone,
    outline = BookHairline,
    outlineVariant = WarmStone,
    error = ErrorRed,
    onError = Color.White,
    errorContainer = ErrorContainerLight,
    onErrorContainer = Color(0xFF410E0B)
)

private val NightEditorialDarkColorScheme = darkColorScheme(
    primary = NightPrimary,
    onPrimary = NightOnPrimary,
    primaryContainer = NightPrimaryContainer,
    onPrimaryContainer = NightPaperText,
    secondary = Color(0xFFB4C5DF),
    onSecondary = Color(0xFF182A44),
    secondaryContainer = Color(0xFF283B58),
    onSecondaryContainer = NightPaperText,
    tertiary = NightTertiary,
    onTertiary = Color(0xFF471B09),
    tertiaryContainer = Color(0xFF662E18),
    onTertiaryContainer = Color(0xFFFFDBD0),
    background = NightNavyBackground,
    onBackground = NightPaperText,
    surface = NightNavySurface,
    onSurface = NightPaperText,
    surfaceVariant = NightNavySurfaceHigh,
    onSurfaceVariant = NightMutedText,
    surfaceContainerLowest = NightNavyBackground,
    surfaceContainerLow = NightNavySurface,
    surfaceContainer = NightNavySurfaceHigh,
    surfaceContainerHigh = Color(0xFF263752),
    outline = NightHairline,
    outlineVariant = Color(0xFF223047),
    error = ErrorRedDark,
    onError = Color(0xFF601410),
    errorContainer = ErrorContainerDark,
    onErrorContainer = Color(0xFFF9DEDC)
)

val KlarDokumentShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(18.dp),
    extraLarge = RoundedCornerShape(24.dp)
)

@Composable
private fun animatedEditorialColorScheme(target: ColorScheme): ColorScheme {
    val animSpec = tween<Color>(durationMillis = 260)
    val background by animateColorAsState(target.background, animSpec, label = "bg")
    val surface by animateColorAsState(target.surface, animSpec, label = "surface")
    val primary by animateColorAsState(target.primary, animSpec, label = "primary")
    val onBackground by animateColorAsState(target.onBackground, animSpec, label = "onBg")
    val onSurface by animateColorAsState(target.onSurface, animSpec, label = "onSurface")
    val outline by animateColorAsState(target.outline, animSpec, label = "outline")

    return target.copy(
        background = background,
        surface = surface,
        primary = primary,
        onBackground = onBackground,
        onSurface = onSurface,
        outline = outline
    )
}

/**
 * Editorial Papierweiß Composable Theme with Deep Ink Navy accents.
 * Defaults to Warm Book-Paper Light mode ([darkTheme] = false) with manual dark mode override
 * and switchable reading typography scale ([ReadingScale.STANDARD] / [ReadingScale.LARGE]).
 */
@Composable
fun EditorialPapierweissTheme(
    darkTheme: Boolean = false,
    readingScale: ReadingScale = ReadingScale.STANDARD,
    content: @Composable () -> Unit
) {
    val targetScheme = if (darkTheme) NightEditorialDarkColorScheme else WarmBookPaperLightColorScheme
    val colorScheme = animatedEditorialColorScheme(targetScheme)
    val extendedColors = if (darkTheme) NightNavyExtendedColors else WarmBookPaperExtendedColors
    val typography = remember(readingScale) { buildEditorialTypography(readingScale) }

    CompositionLocalProvider(
        LocalEditorialColors provides extendedColors,
        LocalReadingScale provides readingScale
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = typography,
            shapes = KlarDokumentShapes,
            content = content
        )
    }
}

@Composable
fun KlarDokumentTheme(
    darkTheme: Boolean = false,
    readingScale: ReadingScale = ReadingScale.STANDARD,
    content: @Composable () -> Unit
) {
    EditorialPapierweissTheme(
        darkTheme = darkTheme,
        readingScale = readingScale,
        content = content
    )
}

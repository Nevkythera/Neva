/**
 * Theme setup: Wear Material3 expressive theme plus a seed-derived app color scheme.
 */

package com.nevkythera.neva.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.wear.compose.material3.ColorScheme
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.dynamicColorScheme

@Composable
fun NevaTheme(
    followSystemColor: Boolean = true,
    customColorIndex: Int = 0,
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val colorScheme = remember(followSystemColor, customColorIndex) {
        val seed = AppColorPalette.colors[customColorIndex.coerceIn(AppColorPalette.colors.indices)]
        if (followSystemColor) {
            dynamicColorScheme(context) ?: colorSchemeFromSeed(seed)
        } else {
            colorSchemeFromSeed(seed)
        }
    }
    CompositionLocalProvider(LocalNevaColorScheme provides colorScheme) {
        MaterialTheme(colorScheme = colorScheme) {
            content()
        }
    }
}

@Composable
fun NevaM3Theme(content: @Composable () -> Unit) {
    val wearScheme = LocalNevaColorScheme.current
    val m3Scheme = remember(wearScheme) { wearScheme.toStandardM3ColorScheme() }
    androidx.compose.material3.MaterialTheme(colorScheme = m3Scheme) {
        content()
    }
}

private val LocalNevaColorScheme = staticCompositionLocalOf<ColorScheme> {
    colorSchemeFromSeed(AppColorPalette.colors.first())
}

private fun ColorScheme.toStandardM3ColorScheme() = androidx.compose.material3.darkColorScheme().copy(
    primary = primary,
    onPrimary = onPrimary,
    primaryContainer = primaryContainer,
    onPrimaryContainer = onPrimaryContainer,
    inversePrimary = primary,
    secondary = secondary,
    onSecondary = onSecondary,
    secondaryContainer = secondaryContainer,
    onSecondaryContainer = onSecondaryContainer,
    tertiary = tertiary,
    onTertiary = onTertiary,
    tertiaryContainer = tertiaryContainer,
    onTertiaryContainer = onTertiaryContainer,
    background = background,
    onBackground = onBackground,
    surface = surfaceContainerLow,
    onSurface = onSurface,
    surfaceVariant = surfaceContainer,
    onSurfaceVariant = onSurfaceVariant,
    surfaceTint = primary,
    error = error,
    onError = onError,
    errorContainer = errorContainer,
    onErrorContainer = onErrorContainer,
    outline = outline,
    outlineVariant = outlineVariant,
)

private fun colorSchemeFromSeed(seed: Color): ColorScheme = ColorScheme(
    primary = seed.withLuminance(0.80f),
    primaryDim = seed.withLuminance(0.70f),
    primaryContainer = seed.withLuminance(0.30f),
    onPrimary = seed.withLuminance(0.20f),
    onPrimaryContainer = seed.withLuminance(0.90f),
    secondary = seed.withLuminance(0.65f),
    secondaryDim = seed.withLuminance(0.55f),
    secondaryContainer = seed.withLuminance(0.25f),
    onSecondary = seed.withLuminance(0.20f),
    onSecondaryContainer = seed.withLuminance(0.90f),
    tertiary = seed.withLuminance(0.75f),
    tertiaryDim = seed.withLuminance(0.65f),
    tertiaryContainer = seed.withLuminance(0.28f),
    onTertiary = seed.withLuminance(0.20f),
    onTertiaryContainer = seed.withLuminance(0.90f),
)

private fun Color.withLuminance(luminance: Float): Color {
    val r = red
    val g = green
    val b = blue
    val max = maxOf(r, g, b)
    val min = minOf(r, g, b)
    val delta = max - min
    if (delta == 0f) return Color(luminance, luminance, luminance, alpha)

    val h = when (max) {
        r -> ((g - b) / delta) % 6f
        g -> (b - r) / delta + 2f
        else -> (r - g) / delta + 4f
    }.let { if (it < 0f) it + 6f else it } * 60f

    val l = (max + min) / 2f
    val s = if (l == 0f || l == 1f) 0f else (max - min) / (1f - kotlin.math.abs(2f * l - 1f))

    val c = (1f - kotlin.math.abs(2f * luminance - 1f)) * s
    val x = c * (1f - kotlin.math.abs((h / 60f) % 2f - 1f))
    val m = luminance - c / 2f
    val (rr, gg, bb) = when ((h / 60f).toInt() % 6) {
        0 -> Triple(c, x, 0f)
        1 -> Triple(x, c, 0f)
        2 -> Triple(0f, c, x)
        3 -> Triple(0f, x, c)
        4 -> Triple(x, 0f, c)
        else -> Triple(c, 0f, x)
    }
    return Color(rr + m, gg + m, bb + m, alpha)
}

object AppColorPalette {
    val colors: List<Color> = listOf(
        Color(0xFFA8C8F0),
        Color(0xFFB4B0E8),
        Color(0xFFD8B0E8),
        Color(0xFFD0A8B8),
        Color(0xFFE8A0B8),
        Color(0xFFF0A080),
        Color(0xFFF0A060),
        Color(0xFFD8B840),
        Color(0xFFA8B040),
        Color(0xFF80C060),
        Color(0xFF60B8A0),
        Color(0xFF40B8C0),
    )
}

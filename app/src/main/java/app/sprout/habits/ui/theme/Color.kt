package app.sprout.habits.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance

/**
 * The Green accent, the default (design 2026-12-24): the logo's own #2B6F52, with the values of
 * `design/TOKENS.md`. The other accents come from [seedColorScheme]'s formulas.
 */
private val greenLight = lightScheme(
    primary = Color(0xFF2B6F52),
    primaryContainer = Color(0xFFD6EBE0),
    onPrimaryContainer = Color(0xFF104630),
    secondaryContainer = Color(0xFFD7E5DF),
    onSecondaryContainer = Color(0xFF1D352B),
    background = Color(0xFFF3F7F5),
    card = Color(0xFFFCFDFD),
    surfaceContainer = Color(0xFFEAF1EE),
    surfaceContainerHigh = Color(0xFFE4ECE9),
    text = Color(0xFF191F1D),
    muted = Color(0xFF55625D),
    outline = Color(0xFF92A09A),
    outlineVariant = Color(0xFFD2DAD7),
    darkPrimary = Color(0xFF92D3B5),
    hue = LOGO_HUE,
)

private val greenDark = darkScheme(
    primary = Color(0xFF92D3B5),
    onPrimary = Color(0xFF0F3D2A),
    primaryContainer = Color(0xFF2B5040),
    onPrimaryContainer = Color(0xFFD6F5E8),
    secondaryContainer = Color(0xFF37433E),
    onSecondaryContainer = Color(0xFFDEEDE7),
    background = Color(0xFF101312),
    card = Color(0xFF1C211F),
    surfaceContainer = Color(0xFF212624),
    surfaceContainerHigh = Color(0xFF2E3331),
    muted = Color(0xFFA9B2AE),
    outline = Color(0xFF6D7874),
    outlineVariant = Color(0xFF3C4440),
    lightPrimary = Color(0xFF2B6F52),
    hue = LOGO_HUE,
)

/** `hsl(hue s% l%)`, the notation used in design/TOKENS.md. */
private fun tone(hue: Float, saturation: Int, lightness: Int): Color =
    Color.hsl(hue, saturation / 100f, lightness / 100f)

/**
 * App chrome when dynamic color is off (design 2026-12-24): the greys keep only a trace of the
 * accent, and in dark the cards are lighter than the page ("Lifted dark").
 */
fun seedColorScheme(hue: Float, dark: Boolean): ColorScheme = when {
    hue == LOGO_HUE -> if (dark) greenDark else greenLight
    dark -> {
        // Rust keeps the tones it had as the default.
        val rust = hue == RUST_HUE
        darkScheme(
            primary = if (rust) Color(0xFFF2B8AA) else tone(hue, 60, 78),
            onPrimary = if (rust) Color(0xFF451C11) else tone(hue, 60, 15),
            primaryContainer = tone(hue, 30, 24),
            onPrimaryContainer = if (rust) Color(0xFFFBE0D8) else tone(hue, 60, 90),
            secondaryContainer = tone(hue, 10, 24),
            onSecondaryContainer = tone(hue, 30, 90),
            background = tone(hue, 8, 7),
            card = tone(hue, 7, 12),
            surfaceContainer = tone(hue, 7, 14),
            surfaceContainerHigh = tone(hue, 6, 19),
            muted = tone(hue, 6, 68),
            outline = tone(hue, 5, 45),
            outlineVariant = tone(hue, 6, 25),
            lightPrimary = lightPrimary(hue),
            hue = hue,
        )
    }
    else -> lightScheme(
        primary = lightPrimary(hue),
        primaryContainer = if (hue == RUST_HUE) Color(0xFFFCDCD4) else tone(hue, 60, 90),
        onPrimaryContainer = tone(hue, 62, 17),
        secondaryContainer = tone(hue, 22, 87),
        onSecondaryContainer = tone(hue, 30, 16),
        background = tone(hue, 18, 96),
        card = tone(hue, 30, 99),
        surfaceContainer = tone(hue, 20, 93),
        surfaceContainerHigh = tone(hue, 16, 91),
        text = tone(hue, 12, 11),
        muted = tone(hue, 7, 36),
        outline = tone(hue, 7, 60),
        outlineVariant = tone(hue, 10, 84),
        darkPrimary = if (hue == RUST_HUE) Color(0xFFF2B8AA) else tone(hue, 60, 78),
        hue = hue,
    )
}

private fun lightPrimary(hue: Float) = if (hue == RUST_HUE) Color(0xFF9E442E) else tone(hue, 55, 38)

private fun lightScheme(
    primary: Color,
    primaryContainer: Color,
    onPrimaryContainer: Color,
    secondaryContainer: Color,
    onSecondaryContainer: Color,
    background: Color,
    card: Color,
    surfaceContainer: Color,
    surfaceContainerHigh: Color,
    text: Color,
    muted: Color,
    outline: Color,
    outlineVariant: Color,
    /** The dark theme's primary, for the snackbars' Undo. */
    darkPrimary: Color,
    hue: Float,
) = lightColorScheme(
    primary = primary,
    onPrimary = Color.White,
    primaryContainer = primaryContainer,
    onPrimaryContainer = onPrimaryContainer,
    secondary = primary,
    onSecondary = Color.White,
    secondaryContainer = secondaryContainer,
    onSecondaryContainer = onSecondaryContainer,
    background = background,
    onBackground = text,
    surface = background,
    onSurface = text,
    surfaceVariant = surfaceContainerHigh,
    onSurfaceVariant = muted,
    surfaceContainerLowest = card,
    surfaceContainerLow = card,
    surfaceContainer = surfaceContainer,
    surfaceContainerHigh = surfaceContainerHigh,
    surfaceContainerHighest = tone(hue, 14, 88),
    outline = outline,
    outlineVariant = outlineVariant,
    error = tone(356f, 64, 44),
    errorContainer = tone(356f, 86, 92),
    onErrorContainer = tone(356f, 60, 22),
    // Snackbars: a dark bar with the dark theme's primary on it (design 2026-12-24).
    inverseSurface = tone(hue, 12, 17),
    inverseOnSurface = tone(hue, 10, 93),
    inversePrimary = darkPrimary,
    scrim = Color(0x6B120C0E),
)

private fun darkScheme(
    primary: Color,
    onPrimary: Color,
    primaryContainer: Color,
    onPrimaryContainer: Color,
    secondaryContainer: Color,
    onSecondaryContainer: Color,
    background: Color,
    card: Color,
    surfaceContainer: Color,
    surfaceContainerHigh: Color,
    muted: Color,
    outline: Color,
    outlineVariant: Color,
    /** The light theme's primary, for the snackbars' Undo. */
    lightPrimary: Color,
    hue: Float,
) = darkColorScheme(
    primary = primary,
    onPrimary = onPrimary,
    primaryContainer = primaryContainer,
    onPrimaryContainer = onPrimaryContainer,
    secondary = primary,
    onSecondary = onPrimary,
    secondaryContainer = secondaryContainer,
    onSecondaryContainer = onSecondaryContainer,
    background = background,
    onBackground = DarkText,
    surface = background,
    onSurface = DarkText,
    surfaceVariant = surfaceContainerHigh,
    onSurfaceVariant = muted,
    surfaceContainerLowest = card,
    surfaceContainerLow = card,
    surfaceContainer = surfaceContainer,
    surfaceContainerHigh = surfaceContainerHigh,
    surfaceContainerHighest = tone(hue, 6, 23),
    outline = outline,
    outlineVariant = outlineVariant,
    error = tone(356f, 90, 78),
    errorContainer = tone(356f, 42, 27),
    onErrorContainer = tone(356f, 90, 92),
    // Snackbars: a light bar with the light theme's primary on it.
    inverseSurface = tone(hue, 10, 90),
    inverseOnSurface = tone(hue, 10, 15),
    inversePrimary = lightPrimary,
    scrim = Color(0x99000000),
)

/** Text in every dark scheme, whatever the accent. */
private val DarkText get() = Color(0xFFE9E4E2)

/** Fixed per-habit colors derived from the habit's hue (see `hab()` in design/TOKENS.md). */
@Immutable
data class HabitColors(
    val solid: Color,
    val soft: Color,
    val mid: Color,
    val on: Color,
    val ink: Color,
    /** A Done card on Today: [soft] in light, [mid] in dark, where soft is barely off the card. */
    val done: Color,
)

fun habitColors(hue: Float, dark: Boolean): HabitColors = if (dark) {
    HabitColors(
        solid = tone(hue, 42, 66),
        soft = tone(hue, 20, 18),
        mid = tone(hue, 24, 22),
        on = tone(hue, 40, 12),
        ink = tone(hue, 50, 85),
        done = tone(hue, 24, 22),
    )
} else {
    HabitColors(
        solid = tone(hue, 48, 40),
        soft = tone(hue, 55, 92),
        mid = tone(hue, 48, 82),
        on = Color.White,
        ink = tone(hue, 50, 24),
        done = tone(hue, 55, 92),
    )
}

/**
 * The ink for a small tile or button in the card colour that sits on a primaryContainer card:
 * onPrimaryContainer, as on the card around it, or onSurface where that can't be read. Some phones'
 * dynamic colours have a bright primaryContainer with near-black ink in the dark theme, and that
 * ink disappeared on the dark tile.
 */
val ColorScheme.inkOnContainerTile: Color
    get() = if (contrast(onPrimaryContainer, surfaceContainerLowest) >= READABLE) onPrimaryContainer else onSurface

private fun contrast(a: Color, b: Color): Float {
    val (dark, light) = listOf(a.luminance(), b.luminance()).sorted()
    return (light + 0.05f) / (dark + 0.05f)
}

/** The contrast text needs (WCAG AA). */
private const val READABLE = 4.5f

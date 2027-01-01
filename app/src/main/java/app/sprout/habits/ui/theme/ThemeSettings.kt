package app.sprout.habits.ui.theme

import androidx.compose.runtime.Immutable

enum class ThemeMode { SYSTEM, LIGHT, DARK }

enum class BodyFont { SYSTEM, SPACE_GROTESK, OUTFIT, LEXEND, ATKINSON }

/** Everything the theme needs from user settings. */
@Immutable
data class ThemeSettings(
    val mode: ThemeMode = ThemeMode.SYSTEM,
    val dynamicColor: Boolean = false,
    /** Seed hue for the app chrome when dynamic color is off or unavailable. */
    val accentHue: Float = DEFAULT_ACCENT_HUE,
    val font: BodyFont = BodyFont.LEXEND,
    /** Multiplies every type-scale size, on top of the system font scale. */
    val textScale: Float = 1f,
)

/** The logo's green tile #2B6F52, and the Green accent's hue. Also used where the accent can't apply (`res/values/colors.xml`). */
const val LOGO_HUE = 155f

/** Green, the default accent since 2.0.0 (design 2026-12-24). Installs keep the hue they saved. */
const val DEFAULT_ACCENT_HUE = LOGO_HUE

/** Rust, the default accent from 1.6.2 to 1.6.6, and still a swatch. */
const val RUST_HUE = 12f

private const val ROSE_HUE = 345f

/** A saved accent as one of today's swatches: Amber is Rust now, Plum and the first Green (150) are Rose. */
fun currentAccent(saved: Float): Float = when (saved) {
    38f -> RUST_HUE
    330f, 150f -> ROSE_HUE
    else -> saved
}

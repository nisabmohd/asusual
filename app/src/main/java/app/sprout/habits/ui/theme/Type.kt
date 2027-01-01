package app.sprout.habits.ui.theme

import androidx.annotation.FontRes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import app.sprout.habits.R

/**
 * One bundled variable font at the app's two weights, Regular and Medium (calmer type, 2027-01-02).
 * The designs are drawn in a browser, whose strokes are heavier than Android's, so each font's wght
 * axis is set a step above its name to match them: the same values as in Unspent. Bold is only for
 * Android's "Bold text" setting, which asks for heavier weights than the app's styles do.
 */
@OptIn(ExperimentalTextApi::class)
private fun variableFamily(@FontRes res: Int, regular: Int, medium: Int) = FontFamily(
    listOf(FontWeight.Normal to regular, FontWeight.Medium to medium, FontWeight.Bold to 700).map { (weight, axis) ->
        Font(res, weight = weight, variationSettings = FontVariation.Settings(FontVariation.weight(axis)))
    },
)

private val OutfitFamily = variableFamily(R.font.outfit, 450, 550)
// Space Grotesk's strokes are about 17% thinner than Lexend's at the same weight.
private val SpaceGroteskFamily = variableFamily(R.font.space_grotesk, 490, 620)
private val LexendFamily = variableFamily(R.font.lexend, 440, 540)
private val AtkinsonFamily = variableFamily(R.font.atkinson_hyperlegible, 440, 680)

fun BodyFont.family(): FontFamily = when (this) {
    BodyFont.SYSTEM -> FontFamily.Default
    BodyFont.SPACE_GROTESK -> SpaceGroteskFamily
    BodyFont.OUTFIT -> OutfitFamily
    BodyFont.LEXEND -> LexendFamily
    BodyFont.ATKINSON -> AtkinsonFamily
}

/**
 * The type scale from TYPOGRAPHY.md, as Material slots so Material components pick it up too.
 * Screens never read these slots or set a size or weight themselves: they use [AsusualType].
 * Every style, headings included, uses [body], the font chosen in More.
 */
fun asusualTypography(body: BodyFont, scale: Float): Typography {
    val bodyFamily = body.family()
    fun style(size: Int, line: Int, weight: FontWeight, tracking: Float = 0f) = TextStyle(
        fontFamily = bodyFamily,
        fontWeight = weight,
        fontSize = (size * scale).sp,
        lineHeight = (line * scale).sp,
        letterSpacing = (tracking * scale).sp,
    )
    // Every style follows the chosen font, titles included (user, 2026-10-19).
    val display = style(40, 52, FontWeight.Medium)
    val score = style(44, 52, FontWeight.Medium, tracking = -0.5f)
    val screenTitle = style(28, 36, FontWeight.Medium)
    val title = style(22, 28, FontWeight.Medium)
    val label = style(14, 20, FontWeight.Medium)
    return Typography(
        // display
        displayLarge = display,
        // score
        displayMedium = score,
        displaySmall = display,
        // screenTitle
        headlineLarge = screenTitle,
        headlineMedium = screenTitle,
        // title
        headlineSmall = title,
        titleLarge = title,
        // cardTitle and body (body reads at 1.5)
        titleMedium = style(16, 22, FontWeight.Medium),
        bodyLarge = style(16, 24, FontWeight.Normal),
        // supporting and label
        bodyMedium = style(14, 20, FontWeight.Normal),
        titleSmall = label,
        labelLarge = label,
        // caption (Regular) and its Medium form
        bodySmall = style(12, 16, FontWeight.Normal),
        labelMedium = style(12, 16, FontWeight.Medium),
        // tiny
        labelSmall = style(11, 14, FontWeight.Medium),
    )
}

/**
 * The only text styles screens use; TYPOGRAPHY.md says what each one is for. Colour is not part
 * of a style: set it where the text is drawn.
 */
/** How far text that doesn't fit shrinks at a time (buttons, nav labels, stat values). */
val AutoSizeStep = 0.5.sp

object AsusualType {
    /** 40 Medium: big input numbers, the Welcome headline. */
    val display: TextStyle @Composable @ReadOnlyComposable get() = MaterialTheme.typography.displayLarge

    /** 44 Medium: the score on Today and Insights, the one loud thing on a screen. */
    val score: TextStyle @Composable @ReadOnlyComposable get() = MaterialTheme.typography.displayMedium

    /** 28 Medium: tab titles, the habit name in habit detail. */
    val screenTitle: TextStyle @Composable @ReadOnlyComposable get() = MaterialTheme.typography.headlineMedium

    /** 22 Medium: top-bar, sheet and dialog titles, stat values. */
    val title: TextStyle @Composable @ReadOnlyComposable get() = MaterialTheme.typography.titleLarge

    /** 16 Medium: habit names, card titles, choices and actions in sheets, button labels. */
    val cardTitle: TextStyle @Composable @ReadOnlyComposable get() = MaterialTheme.typography.titleMedium

    /** 16 Regular: the name of a setting, in More and its pages and in New habit's rows. */
    val settingName: TextStyle @Composable @ReadOnlyComposable get() = cardTitle.copy(fontWeight = FontWeight.Normal)

    /** 16 Regular, 1.5 line height: note text, paragraphs, text fields. */
    val body: TextStyle @Composable @ReadOnlyComposable get() = MaterialTheme.typography.bodyLarge

    /** 14 Regular: the line under a name, dates and day summaries, plain trailing text, descriptions. */
    val supporting: TextStyle @Composable @ReadOnlyComposable get() = MaterialTheme.typography.bodyMedium

    /** 14 Medium: section headers, small buttons, chips, main trailing values, calendar day numbers. */
    val label: TextStyle @Composable @ReadOnlyComposable get() = MaterialTheme.typography.labelLarge

    /** 12 Regular: helper text, legends, font descriptions. */
    val caption: TextStyle @Composable @ReadOnlyComposable get() = MaterialTheme.typography.bodySmall

    /** 12 Medium: field labels, nav bar labels, small labels inside rings. */
    val captionStrong: TextStyle @Composable @ReadOnlyComposable get() = MaterialTheme.typography.labelMedium

    /** 11 Medium: weekday names, heatmap month labels. */
    val tiny: TextStyle @Composable @ReadOnlyComposable get() = MaterialTheme.typography.labelSmall

    /**
     * [display], [screenTitle] and [title] in the chosen body font, for numbers ("40%", "15 / 20",
     * "09 : 00", "13 days"), so they match the text around them. Since 2026-10-19 the titles follow the chosen font too, so these match them; kept so call sites say what they draw.
     */
    val displayNumber: TextStyle @Composable @ReadOnlyComposable get() = display.inBodyFont()
    val screenTitleNumber: TextStyle @Composable @ReadOnlyComposable get() = screenTitle.inBodyFont()
    val titleNumber: TextStyle @Composable @ReadOnlyComposable get() = title.inBodyFont()

    @Composable @ReadOnlyComposable
    private fun TextStyle.inBodyFont() = copy(fontFamily = body.fontFamily)

    /** Exception: the time on the alarm ringing screen, 88 Medium in the body font (design 2026-11-08). */
    val alarmTime: TextStyle
        @Composable @ReadOnlyComposable get() = displayNumber.let { it.copy(fontSize = it.fontSize * (88f / 40f), lineHeight = it.fontSize * (88f / 40f)) }

    /** Exception: the value in Insights' Patterns cards ("Tuesday", "No sugar"), 18 Medium (design 2026-11-08). */
    val patternValue: TextStyle
        @Composable @ReadOnlyComposable get() = cardTitle.let { it.copy(fontSize = it.fontSize * (18f / 16f), lineHeight = it.fontSize * (18f / 16f) * 1.3f) }

    /** Exception: the New note editor, 18 Regular at 1.55, for comfortable writing. */
    val noteEditor: TextStyle
        @Composable @ReadOnlyComposable get() = body.let { it.copy(fontSize = it.fontSize * (18f / 16f), lineHeight = it.fontSize * (18f / 16f) * 1.55f) }
}

/** The smallest a nav bar label may shrink to when a translation is too long for its tab. */
val NavLabelMinSize = 9.sp

/** The smallest a habit detail stat value ("11 days") may shrink to when its card is too narrow for it. */
val StatValueMinSize = 16.sp

/** The smallest a button label may shrink to when its button is too narrow ("Snooze 10 min" at a large text size). */
val ButtonLabelMinSize = 12.sp

/** Sizes for the Glance widgets, which can't use Compose text styles. Same scale as [AsusualType]. */
object WidgetType {
    val display = 40.sp
    val screenTitle = 28.sp
    val title = 22.sp
    val cardTitle = 16.sp
    val supporting = 14.sp
    val caption = 12.sp
    val tiny = 11.sp
}

/** Every digit the same width, so a running clock or a counting number doesn't jitter. */
fun TextStyle.tabular(): TextStyle = copy(fontFeatureSettings = "tnum")

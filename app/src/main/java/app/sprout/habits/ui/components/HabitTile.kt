package app.sprout.habits.ui.components

import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.layout.padding
import app.sprout.habits.ui.theme.NavLabelMinSize
import app.sprout.habits.ui.theme.AutoSizeStep
import app.sprout.habits.ui.theme.IconSizeSmall
import androidx.annotation.DrawableRes
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.sprout.habits.ui.theme.AsusualType
import app.sprout.habits.ui.theme.habitColors

/** The habit tile (SPACING.md → Sizes): 44dp, 14dp corners, a 22dp icon. Everywhere a habit is listed. */
val HabitTileSize = 44.dp
val HabitTileCorner = 14.dp
val HabitTileIconSize = 22.dp
val HabitTileShape = RoundedCornerShape(HabitTileCorner)

/** Today's partial ring, the size of the check circle: 40dp, 4dp stroke, round cap, from 12 o'clock. Also Insights and Get started. */
val ProgressRingSize = 40.dp
val ProgressRingStroke = 4.dp

/** Test tags, so component tests can find the pieces. */
object ComponentTags {
    const val HABIT_TILE = "habitTile"
    const val PROGRESS_RING = "progressRing"
}

/** The tile with any content: [container] behind it, [shape] (the habit tile's by default). */
@Composable
fun HabitTile(container: Color, modifier: Modifier = Modifier, shape: Shape = HabitTileShape, size: Dp = HabitTileSize, content: @Composable () -> Unit) {
    Box(
        modifier.size(size).background(container, shape).testTag(ComponentTags.HABIT_TILE),
        contentAlignment = Alignment.Center,
    ) { content() }
}

/** The tile with an icon in [ink] on [container]. */
@Composable
fun HabitTile(
    @DrawableRes icon: Int,
    container: Color,
    ink: Color,
    modifier: Modifier = Modifier,
    shape: Shape = HabitTileShape,
    size: Dp = HabitTileSize,
    iconSize: Dp = HabitTileIconSize,
) {
    HabitTile(container, modifier, shape, size) {
        Icon(painterResource(icon), contentDescription = null, tint = ink, modifier = Modifier.size(iconSize))
    }
}

/** The usual habit tile: the habit's soft colour with its icon in the ink tone. */
@Composable
fun HabitTile(@DrawableRes icon: Int, hue: Float, modifier: Modifier = Modifier) {
    val hc = habitColors(hue)
    HabitTile(icon, hc.soft, hc.ink, modifier)
}

/**
 * The partial ring: the arc in the habit's solid colour on a track in its mid tone, [label] inside
 * (12sp SemiBold, text colour; shrinks to stay inside the ring).
 * With [icon] that is inside instead (the running timer's stop). [progress] is clamped to 0..1; at 0 only the track shows.
 */
@Composable
fun ProgressRing(progress: Float, hue: Float, label: String, modifier: Modifier = Modifier, description: String = label, @DrawableRes icon: Int? = null) {
    val hc = habitColors(hue)
    val fraction = ringFraction(progress)
    Box(
        modifier.size(ProgressRingSize).testTag(ComponentTags.PROGRESS_RING).semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val stroke = ProgressRingStroke.toPx()
            val radius = (size.minDimension - stroke) / 2
            drawCircle(hc.mid, radius, style = Stroke(stroke))
            if (fraction > 0f) drawArc(
                hc.solid, -90f, 360f * fraction, false,
                Offset(center.x - radius, center.y - radius), Size(radius * 2, radius * 2),
                style = Stroke(stroke, cap = StrokeCap.Round),
            )
        }
        if (icon != null) Icon(painterResource(icon), contentDescription = null, tint = hc.solid, modifier = Modifier.size(IconSizeSmall)) else CappedFontScale {
            val style = AsusualType.captionStrong
            BasicText(
                label,
                Modifier.padding(horizontal = ProgressRingStroke),
                style = style.copy(color = MaterialTheme.colorScheme.onSurface),
                maxLines = 1,
                softWrap = false,
                autoSize = TextAutoSize.StepBased(minFontSize = NavLabelMinSize, maxFontSize = style.fontSize, stepSize = AutoSizeStep),
            )
        }
    }
}

/** How much of the ring is drawn: [progress] clamped to 0..1 (NaN counts as 0). */
fun ringFraction(progress: Float): Float = if (progress.isNaN()) 0f else progress.coerceIn(0f, 1f)

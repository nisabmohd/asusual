package app.sprout.habits.ui.components

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.clipPath
import app.sprout.habits.ui.theme.Space8
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.unit.dp
import app.sprout.habits.ui.theme.habitColors

/** One habit's part of a [SegmentBar]: filled in the habit's color up to [fill] (0..1). */
@Immutable
data class BarSegment(val hue: Float, val fill: Float, val skipped: Boolean = false)

/** The score bar: 8 dp tall, its segments 6 dp apart. */
val SegmentBarHeight = Space8
val SegmentGap = 6.dp

/** More habits than this and the segments turn into slivers: the bar becomes one piece. */
const val MAX_SEGMENTS = 8

/**
 * The score in the habits' colours. Up to [MAX_SEGMENTS] habits: one segment each, solid when full,
 * part-filled otherwise, faint when skipped. More: one bar, filled from the left with what each
 * habit adds.
 */
@Composable
fun SegmentBar(segments: List<BarSegment>, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    val line = colors.surfaceContainerHigh
    val skip = colors.surfaceContainerHigh.copy(alpha = 0.5f)
    val solids = segments.map { habitColors(it.hue).solid }
    Canvas(modifier.fillMaxWidth().height(SegmentBarHeight)) {
        val r = CornerRadius(size.height / 2)
        if (segments.isEmpty() || segments.size > MAX_SEGMENTS) {
            drawRoundRect(line, cornerRadius = r)
            val filled = segments.sumOf { it.fill.coerceIn(0f, 1f).toDouble() }.toFloat()
            if (filled == 0f) return@Canvas
            val whole = Path().apply { addRoundRect(RoundRect(Rect(0f, 0f, size.width * filled / segments.size, size.height), r)) }
            clipPath(whole) {
                var x = 0f
                segments.forEachIndexed { i, s ->
                    val w = size.width * s.fill.coerceIn(0f, 1f) / segments.size
                    drawRect(solids[i], Offset(x, 0f), Size(w, size.height))
                    x += w
                }
            }
            return@Canvas
        }
        val gap = SegmentGap.toPx()
        val w = (size.width - gap * (segments.size - 1)) / segments.size
        segments.forEachIndexed { i, s ->
            val x = i * (w + gap)
            drawRoundRect(if (s.skipped) skip else line, Offset(x, 0f), Size(w, size.height), r)
            if (s.fill > 0f) {
                clipRect(left = x, right = x + w * s.fill.coerceAtMost(1f)) { drawRoundRect(solids[i], Offset(x, 0f), Size(w, size.height), r) }
            }
        }
    }
}

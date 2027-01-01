package app.sprout.habits.ui.components

import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import app.sprout.habits.R
import app.sprout.habits.ui.theme.AsusualType
import app.sprout.habits.ui.theme.IconSizeTiny

/**
 * The app's one segmented control (docs/DESIGN-RULES.md, 14): outlined, 40 dp tall, the picked part
 * filled ([picked] / [onPicked], secondaryContainer unless it is a habit's own) with a check before
 * its label. It fills the width it is given; with [fill] false it is as wide as its labels need.
 */
@Composable
fun <T> Segments(
    options: List<Pair<T, String>>,
    selected: T?,
    modifier: Modifier = Modifier,
    fill: Boolean = true,
    picked: Color = MaterialTheme.colorScheme.secondaryContainer,
    onPicked: Color = MaterialTheme.colorScheme.onSecondaryContainer,
    /** What TalkBack reads for an option, when its label alone doesn't say enough. */
    description: (@Composable (T) -> String)? = null,
    onSelect: (T) -> Unit,
) {
    val haptics = LocalHapticFeedback.current
    // Each segment is a fixed share of the row, so labels stop scaling at 1.3x.
    CappedFontScale {
        SingleChoiceSegmentedButtonRow(if (fill) modifier.fillMaxWidth() else modifier) {
            options.forEachIndexed { index, (value, label) ->
                val on = selected == value
                val spoken = description?.invoke(value)
                SegmentedButton(
                    selected = on,
                    onClick = { if (!on) haptics.tick(); onSelect(value) },
                    shape = SegmentedButtonDefaults.itemShape(index, options.size),
                    modifier = if (spoken == null) Modifier else Modifier.semantics { contentDescription = spoken },
                    colors = SegmentedButtonDefaults.colors(
                        activeContainerColor = picked,
                        activeContentColor = onPicked,
                        inactiveContainerColor = Color.Transparent,
                    ),
                    icon = { if (on) Icon(painterResource(R.drawable.ic_check), contentDescription = null, modifier = Modifier.size(IconSizeTiny)) },
                ) {
                    // As wide as its labels: the whole label's width. The row asks for the least a label
                    // can do with, which for Japanese is one character ("スコア" was cut to "スコ").
                    Text(label, if (fill) Modifier else Modifier.width(IntrinsicSize.Max), style = AsusualType.label, maxLines = 1)
                }
            }
        }
    }
}

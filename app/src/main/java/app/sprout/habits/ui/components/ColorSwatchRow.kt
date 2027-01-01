package app.sprout.habits.ui.components

import app.sprout.habits.ui.theme.BorderThin
import app.sprout.habits.ui.theme.IconSizeChip
import app.sprout.habits.ui.theme.PickedRingStroke
import androidx.compose.runtime.remember
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.BoxWithConstraints
import app.sprout.habits.ui.theme.TouchTarget
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.sprout.habits.R

@Immutable
data class Swatch(val color: Color, val onColor: Color, val label: String)

/** A habit colour: a 36 dp circle, the picked one in a 46 dp ring with a gap between them. */
val SwatchSize = 36.dp
val SwatchRingSize = 46.dp

/**
 * The habit colours in one row that share the width evenly. The picked one gets a check and a ring
 * in its own colour. On a narrow phone the circles shrink, so the ring never touches the next one.
 */
@Composable
fun ColorSwatchRow(swatches: List<Swatch>, selected: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    val haptics = LocalHapticFeedback.current
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val ring = SwatchRingSize - SwatchSize
        val size = minOf(SwatchSize, maxWidth / swatches.size - ring / 2 - BorderThin)
        Row(verticalAlignment = Alignment.CenterVertically) {
            swatches.forEachIndexed { i, swatch ->
                val isSelected = i == selected
                Box(
                    Modifier
                        .weight(1f)
                        .height(TouchTarget)
                        .selectable(isSelected, remember { MutableInteractionSource() }, indication = null, role = Role.RadioButton) { if (!isSelected) haptics.tick(); onSelect(i) }
                        .semantics { contentDescription = swatch.label },
                    contentAlignment = Alignment.Center,
                ) {
                    // The ring may be wider than its share of the row.
                    if (isSelected) Box(Modifier.requiredSize(size + ring).border(PickedRingStroke, swatch.color, CircleShape))
                    Box(Modifier.size(size).background(swatch.color, CircleShape), contentAlignment = Alignment.Center) {
                        if (isSelected) {
                            Icon(painterResource(R.drawable.ic_check), contentDescription = null, tint = swatch.onColor, modifier = Modifier.size(IconSizeChip))
                        }
                    }
                }
            }
        }
    }
}

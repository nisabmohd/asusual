package app.sprout.habits.ui.edit

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import app.sprout.habits.R
import app.sprout.habits.data.HABIT_HUES
import app.sprout.habits.data.HabitIcon
import app.sprout.habits.ui.components.AsusualButton
import app.sprout.habits.ui.components.AsusualSheet
import app.sprout.habits.ui.components.ButtonRole
import app.sprout.habits.ui.components.ColorSwatchRow
import app.sprout.habits.ui.components.SectionGapAbove
import app.sprout.habits.ui.components.SectionGapBelow
import app.sprout.habits.ui.components.SectionHeader
import app.sprout.habits.ui.components.SheetActionGap
import app.sprout.habits.ui.components.SheetHeader
import app.sprout.habits.ui.components.SheetSidePadding
import app.sprout.habits.ui.components.Swatch
import app.sprout.habits.ui.components.sheetBottomPadding
import app.sprout.habits.ui.theme.AsusualType
import app.sprout.habits.ui.theme.BorderThin
import app.sprout.habits.ui.theme.IconLabelGap
import app.sprout.habits.ui.theme.IconSizeChip
import app.sprout.habits.ui.theme.PillShape
import app.sprout.habits.ui.theme.SmallButtonHeight
import app.sprout.habits.ui.theme.Space12
import app.sprout.habits.ui.theme.Space16
import app.sprout.habits.ui.theme.TouchTarget
import app.sprout.habits.ui.theme.habitColors

private const val ICONS_PER_ROW = 6

/**
 * Icon and colour (design 2026-12-31, 26), from the habit's tile in New and Edit habit: twelve
 * icons, All icons for the rest, and the eight colours. A tap shows on the form at once; Done and
 * closing the sheet are the same.
 */
@Composable
fun IconColorSheet(icon: HabitIcon, hue: Int, onIcon: (HabitIcon) -> Unit, onHue: (Int) -> Unit, onDismiss: () -> Unit) {
    val colors = habitColors(hue.toFloat())
    var pickingFromAll by rememberSaveable { mutableStateOf(false) }

    AsusualSheet(onDismissRequest = onDismiss) {
        SheetHeader(stringResource(R.string.icon_and_color))
        Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()).padding(horizontal = SheetSidePadding)) {
            SectionHeader(stringResource(R.string.icon), Modifier.padding(bottom = SectionGapBelow))
            Column(verticalArrangement = Arrangement.spacedBy(Space12)) {
                HabitIcon.suggestedFor(icon).chunked(ICONS_PER_ROW).forEach { row ->
                    // The tiles share what is left between them: the outer two sit at the sheet's sides.
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        row.forEach { IconTile(it, selected = it == icon, colors = colors) { onIcon(it) } }
                    }
                }
            }
            AllIconsChip(Modifier.padding(top = SectionGapBelow)) { pickingFromAll = true }
            SectionHeader(stringResource(R.string.color), Modifier.padding(top = SectionGapAbove, bottom = SectionGapBelow))
            ColorSwatchRow(
                swatches = HABIT_HUES.map { h -> habitColors(h.toFloat()).let { Swatch(it.solid, it.on, colorName(h)) } },
                selected = HABIT_HUES.indexOf(hue),
                onSelect = { i -> onHue(HABIT_HUES[i]) },
            )
        }
        AsusualButton(
            stringResource(R.string.action_done),
            ButtonRole.Primary,
            onClick = onDismiss,
            modifier = Modifier.fillMaxWidth().padding(horizontal = SheetSidePadding).padding(top = SheetActionGap).sheetBottomPadding(),
        )
    }

    if (pickingFromAll) {
        IconPickerSheet(
            current = icon,
            colors = colors,
            onPick = { onIcon(it); pickingFromAll = false },
            onDismiss = { pickingFromAll = false },
        )
    }
}

/** A 40 dp outlined pill in a 48 dp touch area. */
@Composable
private fun AllIconsChip(modifier: Modifier, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Box(modifier.heightIn(min = TouchTarget).clip(PillShape).clickable(role = Role.Button, onClick = onClick), contentAlignment = Alignment.Center) {
        Row(
            Modifier.height(SmallButtonHeight).border(BorderThin, colors.outline, PillShape).padding(horizontal = Space16),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(IconLabelGap),
        ) {
            Icon(painterResource(R.drawable.ic_search), contentDescription = null, tint = colors.onSurface, modifier = Modifier.size(IconSizeChip))
            Text(stringResource(R.string.all_icons), style = AsusualType.label, color = colors.onSurface)
        }
    }
}

/** Names TalkBack reads for the habit colors. */
@Composable
private fun colorName(hue: Int) = stringResource(
    when (hue) {
        275 -> R.string.color_purple
        215 -> R.string.color_blue
        192 -> R.string.color_teal
        150 -> R.string.color_green
        95 -> R.string.color_lime
        38 -> R.string.color_gold
        12 -> R.string.color_rust
        330 -> R.string.color_pink
        else -> R.string.color_color
    },
)

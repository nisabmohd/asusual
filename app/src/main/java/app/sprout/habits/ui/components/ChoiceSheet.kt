package app.sprout.habits.ui.components

import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.foundation.clickable
import app.sprout.habits.ui.theme.IconSizeSmall
import app.sprout.habits.ui.theme.IconLabelGap
import app.sprout.habits.ui.theme.IconSizeTiny
import app.sprout.habits.ui.theme.RowMinHeight
import app.sprout.habits.ui.theme.Space8
import app.sprout.habits.ui.theme.TrailingGap
import androidx.compose.ui.text.font.FontFamily
import app.sprout.habits.ui.theme.AsusualType
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.takeOrElse
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp

/**
 * A bottom sheet for picking one option (Language, Week starts on): the title, then full-width
 * [ChoiceRow]s that scroll, then an optional [footer] that stays below them.
 */
@Composable
fun ChoiceSheet(
    title: String,
    onDismiss: () -> Unit,
    subtitle: String? = null,
    footer: (@Composable () -> Unit)? = null,
    rows: @Composable ColumnScope.() -> Unit,
) {
    AsusualSheet(onDismissRequest = onDismiss) {
        SheetHeader(title, subtitle)
        Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()).selectableGroup(), content = rows)
        if (footer != null) footer() else Spacer(Modifier.sheetBottomPadding())
    }
}

/**
 * One option: title with an optional line under it, the radio on the right; the chosen one is tinted.
 * Picking another one ticks here, so callers add no haptic of their own.
 * [fontFamily] draws the text in that font (the font sheet shows each font in itself).
 */
@Composable
fun ChoiceRow(
    title: String,
    subtitle: String?,
    selected: Boolean,
    fontFamily: FontFamily? = null,
    /** A 16 dp icon before the line, and its colour (the alarm sound's "Playing"). */
    subtitleIcon: Int? = null,
    subtitleColor: Color = Color.Unspecified,
    trailing: (@Composable () -> Unit)? = null,
    onClick: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val haptics = LocalHapticFeedback.current
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = RowMinHeight)
            .background(if (selected) colors.surfaceContainerHigh else Color.Transparent)
            .selectable(selected, role = Role.RadioButton) { if (!selected) haptics.tick(); onClick() }
            // Edge to edge, the text at the sheet's title inset (docs/DESIGN-RULES.md → 4).
            .padding(horizontal = SheetTitleInset, vertical = Space8),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(TrailingGap),
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(TitleLineGap)) {
            Text(title, style = AsusualType.cardTitle.copy(fontFamily = fontFamily ?: AsusualType.cardTitle.fontFamily), color = colors.onSurface)
            subtitle?.let {
                val color = subtitleColor.takeOrElse { colors.onSurfaceVariant }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(IconLabelGap)) {
                    subtitleIcon?.let { icon -> Icon(painterResource(icon), contentDescription = null, tint = color, modifier = Modifier.size(IconSizeTiny)) }
                    Text(it, style = AsusualType.supporting.copy(fontFamily = fontFamily ?: AsusualType.supporting.fontFamily), color = color)
                }
            }
        }
        trailing?.invoke()
        RadioButton(selected = selected, onClick = null)
    }
}

/** A row under the [ChoiceRow]s that opens something instead ([icon]: a chevron, or ↗ outside Asusual); tinted like them when [selected]. */
@Composable
fun ChoiceLinkRow(title: String, subtitle: String, icon: Int, selected: Boolean = false, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = RowMinHeight)
            .background(if (selected) colors.surfaceContainerHigh else Color.Transparent)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = SheetTitleInset, vertical = Space8),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(TrailingGap),
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(TitleLineGap)) {
            Text(title, style = AsusualType.cardTitle, color = colors.onSurface)
            Text(subtitle, style = AsusualType.supporting, color = colors.onSurfaceVariant)
        }
        Icon(painterResource(icon), contentDescription = null, tint = colors.onSurfaceVariant, modifier = Modifier.size(IconSizeSmall))
    }
}

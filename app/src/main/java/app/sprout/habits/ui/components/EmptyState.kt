package app.sprout.habits.ui.components

import kotlin.math.roundToInt
import app.sprout.habits.ui.theme.FabListEndPadding
import app.sprout.habits.ui.theme.EmptyTileTop
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.layout.layout
import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import app.sprout.habits.ui.theme.AsusualType
import app.sprout.habits.ui.theme.EmptyIconSize
import app.sprout.habits.ui.theme.EmptySidePadding
import app.sprout.habits.ui.theme.EmptyTileShape
import app.sprout.habits.ui.theme.EmptyTileSize
import app.sprout.habits.ui.theme.Space24
import app.sprout.habits.ui.theme.Space8
import app.sprout.habits.ui.theme.habitColors

/**
 * Nothing to show, the same on every screen (design 2026-12-24): a 96 dp tile with an icon, a title,
 * a line, and an optional button. The tile is primaryContainer, or the soft colour of [hue] when the
 * list is filtered by one habit.
 *
 * It fills the space under a tab's header ([modifier] is the column's weight) and puts the tile at the
 * same height of the tab everywhere ([EmptyTileTop]), whatever the header, the text or the button take,
 * so the picture doesn't jump between tabs. Only where that would push it under Add note does it move up.
 */
@Composable
fun EmptyState(
    @DrawableRes icon: Int,
    title: String,
    text: String,
    modifier: Modifier = Modifier,
    hue: Float? = null,
    action: String? = null,
    actionRole: ButtonRole = ButtonRole.Primary,
    onAction: () -> Unit = {},
) {
    val colors = MaterialTheme.colorScheme
    val (tile, ink) = hue?.let { habitColors(it).let { hc -> hc.soft to hc.ink } } ?: (colors.primaryContainer to colors.onPrimaryContainer)
    Column(modifier.fillMaxWidth().atEmptyTileTop().padding(horizontal = EmptySidePadding), horizontalAlignment = Alignment.CenterHorizontally) {
        HabitTile(icon, tile, ink, shape = EmptyTileShape, size = EmptyTileSize, iconSize = EmptyIconSize)
        Text(title, style = AsusualType.title, color = colors.onSurface, textAlign = TextAlign.Center, modifier = Modifier.padding(top = Space24))
        Text(text, style = AsusualType.supporting, color = colors.onSurfaceVariant, textAlign = TextAlign.Center, modifier = Modifier.padding(top = Space8))
        if (action != null) AsusualButton(action, actionRole, onClick = onAction, modifier = Modifier.padding(top = Space24))
    }
}

/** Fills the height it is given and places the content [EmptyTileTop] down the parent, which is the whole tab. */
private fun Modifier.atEmptyTileTop() = layout { measurable, constraints ->
    val content = measurable.measure(constraints.copy(minHeight = 0))
    val room = constraints.maxHeight
    layout(content.width, room) {
        val here = coordinates
        val tab = here?.parentLayoutCoordinates?.size?.height ?: room
        val top = (tab * EmptyTileTop).roundToInt() - (here?.positionInParent()?.y ?: 0f).roundToInt()
        val lowest = room - FabListEndPadding.roundToPx() - content.height
        content.place(0, top.coerceAtMost(lowest).coerceAtLeast(0))
    }
}

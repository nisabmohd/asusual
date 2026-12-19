package app.sprout.habits.ui.components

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
 * list is filtered by one habit. The caller centres it.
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
    Column(modifier.fillMaxWidth().padding(horizontal = EmptySidePadding), horizontalAlignment = Alignment.CenterHorizontally) {
        HabitTile(icon, tile, ink, shape = EmptyTileShape, size = EmptyTileSize, iconSize = EmptyIconSize)
        Text(title, style = AsusualType.title, color = colors.onSurface, textAlign = TextAlign.Center, modifier = Modifier.padding(top = Space24))
        Text(text, style = AsusualType.supporting, color = colors.onSurfaceVariant, textAlign = TextAlign.Center, modifier = Modifier.padding(top = Space8))
        if (action != null) AsusualButton(action, actionRole, onClick = onAction, modifier = Modifier.padding(top = Space24))
    }
}

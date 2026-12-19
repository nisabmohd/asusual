package app.sprout.habits.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.takeOrElse
import app.sprout.habits.ui.theme.AsusualType
import app.sprout.habits.ui.theme.RowPadding
import app.sprout.habits.ui.theme.TileTextGap

/**
 * A row with a 40 dp icon tile, a title and a line (How to use, Connect your apps, Write about):
 * the caller gives it its background, shape and click, and what goes on the right.
 */
@Composable
fun TileRow(
    @DrawableRes icon: Int,
    title: String,
    line: String,
    modifier: Modifier = Modifier,
    tile: Color = Color.Unspecified,
    ink: Color = Color.Unspecified,
    padding: PaddingValues = RowPadding,
    trailing: @Composable RowScope.() -> Unit = {},
) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier.fillMaxWidth().heightIn(min = ActionRowTwoLineHeight).padding(padding),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(TileTextGap),
    ) {
        HabitTile(
            icon, tile.takeOrElse { colors.surfaceContainerHigh }, ink.takeOrElse { colors.onSurface },
            size = ActionTileSize, iconSize = ActionIconSize,
        )
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(TitleLineGap)) {
            Text(title, style = AsusualType.cardTitle, color = colors.onSurface)
            Text(line, style = AsusualType.supporting, color = colors.onSurfaceVariant)
        }
        trailing()
    }
}

package app.sprout.habits.ui.components

import app.sprout.habits.ui.theme.TabHeaderPadding
import app.sprout.habits.ui.theme.HeaderButtonSize
import app.sprout.habits.ui.theme.IconSizeTiny
import app.sprout.habits.ui.theme.ItemGap
import app.sprout.habits.ui.theme.SectionHeaderInset
import app.sprout.habits.ui.theme.Space16
import app.sprout.habits.ui.theme.Space8
import app.sprout.habits.ui.theme.TouchTarget
import app.sprout.habits.ui.theme.AsusualType
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import app.sprout.habits.R
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.material3.Text

/**
 * The header of every tab (Today, Habits, Journal, Insights, More), so the title sits at the same
 * place on each: the 28sp title centred on the 48 dp round [actions] ([HeaderIconButton]), and an
 * optional [subtitle] (the date on Today) on the line below it.
 *
 * Each tab wraps it in [TabHeaderPadding], so there are always 16 dp between the header (or its
 * filter chips) and the first card.
 */
@Composable
fun TabHeader(
    title: String,
    subtitle: String? = null,
    actions: @Composable RowScope.() -> Unit = {},
) {
    val colors = MaterialTheme.colorScheme
    Row(
        Modifier.fillMaxWidth().padding(start = SectionHeaderInset, top = Space8),
        verticalAlignment = Alignment.Top,
    ) {
        Column(Modifier.weight(1f)) {
            Box(Modifier.heightIn(min = HeaderButtonSize), contentAlignment = Alignment.CenterStart) {
                Text(title, style = AsusualType.screenTitle, color = colors.onBackground)
            }
            if (subtitle != null) {
                Text(subtitle, style = AsusualType.supporting, color = colors.onSurfaceVariant)
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(ItemGap), content = actions)
    }
}

/**
 * A small round ✕ ([size] wide) whose touch target is still 48 dp: the target overflows the
 * button's own bounds, so the line it sits in keeps its height.
 */
@Composable
fun SmallClearButton(label: String, size: Dp, container: Color, content: Color, onClick: () -> Unit) {
    Box(Modifier.size(size), contentAlignment = Alignment.Center) {
        Box(
            Modifier.requiredSize(TouchTarget).clip(CircleShape).clickable(onClickLabel = label, role = Role.Button, onClick = onClick).semantics { contentDescription = label },
            contentAlignment = Alignment.Center,
        ) {
            Box(Modifier.size(size).background(container, CircleShape), contentAlignment = Alignment.Center) {
                Icon(painterResource(R.drawable.ic_close), contentDescription = null, tint = content, modifier = Modifier.size(IconSizeTiny))
            }
        }
    }
}

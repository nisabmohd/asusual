package app.sprout.habits.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import app.sprout.habits.R
import app.sprout.habits.ui.theme.BorderThick
import app.sprout.habits.ui.theme.IconSizeTiny
import app.sprout.habits.ui.theme.RoundCheckSize

/** The check in a list where several can be picked (docs/DESIGN-RULES.md, 21). Its row is the toggle. */
@Composable
fun RoundCheck(on: Boolean, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    Box(
        modifier.size(RoundCheckSize).then(if (on) Modifier.background(colors.primary, CircleShape) else Modifier.border(BorderThick, colors.onSurfaceVariant, CircleShape)),
        contentAlignment = Alignment.Center,
    ) {
        if (on) Icon(painterResource(R.drawable.ic_check), contentDescription = null, tint = colors.onPrimary, modifier = Modifier.size(IconSizeTiny))
    }
}

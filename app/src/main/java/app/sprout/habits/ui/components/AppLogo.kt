package app.sprout.habits.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import app.sprout.habits.R

/** Asusual's logo as on the launcher: the white wave on the logo's green, the same in every theme. */
@Composable
fun AppLogo(size: Dp, shape: Shape, modifier: Modifier = Modifier) {
    Box(modifier.size(size).background(colorResource(R.color.asusual_primary), shape), contentAlignment = Alignment.Center) {
        Icon(painterResource(R.drawable.ic_asusual), contentDescription = null, tint = Color.White, modifier = Modifier.size(size * MARK_SHARE))
    }
}

/** The wave takes 42 of the 72 dp a launcher shows, and 20 of its drawable's 24 units. */
private const val MARK_SHARE = 0.7f

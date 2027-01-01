package app.sprout.habits.ui.today

import app.sprout.habits.ui.theme.IconSizeSmall
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import app.sprout.habits.R
import app.sprout.habits.data.Settings
import app.sprout.habits.ui.components.TitleLineGap
import app.sprout.habits.ui.theme.AsusualType
import app.sprout.habits.ui.theme.CardContentGap
import app.sprout.habits.ui.theme.CardPadding
import app.sprout.habits.ui.theme.CardShape
import app.sprout.habits.ui.theme.FeatureIconSize
import app.sprout.habits.ui.theme.SmallButtonHeight
import app.sprout.habits.ui.theme.Space16
import app.sprout.habits.ui.theme.Space8
import app.sprout.habits.ui.theme.TouchTarget
import app.sprout.habits.ui.theme.inkOnContainerTile

/** Today's card is for the first days only; every extra is in More. */
private const val CARD_DAYS = 7L

internal fun showsFeaturesCard(settings: Settings, now: Long): Boolean =
    !settings.featuresCardHidden && settings.firstOpenAt != null && now - settings.firstOpenAt < CARD_DAYS * 24 * 60 * 60 * 1000

/**
 * "Want more?", one quiet offer under the score card in the first days (design 2026-12-31, 25):
 * primaryContainer like every info row, so it doesn't look like a habit. Not now puts it
 * away for good, and so does closing the sheet that Have a look opens ([MakeItYoursSheet]).
 */
@Composable
fun FeaturesCard(onNotNow: () -> Unit, onLook: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val ink = colors.onPrimaryContainer
    Column(Modifier.fillMaxWidth().background(colors.primaryContainer, CardShape).padding(CardPadding)) {
        Box(Modifier.size(FeatureIconSize).background(colors.surfaceContainerLowest, CircleShape), contentAlignment = Alignment.Center) {
            Icon(painterResource(R.drawable.ic_features), contentDescription = null, tint = colors.inkOnContainerTile, modifier = Modifier.size(IconSizeSmall))
        }
        Column(Modifier.padding(top = CardContentGap), verticalArrangement = Arrangement.spacedBy(TitleLineGap)) {
            Text(stringResource(R.string.features_card_title), style = AsusualType.cardTitle, color = ink)
            Text(stringResource(R.string.features_card_line), style = AsusualType.supporting, color = ink)
        }
        Row(Modifier.fillMaxWidth().padding(top = Space8), horizontalArrangement = Arrangement.End) {
            CardAction(stringResource(R.string.not_now), Color.Transparent, ink, onNotNow)
            CardAction(stringResource(R.string.features_card_see), colors.surfaceContainerLowest, colors.inkOnContainerTile, onLook)
        }
    }
}

/** A 40 dp pill in a 48 dp touch area. */
@Composable
private fun CardAction(label: String, container: Color, ink: Color, onClick: () -> Unit) {
    Box(Modifier.heightIn(min = TouchTarget).clip(CircleShape).clickable(role = Role.Button, onClick = onClick), contentAlignment = Alignment.Center) {
        Box(Modifier.height(SmallButtonHeight).background(container, CircleShape).padding(horizontal = Space16), contentAlignment = Alignment.Center) {
            Text(label, style = AsusualType.label, color = ink, maxLines = 1)
        }
    }
}

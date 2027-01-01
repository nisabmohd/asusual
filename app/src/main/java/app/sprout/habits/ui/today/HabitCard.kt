package app.sprout.habits.ui.today

import app.sprout.habits.ui.theme.Space4
import app.sprout.habits.notify.clockText
import app.sprout.habits.ui.theme.tabular
import app.sprout.habits.ui.theme.IconSizeTiny
import app.sprout.habits.ui.theme.IconLabelGap
import app.sprout.habits.ui.components.confirm
import app.sprout.habits.ui.components.tick
import app.sprout.habits.ui.theme.BorderThick
import app.sprout.habits.ui.theme.CheckCircleSize
import app.sprout.habits.ui.theme.ChipHeight
import app.sprout.habits.ui.theme.HabitCardMinHeight
import app.sprout.habits.ui.theme.HabitCardPadding
import app.sprout.habits.ui.theme.IconSizeSmall
import app.sprout.habits.ui.theme.Space12
import app.sprout.habits.ui.theme.TileTextGap
import app.sprout.habits.ui.theme.TouchTarget
import app.sprout.habits.ui.theme.TrailingGap
import app.sprout.habits.ui.components.TitleLineGap
import app.sprout.habits.ui.components.ProgressRing
import app.sprout.habits.ui.components.HabitTile
import app.sprout.habits.ui.components.toggle
import app.sprout.habits.ui.theme.AsusualType
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.sprout.habits.R
import app.sprout.habits.domain.DayOutcome
import app.sprout.habits.ui.theme.HabitColors
import app.sprout.habits.ui.theme.habitColors
import kotlin.math.roundToInt
val HabitCardShape = RoundedCornerShape(22.dp)

/**
 * One habit on one day, in one of four states (see design/habit-card-states-and-gestures.png).
 * The tonal fill behind the content grows with progress: full when done, part-way when partial.
 */
@Composable
fun HabitCard(
    habit: HabitRowUi,
    onToggle: () -> Unit,
    onLongPress: () -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onStopTimer: () -> Unit = {},
) {
    val haptics = LocalHapticFeedback.current
    val colors = MaterialTheme.colorScheme
    val hc = habitColors(habit.hue)
    val skipped = habit.outcome == DayOutcome.SKIP
    val elapsed = habit.timer?.let { rememberElapsed(it) }
    val fillFraction = when {
        elapsed != null -> timerProgress(elapsed, habit)
        // A limit never fills the card up on the day: that would look like progress (design 2026-12-24).
        habit.limitPercent != null && habit.outcome != DayOutcome.DONE -> 0f
        else -> when (habit.outcome) {
        DayOutcome.DONE -> 1f
        DayOutcome.PARTIAL -> habit.progress
        else -> 0f
        }
    }
    Box(
        modifier
            .fillMaxWidth()
            // Grows with large text instead of clipping it.
            .heightIn(min = HabitCardMinHeight)
            .height(IntrinsicSize.Min)
            .clip(HabitCardShape)
            .background(if (skipped) colors.surfaceContainerHigh else colors.surfaceContainerLowest)
            .combinedClickable(
                onLongClickLabel = stringResource(R.string.log_amount),
                onLongClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    onLongPress()
                },
                onClickLabel = stringResource(R.string.open_habit, habit.name),
                onClick = onClick,
            ),
    ) {
        if (fillFraction > 0f) {
            Box(
                Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(fillFraction)
                    .background(if (habit.outcome == DayOutcome.DONE && elapsed == null) hc.done else hc.soft),
            )
        }
        Row(
            Modifier.fillMaxWidth().heightIn(min = HabitCardMinHeight).padding(HabitCardPadding),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconTile(habit, hc)
            Spacer(Modifier.width(TileTextGap))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(TitleLineGap)) {
                Text(
                    habit.name,
                    style = AsusualType.cardTitle,
                    color = colors.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(IconLabelGap)) {
                    if (habit.weekDone) {
                        Box(Modifier.size(IconSizeTiny).background(hc.solid, CircleShape), contentAlignment = Alignment.Center) {
                            Icon(painterResource(R.drawable.ic_check), contentDescription = null, tint = hc.on, modifier = Modifier.size(Space12))
                        }
                    }
                    if (habit.fromHealth && elapsed == null) {
                        Icon(painterResource(R.drawable.ic_sym_favorite), contentDescription = stringResource(R.string.health_from), tint = colors.onSurfaceVariant, modifier = Modifier.size(IconSizeTiny))
                    }
                    Text(
                        if (elapsed != null) stringResource(R.string.timer_line, clockText(elapsed), habit.timerGoal) else habit.subtitle,
                        style = if (elapsed != null) AsusualType.supporting.tabular() else AsusualType.supporting,
                        // Over its limit, the line is an error until it is back under.
                        color = when {
                            (habit.limitPercent ?: 0) > 100 -> colors.error
                            habit.outcome == DayOutcome.DONE && !habit.weekDone -> colors.onSurface
                            else -> colors.onSurfaceVariant
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Spacer(Modifier.width(TrailingGap))
            if (elapsed != null) {
                CircleButton(stringResource(R.string.timer_stop_for, habit.name), { haptics.confirm(); onStopTimer() }) {
                    ProgressRing(timerProgress(elapsed, habit), habit.hue, "", icon = R.drawable.ic_stop)
                }
            } else TrailingControl(habit, hc) {
                if (habit.limitPercent != null) haptics.tick() else haptics.toggle(habit.outcome != DayOutcome.DONE)
                onToggle()
            }
        }
    }
}

@Composable
private fun IconTile(habit: HabitRowUi, hc: HabitColors) {
    val colors = MaterialTheme.colorScheme
    val (tile, tint) = when (habit.outcome) {
        DayOutcome.DONE -> hc.solid to hc.on
        DayOutcome.PARTIAL -> hc.mid to hc.ink
        DayOutcome.SKIP -> colors.surfaceContainerLowest to colors.onSurfaceVariant
        DayOutcome.OPEN -> hc.soft to hc.ink
    }
    HabitTile(habit.icon, tile, tint)
}

@Composable
private fun TrailingControl(habit: HabitRowUi, hc: HabitColors, onToggle: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val label = stringResource(if (habit.outcome == DayOutcome.DONE) R.string.mark_not_done else R.string.mark_done, habit.name)
    // A limit's ring fills towards it; tapping it logs an amount.
    if (habit.limitPercent != null && habit.outcome == DayOutcome.OPEN) {
        CircleButton(stringResource(R.string.log_amount), onToggle) {
            // The % only once it's over: under a limit there is nothing to work towards.
            val percent = stringResource(R.string.percent, habit.limitPercent)
            ProgressRing(habit.progress, habit.hue, if (habit.limitPercent > 100) percent else "", description = percent)
        }
        return
    }
    when (habit.outcome) {
        DayOutcome.SKIP -> Box(
            // The round buttons' 4 dp, so the chip ends where their circles do.
            Modifier
                .padding(end = Space4)
                .height(ChipHeight)
                .background(colors.surfaceContainerLowest, CircleShape)
                .padding(horizontal = Space12),
            contentAlignment = Alignment.Center,
        ) {
            Text(stringResource(R.string.outcome_skipped), style = AsusualType.label, color = colors.onSurface)
        }

        DayOutcome.DONE -> CircleButton(label, onToggle) {
            Box(Modifier.size(CheckCircleSize).background(hc.solid, CircleShape), contentAlignment = Alignment.Center) {
                Icon(painterResource(R.drawable.ic_check), contentDescription = null, tint = hc.on, modifier = Modifier.size(IconSizeSmall))
            }
        }

        // A ring (4 dp stroke, round cap) in the habit's solid colour on its mid tone, which
        // stays visible on the card's soft fill, with the % inside. It toggles Done like the circles.
        DayOutcome.PARTIAL -> CircleButton(label, onToggle) {
            ProgressRing(habit.progress, habit.hue, stringResource(R.string.percent, (habit.progress * 100).roundToInt()))
        }

        DayOutcome.OPEN -> CircleButton(label, onToggle) {
            Box(Modifier.size(CheckCircleSize).border(BorderThick, if (habit.weekDone) colors.outlineVariant else hc.solid, CircleShape), contentAlignment = Alignment.Center) {
                if (habit.weekDone) Icon(painterResource(R.drawable.ic_check), contentDescription = null, tint = colors.onSurfaceVariant, modifier = Modifier.size(IconSizeSmall))
            }
        }
    }
}

private fun timerProgress(elapsed: Long, habit: HabitRowUi): Float =
    if (habit.timerTarget > 0) (elapsed.toFloat() / habit.timerTarget).coerceIn(0f, 1f) else 0f

/** 48 dp touch target around the visible circle. */
@Composable
private fun CircleButton(label: String, onClick: () -> Unit, content: @Composable () -> Unit) {
    IconButton(
        onClick = onClick,
        modifier = Modifier.size(TouchTarget).semantics { contentDescription = label },
    ) {
        content()
    }
}

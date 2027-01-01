package app.sprout.habits.ui.today

import app.sprout.habits.ui.LocalFeatures
import app.sprout.habits.data.Feature
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.AnnotatedString
import app.sprout.habits.rememberStrings
import app.sprout.habits.ui.components.Segments
import app.sprout.habits.notify.LocalHabitTimer
import app.sprout.habits.notify.RunningTimer
import app.sprout.habits.notify.clockText
import app.sprout.habits.notify.timedAmount
import app.sprout.habits.ui.theme.tabular
import app.sprout.habits.ui.theme.TimerBarHeight
import app.sprout.habits.ui.theme.TouchTarget
import app.sprout.habits.ui.theme.HabitColors
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.clip
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch
import app.sprout.habits.ui.theme.IconLabelGap
import app.sprout.habits.ui.theme.IconSize
import app.sprout.habits.ui.theme.IconSizeChip
import app.sprout.habits.ui.theme.SmallButtonHeight
import app.sprout.habits.ui.theme.Space12
import app.sprout.habits.ui.theme.Space20
import app.sprout.habits.ui.theme.TileTextGap
import app.sprout.habits.ui.components.TitleLineGap
import app.sprout.habits.ui.components.HabitTile
import app.sprout.habits.ui.components.confirm
import app.sprout.habits.ui.components.stepTick
import app.sprout.habits.ui.components.tick
import androidx.compose.ui.platform.LocalHapticFeedback
import app.sprout.habits.ui.theme.AsusualType
import androidx.compose.ui.res.stringResource
import app.sprout.habits.ui.components.AsusualSheet
import androidx.compose.foundation.background
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.material3.FilledTonalButton
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import kotlinx.coroutines.delay
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import app.sprout.habits.R
import app.sprout.habits.ui.components.sheetBottomPadding
import app.sprout.habits.ui.components.SheetSidePadding
import app.sprout.habits.ui.components.ButtonPair
import app.sprout.habits.ui.components.NoteField
import app.sprout.habits.data.EntryStatus
import app.sprout.habits.data.TrackType
import app.sprout.habits.ui.theme.habitColors
import kotlin.math.roundToInt

/** Log sheet for one habit on one day: outcome, amount (stepper, slider) and an optional note. */
@OptIn(ExperimentalMaterial3Api::class)
/** The − / + step buttons: 52 dp circles. */
private val StepButtonSize = 52.dp

@Composable
fun LogSheet(
    sheet: LogSheetUi,
    onSave: (EntryStatus, Double, String) -> Unit,
    onUndo: () -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val hc = habitColors(sheet.hue)
    val hasAmount = sheet.trackType != TrackType.CHECK
    val step = sheet.step

    var status by rememberSaveable(sheet.habitId, sheet.day) { mutableStateOf(sheet.status) }
    var amount by rememberSaveable(sheet.habitId, sheet.day) { mutableDoubleStateOf(sheet.amount) }
    var note by rememberSaveable(sheet.habitId, sheet.day) { mutableStateOf(sheet.noteText) }

    // Right after a skip on a habit that asks for a note, the cursor waits in the note field.
    val noteFocus = remember { FocusRequester() }
    LaunchedEffect(sheet.habitId, sheet.day) {
        if (sheet.focusNote) {
            delay(300)
            // On a very slow phone the field may not be there yet; then a tap on it does the same.
            runCatching { noteFocus.requestFocus() }
        }
    }

    val haptics = LocalHapticFeedback.current

    // Duration habits can be timed today: the timer counts the amount up from what is there. With
    // Timer off in Habit options, one that still runs keeps its pill until it is stopped.
    val timerOn = Feature.TIMER in LocalFeatures.current
    val timer = LocalHabitTimer.current?.takeIf { sheet.isToday && sheet.minutesPerUnit != null }
    val perUnit = sheet.minutesPerUnit ?: 1.0
    val scope = rememberCoroutineScope()
    val running = timer?.running?.collectAsStateWithLifecycle()?.value?.takeIf { it.habitId == sheet.habitId && it.day == sheet.day }
    val elapsed = running?.let { rememberElapsed(it) }
    // Exactly where it was stopped, so Resume doesn't lose the seconds the amount rounds away.
    var stoppedAt by rememberSaveable(sheet.habitId, sheet.day) { mutableStateOf<Long?>(null) }

    fun timed(millis: Long) = timedAmount(millis, perUnit).let { if (sheet.atMost) it else it.coerceAtMost(sheet.target) }

    fun keepTime(timed: RunningTimer) {
        val millis = timed.elapsed(System.currentTimeMillis().coerceAtMost(timed.endsAt() - 1))
        stoppedAt = millis
        amount = timed(millis)
        status = if (sheet.atMost || amount >= sheet.target) EntryStatus.DONE else EntryStatus.PARTIAL
    }

    // The timer this sheet has seen running and not stopped itself.
    var timing by remember(sheet.habitId, sheet.day) { mutableStateOf<RunningTimer?>(null) }

    /** Stops this habit's timer, never another habit's, and keeps its time as the amount. */
    fun stopTimer() {
        if (running == null) return
        timing = null
        timer.stop()?.let(::keepTime)
    }

    // Stopped somewhere else (its notification, midnight): the sheet takes the time too, or Save
    // would put the amount from before over it.
    LaunchedEffect(running) {
        val ended = timing
        timing = running
        if (running == null && ended != null) keepTime(ended)
    }

    fun setAmount(value: Double, slider: Boolean = false) {
        // An amount stops at its goal; a limit can be passed.
        val next = if (sheet.atMost) value.coerceAtLeast(0.0) else value.coerceIn(0.0, sheet.target)
        // One tick per step the amount actually moves; none at either end.
        if (next != amount) { if (slider) haptics.stepTick() else haptics.tick() }
        amount = next
        status = if (sheet.atMost || amount >= sheet.target) EntryStatus.DONE else EntryStatus.PARTIAL
    }

    AsusualSheet(onDismissRequest = onDismiss) {
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = SheetSidePadding)
                .sheetBottomPadding()
                .imePadding(),
            verticalArrangement = Arrangement.spacedBy(Space20),
        ) {
            val timerPill: (@Composable () -> Unit)? = timer?.takeIf { timerOn || running != null }?.let {
                {
                    TimerPill(elapsed, resume = stoppedAt != null, showTime = !sheet.hasEntry) {
                        haptics.confirm()
                        if (running != null) stopTimer() else {
                            val from = stoppedAt?.takeIf { timed(it) == amount } ?: (amount * perUnit * 60_000).toLong()
                            stoppedAt = null
                            status = if (sheet.atMost || amount >= sheet.target) EntryStatus.DONE else EntryStatus.PARTIAL
                            scope.launch { timer.start(sheet.habitId, sheet.day, from) }
                        }
                    }
                }
            }
            // Clears the day back to not logged; only useful when something is logged.
            val undoPill: (@Composable () -> Unit)? = if (!sheet.hasEntry) null else {
                {
                    val clearLabel = if (sheet.isToday) stringResource(R.string.clear_today_entry, sheet.name) else stringResource(R.string.clear_entry_on, sheet.name, sheet.dayLabel)
                    FilledTonalButton(
                        onClick = {
                            // Nothing is logged after this, so nothing goes on counting either.
                            if (running != null) { timing = null; timer.stop() }
                            onUndo()
                        },
                        contentPadding = PaddingValues(horizontal = Space12),
                        modifier = Modifier.height(SmallButtonHeight).semantics { contentDescription = clearLabel },
                        colors = ButtonDefaults.filledTonalButtonColors(containerColor = colors.surfaceContainerHigh, contentColor = colors.onSurface),
                    ) {
                        Icon(painterResource(R.drawable.ic_undo), contentDescription = null, modifier = Modifier.size(IconSizeChip))
                        Spacer(Modifier.width(IconLabelGap))
                        Text(stringResource(R.string.action_undo), style = AsusualType.label)
                    }
                }
            }
            // One pill sits beside the name. With both, Undo keeps that place and the timer goes under the
            // number, or the name and goal wouldn't fit (design 2026-12-25, 24 · C).
            val twoPills = timerPill != null && undoPill != null
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(TileTextGap)) {
                // The same 44 dp tile as every habit card.
                HabitTile(sheet.icon, hc.soft, hc.ink)
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(TitleLineGap)) {
                    val lines = if (twoPills) 1 else Int.MAX_VALUE
                    Text(sheet.name, style = AsusualType.title, color = colors.onSurface, maxLines = lines, overflow = TextOverflow.Ellipsis)
                    Text(sheet.subtitle, style = AsusualType.supporting, color = colors.onSurfaceVariant, maxLines = lines, overflow = TextOverflow.Ellipsis)
                }
                (undoPill ?: timerPill)?.invoke()
            }

            // While the timer runs the goal decides: Partial until it is reached, then Done.
            val shownStatus = if (elapsed == null) status else if (sheet.atMost || timed(elapsed) >= sheet.target && elapsed >= sheet.target * perUnit * 60_000) EntryStatus.DONE else EntryStatus.PARTIAL
            // A limit is only kept or not: no Partial, and neither is picked once it's passed.
            val options = if (hasAmount && !sheet.atMost) {
                listOf(EntryStatus.DONE to stringResource(R.string.outcome_done), EntryStatus.PARTIAL to stringResource(R.string.outcome_partial), EntryStatus.SKIP to stringResource(R.string.outcome_skip))
            } else {
                listOf(EntryStatus.DONE to stringResource(R.string.outcome_done), EntryStatus.SKIP to stringResource(R.string.outcome_skip))
            }
            Segments(
                options,
                shownStatus.takeUnless { sheet.atMost && it == EntryStatus.DONE && amount > sheet.target },
                picked = hc.mid,
                onPicked = hc.ink,
            ) { value ->
                stopTimer()
                status = value
                if (value == EntryStatus.DONE) amount = if (sheet.atMost) amount.coerceAtMost(sheet.target) else sheet.target
                if (value == EntryStatus.PARTIAL && amount >= sheet.target) amount = (sheet.target - step).coerceAtLeast(0.0)
            }

            if (hasAmount && shownStatus != EntryStatus.SKIP) {
                // Whole minutes while it runs ("12" at 12:34); stopping rounds.
                val shown = if (elapsed == null) amount else timed(elapsed / 60_000 * 60_000)
                Column(verticalArrangement = Arrangement.spacedBy(Space12)) {
                    // With the timer under it, the number is the clock itself and nothing can be stepped.
                    val clock = elapsed?.takeIf { twoPills }
                    val strings = rememberStrings()
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (clock == null) StepButton(R.drawable.ic_minus, stringResource(R.string.less), enabled = elapsed == null) { setAmount(amount - step) }
                        Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                if (clock != null) AnnotatedString(clockText(clock)) else buildAnnotatedString {
                                    append(TodayViewModel.formatNumber(shown))
                                    withStyle(SpanStyle(fontSize = AsusualType.title.fontSize, color = colors.onSurfaceVariant)) {
                                        append(" / ${TodayViewModel.formatNumber(sheet.target)}")
                                    }
                                },
                                style = AsusualType.displayNumber.tabular(),
                                color = colors.onSurface,
                            )
                            // Paused until the amount is changed by hand.
                            val paused = twoPills && elapsed == null && stoppedAt?.let { timed(it) == amount } == true
                            Text(
                                if (clock != null) clockLine(sheet, shown, strings) else sheetLine(sheet, shown, running = elapsed != null, strings, paused),
                                style = AsusualType.label, color = colors.onSurfaceVariant,
                            )
                        }
                        if (clock == null) StepButton(R.drawable.ic_plus, stringResource(R.string.more), enabled = elapsed == null) { setAmount(amount + step) }
                    }
                    if (twoPills) Box(Modifier.align(Alignment.CenterHorizontally)) { timerPill() }
                    if (elapsed != null) RunningBar((elapsed / (sheet.target * perUnit * 60_000)).toFloat(), hc) else {
                    val sliderSteps = (sheet.target / step).roundToInt() - 1
                    Slider(
                        value = amount.toFloat().coerceAtMost(sheet.target.toFloat()),
                        onValueChange = { setAmount((it / step).roundToInt() * step, slider = true) },
                        valueRange = 0f..sheet.target.toFloat(),
                        steps = if (sliderSteps in 1..100) sliderSteps else 0,
                        colors = SliderDefaults.colors(
                            thumbColor = hc.solid,
                            activeTrackColor = hc.solid,
                            inactiveTrackColor = hc.soft,
                            activeTickColor = hc.solid,
                            inactiveTickColor = hc.mid,
                        ),
                    )
                    }
                }
            }

            // Filled like New note's writing area, asking the question for the chosen outcome.
            NoteField(
                value = note,
                onValueChange = { note = it },
                placeholder = stringResource(
                    if (sheet.atMost && shownStatus != EntryStatus.SKIP) R.string.limit_note_hint else when (shownStatus) {
                        EntryStatus.DONE -> R.string.note_placeholder_done
                        EntryStatus.PARTIAL -> R.string.note_placeholder_partial
                        EntryStatus.SKIP -> R.string.note_placeholder_skipped
                    },
                ),
                modifier = Modifier.focusRequester(noteFocus),
            )

            ButtonPair(
                secondaryLabel = stringResource(R.string.action_cancel),
                onSecondary = onDismiss,
                primaryLabel = stringResource(R.string.action_save),
                onPrimary = {
                    haptics.confirm()
                    stopTimer()
                    onSave(status, amount, note)
                },
            )
        }
    }
}

@Composable
private fun StepButton(icon: Int, label: String, enabled: Boolean = true, onClick: () -> Unit) {
    FilledIconButton(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.size(StepButtonSize),
        colors = IconButtonDefaults.filledIconButtonColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            contentColor = MaterialTheme.colorScheme.onSurface,
            disabledContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.5f),
            disabledContentColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f),
        ),
    ) {
        Icon(painterResource(icon), contentDescription = label, modifier = Modifier.size(IconSize))
    }
}

/** Undo's pill for the timer: Timer, then Stop (tinted; the live time with [showTime], where the number doesn't have it), then Resume. */
@Composable
private fun TimerPill(elapsed: Long?, resume: Boolean, showTime: Boolean, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val on = elapsed != null
    val stop = stringResource(R.string.timer_stop)
    FilledTonalButton(
        onClick = onClick,
        shape = CircleShape,
        contentPadding = PaddingValues(horizontal = Space12),
        modifier = Modifier.height(SmallButtonHeight).then(if (on) Modifier.semantics { contentDescription = stop } else Modifier),
        colors = ButtonDefaults.filledTonalButtonColors(
            containerColor = if (on) colors.primaryContainer else colors.surfaceContainerHigh,
            contentColor = if (on) colors.onPrimaryContainer else colors.onSurface,
        ),
    ) {
        Icon(painterResource(if (on) R.drawable.ic_stop else R.drawable.ic_play), contentDescription = null, modifier = Modifier.size(IconSizeChip))
        Spacer(Modifier.width(IconLabelGap))
        Text(
            if (elapsed != null) { if (showTime) clockText(elapsed) else stop } else stringResource(if (resume) R.string.resume else R.string.timer),
            style = AsusualType.label.tabular(),
            maxLines = 1,
        )
    }
}

/** The slider's track without its handle: it fills by itself while the timer runs. */
@Composable
private fun RunningBar(progress: Float, hc: HabitColors) {
    Box(Modifier.fillMaxWidth().height(TouchTarget), contentAlignment = Alignment.CenterStart) {
        Box(Modifier.fillMaxWidth().height(TimerBarHeight).clip(CircleShape).background(hc.soft)) {
            Box(Modifier.fillMaxHeight().fillMaxWidth(progress.coerceIn(0f, 1f)).background(hc.solid, CircleShape))
        }
    }
}

/** The timer's time, once a second. */
@Composable
internal fun rememberElapsed(timer: RunningTimer): Long {
    var now by remember(timer) { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(timer) {
        while (true) {
            // Wakes just as the shown second changes.
            delay(1000 - timer.elapsed(System.currentTimeMillis()) % 1000)
            now = System.currentTimeMillis()
        }
    }
    return timer.elapsed(now)
}

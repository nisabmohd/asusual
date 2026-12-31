package app.sprout.habits.ui.edit

import app.sprout.habits.ui.LocalFeatures
import app.sprout.habits.data.Feature
import app.sprout.habits.ui.components.confirm
import app.sprout.habits.ui.components.SheetActionGap
import app.sprout.habits.data.HABIT_HUES
import app.sprout.habits.ui.components.Segments
import app.sprout.habits.ui.components.ChoiceSheet
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.offset
import app.sprout.habits.ui.components.AsusualButton
import app.sprout.habits.ui.components.SheetSidePadding
import app.sprout.habits.ui.components.sheetBottomPadding
import app.sprout.habits.ui.theme.Space20
import app.sprout.habits.ui.theme.Space16
import app.sprout.habits.data.HealthConnect
import app.sprout.habits.data.HealthSource
import app.sprout.habits.domain.Pause
import app.sprout.habits.ui.components.CustomRangeChip
import app.sprout.habits.ui.theme.ChipHeight
import app.sprout.habits.ui.theme.ChipShape
import app.sprout.habits.ui.theme.IconLabelGap
import app.sprout.habits.ui.theme.IconSizeTiny
import app.sprout.habits.ui.theme.IconSizeSmall
import app.sprout.habits.ui.theme.Space4
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import java.time.LocalDate
import app.sprout.habits.ui.theme.BorderThin
import app.sprout.habits.ui.theme.CardShape
import app.sprout.habits.ui.theme.DayCircleSize
import app.sprout.habits.ui.theme.DetailTileIconSize
import app.sprout.habits.ui.theme.DetailTileShape
import app.sprout.habits.ui.theme.DetailTileSize
import app.sprout.habits.ui.theme.FieldShape
import app.sprout.habits.ui.components.HabitTileShape
import app.sprout.habits.ui.theme.IconSize
import app.sprout.habits.ui.theme.ItemGap
import app.sprout.habits.ui.theme.RowPadding
import app.sprout.habits.ui.theme.ScreenPadding
import app.sprout.habits.ui.theme.SectionHeaderInset
import app.sprout.habits.ui.theme.Space12
import app.sprout.habits.ui.theme.Space2
import app.sprout.habits.ui.theme.Space24
import app.sprout.habits.ui.theme.Space8
import app.sprout.habits.ui.theme.TileTextGap
import app.sprout.habits.ui.theme.TopBarHeight
import app.sprout.habits.ui.theme.TopBarTitleGap
import app.sprout.habits.ui.theme.TopBarTopPadding
import app.sprout.habits.ui.theme.TouchTarget
import app.sprout.habits.ui.theme.TrailingGap
import app.sprout.habits.ui.components.TitleLineGap
import app.sprout.habits.ui.manage.ArchiveHabitSheet
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import app.sprout.habits.ui.components.HabitTile
import app.sprout.habits.ui.components.GroupGap
import app.sprout.habits.ui.components.SectionGapBelow
import app.sprout.habits.ui.components.SectionGapAbove
import app.sprout.habits.ui.components.SectionHeader
import app.sprout.habits.ui.components.toggle
import app.sprout.habits.ui.components.tick
import androidx.compose.ui.platform.LocalHapticFeedback
import app.sprout.habits.ui.theme.AsusualType
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.foundation.focusable
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.sprout.habits.R
import androidx.compose.foundation.selection.selectableGroup
import app.sprout.habits.ui.components.ChoiceRow
import app.sprout.habits.data.ReminderType
import app.sprout.habits.ui.alarm.AlarmSetupSheet
import app.sprout.habits.ui.alarm.rememberAlarmSetup
import app.sprout.habits.ui.components.ButtonPair
import app.sprout.habits.ui.components.ButtonRole
import app.sprout.habits.ui.components.groupedShape
import app.sprout.habits.ui.components.HeaderIconButton
import app.sprout.habits.ui.components.CappedFontScale
import app.sprout.habits.ui.components.ColorSwatchRow
import app.sprout.habits.ui.components.Swatch
import app.sprout.habits.data.HabitIcon
import app.sprout.habits.data.TrackType
import app.sprout.habits.notify.Notifications
import app.sprout.habits.notify.rememberNotificationPermission
import app.sprout.habits.ui.manage.DeleteHabitSheet
import app.sprout.habits.ui.theme.habitColors
import app.sprout.habits.ui.today.TodayViewModel
import java.time.DayOfWeek
import java.time.format.TextStyle
import java.util.Locale
import app.sprout.habits.ui.components.TimePickerSheet
@Composable
fun EditHabitScreen(viewModel: EditHabitViewModel, health: HealthConnect, onClose: () -> Unit, onDeleted: () -> Unit) {
    val form by viewModel.form.collectAsStateWithLifecycle()
    LaunchedEffect(viewModel) { viewModel.saved.collect { onClose() } }
    LaunchedEffect(viewModel) { viewModel.deleted.collect { onDeleted() } }
    if (!form.loaded) return
    var deleting by rememberSaveable { mutableStateOf(false) }
    var archiving by rememberSaveable { mutableStateOf(false) }
    var pausing by rememberSaveable { mutableStateOf(false) }
    val pause = viewModel.currentPause
    EditHabitContent(
        form = form,
        health = health,
        pause = pause,
        onPause = if (viewModel.isArchived) null else {
            { if (pause != null) viewModel.resume() else pausing = true }
        },
        onEdit = viewModel::edit,
        onToggleDay = viewModel::toggleDay,
        onSave = viewModel::save,
        onClose = onClose,
        archiveLabel = stringResource(if (viewModel.isArchived) R.string.restore else R.string.archive),
        // Archiving asks first; restoring just happens. Both offer Undo.
        onArchive = { if (viewModel.isArchived) viewModel.archive() else archiving = true },
        onDelete = { deleting = true },
    )
    if (deleting) {
        DeleteHabitSheet(form.name, onDelete = { deleting = false; viewModel.delete() }, onDismiss = { deleting = false })
    }
    if (pausing) {
        PauseSheet(form.name.trim(), form.weekStart, onPause = { pausing = false; viewModel.pause(it) }, onDismiss = { pausing = false })
    }
    if (archiving) {
        ArchiveHabitSheet(form.name, onArchive = { archiving = false; viewModel.archive() }, onDismiss = { archiving = false })
    }
}

@Composable
private fun EditHabitContent(
    form: HabitForm,
    health: HealthConnect,
    pause: Pause?,
    /** Pauses or resumes; null for an archived habit. */
    onPause: (() -> Unit)?,
    onEdit: ((HabitForm) -> HabitForm) -> Unit,
    onToggleDay: (DayOfWeek) -> Unit,
    onSave: () -> Unit,
    onClose: () -> Unit,
    archiveLabel: String,
    onArchive: () -> Unit,
    onDelete: () -> Unit,
) {
    val haptics = LocalHapticFeedback.current
    val colors = MaterialTheme.colorScheme
    val hc = habitColors(form.hue.toFloat())
    // The reminder time being set: its place in form.times, one past the end for a new one, or -1.
    var editingTime by rememberSaveable { mutableIntStateOf(-1) }
    // "Count it as": whether the number is a target or a limit.
    var countingAs by rememberSaveable { mutableStateOf(false) }
    var pickingHealth by rememberSaveable { mutableStateOf(false) }
    // Set up alarms (alarm-9a/b/c): from the Reminder card warning, or on picking Alarm in the sheet.
    var settingUpAlarms by rememberSaveable { mutableStateOf(false) }
    val alarmSetup = rememberAlarmSetup()
    // What is off in More → Features has no controls here; a habit that uses it keeps it.
    val features = LocalFeatures.current
    val alarms = Feature.ALARMS in features
    // The Reminder sheet's Notification / Alarm choice, set from the habit each time it opens.
    var type by rememberSaveable { mutableStateOf(form.reminderType) }
    // Tapping anything that isn't a text field ends typing, so the keyboard doesn't come back
    // on the Name field when a dialog closes or a switch flips. Focus moves to the screen itself
    // rather than being cleared: before Android 9, clearing focus hands it straight back to the
    // first text field and the keyboard pops up again.
    val focusSink = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    fun endTyping() {
        focusSink.requestFocus()
        keyboard?.hide()
    }
    fun edit(change: (HabitForm) -> HabitForm) {
        endTyping()
        onEdit(change)
    }
    val notifications = rememberNotificationPermission()
    val context = LocalContext.current
    var exactAlarms by remember { mutableStateOf(canScheduleExactAlarms(context)) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { exactAlarms = canScheduleExactAlarms(context) }
    /** Turning on anything that notifies asks for the permission first, if needed. */
    fun needsNotifications(on: Boolean) {
        if (on && !notifications.granted) notifications.request()
    }

    Column(Modifier.fillMaxSize().background(colors.background).statusBarsPadding().imePadding().focusRequester(focusSink).focusable()) {
        Row(
            Modifier.fillMaxWidth().height(TopBarHeight).padding(start = ScreenPadding, end = ScreenPadding, top = TopBarTopPadding),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            HeaderIconButton(R.drawable.ic_close, stringResource(R.string.action_close), onClick = onClose)
            Text(
                stringResource(if (form.isNew) R.string.new_habit else R.string.edit_habit),
                style = AsusualType.title,
                color = colors.onBackground,
                modifier = Modifier.weight(1f).padding(start = TopBarTitleGap),
            )
            HeaderIconButton(R.drawable.ic_check, stringResource(R.string.action_save), primary = true, enabled = form.canSave) { haptics.confirm(); onSave() }
        }

        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = ScreenPadding)
                .padding(top = Space8, bottom = Space24)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(SectionGapAbove),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                // The text field keeps 8 dp above its outline for the floating label; match it so the
                // tile lines up with the outline, not with the label space.
                Box(Modifier.padding(top = Space8).size(DetailTileSize).background(hc.soft, DetailTileShape), contentAlignment = Alignment.Center) {
                    Icon(painterResource(form.icon.drawable), contentDescription = null, tint = hc.ink, modifier = Modifier.size(DetailTileIconSize))
                }
                OutlinedTextField(
                    value = form.name,
                    onValueChange = { v -> onEdit { it.copy(name = v) } },
                    label = { Text(stringResource(R.string.name)) },
                    singleLine = true,
                    textStyle = AsusualType.cardTitle,
                    shape = FieldShape,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                    modifier = Modifier.weight(1f).padding(start = TileTextGap),
                )
            }

            val moreIcons = stringResource(R.string.more_icons)
            Section(stringResource(R.string.icon)) {
                // Seven suggestions and a More tile that opens every icon in a sheet.
                var pickingIcon by rememberSaveable { mutableStateOf(false) }
                Row(horizontalArrangement = Arrangement.spacedBy(Space8)) {
                    HabitIcon.suggestedFor(form.icon).forEach { icon ->
                        IconTile(icon, selected = icon == form.icon, colors = hc, modifier = Modifier.weight(1f).aspectRatio(1f)) {
                            edit { it.copy(icon = icon) }
                        }
                    }
                    Box(
                        Modifier
                            .weight(1f)
                            .aspectRatio(1f)
                            .clip(HabitTileShape)
                            .background(colors.surfaceContainerHigh)
                            .clickable(onClickLabel = moreIcons) { endTyping(); pickingIcon = true }
                            .semantics { contentDescription = moreIcons },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(painterResource(R.drawable.ic_more_horiz), contentDescription = null, tint = colors.onSurface, modifier = Modifier.size(IconSize))
                    }
                }
                if (pickingIcon) {
                    IconPickerSheet(
                        current = form.icon,
                        colors = hc,
                        onPick = { icon -> edit { it.copy(icon = icon) }; pickingIcon = false },
                        onDismiss = { pickingIcon = false },
                    )
                }
            }

            Section(stringResource(R.string.color)) {
                ColorSwatchRow(
                    swatches = HABIT_HUES.map { hue ->
                        val c = habitColors(hue.toFloat())
                        Swatch(c.solid, c.on, colorName(hue))
                    },
                    selected = HABIT_HUES.indexOf(form.hue),
                    onSelect = { i -> edit { it.copy(hue = HABIT_HUES[i]) } },
                )
            }

            Section(stringResource(R.string.how_track)) {
                val options = listOf(TrackType.CHECK to stringResource(R.string.track_check), TrackType.AMOUNT to stringResource(R.string.track_amount))
                Segments(options, form.trackType) { value -> edit { it.copy(trackType = value) } }
                if (form.trackType == TrackType.AMOUNT) {
                    // 8 dp more above, so the first label's touch area stays clear of the control over it.
                    Row(Modifier.padding(top = Space8), horizontalArrangement = Arrangement.spacedBy(ItemGap)) {
                        if (Feature.LIMITS in features) {
                            KindField(form.atMost, form.target, Modifier.weight(1f), onKind = { endTyping(); countingAs = true }) { v -> onEdit { it.copy(target = v) } }
                        } else {
                            NumberField(stringResource(if (form.atMost) R.string.limit else R.string.target), form.target, Modifier.weight(1f)) { v -> onEdit { it.copy(target = v) } }
                        }
                        OutlinedTextField(
                            value = form.unit,
                            onValueChange = { v -> onEdit { it.copy(unit = v) } },
                            label = { Text(stringResource(R.string.unit)) },
                            placeholder = { Text(stringResource(R.string.unit_placeholder)) },
                            singleLine = true,
                            shape = RoundedCornerShape(Space12),
                            modifier = Modifier.weight(1.3f),
                        )
                        NumberField(stringResource(R.string.step), form.step, Modifier.weight(0.9f)) { v -> onEdit { it.copy(step = v) } }
                    }
                }
                val showHealth = form.trackType == TrackType.AMOUNT && health.available && Feature.HEALTH in features
                if (showHealth) {
                    HealthRow(form.healthSource, health, onOpen = { endTyping(); pickingHealth = true }) { source -> edit { it.copy(healthSource = source) } }
                }
                Text(
                    stringResource(
                        when {
                            form.trackType != TrackType.AMOUNT -> R.string.partial_hint
                            showHealth && form.healthSource != HealthSource.NONE -> R.string.health_manual_wins
                            form.atMost -> R.string.limit_hint
                            else -> R.string.step_hint
                        },
                    ),
                    style = AsusualType.supporting,
                    color = colors.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = SectionHeaderInset),
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(SectionGapBelow)) {
                SectionHeader(stringResource(R.string.days), meta = if (form.weekly) null else daysLabel(form.daysMask))
                if (!form.limit) {
                    Segments(
                        listOf(false to stringResource(R.string.pick_days), true to stringResource(R.string.any_days)),
                        form.anyDays,
                        // 12 dp above and below (design 2026-12-24); the column gives 8.
                        Modifier.padding(vertical = Space4),
                    ) { value -> edit { it.copy(anyDays = value) } }
                }
                if (form.weekly) TimesPerWeek(form.timesPerWeek, form.weekStart) { n -> edit { it.copy(timesPerWeek = n) } } else Row(Modifier.fillMaxWidth()) {
                    orderedDays(form.weekStart).forEach { day ->
                        val on = form.daysMask and (1 shl (day.value - 1)) != 0
                        // Seven equal cells, so the row fits narrow phones; each is a 48 dp target.
                        Box(
                            Modifier
                                .weight(1f)
                                .height(TouchTarget)
                                .clip(CircleShape)
                                .semantics { contentDescription = day.getDisplayName(TextStyle.FULL, Locale.getDefault()) }
                                .toggleable(value = on, role = Role.Checkbox) { haptics.toggle(!on); endTyping(); onToggleDay(day) },
                            contentAlignment = Alignment.Center,
                        ) {
                            Box(
                                Modifier
                                    .size(DayCircleSize)
                                    .padding(Space2)
                                    .aspectRatio(1f)
                                    .clip(CircleShape)
                                    .background(if (on) hc.solid else colors.surfaceContainerLowest)
                                    .border(BorderThin, if (on) hc.solid else colors.outlineVariant, CircleShape),
                                contentAlignment = Alignment.Center,
                            ) {
                                CappedFontScale {
                                    Text(
                                        day.getDisplayName(TextStyle.NARROW, Locale.getDefault()),
                                        style = AsusualType.label,
                                        color = if (on) hc.on else colors.onSurface,
                                        // The full day name is on the toggle; don't also read "M".
                                        modifier = Modifier.clearAndSetSemantics {},
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Section(stringResource(R.string.reminder)) {
                Column(verticalArrangement = Arrangement.spacedBy(GroupGap)) {
                val rows = if (form.reminderOn) 2 else 1
                Card(groupedShape(0, rows)) {
                    Row(
                        Modifier.fillMaxWidth().clickable {
                            endTyping()
                            type = form.reminderType
                            editingTime = 0
                        }.padding(RowPadding),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        // The habit's own tile, with what the reminder is: a bell or an alarm.
                        HabitTile(if (form.reminderType == ReminderType.ALARM) R.drawable.ic_sym_alarm else R.drawable.ic_bell_filled, hc.soft, hc.ink)
                        Column(Modifier.weight(1f).padding(start = TileTextGap, end = TrailingGap), verticalArrangement = Arrangement.spacedBy(TitleLineGap)) {
                            // 16sp like the titles in the card below; 22sp looked too big next to them.
                            Text(TodayViewModel.formatTime(form.reminderMinutes), style = AsusualType.cardTitle, color = colors.onSurface)
                            Text(
                                if (form.reminderOn) {
                                    stringResource(
                                        R.string.line_pair,
                                        stringResource(if (form.reminderType == ReminderType.ALARM) R.string.reminder_type_alarm else R.string.reminder_type_notification),
                                        if (form.weekly) pluralStringResource(R.plurals.until_done, form.timesPerWeek, form.timesPerWeek) else daysLabelLower(form.daysMask),
                                    )
                                } else {
                                    stringResource(R.string.reminder_card_off)
                                },
                                style = AsusualType.supporting,
                                color = colors.onSurfaceVariant,
                            )
                        }
                        Switch(checked = form.reminderOn, onCheckedChange = { v -> haptics.toggle(v); needsNotifications(v); edit { it.copy(reminderOn = v) } })
                    }
                }
                if (form.reminderOn) {
                    Card(groupedShape(1, 2)) {
                        ReminderTimes(
                            form.times,
                            onOpen = { i -> endTyping(); type = form.reminderType; editingTime = i },
                            onRemove = { minutes ->
                                haptics.tick()
                                // Without its only time the reminder is off; the time stays for the next switch on.
                                edit { if (it.extraTimes.isEmpty()) it.copy(reminderOn = false) else it.withTimes(it.times - minutes) }
                            },
                            onAdd = { endTyping(); type = form.reminderType; editingTime = form.times.size },
                        )
                    }
                }
                }
                Text(
                    stringResource(
                        when {
                            form.reminderOn && form.extraTimes.isNotEmpty() -> R.string.reminder_hint_several
                            alarms -> R.string.reminder_card_hint
                            else -> R.string.reminder_card_hint_time
                        },
                    ),
                    style = AsusualType.supporting,
                    color = colors.onSurfaceVariant,
                    modifier = Modifier.padding(start = SectionHeaderInset, top = Space8),
                )
            }

            if (form.reminderOn && form.reminderType != ReminderType.ALARM && notifications.granted && !exactAlarms) {
                Row(Modifier.padding(start = SectionHeaderInset), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        stringResource(R.string.exact_alarm_hint),
                        style = AsusualType.supporting,
                        color = colors.onSurfaceVariant,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(onClick = { Notifications.openExactAlarmSettings(context) }) { Text(stringResource(R.string.allow)) }
                }
            }
            if ((form.reminderOn || form.askForNote) && !notifications.granted) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        stringResource(R.string.notifications_off_hint),
                        style = AsusualType.supporting,
                        color = colors.error,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(onClick = { Notifications.openSettings(context) }) { Text(stringResource(R.string.turn_on)) }
                }
            }

            // Grouped like the Journal: separate cards 2 dp apart, no divider.
            Column(verticalArrangement = Arrangement.spacedBy(GroupGap)) {
                Card(groupedShape(0, 2)) {
                    ToggleRow(stringResource(R.string.ask_note), stringResource(R.string.ask_note_desc), form.askForNote) { v -> needsNotifications(v); edit { it.copy(askForNote = v) } }
                }
                Card(groupedShape(1, 2)) {
                    ToggleRow(stringResource(R.string.show_widget), stringResource(R.string.show_widget_desc), form.showOnWidget) { v -> edit { it.copy(showOnWidget = v) } }
                }
            }

            if (!form.isNew && onPause != null) {
                Card {
                    Row(
                        Modifier.fillMaxWidth().clickable { endTyping(); onPause() }.padding(RowPadding),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f).padding(end = TrailingGap), verticalArrangement = Arrangement.spacedBy(TitleLineGap)) {
                            Text(stringResource(if (pause != null) R.string.resume else R.string.pause), style = AsusualType.cardTitle, color = colors.onSurface)
                            Text(
                                when {
                                    pause == null -> stringResource(R.string.pause_desc)
                                    pause.until == null -> stringResource(R.string.paused)
                                    else -> stringResource(R.string.paused_until, backLabel(LocalDate.ofEpochDay(pause.until)))
                                },
                                style = AsusualType.supporting,
                                color = colors.onSurfaceVariant,
                            )
                        }
                        if (pause == null) Icon(painterResource(R.drawable.ic_chevron_right), contentDescription = null, tint = colors.onSurfaceVariant, modifier = Modifier.size(IconSizeSmall))
                    }
                }
            }

            if (!form.isNew) {
                // The one button pair (never outlined): Archive, then Delete in the error colours.
                ButtonPair(
                    secondaryLabel = archiveLabel,
                    onSecondary = onArchive,
                    primaryLabel = stringResource(R.string.action_delete),
                    onPrimary = onDelete,
                    primaryRole = ButtonRole.Destructive,
                )
            }
        }
    }

    if (editingTime >= 0) {
        val adding = editingTime >= form.times.size
        // The Reminder sheet (alarm-2-reminder-sheet.png): the time wheel, then Notification / Alarm.
        TimePickerSheet(
            title = stringResource(R.string.reminder),
            initialMinutes = if (adding) nextReminderTime(form.times) else form.times[editingTime],
            onApply = { minutes ->
                needsNotifications(true)
                val index = editingTime
                edit { f ->
                    val times = if (index >= f.times.size) f.times + minutes else f.times.toMutableList().also { it[index] = minutes }
                    f.withTimes(times).copy(reminderOn = true, reminderType = type)
                }
                editingTime = -1
            },
            onDismiss = { editingTime = -1 },
            line = form.name.trim().ifEmpty { null },
            applyLabel = stringResource(R.string.set_reminder),
            below = {
                if (alarms) Column(Modifier.selectableGroup()) {
                    ChoiceRow(
                        stringResource(R.string.reminder_type_notification),
                        stringResource(R.string.reminder_type_notification_desc),
                        selected = type == ReminderType.NOTIFICATION,
                    ) { type = ReminderType.NOTIFICATION }
                    ChoiceRow(
                        stringResource(R.string.reminder_type_alarm),
                        stringResource(R.string.reminder_type_alarm_desc),
                        selected = type == ReminderType.ALARM,
                    ) {
                        type = ReminderType.ALARM
                        // Everything an alarm still needs, in one sheet over this one.
                        if (!alarmSetup.allSet) settingUpAlarms = true
                    }
                }
            },
        )
    }

    if (countingAs) {
        ChoiceSheet(
            title = stringResource(R.string.count_it_as),
            subtitle = stringResource(R.string.count_it_as_text),
            onDismiss = { countingAs = false },
            footer = {
                AsusualButton(
                    stringResource(R.string.action_done), ButtonRole.Primary, onClick = { countingAs = false },
                    modifier = Modifier.fillMaxWidth().padding(horizontal = SheetSidePadding).padding(top = SheetActionGap).sheetBottomPadding(),
                )
            },
        ) {
            ChoiceRow(stringResource(R.string.target), stringResource(R.string.count_target_desc), !form.atMost) { onEdit { it.copy(atMost = false) } }
            ChoiceRow(stringResource(R.string.limit), stringResource(R.string.count_limit_desc), form.atMost) { onEdit { it.copy(atMost = true) } }
        }
    }

    if (pickingHealth) {
        HealthSheet(form.healthSource, health, onPick = { source -> onEdit { it.copy(healthSource = source) } }, onDismiss = { pickingHealth = false })
    }

    if (settingUpAlarms) {
        AlarmSetupSheet(
            onDismiss = { settingUpAlarms = false },
            // "Use a notification instead": this reminder becomes a notification.
            onUseNotification = {
                settingUpAlarms = false
                type = ReminderType.NOTIFICATION
                edit { it.copy(reminderType = ReminderType.NOTIFICATION) }
            },
        )
    }
}

/** Any days: − 3 days a week +, 1 to 6 (7 is every day, which Pick days has). */
@Composable
private fun TimesPerWeek(times: Int, weekStart: DayOfWeek, onChange: (Int) -> Unit) {
    val colors = MaterialTheme.colorScheme
    val haptics = LocalHapticFeedback.current
    Row(Modifier.fillMaxWidth().padding(horizontal = SectionHeaderInset), verticalAlignment = Alignment.CenterVertically) {
        HeaderIconButton(R.drawable.ic_minus, stringResource(R.string.fewer_days), enabled = times > 1) { haptics.tick(); onChange(times - 1) }
        val label = pluralStringResource(R.plurals.days_a_week, times, times)
        Row(
            Modifier.weight(1f).clearAndSetSemantics { contentDescription = label; liveRegion = LiveRegionMode.Polite },
            horizontalArrangement = Arrangement.spacedBy(Space8, Alignment.CenterHorizontally),
        ) {
            Text("$times", style = AsusualType.titleNumber, color = colors.onSurface, modifier = Modifier.alignByBaseline())
            Text(pluralStringResource(R.plurals.any_days_unit, times), style = AsusualType.body, color = colors.onSurface, modifier = Modifier.alignByBaseline())
        }
        HeaderIconButton(R.drawable.ic_plus, stringResource(R.string.more_days), enabled = times < 6) { haptics.tick(); onChange(times + 1) }
    }
    val locale = Locale.getDefault()
    Text(
        pluralStringResource(R.plurals.any_days_hint, times, times, weekStart.getDisplayName(TextStyle.FULL, locale), weekStart.plus(6).getDisplayName(TextStyle.FULL, locale)),
        style = AsusualType.supporting,
        color = colors.onSurfaceVariant,
        modifier = Modifier.padding(start = SectionHeaderInset),
    )
}

/** Every reminder time as a chip with a ✕, the first one included, and Add time while there are fewer than five. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ReminderTimes(times: List<Int>, onOpen: (Int) -> Unit, onRemove: (Int) -> Unit, onAdd: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    FlowRow(
        // The chips are 32 dp in 48 dp touch rows: with 8 dp around them the 16 dp padding looks right.
        Modifier.fillMaxWidth().padding(horizontal = Space16, vertical = Space8),
        horizontalArrangement = Arrangement.spacedBy(ItemGap),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        times.forEachIndexed { i, minutes ->
            val time = TodayViewModel.formatTime(minutes)
            Box(Modifier.heightIn(min = TouchTarget), contentAlignment = Alignment.Center) {
                CustomRangeChip(time, stringResource(R.string.change_time, time), stringResource(R.string.remove_time, time), onOpen = { onOpen(i) }, onClear = { onRemove(minutes) })
            }
        }
        if (times.size < MAX_TIMES) {
            Row(
                Modifier
                    .minimumInteractiveComponentSize()
                    .heightIn(min = ChipHeight)
                    .clip(ChipShape)
                    .border(BorderThin, colors.outline, ChipShape)
                    .clickable(role = Role.Button, onClick = onAdd)
                    .padding(horizontal = Space12),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(IconLabelGap),
            ) {
                Icon(painterResource(R.drawable.ic_plus), contentDescription = null, tint = colors.onSurface, modifier = Modifier.size(IconSizeTiny))
                Text(stringResource(R.string.add_time), style = AsusualType.label, color = colors.onSurface)
            }
        }
    }
}

/** A habit's reminder times, the first one included (design 2026-12-24). */
private const val MAX_TIMES = 5

@Composable
private fun Section(title: String, content: @Composable ColumnScope.() -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(SectionGapBelow)) {
        SectionHeader(title)
        content()
    }
}

@Composable
private fun Card(shape: Shape = CardShape, content: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier.fillMaxWidth().clip(shape).background(MaterialTheme.colorScheme.surfaceContainerLowest),
        content = content,
    )
}

@Composable
private fun ToggleRow(title: String, subtitle: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    val haptics = LocalHapticFeedback.current
    Row(
        Modifier
            .fillMaxWidth()
            .toggleable(value = checked, role = Role.Switch) { haptics.toggle(it); onChange(it) }
            .padding(RowPadding),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f).padding(end = TrailingGap), verticalArrangement = Arrangement.spacedBy(TitleLineGap)) {
            Text(title, style = AsusualType.cardTitle, color = MaterialTheme.colorScheme.onSurface)
            Text(subtitle, style = AsusualType.supporting, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = null)
    }
}

/**
 * The goal's number, whose floating label says what it is, "Target ▾" or "Limit ▾", and opens the
 * Count it as sheet. The label is small, so the touch area reaches around it.
 */
@Composable
private fun KindField(limit: Boolean, value: String, modifier: Modifier, onKind: () -> Unit, onChange: (String) -> Unit) {
    val kind = stringResource(if (limit) R.string.limit else R.string.target)
    val change = stringResource(R.string.count_it_as)
    Box(modifier) {
        OutlinedTextField(
            value = value,
            onValueChange = { v -> onChange(v.filter { it.isDigit() || it == '.' || it == ',' }) },
            label = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(kind, maxLines = 1)
                    Icon(painterResource(R.drawable.ic_chevron_down), contentDescription = null, modifier = Modifier.padding(start = Space2).size(Space12))
                }
            },
            singleLine = true,
            shape = FieldShape,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        )
        Box(
            Modifier
                .offset(y = -Space20)
                .fillMaxWidth()
                .height(TouchTarget)
                .clickable(remember { MutableInteractionSource() }, indication = null, role = Role.Button, onClickLabel = change, onClick = onKind)
                .semantics { contentDescription = "$change, $kind" },
        )
    }
}

@Composable
private fun NumberField(label: String, value: String, modifier: Modifier, onChange: (String) -> Unit) {
    OutlinedTextField(
        value = value,
        onValueChange = { v -> onChange(v.filter { it.isDigit() || it == '.' || it == ',' }) },
        label = { Text(label) },
        singleLine = true,
        shape = RoundedCornerShape(Space12),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        modifier = modifier,
    )
}


private fun orderedDays(weekStart: DayOfWeek): List<DayOfWeek> = List(7) { weekStart.plus(it.toLong()) }

@Composable
private fun daysLabel(mask: Int): String = when (mask) {
    0b111_1111 -> stringResource(R.string.every_day)
    0b001_1111 -> stringResource(R.string.weekdays)
    0b110_0000 -> stringResource(R.string.weekends)
    0 -> stringResource(R.string.pick_one_day)
    else -> Integer.bitCount(mask).let { pluralStringResource(R.plurals.days_a_week, it, it) }
}

/** [daysLabel] inside a line: "Notification · every day". */
@Composable
private fun daysLabelLower(mask: Int): String = when (mask) {
    0b111_1111 -> stringResource(R.string.every_day_lower)
    0b001_1111 -> stringResource(R.string.weekdays_lower)
    0b110_0000 -> stringResource(R.string.weekends_lower)
    else -> daysLabel(mask)
}

private fun canScheduleExactAlarms(context: android.content.Context): Boolean =
    android.os.Build.VERSION.SDK_INT < android.os.Build.VERSION_CODES.S ||
        context.getSystemService(android.app.AlarmManager::class.java).canScheduleExactAlarms()

/** Names TalkBack reads for the habit colors. */
@Composable
private fun colorName(hue: Int) = stringResource(
    when (hue) {
        275 -> R.string.color_purple
        215 -> R.string.color_blue
        192 -> R.string.color_teal
        150 -> R.string.color_green
        95 -> R.string.color_lime
        38 -> R.string.color_gold
        12 -> R.string.color_rust
        330 -> R.string.color_pink
        else -> R.string.color_color
    },
)

/**
 * Where a new time starts: four hours after the last one, as long as that is still today, and never
 * on a time the habit already has (it would be dropped as a repeat).
 */
internal fun nextReminderTime(times: List<Int>): Int {
    val later = (times.last() + 4 * 60).coerceAtMost(23 * 60)
    return if (later !in times) later else (23 downTo 0).map { it * 60 }.first { it !in times }
}

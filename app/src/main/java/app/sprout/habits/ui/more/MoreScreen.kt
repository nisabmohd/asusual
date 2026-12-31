package app.sprout.habits.ui.more

import app.sprout.habits.data.Feature
import app.sprout.habits.ui.components.stepTick
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.BoxWithConstraints
import app.sprout.habits.ui.components.Segments
import app.sprout.habits.ui.components.AppLogo
import app.sprout.habits.ui.theme.RowLogoSize
import app.sprout.habits.ui.theme.FieldShape
import app.sprout.habits.ui.theme.AccentRingSize
import app.sprout.habits.ui.theme.AccentRingStroke
import app.sprout.habits.ui.theme.AccentSwatchSize
import app.sprout.habits.ui.theme.NavLabelMinSize
import app.sprout.habits.ui.theme.AutoSizeStep
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.border
import androidx.compose.foundation.background
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import app.sprout.habits.ui.theme.IconSizeSmall
import app.sprout.habits.ui.theme.RowPadding
import app.sprout.habits.ui.theme.Space12
import app.sprout.habits.ui.theme.Space16
import app.sprout.habits.ui.theme.Space4
import app.sprout.habits.ui.theme.Space8
import app.sprout.habits.ui.theme.CardGap
import app.sprout.habits.ui.theme.ListEndPadding
import app.sprout.habits.ui.theme.ScreenPadding
import app.sprout.habits.ui.theme.TabHeaderPadding
import app.sprout.habits.ui.components.PendingUndoHost
import app.sprout.habits.ui.LocalUndoableActions
import app.sprout.habits.ui.components.PromptSheet
import androidx.compose.ui.graphics.Color
import app.sprout.habits.ui.alarm.rememberAlarmSetup
import app.sprout.habits.ui.components.SectionGapAbove
import app.sprout.habits.ui.components.tick
import androidx.compose.ui.platform.LocalHapticFeedback
import app.sprout.habits.ui.theme.AsusualType
import app.sprout.habits.ui.today.UndoSnackbarHost
import app.sprout.habits.ui.update.UpdateBadge
import app.sprout.habits.domain.isNewerVersion
import androidx.compose.ui.res.stringResource
import android.app.Activity
import android.os.Build
import app.sprout.habits.AppLanguage
import app.sprout.habits.ui.components.ChoiceRow
import app.sprout.habits.ui.components.ChoiceSheet
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import app.sprout.habits.BuildConfig
import androidx.compose.runtime.setValue
import app.sprout.habits.R
import app.sprout.habits.data.backup.DriveBackup
import app.sprout.habits.ui.components.TabHeader
import app.sprout.habits.data.Settings
import app.sprout.habits.data.SettingsRepository
import app.sprout.habits.ui.theme.ThemeMode
import app.sprout.habits.ui.theme.RUST_HUE
import app.sprout.habits.ui.theme.LOGO_HUE
import app.sprout.habits.ui.theme.seedColorScheme
import java.time.DayOfWeek
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

/** Accent choices when dynamic color is off (design 2026-12-24): Green, the logo's and the default, first. */
private val ACCENTS = listOf(
    LOGO_HUE to R.string.color_green, 192f to R.string.color_teal, 215f to R.string.color_blue,
    275f to R.string.color_purple, 345f to R.string.color_rose, RUST_HUE to R.string.color_rust,
)

private val TEXT_SCALES = listOf(0.85f to R.string.text_small, 1f to R.string.text_default, 1.15f to R.string.text_large, 1.3f to R.string.text_largest)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MoreScreen(
    settings: Settings,
    repository: SettingsRepository,
    drive: DriveBackup,
    onOpenBackup: () -> Unit,
    onOpenFeatures: () -> Unit,
    onOpenAlarms: () -> Unit,
    onOpenAbout: () -> Unit,
    onOpenHowTo: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    PendingUndoHost(snackbar)
    val actions = LocalUndoableActions.current
    var clearingSuggestions by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val theme = settings.theme
    var pickingWeekStart by remember { mutableStateOf(false) }
    var pickingLanguage by remember { mutableStateOf(false) }
    var pickingFont by remember { mutableStateOf(false) }
    fun save(block: suspend SettingsRepository.() -> Unit) { scope.launch { repository.block() } }

    Box(Modifier.fillMaxSize()) {
        // The header stays put while the list scrolls under it, so its buttons are always in reach.
        Column(Modifier.fillMaxSize()) {
        Box(Modifier.padding(TabHeaderPadding)) {
                TabHeader(stringResource(R.string.tab_more))
            
        }
        LazyColumn(
            Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(start = ScreenPadding, end = ScreenPadding, bottom = ListEndPadding),
            verticalArrangement = Arrangement.spacedBy(CardGap),
        ) {

            item(key = "backup") {
                // One row that opens Backup & restore (FEATURE-BACKUP-SCREEN.md, 2026-10-31).
                SectionLabel(stringResource(R.string.backup_restore), first = true)
                val backingUp by drive.backingUp.collectAsState()
                val icon = when {
                    !drive.enabled -> R.drawable.ic_smartphone
                    settings.driveAccount != null -> R.drawable.ic_cloud_done
                    else -> R.drawable.ic_cloud
                }
                SettingsGroup(
                    { SettingsRow(stringResource(R.string.backups), backupsRowLine(settings, drive.enabled, backingUp), icon = icon, onClick = onOpenBackup) { Chevron() } },
                    { SettingsRow(stringResource(R.string.features), stringResource(R.string.features_line), icon = R.drawable.ic_features, onClick = onOpenFeatures) { Chevron() } },
                )
            }

            item(key = "appearance") {
                SectionLabel(stringResource(R.string.appearance))
                val dynamicSupported = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
                SettingsGroup(
                    {
                        Column(Modifier.padding(Space16), verticalArrangement = Arrangement.spacedBy(Space12)) {
                            Text(stringResource(R.string.theme), style = AsusualType.cardTitle)
                            Segments(
                                listOf(
                                    ThemeMode.SYSTEM to stringResource(R.string.theme_system),
                                    ThemeMode.LIGHT to stringResource(R.string.theme_light),
                                    ThemeMode.DARK to stringResource(R.string.theme_dark),
                                ),
                                theme.mode,
                            ) { mode -> save { setThemeMode(mode) } }
                        }
                    },
                    if (dynamicSupported) {
                        { SwitchRow(stringResource(R.string.dynamic_color), stringResource(R.string.dynamic_color_desc), theme.dynamicColor) { on -> save { setDynamicColor(on) } } }
                    } else null,
                    if (!dynamicSupported || !theme.dynamicColor) {
                        { AccentPicker(theme.accentHue) { hue -> save { setAccentHue(hue) } } }
                    } else null,
                    {
                        SettingsRow(stringResource(R.string.font), onClick = { pickingFont = true }) {
                            TrailingValue(fontName(theme.font))
                            Icon(painterResource(R.drawable.ic_chevron_right), contentDescription = null, modifier = Modifier.padding(start = Space4).size(IconSizeSmall))
                        }
                    },
                    { TextSizeRow(theme.textScale) { scale -> save { setTextScale(scale) } } },
                )
            }

            item(key = "general") {
                SectionLabel(stringResource(R.string.general))
                SettingsGroup(
                    {
                        SettingsRow(stringResource(R.string.language), onClick = { pickingLanguage = true }) {
                            val tag = AppLanguage.current(context)
                            TrailingValue(AppLanguage.LANGUAGES.firstOrNull { it.tag == tag }?.nativeName ?: stringResource(R.string.language_system))
                            Icon(painterResource(R.drawable.ic_chevron_right), contentDescription = null, modifier = Modifier.padding(start = Space4).size(IconSizeSmall))
                        }
                    },
                    {
                        SettingsRow(stringResource(R.string.week_starts_on), onClick = { pickingWeekStart = true }) {
                            TrailingValue(settings.weekStart.getDisplayName(TextStyle.FULL, Locale.getDefault()))
                        }
                    },
                    {
                        // Reminders & alarms (more-reminders-alarms-row.png): what's wrong, in plain
                        // words and the error colour; everything about reminders is on its screen.
                        // With Alarms off in Features it is only about reminders.
                        val setup = rememberAlarmSetup()
                        val alarms = Feature.ALARMS in settings.features
                        SettingsRow(
                            stringResource(if (alarms) R.string.reminders_alarms else R.string.reminders_section),
                            remindersLine(setup, alarms),
                            onClick = onOpenAlarms,
                            subtitleColor = if (reminderProblem(setup, alarms) == null) Color.Unspecified else MaterialTheme.colorScheme.error,
                        ) { Chevron() }
                    },
                )
            }

            item(key = "journal") {
                SectionLabel(stringResource(R.string.journal_title))
                SettingsGroup(
                    {
                        SwitchRow(stringResource(R.string.writing_suggestions), stringResource(R.string.writing_suggestions_desc), settings.writingSuggestions) { on ->
                            save { setWritingSuggestions(on) }
                        }
                    },
                    {
                        SettingsRow(
                            stringResource(R.string.clear_suggestion_history),
                            stringResource(R.string.clear_suggestion_history_desc),
                            onClick = { clearingSuggestions = true },
                        )
                    },
                )
            }

            item(key = "about") {
                Box(Modifier.padding(top = SectionGapAbove - CardGap)) {
                    val update = settings.availableUpdate?.takeIf { isNewerVersion(it, BuildConfig.VERSION_NAME) }
                    SettingsGroup(
                        {
                            SettingsRow(stringResource(R.string.how_to_use_asusual), stringResource(R.string.how_to_line), icon = R.drawable.ic_question, onClick = onOpenHowTo) {
                                Icon(painterResource(R.drawable.ic_chevron_right), contentDescription = null, modifier = Modifier.size(IconSizeSmall))
                            }
                        },
                        {
                            SettingsRow(
                                stringResource(R.string.about_asusual),
                                stringResource(R.string.version_open_source, BuildConfig.VERSION_NAME),
                                leading = { AppLogo(RowLogoSize, CircleShape) },
                                onClick = onOpenAbout,
                                badge = if (update != null) { { UpdateBadge() } } else null,
                            ) {
                                Icon(painterResource(R.drawable.ic_chevron_right), contentDescription = null, modifier = Modifier.size(IconSizeSmall))
                            }
                        },
                    )
                }
            }
        }
        }
        UndoSnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter))
    }

    if (clearingSuggestions) {
        PromptSheet(
            title = stringResource(R.string.clear_suggestions_title),
            text = stringResource(R.string.clear_suggestions_text),
            action = stringResource(R.string.action_clear),
            onAction = { clearingSuggestions = false; actions.clearSuggestionHistory() },
            onDismiss = { clearingSuggestions = false },
        )
    }

    if (pickingLanguage) {
        LanguageSheet(
            current = AppLanguage.current(context),
            onPick = { tag ->
                pickingLanguage = false
                (context as? Activity)?.let { AppLanguage.set(it, tag) }
            },
            onDismiss = { pickingLanguage = false },
        )
    }

    if (pickingFont) {
        FontSheet(
            current = theme.font,
            onPick = { font -> save { setFont(font) }; pickingFont = false },
            onDismiss = { pickingFont = false },
        )
    }

    if (pickingWeekStart) {
        ChoiceSheet(title = stringResource(R.string.week_starts_on), onDismiss = { pickingWeekStart = false }) {
            listOf(DayOfWeek.MONDAY, DayOfWeek.SUNDAY, DayOfWeek.SATURDAY).forEach { day ->
                ChoiceRow(day.getDisplayName(TextStyle.FULL, Locale.getDefault()), null, settings.weekStart == day) {
                    save { setWeekStart(day) }
                    pickingWeekStart = false
                }
            }
        }
    }

}

/** Six swatches with their names under them; the picked one has a check and a ring. */
@Composable
private fun AccentPicker(selectedHue: Float, onSelect: (Float) -> Unit) {
    val haptics = LocalHapticFeedback.current
    val colors = MaterialTheme.colorScheme
    val ring = AccentRingSize - AccentSwatchSize
    Column(Modifier.padding(vertical = Space12), verticalArrangement = Arrangement.spacedBy(Space8)) {
        Text(stringResource(R.string.accent), style = AsusualType.cardTitle, modifier = Modifier.padding(horizontal = Space16))
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            // The first swatch starts and the last one ends at the card's padding, like the rows around
            // them. On a narrow phone they shrink, so the ring always has room and stays round.
            val width = maxWidth - Space16 * 2
            val gaps = ACCENTS.size - 1
            val size = minOf(AccentSwatchSize, (width - ring * gaps) / ACCENTS.size)
            val cell = minOf((width - size) / gaps, size + Space16 * 2)
            Row(Modifier.padding(start = Space16 - (cell - size) / 2).selectableGroup()) {
                ACCENTS.forEach { (hue, name) ->
                    val scheme = seedColorScheme(hue, false)
                    val on = hue == selectedHue
                    Column(
                        Modifier.width(cell).clip(FieldShape).selectable(on, role = Role.RadioButton) { if (!on) haptics.tick(); onSelect(hue) },
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(Space4),
                    ) {
                        Box(
                            Modifier.size(size + ring).then(if (on) Modifier.border(AccentRingStroke, scheme.primary, CircleShape) else Modifier),
                            contentAlignment = Alignment.Center,
                        ) {
                            Box(Modifier.size(size).background(scheme.primary, CircleShape), contentAlignment = Alignment.Center) {
                                if (on) Icon(painterResource(R.drawable.ic_check), contentDescription = null, tint = scheme.onPrimary, modifier = Modifier.size(IconSizeSmall))
                            }
                        }
                        // Six names in one row: they shrink before they are cut off.
                        val style = if (on) AsusualType.captionStrong else AsusualType.caption
                        BasicText(
                            stringResource(name),
                            style = style.copy(color = if (on) colors.onSurface else colors.onSurfaceVariant),
                            maxLines = 1,
                            autoSize = TextAutoSize.StepBased(minFontSize = NavLabelMinSize, maxFontSize = style.fontSize, stepSize = AutoSizeStep),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TextSizeRow(scale: Float, onChange: (Float) -> Unit) {
    val haptics = LocalHapticFeedback.current
    // Unknown saved value → show "Default"; index 0 (Small) is a real choice.
    val index = TEXT_SCALES.indexOfFirst { it.first == scale }.takeIf { it >= 0 } ?: 1
    val label = stringResource(TEXT_SCALES[index].second)
    Column(Modifier.padding(RowPadding)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.text_size), style = AsusualType.cardTitle, modifier = Modifier.weight(1f))
            Text(label, style = AsusualType.supporting, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Slider(
            value = index.toFloat(),
            onValueChange = {
                val next = it.roundToInt()
                if (next != index) {
                    haptics.stepTick()
                    onChange(TEXT_SCALES[next].first)
                }
            },
            valueRange = 0f..(TEXT_SCALES.size - 1).toFloat(),
            steps = TEXT_SCALES.size - 2,
            modifier = Modifier.semantics { stateDescription = label },
        )
    }
}



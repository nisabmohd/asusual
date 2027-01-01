package app.sprout.habits.ui.more

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import app.sprout.habits.R
import app.sprout.habits.data.Feature
import app.sprout.habits.data.Settings
import app.sprout.habits.data.SettingsRepository
import app.sprout.habits.ui.LocalUndoableActions
import app.sprout.habits.ui.components.PendingUndoHost
import app.sprout.habits.ui.components.PromptSheet
import app.sprout.habits.ui.theme.ItemGap
import app.sprout.habits.ui.theme.Space16
import app.sprout.habits.ui.theme.Space24
import app.sprout.habits.ui.today.UndoSnackbarHost
import kotlinx.coroutines.launch

/** More → Journal (design 2026-12-31, 25): the note prompt, off on a new install, and the writing suggestions. */
@Composable
fun JournalSettingsScreen(settings: Settings, repository: SettingsRepository, onBack: () -> Unit) {
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    PendingUndoHost(snackbar)
    val actions = LocalUndoableActions.current
    var clearing by remember { mutableStateOf(false) }

    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            TopBar(stringResource(R.string.journal_title), onBack)
            Column(
                Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState())
                    .padding(start = Space16, end = Space16, top = Space16, bottom = Space24).navigationBarsPadding(),
                verticalArrangement = Arrangement.spacedBy(ItemGap),
            ) {
                SectionLabel(stringResource(R.string.journal_prompts), first = true)
                SettingsCard {
                    SwitchRow(stringResource(R.string.feature_note_prompt), stringResource(R.string.feature_note_prompt_line), Feature.NOTE_PROMPT in settings.features) { on ->
                        scope.launch { repository.setFeature(Feature.NOTE_PROMPT, on) }
                    }
                }

                SectionLabel(stringResource(R.string.journal_writing))
                SettingsGroup(
                    {
                        SwitchRow(stringResource(R.string.writing_suggestions), stringResource(R.string.writing_suggestions_desc), settings.writingSuggestions) { on ->
                            scope.launch { repository.setWritingSuggestions(on) }
                        }
                    },
                    { SettingsRow(stringResource(R.string.clear_suggestion_history), stringResource(R.string.clear_suggestion_history_desc), onClick = { clearing = true }) },
                )
            }
        }
        UndoSnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(Space16))
    }

    if (clearing) {
        PromptSheet(
            title = stringResource(R.string.clear_suggestions_title),
            text = stringResource(R.string.clear_suggestions_text),
            action = stringResource(R.string.action_clear),
            onAction = { clearing = false; actions.clearSuggestionHistory() },
            onDismiss = { clearing = false },
        )
    }
}

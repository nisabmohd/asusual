package app.sprout.habits.ui

import android.content.res.Configuration
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import app.sprout.habits.R
import app.sprout.habits.ui.components.Segments
import app.sprout.habits.ui.theme.AsusualTheme
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Every segmented control keeps its whole labels, in every language, on a 360 dp wide phone. */
@RunWith(AndroidJUnit4::class)
class SegmentsTest {
    @get:Rule val rule = createComposeRule()

    private data class Case(val language: String, val labels: List<String>, val picked: Int, val fill: Boolean)

    @Test fun noLabelIsCutInAnyLanguage() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val controls = listOf(
            intArrayOf(R.string.insights_sort_score, R.string.insights_sort_streak) to false,
            intArrayOf(R.string.week, R.string.overall) to true,
            intArrayOf(R.string.theme_system, R.string.theme_light, R.string.theme_dark) to true,
            intArrayOf(R.string.track_check, R.string.track_amount) to true,
            intArrayOf(R.string.pick_days, R.string.any_days) to true,
            intArrayOf(R.string.outcome_done, R.string.outcome_partial, R.string.outcome_skip) to true,
        )
        val cases = listOf("en", "de", "es", "fr", "hi", "ja", "pt-BR").flatMap { language ->
            val config = Configuration(context.resources.configuration).apply { setLocale(Locale.forLanguageTag(language)) }
            val res = context.createConfigurationContext(config).resources
            controls.flatMap { (ids, fill) -> ids.indices.map { Case(language, ids.map(res::getString), it, fill) } }
        }
        var case by mutableStateOf(cases.first())
        rule.setContent {
            AsusualTheme {
                // The screen less its side padding; the sort toggle shares its row with a title.
                Box(Modifier.width(if (case.fill) 320.dp else 240.dp)) {
                    Segments(case.labels.withIndex().map { it.index to it.value }, case.picked, fill = case.fill) {}
                }
            }
        }
        val cut = cases.flatMap { next ->
            rule.runOnIdle { case = next }
            next.labels.filter { label ->
                val results = mutableListOf<TextLayoutResult>()
                rule.onNode(hasText(label), useUnmergedTree = true).fetchSemanticsNode().config[SemanticsActions.GetTextLayoutResult].action!!(results)
                // All of it on the one line, and that line no wider than the room it got.
                results.single().let { it.getLineEnd(0) < label.length || it.getLineRight(0) - it.getLineLeft(0) > it.size.width + 1 }
            }.map { "${next.language}: $it, ${next.labels[next.picked]} picked" }
        }
        assertEquals("cut off", emptyList<String>(), cut)
    }
}

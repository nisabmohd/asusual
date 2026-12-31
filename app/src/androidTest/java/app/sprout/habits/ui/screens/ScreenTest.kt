package app.sprout.habits.ui.screens

import android.content.Context
import android.os.Build
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollToNode
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelStore
import androidx.room.Room
import androidx.test.platform.app.InstrumentationRegistry
import app.sprout.habits.ResourceStrings
import app.sprout.habits.data.AsusualDatabase
import app.sprout.habits.data.Entry
import app.sprout.habits.data.EntryStatus
import app.sprout.habits.data.Feature
import app.sprout.habits.data.Habit
import app.sprout.habits.data.HabitRepository
import app.sprout.habits.data.SettingsRepository
import app.sprout.habits.data.TrackType
import app.sprout.habits.notify.HabitTimer
import app.sprout.habits.notify.LocalHabitTimer
import app.sprout.habits.notify.NotificationUndo
import app.sprout.habits.ui.LocalFeatures
import app.sprout.habits.ui.LocalUndoableActions
import app.sprout.habits.ui.UndoableActions
import app.sprout.habits.ui.components.LocalPendingUndo
import app.sprout.habits.ui.components.PendingUndo
import app.sprout.habits.ui.theme.AsusualTheme
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestDispatcher
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import org.junit.After
import org.junit.Before
import org.junit.Rule

/**
 * A whole screen on a real, empty database. The week starts three days before today, whatever day
 * the test runs on, so today is always its fourth day: three days are over and three are to come.
 */
@OptIn(ExperimentalTestApi::class, ExperimentalCoroutinesApi::class)
abstract class ScreenTest(
    /** [StandardTestDispatcher] for a screen that swaps its whole content while data comes in: the default may redraw it off the main thread. */
    dispatcher: TestDispatcher = UnconfinedTestDispatcher(),
) {
    @get:Rule val rule = createComposeRule(dispatcher)

    protected val context: Context = InstrumentationRegistry.getInstrumentation().targetContext
    protected val strings = ResourceStrings(context)
    protected val settings = SettingsRepository(context)
    protected val today: LocalDate = LocalDate.now()
    protected val day = today.toEpochDay()

    protected lateinit var repository: HabitRepository
    protected lateinit var timer: HabitTimer
    protected lateinit var pending: PendingUndo
    protected lateinit var actions: UndoableActions
    protected val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val models = ViewModelStore()

    @Before fun openApp() {
        // Turning a reminder on would otherwise put Android's own question over the screen.
        if (Build.VERSION.SDK_INT >= 33) grant("android.permission.POST_NOTIFICATIONS")
        val db = Room.inMemoryDatabaseBuilder(context, AsusualDatabase::class.java).build()
        repository = HabitRepository(db)
        timer = HabitTimer(context, repository, settings, NotificationUndo(context))
        timer.stop()
        pending = PendingUndo(scope)
        actions = UndoableActions(repository, settings, strings, pending, scope)
        runBlocking {
            settings.setWeekStart(today.minusDays(3).dayOfWeek)
            settings.hideJournalPrompt(0)
        }
        // Most tests are about something that is off until it is turned on.
        turnOn(*Feature.entries.toTypedArray())
    }

    @After fun closeApp() {
        timer.stop()
        rule.runOnIdle { models.clear() }
        scope.cancel()
        // The database is in memory and goes with the test; closing it here would race the last queries.
    }

    private var features by mutableStateOf(emptySet<Feature>())

    /** Exactly [on] is on in More → Features. */
    protected fun turnOn(vararg on: Feature) {
        runBlocking { Feature.entries.forEach { settings.setFeature(it, it in on) } }
        features = on.toSet()
    }

    /** Scrolls a lazy list to [text]. */
    protected fun listRow(text: String): SemanticsNodeInteraction {
        rule.onNode(hasScrollToNodeAction()).performScrollToNode(hasText(text))
        return rule.onNodeWithText(text)
    }

    protected fun grant(permission: String) =
        InstrumentationRegistry.getInstrumentation().uiAutomation.grantRuntimePermission(context.packageName, permission)

    /** Shows [content] the way MainActivity does, with Undo and the timer in reach. */
    protected fun show(content: @Composable () -> Unit) = rule.setContent {
        AsusualTheme {
            CompositionLocalProvider(LocalPendingUndo provides pending, LocalUndoableActions provides actions, LocalHabitTimer provides timer, LocalFeatures provides features, content = content)
        }
    }

    /** Keeps [model] so it is cleared after the test, like when its screen closes. */
    protected fun <T : ViewModel> keep(model: T): T = model.also { models.put(it.toString(), it) }

    protected fun habit(
        name: String,
        target: Double? = null,
        unit: String = "",
        daysAgo: Long = 60,
        change: (Habit) -> Habit = { it },
    ): Habit = runBlocking {
        val created = today.minusDays(daysAgo).atTime(8, 0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        val base = Habit(name = name, icon = "menu_book", colorHue = 215, createdAt = created)
        val habit = if (target == null) base else base.copy(trackType = TrackType.AMOUNT, target = target, unit = unit)
        repository.getHabit(repository.saveHabit(change(habit)))!!
    }

    protected fun log(habit: Habit, daysAgo: Long, status: EntryStatus = EntryStatus.DONE, amount: Double = habit.target) = runBlocking {
        repository.setEntry(Entry(habit.id, day - daysAgo, status, if (status == EntryStatus.SKIP) 0.0 else amount, loggedAt = System.currentTimeMillis() - 60_000))
    }

    protected fun entry(habit: Habit, daysAgo: Long = 0): Entry? = runBlocking { repository.getEntry(habit.id, day - daysAgo) }

    /** The habit as it is stored now. */
    protected fun stored(habit: Habit): Habit = runBlocking { repository.getHabit(habit.id)!! }

    /** The database answers on its own threads, which Compose doesn't wait for. */
    protected fun waitFor(what: String = "the change", condition: () -> Boolean) = rule.waitUntil(what, 5_000) { condition() }

    @OptIn(ExperimentalTestApi::class)
    protected fun waitForText(text: String, substring: Boolean = false) =
        rule.waitUntilAtLeastOneExists(hasText(text, substring = substring) or hasContentDescription(text, substring = substring), 5_000)
}

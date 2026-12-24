package app.sprout.habits.ui.screens

import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.core.content.IntentCompat
import app.sprout.habits.data.EntryStatus
import app.sprout.habits.data.Habit
import app.sprout.habits.data.Note
import app.sprout.habits.domain.firstDay
import app.sprout.habits.domain.paused
import app.sprout.habits.ui.datePattern
import app.sprout.habits.ui.detail.HabitDetailScreen
import app.sprout.habits.ui.detail.HabitDetailUi
import app.sprout.habits.ui.detail.HabitDetailViewModel
import app.sprout.habits.ui.detail.shareStreak
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** A habit's own page and its share picture. */
class HabitDetailScreenTest : ScreenTest() {
    private var backs = 0

    /** Catches the share sheet instead of opening it. */
    private class Sharing(base: Context) : ContextWrapper(base) {
        @Volatile var sent: Intent? = null
        override fun startActivity(intent: Intent) { sent = intent }

        val picture: Uri
            get() = IntentCompat.getParcelableExtra(
                IntentCompat.getParcelableExtra(sent!!, Intent.EXTRA_INTENT, Intent::class.java)!!, Intent.EXTRA_STREAM, Uri::class.java,
            )!!
    }

    private fun open(habit: Habit) {
        val model = keep(HabitDetailViewModel(repository, settings, strings, habit.id))
        runBlocking { model.state.first { it != null } }
        show { HabitDetailScreen(model, onBack = { backs++ }, onEdit = {}, onAddNote = {}, onOpenNote = {}, onSeeAllNotes = {}) }
        waitForText(habit.name)
    }

    private fun dayText(daysAgo: Long, state: String) = "${today.minusDays(daysAgo).format(datePattern("EEEE d MMMM"))}: $state"

    /** The calendar opens on this month; [daysAgo] may be in the one before. */
    private fun showMonthOf(daysAgo: Long) {
        if (today.minusDays(daysAgo).month != today.month) rule.onNodeWithContentDescription("Previous month").performClick()
    }

    private fun scrollTo(description: String) {
        waitForText(description)
        rule.onNode(hasScrollToNodeAction()).performScrollToNode(hasContentDescription(description) or hasText(description))
    }

    // ---- Paused ----

    @Test fun pausedUntilADayThenResumeAndUndo() {
        val back = today.plusDays(4)
        val read = habit("Read") { it.paused(day - 1, back.toEpochDay()) }
        open(read)
        val title = "Paused until ${back.format(datePattern("EEE d MMM"))}"
        waitForText(title)
        rule.onNodeWithText("Paused days don’t count").assertIsDisplayed()
        rule.onNodeWithText("Paused · Every day").assertIsDisplayed()

        rule.onNodeWithText("Resume").performClick()
        waitForText("Read resumed")
        rule.onNodeWithText(title).assertDoesNotExist()
        // The day it was paused stays excused.
        assertEquals("${day - 1}-$day", stored(read).pauses)

        rule.onNodeWithText("Undo").performClick()
        waitForText(title)
        assertEquals(read.pauses, stored(read).pauses)
    }

    @Test fun pausedUntilResumedHasNoDate() {
        val read = habit("Read") { it.paused(day, null) }
        open(read)
        rule.onNodeWithText("Paused").assertIsDisplayed()
        rule.onNodeWithText("Resume").performClick()
        waitForText("Read resumed")
        // Paused and resumed on one day leaves nothing behind.
        waitFor { stored(read).pauses.isEmpty() }
    }

    @Test fun aPauseThatIsOverIsNotShown() {
        val read = habit("Read") { it.paused(day - 5, day) }
        open(read)
        rule.onNodeWithText("Every day").assertIsDisplayed()
        rule.onNodeWithText("Resume").assertDoesNotExist()
        showMonthOf(1)
        waitForText(dayText(1, "paused"))
    }

    // ---- Stats ----

    @Test fun anAnyDaysHabitCountsItsWeek() {
        val gym = habit("Gym", daysAgo = 31) { it.copy(timesPerWeek = 3) }
        listOf(17L, 16L, 15L, 10L, 9L, 8L, 2L, 1L).forEach { log(gym, it) }
        open(gym)
        rule.onNodeWithText("3 days a week").assertIsDisplayed()
        rule.onNodeWithText("2 of 3").assertIsDisplayed()
        rule.onNodeWithText("this week").assertIsDisplayed()
        rule.onNodeWithText("2 weeks").assertIsDisplayed()
        // The third time this week makes it three weeks.
        log(gym, 0)
        waitForText("3 of 3")
        waitForText("3 weeks")
    }

    @Test fun aLimitNamesItAndCountsTheDaysUnderIt() {
        val coffee = habit("Coffee", target = 2.0, unit = "cups", daysAgo = 4) { it.copy(atMost = true) }
        log(coffee, 2, EntryStatus.PARTIAL, 4.0)
        open(coffee)
        rule.onNodeWithText("Every day · At most 2 cups").assertIsDisplayed()
        // Two empty days, one over, one empty; today isn't over yet.
        rule.onNodeWithText("2 days").assertIsDisplayed()
        showMonthOf(2)
        waitForText(dayText(2, "skipped"))
        if (today.minusDays(2).month != today.month) rule.onNodeWithContentDescription("Next month").performClick()
        waitForText(dayText(0, "not logged yet"))
    }

    // ---- The calendar ----

    @Test fun aDayBeforeTheStartCanBeLoggedAndUndone() {
        val read = habit("Read", daysAgo = 0)
        open(read)
        showMonthOf(1)
        val before = dayText(1, "before the start")
        scrollTo(before)
        rule.onNodeWithContentDescription(before).performClick()
        waitForText("Save")
        rule.onNodeWithText("Save").performClick()
        waitForText(dayText(1, "done"))
        assertEquals(day - 1, stored(read).firstDay())
        waitForText("Undo")
        rule.onNodeWithText("Undo").performClick()
        waitForText(before)
        assertNull(entry(read, 1))
        waitFor("the old start") { stored(read).createdAt == read.createdAt }
    }

    // ---- Archive, delete ----

    @Test fun anArchivedHabitIsRestoredAtOnceWithUndo() {
        val read = habit("Read") { it.copy(archived = true) }
        open(read)
        rule.onNodeWithContentDescription("Restore").performClick()
        waitForText("Read restored")
        assertFalse(stored(read).archived)
        rule.onNodeWithText("Undo").performClick()
        waitForText("Restore")
        assertTrue(stored(read).archived)
    }

    @Test fun deletingAsksFirstAndGoesBack() {
        val read = habit("Read")
        log(read, 0)
        runBlocking { repository.saveNote(Note(habitId = read.id, date = day, text = "Two chapters")) }
        open(read)
        rule.onNodeWithContentDescription("Delete").performClick()
        waitForText("Cancel")
        assertEquals(0, backs)
        rule.onNodeWithText("Cancel").performClick()
        waitFor("the sheet to close") { rule.onAllNodes(hasText("Cancel")).fetchSemanticsNodes().isEmpty() }
        assertEquals("Read", stored(read).name)

        rule.onNodeWithContentDescription("Delete").performClick()
        waitForText("Cancel")
        rule.onNode(hasText("Delete") and hasClickAction()).performClick()
        waitFor("the habit to go") { runBlocking { repository.getHabit(read.id) } == null }
        assertEquals(1, backs)
        // The screen underneath offers Undo, which brings back its days and notes.
        val offer = runBlocking { pending.item.first { it != null }!! }
        assertEquals("Read deleted", offer.message)
        runBlocking { offer.undo!!() }
        assertEquals(read, stored(read))
        assertEquals(EntryStatus.DONE, entry(read)?.status)
        assertEquals("Two chapters", runBlocking { repository.getNote(read.id, day) }?.text)
    }

    // ---- The share picture ----

    private fun state(habit: Habit): HabitDetailUi = runBlocking {
        keep(HabitDetailViewModel(repository, settings, strings, habit.id)).state.first { it != null }!!
    }

    private fun picture(habit: Habit): Bitmap {
        val sharing = Sharing(context)
        runBlocking { shareStreak(sharing, state(habit)) }
        return read(sharing.picture)
    }

    private fun read(uri: Uri): Bitmap {
        assertEquals("content", uri.scheme)
        assertEquals("image/png", context.contentResolver.getType(uri))
        val bitmap = context.contentResolver.openInputStream(uri)!!.use { BitmapFactory.decodeStream(it) }
        assertEquals(1080 to 1350, bitmap.width to bitmap.height)
        return bitmap
    }

    /** The pixels of a part of the picture, in the design's units (440 wide). */
    private fun Bitmap.part(left: Int, top: Int, right: Int, bottom: Int): List<Int> {
        val unit = 1080 / 440f
        val x = (left * unit).toInt()
        val y = (top * unit).toInt()
        val w = (right * unit).toInt() - x
        val h = (bottom * unit).toInt() - y
        return IntArray(w * h).also { getPixels(it, 0, w, x, y, w, h) }.toList()
    }

    private fun Bitmap.number() = part(0, 130, 440, 230)
    private fun Bitmap.label() = part(0, 235, 440, 270)

    @Test fun theShareButtonSendsThePicture() {
        val read = habit("Read")
        log(read, 1)
        val sharing = Sharing(context)
        val model = keep(HabitDetailViewModel(repository, settings, strings, read.id))
        show {
            CompositionLocalProvider(LocalContext provides sharing) {
                HabitDetailScreen(model, onBack = {}, onEdit = {}, onAddNote = {}, onOpenNote = {}, onSeeAllNotes = {})
            }
        }
        waitForText("Share Read")
        rule.onNodeWithContentDescription("Share Read").performClick()
        waitFor("the share sheet") { sharing.sent != null }
        assertEquals(Intent.ACTION_CHOOSER, sharing.sent!!.action)
        read(sharing.picture)
    }

    @Test fun aBrokenStreakSharesTheBestOne() {
        val running = habit("Read")
        (1L..3L).forEach { log(running, it) }
        val broken = habit("Read")
        (5L..7L).forEach { log(broken, it) }
        val a = picture(running)
        val b = picture(broken)
        assertTrue("both say 3", a.number() == b.number())
        assertFalse("day streak and best streak", a.label() == b.label())
        // The name and the mark are the same on both.
        assertTrue(a.part(0, 30, 440, 100) == b.part(0, 30, 440, 100))
    }

    @Test fun nothingKeptYetStillDraws() {
        val zero = picture(habit("Read", daysAgo = 0))
        val one = habit("Read")
        log(one, 0)
        assertFalse(zero.number() == picture(one).number())
        // Something is written there: not one flat colour.
        assertTrue(zero.part(34, 140, 110, 220).toSet().size > 1)
    }

    @Test fun aLongNameStaysOnThePicture() {
        val short = picture(habit("Read"))
        val long = picture(habit("Read one whole chapter of a very long book before going to sleep every night"))
        assertFalse(short.part(113, 50, 406, 90) == long.part(113, 50, 406, 90))
        // Nothing runs into the margin on the right.
        assertTrue(short.part(407, 0, 440, 130) == long.part(407, 0, 440, 130))
    }

    @Test fun anAnyDaysHabitSharesWeeks() {
        val gym = habit("Read", daysAgo = 24) { it.copy(timesPerWeek = 1) }
        listOf(15L, 8L, 1L).forEach { log(gym, it) }
        val read = habit("Read")
        (1L..3L).forEach { log(read, it) }
        assertEquals(3, state(gym).currentStreak)
        val weeks = picture(gym)
        val days = picture(read)
        assertTrue(weeks.number() == days.number())
        assertFalse(weeks.label() == days.label())
    }

    @Test fun theDotsAreTheLastEightWeeks() {
        val read = habit("Read", daysAgo = 200)
        log(read, 0)
        log(read, 2)
        val recent = state(read).recent
        assertEquals(56, recent.size)
        // Today is the fourth day of the last column.
        assertEquals(listOf(false, true, false, true, null, null, null), recent.takeLast(7))
    }
}

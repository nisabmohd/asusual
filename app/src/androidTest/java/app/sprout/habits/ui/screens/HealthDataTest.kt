package app.sprout.habits.ui.screens

import android.app.Activity
import android.content.pm.PackageManager
import android.health.connect.HealthConnectException
import android.health.connect.HealthConnectManager
import android.health.connect.InsertRecordsResponse
import android.health.connect.TimeInstantRangeFilter
import android.health.connect.datatypes.ExerciseSessionRecord
import android.health.connect.datatypes.ExerciseSessionType
import android.health.connect.datatypes.Metadata
import android.health.connect.datatypes.Record
import android.health.connect.datatypes.SleepSessionRecord
import android.health.connect.datatypes.StepsRecord
import android.os.OutcomeReceiver
import android.view.accessibility.AccessibilityNodeInfo
import androidx.activity.compose.LocalActivity
import androidx.compose.material3.Text
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.SdkSuppress
import androidx.test.platform.app.InstrumentationRegistry
import app.sprout.habits.data.EntryStatus
import app.sprout.habits.data.HealthConnect
import app.sprout.habits.data.HealthSource
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.suspendCancellableCoroutine
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/** Real records in the phone's Health Connect, read back the way the app does on resume. */
@SdkSuppress(minSdkVersion = 34)
@RunWith(AndroidJUnit4::class)
class HealthDataTest : ScreenTest() {
    private val manager by lazy { context.getSystemService(HealthConnectManager::class.java) }
    private val health by lazy { HealthConnect(context, repository) }
    private val yesterday = today.minusDays(1)

    @Before fun allow() {
        // Health Connect answers only an app that is on screen.
        lateinit var activity: Activity
        show { activity = LocalActivity.current!!; Text("Health") }
        rule.waitForIdle()
        // Allowed on Health Connect's own screen, like a person does: only that puts an app among
        // the sources whose records it adds up.
        val all = listOf("STEPS", "SLEEP", "EXERCISE").flatMap { listOf("android.permission.health.READ_$it", "android.permission.health.WRITE_$it") }
        if (all.any { context.checkSelfPermission(it) != PackageManager.PERMISSION_GRANTED }) {
            activity.requestPermissions(all.toTypedArray(), 1)
            press("Allow all", onTheWay = "Get started") // the page Health Connect opens with the first time
            press("Allow")
            waitFor("Health Connect to allow it") { all.all { context.checkSelfPermission(it) == PackageManager.PERMISSION_GRANTED } }
        }
        clear()
    }

    /** Taps [text] on the system's screen, once it is there and can be tapped, and [onTheWay] if that comes first. */
    private fun press(text: String, onTheWay: String? = null) = waitFor("\"$text\" in Health Connect") {
        if (onTheWay != null) tap(onTheWay)
        tap(text)
    }

    private fun tap(text: String): Boolean {
        val root = InstrumentationRegistry.getInstrumentation().uiAutomation.rootInActiveWindow
        var node = root?.findAccessibilityNodeInfosByText(text)?.firstOrNull { it.text?.toString() == text }
        while (node != null && !node.isClickable) node = node.parent
        return node?.isEnabled == true && node.performAction(AccessibilityNodeInfo.ACTION_CLICK)
    }

    @After fun clear() = runBlocking {
        if (context.checkSelfPermission("android.permission.health.WRITE_STEPS") != PackageManager.PERMISSION_GRANTED) return@runBlocking
        val all = TimeInstantRangeFilter.Builder().setStartTime(Instant.EPOCH).setEndTime(Instant.now().plusSeconds(86_400)).build()
        listOf(StepsRecord::class.java, SleepSessionRecord::class.java, ExerciseSessionRecord::class.java).forEach { type ->
            suspendCancellableCoroutine<Void?> { manager.deleteRecords(type, all, context.mainExecutor, answer(it)) }
        }
    }

    private fun <T> answer(to: kotlinx.coroutines.CancellableContinuation<T>) = object : OutcomeReceiver<T, HealthConnectException> {
        override fun onResult(result: T) = to.resume(result)
        override fun onError(error: HealthConnectException) = to.resumeWithException(error)
    }

    private fun insert(vararg records: Record) = runBlocking<Unit> {
        suspendCancellableCoroutine<InsertRecordsResponse> { manager.insertRecords(records.toList(), context.mainExecutor, answer(it)) }
    }

    private fun at(time: LocalDateTime): Instant = time.atZone(ZoneId.systemDefault()).toInstant()
    private fun meta() = Metadata.Builder().build()
    private fun steps(count: Long, from: LocalDateTime) = StepsRecord.Builder(meta(), at(from), at(from.plusMinutes(10)), count).build()
    private fun sync() = runBlocking { health.sync() }

    private fun measured(source: HealthSource, unit: String, target: Double) =
        habit("Health", target = target, unit = unit, daysAgo = 5) { it.copy(healthSource = source) }

    @Test fun stepsAreAddedUpForTheDayTheyWereTaken() {
        val walk = measured(HealthSource.STEPS, "steps", 8000.0)
        insert(steps(3000, yesterday.atTime(9, 0)), steps(2240, yesterday.atTime(18, 0)), steps(9999, today.minusDays(2).atTime(12, 0)))
        sync()
        val entry = entry(walk, 1)!!
        assertEquals(Triple(EntryStatus.PARTIAL, 5240.0, true), Triple(entry.status, entry.amount, entry.fromHealth))
        assertNull("only today and yesterday are read", entry(walk, 2))
        // A watch that syncs later brings the rest.
        insert(steps(3000, yesterday.atTime(20, 0)))
        sync()
        assertEquals(EntryStatus.DONE to 8240.0, entry(walk, 1)!!.let { it.status to it.amount })
    }

    @Test fun aLogByHandIsNeverReplaced() {
        val walk = measured(HealthSource.STEPS, "steps", 8000.0)
        log(walk, 1, EntryStatus.PARTIAL, 1000.0)
        insert(steps(9000, yesterday.atTime(9, 0)))
        sync()
        assertEquals(1000.0 to false, entry(walk, 1)!!.let { it.amount to it.fromHealth })
    }

    @Test fun aNightBelongsToTheDayItEndedOn() {
        val sleep = measured(HealthSource.SLEEP, "h", 8.0)
        insert(SleepSessionRecord.Builder(meta(), at(today.minusDays(2).atTime(23, 0)), at(yesterday.atTime(6, 30))).build())
        sync()
        assertEquals(7.5, entry(sleep, 1)!!.amount, 0.01)
        assertNull(entry(sleep, 2))
    }

    @Test fun exerciseIsCountedInTheHabitsUnit() {
        val minutes = measured(HealthSource.EXERCISE, "min", 45.0)
        val hours = measured(HealthSource.EXERCISE, "h", 1.0)
        insert(ExerciseSessionRecord.Builder(meta(), at(yesterday.atTime(7, 0)), at(yesterday.atTime(7, 45)), ExerciseSessionType.EXERCISE_SESSION_TYPE_RUNNING).build())
        sync()
        assertEquals(EntryStatus.DONE to 45.0, entry(minutes, 1)!!.let { it.status to it.amount })
        assertEquals(0.75, entry(hours, 1)!!.amount, 0.01)
    }

    @Test fun nothingInHealthConnectLogsNothing() {
        val walk = measured(HealthSource.STEPS, "steps", 8000.0)
        sync()
        assertNull(entry(walk, 0))
        assertNull(entry(walk, 1))
    }
}

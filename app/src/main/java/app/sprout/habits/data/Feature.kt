package app.sprout.habits.data

/**
 * The optional extras (design 2026-12-31, 25), all off on a new install. Each switch is on the page it
 * belongs to: More → Habit options, Reminders & alarms (alarms) and Journal (the note prompt). Off only hides a feature's controls: habits that already use it keep working.
 * [key] is what settings and backups store, so it never changes.
 */
enum class Feature(val key: String) {
    /** Today under Morning, Afternoon, Evening and Any time. */
    GROUPS("groups"),
    /** "How did today go?" in the Journal. */
    NOTE_PROMPT("notePrompt"),
    LIMITS("limits"),
    TIMER("timer"),
    ALARMS("alarms"),
    HEALTH("healthConnect"),
    ;

    /** True when [habit] was set up with this feature. The others aren't something a habit is set to. */
    fun usedBy(habit: Habit): Boolean = when (this) {
        LIMITS -> habit.atMost && habit.trackType == TrackType.AMOUNT
        ALARMS -> habit.reminderMinutes != null && habit.reminderType == ReminderType.ALARM
        HEALTH -> habit.healthSource != HealthSource.NONE
        GROUPS, NOTE_PROMPT, TIMER -> false
    }

    companion object {
        /** Keys from a newer version are left out. */
        fun of(keys: Collection<String>): Set<Feature> = entries.filterTo(LinkedHashSet()) { it.key in keys }

        fun usedIn(habits: List<Habit>): Set<Feature> = entries.filterTo(LinkedHashSet()) { feature -> habits.any(feature::usedBy) }
    }
}

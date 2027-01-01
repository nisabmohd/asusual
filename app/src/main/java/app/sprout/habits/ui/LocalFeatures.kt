package app.sprout.habits.ui

import androidx.compose.runtime.compositionLocalOf
import app.sprout.habits.data.Feature

/** What is turned on of the extras. Whatever belongs to one shows only while it is in here. */
val LocalFeatures = compositionLocalOf<Set<Feature>> { emptySet() }

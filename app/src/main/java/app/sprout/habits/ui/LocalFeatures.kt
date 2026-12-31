package app.sprout.habits.ui

import androidx.compose.runtime.compositionLocalOf
import app.sprout.habits.data.Feature

/** What is turned on in More → Features. Whatever belongs to a feature shows only while it is in here. */
val LocalFeatures = compositionLocalOf<Set<Feature>> { emptySet() }

package com.harsh.workout

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import com.harsh.workout.core.Workout
import com.harsh.workout.data.AppDatabase
import com.harsh.workout.data.Persistence
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.concurrent.thread

/** Drives the real app, from a fresh install through two workouts, and reads the database back. */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w390dp-h844dp-xhdpi")
class AppFlowTest {
    @get:Rule val rule = createAndroidComposeRule<MainActivity>()

    private fun tap(text: String) = rule.onAllNodesWithText(text).onFirst().performClick()

    private fun field(description: String) = rule.onNodeWithContentDescription(description)

    private fun logBench(weight: String, reps: String) {
        tap("Add exercise")
        // After the first workout it is listed twice: under Recent and under All exercises.
        tap("Bench Press")
        tap("Add 1 exercise")
        field("Weight in kg, set 1").performTextInput(weight)
        field("Reps, set 1").performTextInput(reps)
        field("Set 1 done").performClick()
        tap("Finish")
    }

    @Test fun loggingTwoWorkoutsRecordsAPrAndSavesIt() {
        rule.waitUntilAtLeastOneExists(hasText("No routine yet"), 10_000)

        tap("Empty workout")
        logBench("60", "5")
        rule.onNodeWithText("Workout complete").assertExists()
        // The first time is not a new PR.
        rule.onNodeWithText("1 new PR").assertDoesNotExist()
        tap("Done")

        tap("Empty workout")
        logBench("62.5", "5")
        rule.onNodeWithText("1 new PR").assertExists()
        rule.onNodeWithText("62.5 kg × 5").assertExists()
        rule.onNodeWithText("was 60 × 5").assertExists()
        tap("Done")

        val app = ApplicationProvider.getApplicationContext<WorkoutApp>()
        val expected = app.store!!.data
        assertEquals(2, expected.finished.size)

        // Saving happens in the background, and Room refuses reads on the main thread.
        val database = AppDatabase.open(app)
        fun load(): List<Workout> {
            var loaded = emptyList<Workout>()
            thread { loaded = Persistence(database).load().workouts }.join()
            return loaded
        }
        rule.waitUntil(10_000) { load() == expected.workouts }
        database.close()
    }
}

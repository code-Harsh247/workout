package com.harsh.workout

import android.app.Application
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.navigation.NavHostController
import androidx.navigation.compose.rememberNavController
import com.github.takahirom.roborazzi.captureRoboImage
import com.harsh.workout.core.AppData
import com.harsh.workout.core.finishWorkout
import com.harsh.workout.core.startWorkout
import com.harsh.workout.core.toggleDone
import com.harsh.workout.core.updateSet
import com.harsh.workout.ui.AppRoot
import com.harsh.workout.ui.Routes
import com.harsh.workout.ui.editRoutine
import com.harsh.workout.ui.PickerMode
import com.harsh.workout.ui.picker
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Renders each screen to build/screens so it can be compared with the mockup. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w390dp-h844dp-xhdpi", application = Application::class)
class ScreensTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    private lateinit var nav: NavHostController

    private fun show(store: AppStore) {
        rule.setContent {
            nav = rememberNavController()
            AppRoot(store, nav)
        }
        rule.waitForIdle()
    }

    private fun go(action: NavHostController.() -> Unit) {
        rule.runOnUiThread { nav.action() }
        rule.waitForIdle()
    }

    private fun shot(name: String) {
        rule.waitForIdle()
        rule.onRoot().captureRoboImage("build/screens/$name.png")
    }

    /** A push workout with two sets done, like the live workout mockup. */
    private fun live(store: AppStore): Long {
        var id = 0L
        store.update { d -> d.startWorkout(1, Demo.at(12, 8, 18, 12)).also { id = it.second }.first }
        store.update { it.toggleDone(id, 0, 0)!! }
        store.update { it.updateSet(id, 0, 1) { s -> s.copy(reps = 7) }.toggleDone(id, 0, 1)!! }
        return id
    }

    @Test fun tabs() {
        val store = Demo.store()
        show(store)
        shot("Main")
        go { navigate(Routes.HISTORY) }
        shot("HistoryHome")
        rule.onNodeWithText("Exercises").performClick()
        shot("Exercises")
        go { navigate(Routes.exercise(Demo.id("Bench Press"))) }
        shot("History")
        go { navigate(Routes.detail(store.data.finished.last { it.name == "Push day" }.id)) }
        shot("WorkoutDetail")
        go { navigate(Routes.PROGRESS) }
        shot("Progress")
        go { navigate(Routes.START) }
        shot("StartWorkout")
        go { navigate(Routes.SETTINGS) }
        shot("Settings")
    }

    @Test fun workoutScreens() {
        val store = Demo.store()
        val id = live(store)
        show(store)
        shot("Main-InProgress")
        go { navigate(Routes.workout(id)) }
        shot("Workout")
        rule.onNodeWithContentDescription("Exercise options").performClick()
        shot("SheetExerciseOptions")
        go { picker(PickerMode.WORKOUT, id) }
        shot("Picker")
        go { popBackStack() }
        rule.onNodeWithContentDescription("Leave workout").performClick()
        shot("SheetLeaveWorkout")
    }

    @Test fun summaries() {
        val store = Demo.store()
        val id = live(store)
        store.update { it.updateSet(id, 0, 2) { s -> s.copy(weight = 72.5, reps = 5) }.toggleDone(id, 0, 2)!! }
        store.update { it.updateSet(id, 3, 0) { s -> s.copy(weight = 12.5, reps = 12) }.toggleDone(id, 3, 0)!! }
        store.update { it.finishWorkout(id, Demo.at(12, 8, 19, 6)) }
        show(store)
        go { navigate(Routes.summary(id)) }
        shot("Summary")
        rule.onNodeWithText("Add note").performClick()
        shot("SheetAddNote")
    }

    @Test fun summaryWithoutRecords() {
        val store = Demo.store()
        val id = live(store)
        store.update { it.finishWorkout(id, Demo.at(12, 8, 19, 3)) }
        show(store)
        go { navigate(Routes.summary(id)) }
        shot("Summary-NoPR")
    }

    @Test fun routineScreens() {
        val store = Demo.store()
        show(store)
        rule.runOnUiThread { editRoutine(store, nav, store.data.routines.first()) }
        shot("Routine")
        rule.onNodeWithText("6 – 8").performClick()
        shot("SheetRepRange")
        rule.onNodeWithText("Done").performClick()
        rule.onNodeWithText("Delete routine").performClick()
        shot("SheetDeleteRoutine")
    }

    @Test fun deletingAPastWorkoutEndsOnHistory() {
        val store = Demo.store()
        val id = store.data.finished.last().id
        show(store)
        go { navigate(Routes.HISTORY) }
        go { navigate(Routes.detail(id)) }
        rule.onNodeWithText("Edit").performClick()
        rule.onNodeWithText("Delete workout").performScrollTo().performClick()
        rule.onNodeWithText("Delete").performClick()
        rule.waitForIdle()
        assertNull(store.data.workout(id))
        assertEquals(Routes.HISTORY, nav.currentDestination?.route)
    }

    @Test fun emptyStates() {
        show(Demo.store(AppData(exercises = Demo.library)))
        shot("TodayEmpty")
        go { navigate(Routes.HISTORY) }
        shot("HistoryEmpty")
        go { navigate(Routes.PROGRESS) }
        shot("ProgressEmpty")
    }
}

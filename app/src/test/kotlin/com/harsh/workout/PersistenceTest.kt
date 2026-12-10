package com.harsh.workout

import android.app.Application
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.harsh.workout.core.Accent
import com.harsh.workout.core.AppData
import com.harsh.workout.core.Kind
import com.harsh.workout.core.addExercise
import com.harsh.workout.core.emptyPhone
import com.harsh.workout.core.withGlobalIds
import com.harsh.workout.core.WeightUnit
import com.harsh.workout.core.deleteRoutine
import com.harsh.workout.core.deleteWorkout
import com.harsh.workout.core.logWeight
import com.harsh.workout.core.removeWeight
import com.harsh.workout.core.setEntryNote
import com.harsh.workout.core.setWorkoutNote
import com.harsh.workout.core.startWorkout
import com.harsh.workout.data.AppDatabase
import com.harsh.workout.data.Persistence
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.DayOfWeek
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = Application::class)
class PersistenceTest {
    private val database = Room
        .inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), AppDatabase::class.java)
        .allowMainThreadQueries()
        .build()
    private val persistence = Persistence(database)

    @After fun close() = database.close()

    private fun AppData.comparable() = copy(
        routines = routines.sortedBy { it.id },
        workouts = workouts.sortedBy { it.id },
    )

    @Test fun aNewInstallHasTheExerciseLibraryAndNothingElse() {
        val data = persistence.load()
        assertEquals(Demo.library, data.exercises)
        assertEquals(AppData(exercises = Demo.library), data)
    }

    @Test fun everythingSurvivesAReload() {
        val empty = persistence.load()
        var data = Demo.data()
        data = data.setWorkoutNote(1, "Slept badly").setEntryNote(1, 0, "Slow tempo")
        data = data.startWorkout(1, Demo.at(12, 8, 18, 0)).first
        data = data.copy(
            settings = data.settings.copy(
                unit = WeightUnit.LB, weightStep = 5.0, weekStart = DayOfWeek.SUNDAY, accent = Accent.SKY,
            ),
        )
        data = data.logWeight(LocalDate.of(2026, 12, 7), 78.9).logWeight(LocalDate.of(2026, 12, 8), 78.4)
        persistence.save(empty, data)
        assertEquals(data.comparable(), persistence.load().comparable())

        val changed = data.deleteRoutine(1).deleteWorkout(2).setWorkoutNote(1, "")
            .removeWeight(LocalDate.of(2026, 12, 7)).logWeight(LocalDate.of(2026, 12, 8), 78.0)
        persistence.save(data, changed)
        assertEquals(changed.comparable(), persistence.load().comparable())
    }

    @Test fun clearingThePhoneLeavesNothingOfTheLastPersonOnDisk() {
        val empty = persistence.load()
        val data = Demo.data().addExercise("Zercher Squat", "Barbell", "Legs", Kind.WEIGHTED).first.withGlobalIds()
        persistence.save(empty, data)
        assertEquals(data.comparable(), persistence.load().comparable())

        persistence.save(data, emptyPhone())
        assertEquals(emptyPhone(), persistence.load())
    }
}

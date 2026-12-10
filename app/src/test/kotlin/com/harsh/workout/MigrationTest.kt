package com.harsh.workout

import android.app.Application
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.harsh.workout.core.BodyWeight
import com.harsh.workout.core.SetEntry
import com.harsh.workout.core.logWeight
import com.harsh.workout.data.AppDatabase
import com.harsh.workout.data.Persistence
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate
import java.util.concurrent.CompletableFuture

/** A phone with version 1.0 installed must keep its data when the app is updated. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = Application::class)
class MigrationTest {
    private val context = ApplicationProvider.getApplicationContext<Application>()

    /** The database exactly as version 1.0 created it (copied from its generated Room code). */
    private fun createVersion1() {
        val db = context.openOrCreateDatabase("workout.db", Context.MODE_PRIVATE, null)
        listOf(
            "CREATE TABLE `exercises` (`id` INTEGER NOT NULL, `name` TEXT NOT NULL, `equipment` TEXT NOT NULL, `muscle` TEXT NOT NULL, `kind` TEXT NOT NULL, PRIMARY KEY(`id`))",
            "CREATE TABLE `routines` (`id` INTEGER NOT NULL, `name` TEXT NOT NULL, PRIMARY KEY(`id`))",
            "CREATE TABLE `routine_items` (`routineId` INTEGER NOT NULL, `position` INTEGER NOT NULL, `exerciseId` INTEGER NOT NULL, `sets` INTEGER NOT NULL, `repMin` INTEGER NOT NULL, `repMax` INTEGER NOT NULL, PRIMARY KEY(`routineId`, `position`))",
            "CREATE TABLE `workouts` (`id` INTEGER NOT NULL, `routineId` INTEGER, `name` TEXT NOT NULL, `startedAt` INTEGER NOT NULL, `endedAt` INTEGER, `note` TEXT, PRIMARY KEY(`id`))",
            "CREATE TABLE `entries` (`workoutId` INTEGER NOT NULL, `position` INTEGER NOT NULL, `exerciseId` INTEGER NOT NULL, `note` TEXT, PRIMARY KEY(`workoutId`, `position`))",
            "CREATE TABLE `sets` (`workoutId` INTEGER NOT NULL, `entryPosition` INTEGER NOT NULL, `position` INTEGER NOT NULL, `weight` REAL, `reps` INTEGER, `seconds` INTEGER, `done` INTEGER NOT NULL, PRIMARY KEY(`workoutId`, `entryPosition`, `position`))",
            "CREATE TABLE `settings` (`key` TEXT NOT NULL, `value` TEXT NOT NULL, PRIMARY KEY(`key`))",
            "CREATE TABLE room_master_table (id INTEGER PRIMARY KEY,identity_hash TEXT)",
            "INSERT INTO room_master_table (id,identity_hash) VALUES(42, '0278241a59eedea62d2d81c2f6c53359')",
            "INSERT INTO exercises VALUES(1, 'Bench Press', 'Barbell', 'Chest', 'WEIGHTED')",
            "INSERT INTO routines VALUES(1, 'Push day')",
            "INSERT INTO routine_items VALUES(1, 0, 1, 3, 6, 8)",
            "INSERT INTO workouts VALUES(1, 1, 'Push day', 1000, 2000, 'Good one')",
            "INSERT INTO entries VALUES(1, 0, 1, NULL)",
            "INSERT INTO sets VALUES(1, 0, 0, 62.5, 5, NULL, 1)",
            "INSERT INTO settings VALUES('name', 'Sam')",
        ).forEach(db::execSQL)
        db.version = 1
        db.close()
    }

    /** The real database refuses to be used on the main thread. */
    private fun <T> offMain(block: () -> T): T = CompletableFuture.supplyAsync(block).get()

    @Test fun updatingFromVersion1KeepsEverything() {
        createVersion1()
        val database = AppDatabase.open(context)
        val persistence = Persistence(database)

        val data = offMain { persistence.load() }
        assertEquals("Sam", data.settings.name)
        assertEquals("Push day", data.routines.single().name)
        val workout = data.workouts.single()
        assertEquals("Good one", workout.note)
        assertEquals(SetEntry(weight = 62.5, reps = 5, done = true), workout.entries.single().sets.single())
        assertEquals(emptyList<BodyWeight>(), data.bodyWeights)

        val day = LocalDate.of(2026, 12, 8)
        offMain { persistence.save(data, data.logWeight(day, 78.4)) }
        assertEquals(listOf(BodyWeight(day, 78.4)), offMain { persistence.load() }.bodyWeights)
        database.close()
    }
}

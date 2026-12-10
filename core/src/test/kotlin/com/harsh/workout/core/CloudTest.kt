package com.harsh.workout.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate

class CloudTest {
    private val day = LocalDate.of(2026, 12, 8)
    private val bench = exerciseLibrary().first { it.name == "Bench Press" }.id

    /** A phone as version 1 left it: everything numbered from 1. */
    private fun oldPhone(custom: String = "Zercher Squat"): AppData {
        val own = (libraryExerciseIds.max()) + 1
        return emptyPhone().copy(
            exercises = exerciseLibrary() + Exercise(own, custom, "Barbell", "Legs", Kind.WEIGHTED),
            routines = listOf(Routine(1, "Push day", listOf(RoutineItem(bench, 3, 6, 8), RoutineItem(own, 3, 8, 10)))),
            workouts = listOf(
                Workout(
                    1, 1, "Push day", 1_000, 2_000, "Good",
                    listOf(Entry(own, listOf(SetEntry(weight = 62.5, reps = 5, done = true)), "Slow")),
                ),
            ),
            settings = Settings(name = "Sam", schedule = mapOf(DayOfWeek.TUESDAY to 1L)),
        ).logWeight(day, 78.4)
    }

    @Test fun newIdsAreUniqueAndKeepOrder() {
        val ids = generateSequence(newId()) { newId(it) }.take(1000).toList()
        assertEquals(ids.sorted(), ids)
        assertEquals(1000, ids.toSet().size)
        assertTrue(ids.all { it >= FIRST_GLOBAL_ID })
    }

    @Test fun renumberingKeepsEveryReference() {
        val data = oldPhone().withGlobalIds()
        val own = data.exercises.single { it.name == "Zercher Squat" }
        val routine = data.routines.single()
        val workout = data.workouts.single()
        assertTrue(own.id >= FIRST_GLOBAL_ID && routine.id >= FIRST_GLOBAL_ID && workout.id >= FIRST_GLOBAL_ID)
        assertEquals(listOf(bench, own.id), routine.items.map { it.exerciseId })
        assertEquals(routine.id, workout.routineId)
        assertEquals(own.id, workout.entries.single().exerciseId)
        assertEquals(routine.id, data.settings.schedule[DayOfWeek.TUESDAY])
        // Built-in exercises keep their numbers, and doing it again changes nothing.
        assertEquals(bench, data.exercises.single { it.name == "Bench Press" }.id)
        assertSame(data, data.withGlobalIds())
    }

    @Test fun everythingSurvivesTheTripThroughTheCloud() {
        val data = oldPhone().withGlobalIds()
        assertEquals(data, emptyPhone().applyCloud(data.cloudDocs()))
        // Only the one exercise you made is uploaded, not the built-in ones.
        assertEquals(1, data.cloudDocs().count { it.key.kind == CloudKind.EXERCISE })
    }

    @Test fun theWorkoutBeingLoggedStaysOnThePhone() {
        val (started, id) = emptyPhone().startWorkout(null, 1_000)
        assertTrue(cloudChanges(emptyPhone(), started).isEmpty())
        val logged = started.addExercisesToWorkout(id, listOf(bench))
            .updateSet(id, 0, 0) { it.copy(weight = 60.0, reps = 5, done = true) }
        val change = cloudChanges(logged, logged.finishWorkout(id, 2_000)).single()
        assertEquals(CloudKey(CloudKind.WORKOUT, "$id"), change.key)
    }

    @Test fun deletionsTravel() {
        val data = oldPhone().withGlobalIds()
        val deleted = data.deleteWorkout(data.workouts.single().id).removeWeight(day)
        val changes = cloudChanges(data, deleted)
        assertEquals(2, changes.size)
        assertTrue(changes.all { it.fields == null })
        assertEquals(deleted, data.applyCloud(changes))
    }

    @Test fun anEchoOfOurOwnDataChangesNothing() {
        val data = oldPhone().withGlobalIds()
        assertSame(data, data.applyCloud(data.cloudDocs()))
    }

    @Test fun unreadableDocumentsAreSkipped() {
        val data = oldPhone().withGlobalIds()
        val junk = listOf(
            CloudDoc(CloudKey(CloudKind.WORKOUT, "abc"), mapOf("name" to "x")),
            CloudDoc(CloudKey(CloudKind.WORKOUT, "${data.workouts.single().id}"), mapOf("nonsense" to 1L)),
            CloudDoc(CloudKey(CloudKind.WEIGHT, "someday"), mapOf("kg" to 1.0)),
        )
        assertSame(data, data.applyCloud(junk))
    }

    @Test fun firstSignInUploadsThePhone() {
        val link = linkAccount(oldPhone(), emptyList())
        assertEquals(link.data.cloudDocs(), link.upload)
        assertEquals("Sam", link.data.settings.name)
        assertEquals(1, link.data.workouts.size)
    }

    @Test fun twoOldPhonesMergeWithoutClashing() {
        val first = linkAccount(oldPhone(), emptyList())
        // The second phone also numbered things from 1, and made the same exercise.
        val second = oldPhone("zercher squat").let { it.copy(workouts = it.workouts.map { w -> w.copy(startedAt = 9_000) }) }
        val link = linkAccount(second, first.upload)
        assertEquals(2, link.data.workouts.size)
        assertEquals(2, link.data.routines.size)
        val own = link.data.exercises.filter { it.id !in libraryExerciseIds }
        assertEquals(1, own.size)
        assertTrue(link.data.workouts.all { it.entries.single().exerciseId == own.single().id })
        assertNotEquals(link.data.workouts[0].id, link.data.workouts[1].id)
        // Only what the account lacked is sent: the second workout and routine.
        assertEquals(setOf(CloudKind.WORKOUT, CloudKind.ROUTINE), link.upload.map { it.key.kind }.toSet())
    }
}

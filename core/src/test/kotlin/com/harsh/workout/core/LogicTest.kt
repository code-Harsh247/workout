package com.harsh.workout.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import kotlin.math.roundToInt

private val zone: ZoneId = ZoneId.of("Asia/Kolkata")

private fun at(month: Int, day: Int, hour: Int = 18, minute: Int = 0) =
    LocalDateTime.of(2026, month, day, hour, minute).atZone(zone).toInstant().toEpochMilli()

private val base = AppData(exercises = exerciseLibrary())
private val bench = base.exercises.first { it.name == "Bench Press" }.id
private val pullUp = base.exercises.first { it.name == "Pull-up" }.id
private val routine = Routine(1, "Push day", listOf(RoutineItem(bench, 3, 6, 8)))

private fun finished(id: Long, start: Long, vararg sets: SetEntry) =
    Workout(id, 1, "Push day", start, start + 50 * 60_000, entries = listOf(Entry(bench, sets.toList())))

private fun lift(kg: Double, reps: Int) = SetEntry(weight = kg, reps = reps, done = true)

class LogicTest {
    @Test fun startingARoutineMakesItsEmptySets() {
        val (data, id) = base.saveRoutine(routine).startWorkout(1, at(12, 8))
        val workout = data.workout(id)!!
        assertEquals("Push day", workout.name)
        assertEquals(3, workout.entries.single().sets.size)
        assertNull(workout.endedAt)
        // A second start returns the running workout instead of making another.
        assertEquals(id, data.startWorkout(null, at(12, 8)).second)
    }

    @Test fun tickingAnEmptySetUsesLastSessionsValues() {
        val history = base.saveRoutine(routine).copy(workouts = listOf(finished(1, at(12, 2), lift(62.5, 8))))
        val (data, id) = history.startWorkout(1, at(12, 8))
        val set = data.toggleDone(id, 0, 0)!!.workout(id)!!.entries[0].sets[0]
        assertEquals(SetEntry(weight = 62.5, reps = 8, done = true), set)
    }

    @Test fun tickingASetWithNoWeightAnywhereIsRefused() {
        val (data, id) = base.saveRoutine(routine).startWorkout(1, at(12, 8))
        assertNull(data.toggleDone(id, 0, 0))
        val typed = data.updateSet(id, 0, 0) { it.copy(weight = 60.0) }
        // Reps fall back to the routine's lower target.
        assertEquals(6, typed.toggleDone(id, 0, 0)!!.workout(id)!!.entries[0].sets[0].reps)
    }

    @Test fun finishingKeepsOnlyDoneSets() {
        val (data, id) = base.saveRoutine(routine).startWorkout(1, at(12, 8))
        val ticked = data.updateSet(id, 0, 0) { it.copy(weight = 60.0, reps = 5, done = true) }
        val saved = ticked.finishWorkout(id, at(12, 8, 19))
        assertEquals(1, saved.workout(id)!!.entries.single().sets.size)
        assertEquals(60, saved.workout(id)!!.durationMinutes())
        assertNull(data.finishWorkout(id, at(12, 8, 19)).workout(id))
    }

    @Test fun deletingARoutineKeepsHistoryAndClearsTheSchedule() {
        val data = base.saveRoutine(routine).copy(
            workouts = listOf(finished(1, at(12, 2), lift(60.0, 5))),
            settings = Settings(schedule = mapOf(DayOfWeek.TUESDAY to 1L)),
        ).deleteRoutine(1)
        assertTrue(data.routines.isEmpty())
        assertTrue(data.settings.schedule.isEmpty())
        assertEquals("Push day", data.finished.single().name)
    }

    @Test fun streakCountsWeeksAndForgivesAnEmptyCurrentWeek() {
        val dates = listOf(LocalDate.of(2026, 11, 20), LocalDate.of(2026, 11, 24), LocalDate.of(2026, 12, 2))
        assertEquals(3, weekStreak(dates, LocalDate.of(2026, 12, 8), DayOfWeek.MONDAY))
        assertEquals(0, weekStreak(dates, LocalDate.of(2026, 12, 15), DayOfWeek.MONDAY))
    }

    @Test fun volumeAndEstimatedMax() {
        assertEquals(850.0, finished(1, at(12, 2), lift(70.0, 5), lift(62.5, 8)).volumeKg(), 0.0001)
        assertEquals(82, epley(70.0, 5).roundToInt())
    }

    @Test fun weekProgressComparesWithTheSevenDaysBefore() {
        val data = base.copy(
            workouts = listOf(finished(1, at(11, 27), lift(50.0, 10)), finished(2, at(12, 2), lift(55.0, 10))),
        )
        val week = progress(data, Period.WEEK, LocalDate.of(2026, 12, 8), zone)
        assertEquals(550.0, week.volumeKg, 0.0001)
        assertEquals(500.0, week.previousVolumeKg, 0.0001)
        assertEquals(1, week.workouts)
        assertEquals(50, week.averageMinutes)
        assertEquals(listOf("Chest" to 1), week.setsByMuscle)
        assertEquals(7, week.buckets.size)
    }

    @Test fun numbersAndTimesAreFormattedLikeTheDesign() {
        assertEquals("62.5", num(62.5))
        assertEquals("70", num(70.0))
        assertEquals("10,220", thousands(10220.0))
        assertEquals("6:12 – 7:06 pm", timeRange(at(12, 8, 18, 12), at(12, 8, 19, 6), zone))
        assertEquals("70 kg × 5", setLong(Kind.WEIGHTED, lift(70.0, 5), WeightUnit.KG))
        assertEquals("135 lb × 5", setLong(Kind.WEIGHTED, lift(WeightUnit.LB.toKg(135.0), 5), WeightUnit.LB))
    }

    @Test fun exportThenImportGivesTheSameWorkouts() {
        val note = "Felt strong, \"really\"\nsecond line"
        val data = base.copy(
            workouts = listOf(
                finished(1, at(12, 2), lift(62.5, 8), lift(67.5, 6)).copy(note = note),
                Workout(
                    2, null, "Pulls, mostly", at(12, 5), at(12, 5, 19),
                    entries = listOf(Entry(pullUp, listOf(SetEntry(reps = 12, done = true)), "wide grip")),
                ),
            ),
        )
        val result = importCsv(base, exportCsv(data, zone), zone)
        assertEquals(2, result.added)
        assertEquals(note, result.data.finished[0].note)
        assertEquals(data.finished.map { it.entries }, result.data.finished.map { it.entries })
        // Importing the same file again adds nothing.
        val again = importCsv(result.data, exportCsv(data, zone), zone)
        assertEquals(0, again.added)
        assertEquals(2, again.skipped)
    }

    @Test fun readsAStrongStyleExport() {
        val csv = "Date;Workout Name;Duration;Exercise Name;Set Order;Weight;Reps;Distance;Seconds\n" +
            "2026-12-02 18:05:00;Push;52m;Bench Press;1;70;5;0;0\n" +
            "2026-12-02 18:05:00;Push;52m;Zercher Squat;1;80;3;0;0\n"
        val result = importCsv(base, csv, zone)
        assertEquals(1, result.added)
        assertEquals(52, result.data.finished.single().durationMinutes())
        assertEquals(bench, result.data.finished.single().entries[0].exerciseId)
        assertTrue(result.data.exercises.any { it.name == "Zercher Squat" })
    }

    @Test(expected = ImportException::class) fun refusesAnUnknownLayout() {
        importCsv(base, "a,b\n1,2\n", zone)
    }
}

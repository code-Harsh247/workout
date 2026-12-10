package com.harsh.workout.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

private const val BENCH = 1L
private const val PULL_UP = 2L
private const val PLANK = 3L

private val exercises = listOf(
    Exercise(BENCH, "Bench Press", "Barbell", "Chest", Kind.WEIGHTED),
    Exercise(PULL_UP, "Pull-up", "Bodyweight", "Back", Kind.BODYWEIGHT),
    Exercise(PLANK, "Plank", "Bodyweight", "Core", Kind.TIMED),
).associateBy { it.id }

private fun lift(kg: Double, reps: Int, done: Boolean = true) = SetEntry(weight = kg, reps = reps, done = done)
private fun reps(count: Int) = SetEntry(reps = count, done = true)
private fun hold(seconds: Int) = SetEntry(seconds = seconds, done = true)

private fun session(id: Long, exerciseId: Long, vararg sets: SetEntry) =
    Workout(id, null, "W$id", id * 86_400_000, id * 86_400_000 + 1, entries = listOf(Entry(exerciseId, sets.toList())))

private fun records(vararg workouts: Workout) = Records.from(exercises, workouts.toList())

class RecordsTest {
    @Test fun heavierWeightWinsEvenWithFewerReps() {
        assertTrue(beats(Kind.WEIGHTED, lift(72.5, 1), lift(70.0, 12)))
        assertFalse(beats(Kind.WEIGHTED, lift(70.0, 12), lift(72.5, 1)))
    }

    @Test fun atTheSameWeightMoreRepsWins() {
        assertTrue(beats(Kind.WEIGHTED, lift(70.0, 6), lift(70.0, 5)))
        assertFalse(beats(Kind.WEIGHTED, lift(70.0, 4), lift(70.0, 5)))
    }

    @Test fun aFullTieKeepsTheEarlierRecord() {
        val result = records(session(1, BENCH, lift(70.0, 5)), session(2, BENCH, lift(70.0, 5)))
        assertEquals(1L, result.best.getValue(BENCH).workoutId)
        assertTrue(result.newIn(2).isEmpty())
    }

    @Test fun poundConversionNoiseIsStillATie() {
        val once = WeightUnit.LB.toKg(135.0)
        val again = WeightUnit.LB.toKg(WeightUnit.LB.fromKg(once))
        assertFalse(beats(Kind.WEIGHTED, lift(again, 5), lift(once, 5)))
        assertFalse(beats(Kind.WEIGHTED, lift(once, 5), lift(again, 5)))
    }

    @Test fun bodyweightUsesMostReps() {
        val result = records(session(1, PULL_UP, reps(10)), session(2, PULL_UP, reps(12), reps(11)))
        assertEquals(12, result.best.getValue(PULL_UP).set.reps)
        assertEquals(10, result.newIn(2).single().previous.set.reps)
    }

    @Test fun timedUsesLongestTime() {
        val result = records(session(1, PLANK, hold(90)), session(2, PLANK, hold(60)), session(3, PLANK, hold(91)))
        assertEquals(91, result.best.getValue(PLANK).set.seconds)
        assertTrue(result.newIn(2).isEmpty())
        assertEquals(3, result.best.getValue(PLANK).workoutId.toInt())
    }

    @Test fun setsThatAreNotDoneNeverCount() {
        val result = records(session(1, BENCH, lift(60.0, 5)), session(2, BENCH, lift(100.0, 5, done = false)))
        assertEquals(60.0, result.best.getValue(BENCH).set.weight!!, 0.0)
        assertTrue(result.newIn(2).isEmpty())
    }

    @Test fun theFirstTimeIsNotANewPr() {
        val result = records(session(1, BENCH, lift(60.0, 5)))
        assertTrue(result.newIn(1).isEmpty())
        assertEquals(1L, result.best.getValue(BENCH).workoutId)
    }

    @Test fun onlyTheBestSetOfAWorkoutIsTheNewPrAndTheEarlierOfATieWins() {
        val result = records(
            session(1, BENCH, lift(70.0, 5)),
            session(2, BENCH, lift(71.0, 5), lift(72.5, 5), lift(72.5, 5)),
        )
        val pr = result.newIn(2).single()
        assertEquals(72.5, pr.set.weight!!, 0.0)
        assertEquals(1, pr.setIndex)
        assertEquals(70.0, pr.previous.set.weight!!, 0.0)
    }

    @Test fun workoutsAreJudgedInTimeOrderNotListOrder() {
        val result = records(session(2, BENCH, lift(80.0, 5)), session(1, BENCH, lift(70.0, 5)))
        assertEquals(70.0, result.newIn(2).single().previous.set.weight!!, 0.0)
        assertTrue(result.newIn(1).isEmpty())
    }

    @Test fun estimatedOneRepMaxNeverDecidesAPr() {
        // 60 × 20 has a higher estimate (100) than 70 × 5 (82), but the heavier set stays the record.
        assertTrue(epley(60.0, 20) > epley(70.0, 5))
        val result = records(session(1, BENCH, lift(70.0, 5)), session(2, BENCH, lift(60.0, 20)))
        assertEquals(70.0, result.best.getValue(BENCH).set.weight!!, 0.0)
    }

    @Test fun exercisesWithNoDoneSetsHaveNoRecord() {
        assertNull(records(session(1, BENCH, lift(70.0, 0))).best[BENCH])
    }
}

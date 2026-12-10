package com.harsh.workout.core

import kotlin.math.roundToLong

/** The best set of an exercise and the workout it was done in. */
data class Record(val set: SetEntry, val workoutId: Long, val date: Long)

/** A set that beat the previous best. */
data class NewPr(
    val exerciseId: Long,
    val set: SetEntry,
    val entryIndex: Int,
    val setIndex: Int,
    val previous: Record,
)

/** Only completed sets with the values their kind needs can hold a record. */
fun SetEntry.counts(kind: Kind): Boolean = done && when (kind) {
    Kind.WEIGHTED -> weight != null && weight >= 0 && (reps ?: 0) > 0
    Kind.BODYWEIGHT -> (reps ?: 0) > 0
    Kind.TIMED -> (seconds ?: 0) > 0
}

/** Compares in grams so unit conversion noise never turns a tie into a record. */
private fun grams(kg: Double?): Long = ((kg ?: 0.0) * 1000).roundToLong()

/**
 * True when [candidate] is strictly better than [current]. A full tie is not better,
 * so the earlier record stays.
 */
fun beats(kind: Kind, candidate: SetEntry, current: SetEntry): Boolean = when (kind) {
    Kind.WEIGHTED -> {
        val a = grams(candidate.weight)
        val b = grams(current.weight)
        a > b || (a == b && (candidate.reps ?: 0) > (current.reps ?: 0))
    }
    Kind.BODYWEIGHT -> (candidate.reps ?: 0) > (current.reps ?: 0)
    Kind.TIMED -> (candidate.seconds ?: 0) > (current.seconds ?: 0)
}

class Records private constructor(
    /** Current record per exercise id. */
    val best: Map<Long, Record>,
    private val newByWorkout: Map<Long, List<NewPr>>,
) {
    /** Records set in a workout. The first time an exercise is done is not a new PR. */
    fun newIn(workoutId: Long): List<NewPr> = newByWorkout[workoutId].orEmpty()

    companion object {
        private data class Candidate(val set: SetEntry, val entryIndex: Int, val setIndex: Int)

        fun from(exercises: Map<Long, Exercise>, workouts: List<Workout>): Records {
            val best = HashMap<Long, Record>()
            val newByWorkout = HashMap<Long, List<NewPr>>()
            for (workout in workouts.sortedWith(compareBy({ it.startedAt }, { it.id }))) {
                val top = LinkedHashMap<Long, Candidate>()
                workout.entries.forEachIndexed { entryIndex, entry ->
                    val kind = exercises[entry.exerciseId]?.kind ?: return@forEachIndexed
                    entry.sets.forEachIndexed { setIndex, set ->
                        val held = top[entry.exerciseId]
                        if (set.counts(kind) && (held == null || beats(kind, set, held.set))) {
                            top[entry.exerciseId] = Candidate(set, entryIndex, setIndex)
                        }
                    }
                }
                val fresh = ArrayList<NewPr>()
                for ((exerciseId, candidate) in top) {
                    val kind = exercises.getValue(exerciseId).kind
                    val previous = best[exerciseId]
                    if (previous != null && !beats(kind, candidate.set, previous.set)) continue
                    if (previous != null) {
                        fresh += NewPr(exerciseId, candidate.set, candidate.entryIndex, candidate.setIndex, previous)
                    }
                    best[exerciseId] = Record(candidate.set, workout.id, workout.startedAt)
                }
                if (fresh.isNotEmpty()) newByWorkout[workout.id] = fresh
            }
            return Records(best, newByWorkout)
        }
    }
}

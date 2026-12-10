package com.harsh.workout.core

import kotlin.random.Random

/* Ids are the clock plus random bits: two phones never pick the same one, and sorting by id still
   gives the order things were made in. Version 1 numbered them 1, 2, 3, which clashes across phones. */

/** Ids below this are version 1 numbers (or the built-in exercises). */
const val FIRST_GLOBAL_ID = 1L shl 40

/** An id above every id in [after]. */
fun newId(after: Long = 0, now: Long = System.currentTimeMillis()): Long =
    maxOf((now shl 20) or Random.nextLong(1L shl 20), after + 1)

val libraryExerciseIds: Set<Long> by lazy { exerciseLibrary().mapTo(HashSet()) { it.id } }

/** Renumbers everything still carrying a version 1 number. Built-in exercises keep theirs. */
fun AppData.withGlobalIds(): AppData {
    var last = 0L
    fun renumber(ids: List<Long>): Map<Long, Long> =
        ids.filter { it < FIRST_GLOBAL_ID }.sorted().associateWith { newId(last).also { next -> last = next } }

    return remapIds(
        exerciseIds = renumber(exercises.map { it.id }.filter { it !in libraryExerciseIds }),
        routineIds = renumber(routines.map { it.id }),
        workoutIds = renumber(workouts.map { it.id }),
    )
}

/** Changes ids and every reference to them. */
fun AppData.remapIds(
    exerciseIds: Map<Long, Long> = emptyMap(),
    routineIds: Map<Long, Long> = emptyMap(),
    workoutIds: Map<Long, Long> = emptyMap(),
): AppData {
    if (exerciseIds.isEmpty() && routineIds.isEmpty() && workoutIds.isEmpty()) return this
    fun exercise(id: Long) = exerciseIds[id] ?: id
    fun routine(id: Long) = routineIds[id] ?: id
    return copy(
        exercises = exercises.map { it.copy(id = exercise(it.id)) },
        routines = routines.map { r ->
            r.copy(id = routine(r.id), items = r.items.map { it.copy(exerciseId = exercise(it.exerciseId)) })
        },
        workouts = workouts.map { w ->
            w.copy(
                id = workoutIds[w.id] ?: w.id,
                routineId = w.routineId?.let(::routine),
                entries = w.entries.map { it.copy(exerciseId = exercise(it.exerciseId)) },
            )
        },
        settings = settings.copy(schedule = settings.schedule.mapValues { routine(it.value) }),
    )
}

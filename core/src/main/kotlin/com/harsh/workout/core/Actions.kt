package com.harsh.workout.core

/* Every change to the data is a pure function, so it can be tested without a phone. */

fun <T> List<T>.moved(from: Int, to: Int): List<T> {
    if (from == to || from !in indices || to !in indices) return this
    return toMutableList().apply { add(to, removeAt(from)) }
}

private fun <T> List<T>.replaced(index: Int, change: (T) -> T): List<T> =
    if (index !in indices) this else toMutableList().also { it[index] = change(it[index]) }

fun AppData.nextExerciseId(): Long = newId(exercises.maxOfOrNull { it.id } ?: 0)
fun AppData.nextRoutineId(): Long = newId(routines.maxOfOrNull { it.id } ?: 0)
fun AppData.nextWorkoutId(): Long = newId(workouts.maxOfOrNull { it.id } ?: 0)

fun AppData.changeWorkout(id: Long, change: (Workout) -> Workout): AppData =
    copy(workouts = workouts.map { if (it.id == id) change(it) else it })

private fun AppData.changeEntry(workoutId: Long, entry: Int, change: (Entry) -> Entry): AppData =
    changeWorkout(workoutId) { it.copy(entries = it.entries.replaced(entry, change)) }

/**
 * Starts a workout from a routine (or an empty one). If a workout is already running, it is
 * returned unchanged so there is never more than one.
 */
fun AppData.startWorkout(routineId: Long?, now: Long): Pair<AppData, Long> {
    active?.let { return this to it.id }
    val routine = routine(routineId)
    val workout = Workout(
        id = nextWorkoutId(),
        routineId = routine?.id,
        name = routine?.name ?: "Workout",
        startedAt = now,
        endedAt = null,
        entries = routine?.items.orEmpty().map { item ->
            Entry(item.exerciseId, List(item.sets.coerceAtLeast(1)) { SetEntry() })
        },
    )
    return copy(workouts = workouts + workout) to workout.id
}

fun AppData.updateSet(workoutId: Long, entry: Int, set: Int, change: (SetEntry) -> SetEntry): AppData =
    changeEntry(workoutId, entry) { it.copy(sets = it.sets.replaced(set, change)) }

/**
 * The values a set would get if it were ticked off without typing: last session's set, else the
 * set above it, else the routine's lower rep target.
 */
fun AppData.suggestion(workoutId: Long, entry: Int, set: Int): SetEntry {
    val workout = workout(workoutId) ?: return SetEntry()
    val item = workout.entries.getOrNull(entry) ?: return SetEntry()
    val previous = previousSets(this, item.exerciseId, workout.startedAt).getOrNull(set)
    val above = item.sets.take(set).lastOrNull { it.done }
    val target = routine(workout.routineId)?.items?.firstOrNull { it.exerciseId == item.exerciseId }
    return SetEntry(
        weight = previous?.weight ?: above?.weight,
        reps = previous?.reps ?: above?.reps ?: target?.repMin,
        seconds = previous?.seconds ?: above?.seconds,
    )
}

/**
 * Ticks a set done (filling blanks from the suggestion) or un-ticks it. Returns null when a
 * needed value is still missing.
 */
fun AppData.toggleDone(workoutId: Long, entry: Int, set: Int): AppData? {
    val item = workout(workoutId)?.entries?.getOrNull(entry) ?: return null
    val current = item.sets.getOrNull(set) ?: return null
    if (current.done) return updateSet(workoutId, entry, set) { it.copy(done = false) }
    val hint = suggestion(workoutId, entry, set)
    val kind = exercise(item.exerciseId).kind
    val filled = SetEntry(
        weight = if (kind == Kind.WEIGHTED) current.weight ?: hint.weight else null,
        reps = if (kind != Kind.TIMED) current.reps ?: hint.reps else null,
        seconds = if (kind == Kind.TIMED) current.seconds ?: hint.seconds else null,
        done = true,
    )
    if (!filled.counts(kind)) return null
    return updateSet(workoutId, entry, set) { filled }
}

fun AppData.addSet(workoutId: Long, entry: Int): AppData =
    changeEntry(workoutId, entry) { it.copy(sets = it.sets + SetEntry()) }

fun AppData.removeSet(workoutId: Long, entry: Int, set: Int): AppData =
    changeEntry(workoutId, entry) { e ->
        if (e.sets.size <= 1) e else e.copy(sets = e.sets.filterIndexed { i, _ -> i != set })
    }

fun AppData.addExercisesToWorkout(workoutId: Long, exerciseIds: List<Long>): AppData =
    changeWorkout(workoutId) { workout ->
        val have = workout.entries.map { it.exerciseId }.toSet()
        val added = exerciseIds.filter { it !in have }.map { Entry(it, List(3) { SetEntry() }) }
        workout.copy(entries = workout.entries + added)
    }

/** Swaps the exercise and keeps the number of sets; logged values belonged to the old one. */
fun AppData.replaceExercise(workoutId: Long, entry: Int, exerciseId: Long): AppData =
    changeWorkout(workoutId) { workout ->
        if (workout.entries.any { it.exerciseId == exerciseId }) workout
        else workout.copy(entries = workout.entries.replaced(entry) {
            Entry(exerciseId, List(it.sets.size) { SetEntry() })
        })
    }

fun AppData.removeEntry(workoutId: Long, entry: Int): AppData =
    changeWorkout(workoutId) { it.copy(entries = it.entries.filterIndexed { i, _ -> i != entry }) }

fun AppData.moveEntry(workoutId: Long, from: Int, to: Int): AppData =
    changeWorkout(workoutId) { it.copy(entries = it.entries.moved(from, to)) }

fun AppData.setEntryNote(workoutId: Long, entry: Int, note: String): AppData =
    changeEntry(workoutId, entry) { it.copy(note = note.trim().ifEmpty { null }) }

fun AppData.setWorkoutNote(workoutId: Long, note: String): AppData =
    changeWorkout(workoutId) { it.copy(note = note.trim().ifEmpty { null }) }

/**
 * Saves the done sets and drops the rest. A workout with nothing done is removed. Editing an
 * already finished workout keeps its original end time.
 */
fun AppData.finishWorkout(workoutId: Long, now: Long): AppData {
    val workout = workout(workoutId) ?: return this
    val entries = workout.entries
        .map { e -> e.copy(sets = e.sets.filter { it.done }) }
        .filter { it.sets.isNotEmpty() }
    if (entries.isEmpty()) return deleteWorkout(workoutId)
    return changeWorkout(workoutId) { it.copy(entries = entries, endedAt = it.endedAt ?: now) }
}

fun AppData.deleteWorkout(workoutId: Long): AppData =
    copy(workouts = workouts.filter { it.id != workoutId })

/** Adds the routine, or replaces the one with the same id. */
fun AppData.saveRoutine(routine: Routine): AppData =
    if (routines.any { it.id == routine.id }) {
        copy(routines = routines.map { if (it.id == routine.id) routine else it })
    } else {
        copy(routines = routines + routine)
    }

/** Past workouts stay; only the routine and its places in the schedule go. */
fun AppData.deleteRoutine(routineId: Long): AppData = copy(
    routines = routines.filter { it.id != routineId },
    settings = settings.copy(schedule = settings.schedule.filterValues { it != routineId }),
)

fun AppData.addExercise(name: String, equipment: String, muscle: String, kind: Kind): Pair<AppData, Long> {
    val clean = name.trim()
    exercises.firstOrNull { it.name.equals(clean, ignoreCase = true) }?.let { return this to it.id }
    val exercise = Exercise(nextExerciseId(), clean, equipment, muscle, kind)
    return copy(exercises = exercises + exercise) to exercise.id
}

/** Changing units also resets the weight step to the usual one for that unit. */
fun AppData.setUnit(unit: WeightUnit): AppData =
    if (unit == settings.unit) this
    else copy(settings = settings.copy(unit = unit, weightStep = if (unit == WeightUnit.KG) 2.5 else 5.0))

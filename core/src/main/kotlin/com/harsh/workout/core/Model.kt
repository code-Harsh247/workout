package com.harsh.workout.core

import java.time.DayOfWeek

enum class Kind { WEIGHTED, BODYWEIGHT, TIMED }

/** Weights are always stored in kilograms; the unit only changes what is shown and typed. */
enum class WeightUnit(val label: String, private val perKg: Double) {
    KG("kg", 1.0),
    LB("lb", 2.2046226218);

    fun fromKg(kg: Double): Double = kg * perKg
    fun toKg(value: Double): Double = value / perKg
}

enum class Accent(val label: String, val argb: Long) {
    LIME("Lime", 0xFFC8F031),
    SKY("Sky", 0xFF7DD3FC),
    ORANGE("Orange", 0xFFFF8A4C),
    WHITE("White", 0xFFF4F4F5),
}

data class Exercise(
    val id: Long,
    val name: String,
    val equipment: String,
    val muscle: String,
    val kind: Kind,
)

data class RoutineItem(val exerciseId: Long, val sets: Int, val repMin: Int, val repMax: Int)

data class Routine(val id: Long, val name: String, val items: List<RoutineItem>)

data class SetEntry(
    val weight: Double? = null,
    val reps: Int? = null,
    val seconds: Int? = null,
    val done: Boolean = false,
)

/** One exercise inside a workout. An exercise appears at most once per workout. */
data class Entry(val exerciseId: Long, val sets: List<SetEntry>, val note: String? = null)

data class Workout(
    val id: Long,
    val routineId: Long?,
    /** Kept on the workout so history keeps its name after a routine is deleted. */
    val name: String,
    val startedAt: Long,
    val endedAt: Long?,
    val note: String? = null,
    val entries: List<Entry>,
)

data class Settings(
    val name: String = "",
    val unit: WeightUnit = WeightUnit.KG,
    /** In the chosen unit. */
    val weightStep: Double = 2.5,
    /** Weekday to routine id. Days without an entry are rest days. */
    val schedule: Map<DayOfWeek, Long> = emptyMap(),
    val weekStart: DayOfWeek = DayOfWeek.MONDAY,
    val accent: Accent = Accent.LIME,
)

data class AppData(
    val exercises: List<Exercise> = emptyList(),
    val routines: List<Routine> = emptyList(),
    val workouts: List<Workout> = emptyList(),
    val settings: Settings = Settings(),
    /** Oldest first, one per day. */
    val bodyWeights: List<BodyWeight> = emptyList(),
) {
    val exercisesById: Map<Long, Exercise> by lazy { exercises.associateBy { it.id } }

    /** Finished workouts, oldest first. */
    val finished: List<Workout> by lazy {
        workouts.filter { it.endedAt != null }.sortedWith(compareBy({ it.startedAt }, { it.id }))
    }

    /** The workout being logged right now, if any. */
    val active: Workout? get() = workouts.firstOrNull { it.endedAt == null }

    fun exercise(id: Long): Exercise =
        exercisesById[id] ?: Exercise(id, "Unknown exercise", "Other", "Other", Kind.WEIGHTED)

    fun workout(id: Long): Workout? = workouts.firstOrNull { it.id == id }

    fun routine(id: Long?): Routine? = routines.firstOrNull { it.id == id }
}

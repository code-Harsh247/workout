package com.harsh.workout

import com.harsh.workout.core.AppData
import com.harsh.workout.core.BodyWeight
import com.harsh.workout.core.Entry
import com.harsh.workout.core.Routine
import com.harsh.workout.core.RoutineItem
import com.harsh.workout.core.SetEntry
import com.harsh.workout.core.Settings
import com.harsh.workout.core.Workout
import com.harsh.workout.core.exerciseLibrary
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

/** Sample data that mirrors the mockups, dated around Tuesday 8 December 2026. */
object Demo {
    val zone: ZoneId = ZoneId.of("Asia/Kolkata")

    fun at(month: Int, day: Int, hour: Int, minute: Int): Long =
        LocalDateTime.of(2026, month, day, hour, minute).atZone(zone).toInstant().toEpochMilli()

    val library = exerciseLibrary()
    fun id(name: String) = library.first { it.name == name }.id

    private fun sets(vararg pairs: Pair<Number, Int>) =
        pairs.map { (kg, reps) -> SetEntry(weight = kg.toDouble(), reps = reps, done = true) }

    private fun item(name: String, sets: Int, min: Int, max: Int) = RoutineItem(id(name), sets, min, max)

    val routines = listOf(
        Routine(1, "Push day", listOf(
            item("Bench Press", 4, 6, 8), item("Overhead Press", 3, 6, 8), item("Incline DB Press", 3, 8, 10),
            item("Lateral Raise", 3, 10, 12), item("Triceps Pushdown", 3, 10, 12),
        )),
        Routine(2, "Pull day", listOf(
            item("Deadlift", 3, 3, 5), item("Pull-up", 3, 6, 10), item("Barbell Row", 3, 6, 8),
            item("Lat Pulldown", 3, 8, 10), item("Face Pull", 3, 12, 15), item("Bicep Curl", 3, 8, 10),
        )),
        Routine(3, "Leg day", listOf(
            item("Back Squat", 4, 5, 8), item("Romanian Deadlift", 3, 8, 10), item("Leg Press", 3, 10, 12),
            item("Leg Curl", 3, 10, 12), item("Standing Calf Raise", 3, 12, 15),
        )),
    )

    private fun weighIn(month: Int, day: Int, kg: Double) = BodyWeight(LocalDate.of(2026, month, day), kg)

    private var next = 1L

    private fun workout(
        routine: Long, name: String, month: Int, day: Int, minutes: Int, vararg entries: Pair<String, List<SetEntry>>,
    ): Workout {
        val start = at(month, day, 18, 5)
        return Workout(
            next++, routine, name, start, start + minutes * 60_000L,
            entries = entries.map { Entry(id(it.first), it.second) },
        )
    }

    private fun push(month: Int, day: Int, minutes: Int, bench: List<SetEntry>, raise: List<SetEntry>) = workout(
        1, "Push day", month, day, minutes,
        "Bench Press" to bench,
        "Overhead Press" to sets(40 to 8, 40 to 8, 42.5 to 6),
        "Incline DB Press" to sets(22.5 to 10, 22.5 to 9, 22.5 to 8),
        "Lateral Raise" to raise,
        "Triceps Pushdown" to sets(30 to 12, 30 to 10, 27.5 to 12),
    )

    private fun history(): List<Workout> {
        next = 1
        val raise = sets(10 to 12, 10 to 12, 10 to 10)
        val older = listOf(
            Triple(10, 14, 62.5 to 5), Triple(10, 21, 62.5 to 6), Triple(10, 28, 65 to 5), Triple(11, 4, 65 to 5),
            Triple(11, 11, 65 to 6), Triple(11, 18, 67.5 to 5),
        ).map { (month, day, top) -> push(month, day, 50, sets(55 to 8, 60 to 6, top), raise) }
        return older + listOf(
            push(11, 27, 50, sets(60 to 8, 65 to 6, 67.5 to 5), raise),
            workout(3, "Leg day", 11, 28, 58, "Back Squat" to sets(90 to 6, 90 to 6, 90 to 6)),
            push(12, 2, 52, sets(62.5 to 8, 67.5 to 6, 70 to 5), sets(12.5 to 10, 12.5 to 10, 10 to 12)),
            workout(2, "Pull day", 12, 4, 55, "Barbell Row" to sets(70 to 8, 70 to 7), "Pull-up" to listOf(
                SetEntry(reps = 12, done = true), SetEntry(reps = 10, done = true),
            )),
            workout(3, "Leg day", 12, 5, 61, "Back Squat" to sets(95 to 5, 95 to 5, 95 to 4),
                "Leg Press" to sets(160 to 12, 160 to 12, 160 to 10)),
            workout(2, "Pull day", 12, 7, 48, "Deadlift" to sets(120 to 5, 120 to 4),
                "Barbell Row" to sets(65 to 8, 65 to 8), "Face Pull" to sets(25 to 15, 25 to 12),
                "Bicep Curl" to sets(14 to 10, 14 to 8)),
        )
    }

    fun data() = AppData(
        exercises = library,
        routines = routines,
        workouts = history(),
        settings = Settings(
            name = "Harsh",
            schedule = mapOf(
                DayOfWeek.MONDAY to 2L, DayOfWeek.TUESDAY to 1L, DayOfWeek.FRIDAY to 2L, DayOfWeek.SATURDAY to 3L,
            ),
        ),
        bodyWeights = listOf(
            weighIn(10, 17, 79.8), weighIn(10, 24, 79.5), weighIn(10, 31, 79.9), weighIn(11, 7, 79.2),
            weighIn(11, 14, 79.0), weighIn(11, 21, 78.8), weighIn(12, 5, 78.9), weighIn(12, 8, 78.4),
        ),
    )

    fun store(data: AppData = data(), now: Long = at(12, 8, 18, 44)) = AppStore(data, zone) { now }
}

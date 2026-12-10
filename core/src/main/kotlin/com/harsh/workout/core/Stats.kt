package com.harsh.workout.core

import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.YearMonth
import java.time.format.TextStyle
import java.time.temporal.TemporalAdjusters
import java.util.Locale
import kotlin.math.roundToInt

fun dateOf(millis: Long, zone: ZoneId): LocalDate = Instant.ofEpochMilli(millis).atZone(zone).toLocalDate()

/** Σ weight × reps of the done sets, in kg. */
fun Workout.volumeKg(): Double = entries.sumOf { entry ->
    entry.sets.filter { it.done }.sumOf { (it.weight ?: 0.0) * (it.reps ?: 0) }
}

fun Workout.doneSets(): Int = entries.sumOf { entry -> entry.sets.count { it.done } }

fun Workout.totalSets(): Int = entries.sumOf { it.sets.size }

fun Workout.durationMinutes(now: Long = endedAt ?: startedAt): Int =
    (((endedAt ?: now) - startedAt).coerceAtLeast(0) / 60_000.0).roundToInt()

/** Epley estimate. Shown only on the exercise history screen; it never decides a PR. */
fun epley(weight: Double, reps: Int): Double = weight * (1 + reps / 30.0)

fun weekStartOf(date: LocalDate, weekStart: DayOfWeek): LocalDate =
    date.with(TemporalAdjusters.previousOrSame(weekStart))

/**
 * Consecutive weeks with at least one workout. The current week does not break the streak
 * while it is still empty.
 */
fun weekStreak(workoutDates: Collection<LocalDate>, today: LocalDate, weekStart: DayOfWeek): Int {
    val weeks = workoutDates.mapTo(HashSet()) { weekStartOf(it, weekStart) }
    var week = weekStartOf(today, weekStart)
    if (week !in weeks) week = week.minusWeeks(1)
    var count = 0
    while (week in weeks) {
        count++
        week = week.minusWeeks(1)
    }
    return count
}

fun countInLastDays(workoutDates: Collection<LocalDate>, today: LocalDate, days: Long): Int =
    workoutDates.count { it > today.minusDays(days) && it <= today }

/** Average of the last three sessions of the routine, or a guess from its set count. */
fun estimatedMinutes(routine: Routine, finished: List<Workout>): Int {
    val recent = finished.filter { it.routineId == routine.id }.takeLast(3)
    val minutes = if (recent.isNotEmpty()) {
        recent.map { it.durationMinutes() }.average()
    } else {
        routine.items.sumOf { it.sets } * 3.4
    }
    return (minutes / 5).roundToInt() * 5
}

/** The done sets from the latest finished workout with this exercise that started before [before]. */
fun previousSets(data: AppData, exerciseId: Long, before: Long): List<SetEntry> {
    for (workout in data.finished.asReversed()) {
        if (workout.startedAt >= before) continue
        val sets = workout.entries.filter { it.exerciseId == exerciseId }.flatMap { e -> e.sets.filter { it.done } }
        if (sets.isNotEmpty()) return sets
    }
    return emptyList()
}

enum class Period(val label: String, val caption: String) {
    WEEK("Week", "last 7 days"),
    MONTH("Month", "last 30 days"),
    YEAR("Year", "last 12 months"),
}

data class Bucket(val label: String, val volumeKg: Double, val isCurrent: Boolean)

data class Progress(
    val buckets: List<Bucket>,
    val volumeKg: Double,
    val previousVolumeKg: Double,
    val workouts: Int,
    val averageMinutes: Int,
    val setsByMuscle: List<Pair<String, Int>>,
)

fun progress(data: AppData, period: Period, today: LocalDate, zone: ZoneId): Progress {
    val dated = data.finished.map { dateOf(it.startedAt, zone) to it }
    fun between(from: LocalDate, to: LocalDate) = dated.filter { it.first in from..to }.map { it.second }

    val spans: List<Triple<String, LocalDate, LocalDate>> = when (period) {
        Period.WEEK -> (6L downTo 0L).map { back ->
            val day = today.minusDays(back)
            Triple(day.dayOfWeek.getDisplayName(TextStyle.NARROW, Locale.ENGLISH), day, day)
        }
        Period.MONTH -> (5L downTo 0L).map { back ->
            val end = today.minusDays(back * 5)
            val start = end.minusDays(4)
            Triple(start.dayOfMonth.toString(), start, end)
        }
        Period.YEAR -> (11L downTo 0L).map { back ->
            val month = YearMonth.from(today).minusMonths(back)
            Triple(month.month.getDisplayName(TextStyle.NARROW, Locale.ENGLISH), month.atDay(1), month.atEndOfMonth())
        }
    }
    val from = spans.first().second
    val previousFrom = when (period) {
        Period.WEEK -> from.minusDays(7)
        Period.MONTH -> from.minusDays(30)
        Period.YEAR -> from.minusMonths(12)
    }
    val inRange = between(from, today)
    return Progress(
        buckets = spans.map { (label, start, end) ->
            Bucket(label, between(start, end).sumOf { it.volumeKg() }, today in start..end)
        },
        volumeKg = inRange.sumOf { it.volumeKg() },
        previousVolumeKg = between(previousFrom, from.minusDays(1)).sumOf { it.volumeKg() },
        workouts = inRange.size,
        averageMinutes = if (inRange.isEmpty()) 0 else inRange.map { it.durationMinutes() }.average().roundToInt(),
        setsByMuscle = inRange.flatMap { it.entries }
            .groupBy { data.exercise(it.exerciseId).muscle }
            .map { (muscle, entries) -> muscle to entries.sumOf { e -> e.sets.count { it.done } } }
            .filter { it.second > 0 }
            .sortedWith(compareByDescending<Pair<String, Int>> { it.second }.thenBy { it.first }),
    )
}

data class Session(val workout: Workout, val sets: List<SetEntry>, val newBest: Boolean)

/** One bar of the weekly chart. [value] is null for a week without the exercise. */
data class WeekBest(val date: LocalDate, val value: Double?)

data class ExerciseHistory(
    val record: Record?,
    /** Newest first. */
    val sessions: List<Session>,
    /** Eight weeks ending with the week of the latest session. */
    val weeks: List<WeekBest>,
)

/** The number charted for a set: estimated 1RM in kg, reps, or seconds. */
fun chartValue(kind: Kind, set: SetEntry): Double = when (kind) {
    Kind.WEIGHTED -> epley(set.weight ?: 0.0, set.reps ?: 0)
    Kind.BODYWEIGHT -> (set.reps ?: 0).toDouble()
    Kind.TIMED -> (set.seconds ?: 0).toDouble()
}

fun exerciseHistory(data: AppData, exerciseId: Long, records: Records, zone: ZoneId): ExerciseHistory {
    val kind = data.exercise(exerciseId).kind
    val sessions = data.finished.mapNotNull { workout ->
        val sets = workout.entries.filter { it.exerciseId == exerciseId }
            .flatMap { e -> e.sets.filter { it.counts(kind) } }
        if (sets.isEmpty()) null
        else Session(workout, sets, records.newIn(workout.id).any { it.exerciseId == exerciseId })
    }.reversed()

    val latest = sessions.firstOrNull()?.let { dateOf(it.workout.startedAt, zone) }
    val weeks = if (latest == null) emptyList() else {
        val lastWeek = weekStartOf(latest, data.settings.weekStart)
        (7L downTo 0L).map { back ->
            val week = lastWeek.minusWeeks(back)
            val inWeek = sessions.filter {
                weekStartOf(dateOf(it.workout.startedAt, zone), data.settings.weekStart) == week
            }
            val best = inWeek.maxByOrNull { s -> s.sets.maxOf { chartValue(kind, it) } }
            WeekBest(
                date = best?.let { dateOf(it.workout.startedAt, zone) } ?: week,
                value = best?.sets?.maxOf { chartValue(kind, it) },
            )
        }
    }
    return ExerciseHistory(records.best[exerciseId], sessions, weeks)
}

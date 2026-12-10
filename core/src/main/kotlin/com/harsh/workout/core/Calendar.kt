package com.harsh.workout.core

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId

/** How one day looks on the Today calendar. Each day is exactly one of these. */
enum class DayState { WORKOUT, TODAY, PLANNED, REST }

data class CalendarDay(
    val date: LocalDate,
    val state: DayState,
    /** The latest finished workout that day, if any. */
    val workoutId: Long? = null,
)

/** The month as whole weeks starting on [weekStart]; null where a cell belongs to another month. */
fun monthGrid(month: YearMonth, weekStart: DayOfWeek): List<LocalDate?> {
    val leading = (month.atDay(1).dayOfWeek.value - weekStart.value + 7) % 7
    val cells = List<LocalDate?>(leading) { null } + (1..month.lengthOfMonth()).map { month.atDay(it) }
    return cells + List<LocalDate?>((7 - cells.size % 7) % 7) { null }
}

/**
 * States are worked out from finished workouts and the weekly schedule; rest days are never stored.
 * Any day that isn't a workout, today or a planned future day is a rest day.
 */
fun AppData.calendarDays(month: YearMonth, today: LocalDate, zone: ZoneId): Map<LocalDate, CalendarDay> {
    // Oldest first, so the latest workout of a day wins.
    val workoutOn = finished.associate { dateOf(it.startedAt, zone) to it.id }
    return (1..month.lengthOfMonth()).map { month.atDay(it) }.associateWith { date ->
        val workout = workoutOn[date]
        val state = when {
            workout != null -> DayState.WORKOUT
            date == today -> DayState.TODAY
            date > today && routine(settings.schedule[date.dayOfWeek]) != null -> DayState.PLANNED
            else -> DayState.REST
        }
        CalendarDay(date, state, workout)
    }
}

/** Nothing to mark yet: no finished workout and nothing on the schedule. */
val AppData.calendarIsEmpty: Boolean
    get() = finished.isEmpty() && settings.schedule.values.none { routine(it) != null }

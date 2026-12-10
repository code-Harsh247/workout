package com.harsh.workout.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneOffset

class CalendarWeightTest {
    private val zone = ZoneOffset.UTC
    private val today = LocalDate.of(2026, 12, 8)
    private val december = YearMonth.of(2026, 12)

    private fun day(n: Int) = LocalDate.of(2026, 12, n)

    private fun workout(id: Long, day: Int, hour: Int, finished: Boolean = true): Workout {
        val start = LocalDate.of(2026, 12, day).atTime(hour, 0).toInstant(zone).toEpochMilli()
        return Workout(id, null, "Workout", start, if (finished) start + 60_000 else null, entries = emptyList())
    }

    private val planned = AppData(
        routines = listOf(Routine(1, "Push day", emptyList())),
        settings = Settings(schedule = mapOf(DayOfWeek.TUESDAY to 1L, DayOfWeek.FRIDAY to 1L)),
    )

    @Test fun gridIsWholeWeeksFromTheChosenFirstDay() {
        // 1 December 2026 is a Tuesday.
        val monday = monthGrid(december, DayOfWeek.MONDAY)
        assertEquals(35, monday.size)
        assertNull(monday[0])
        assertEquals(day(1), monday[1])
        assertEquals(day(31), monday[31])
        assertNull(monday[32])
        assertEquals(day(1), monthGrid(december, DayOfWeek.SUNDAY)[2])
        assertEquals(day(1), monthGrid(december, DayOfWeek.SATURDAY)[3])
    }

    @Test fun eachDayHasOneState() {
        val data = planned.copy(workouts = listOf(workout(1, 2, 9), workout(2, 2, 18), workout(3, 6, 9)))
        val days = data.calendarDays(december, today, zone)
        assertEquals(31, days.size)
        // Two workouts on a day: the later one opens.
        assertEquals(CalendarDay(day(2), DayState.WORKOUT, 2), days[day(2)])
        // An unscheduled day with a workout is still a workout day.
        assertEquals(DayState.WORKOUT, days.getValue(day(6)).state)
        // A scheduled day that was missed is just a rest day.
        assertEquals(DayState.REST, days.getValue(day(4)).state)
        assertEquals(DayState.TODAY, days.getValue(today).state)
        assertEquals(DayState.PLANNED, days.getValue(day(11)).state)
        assertEquals(DayState.REST, days.getValue(day(12)).state)
    }

    @Test fun trainingTodayFillsTheDay() {
        val data = planned.copy(workouts = listOf(workout(1, 8, 7)))
        assertEquals(DayState.WORKOUT, data.calendarDays(december, today, zone).getValue(today).state)
    }

    @Test fun anUnfinishedWorkoutDoesNotMarkTheDay() {
        val data = planned.copy(workouts = listOf(workout(1, 8, 7, finished = false)))
        assertEquals(DayState.TODAY, data.calendarDays(december, today, zone).getValue(today).state)
        assertTrue(AppData(workouts = data.workouts).calendarIsEmpty)
        assertFalse(planned.calendarIsEmpty)
    }

    @Test fun loggingTheSameDayAgainReplacesTheValue() {
        val data = AppData().logWeight(today, 78.9).logWeight(day(2), 79.0).logWeight(today, 78.4)
        assertEquals(listOf(BodyWeight(day(2), 79.0), BodyWeight(today, 78.4)), data.bodyWeights)
        assertEquals(listOf(BodyWeight(day(2), 79.0)), data.removeWeight(today).bodyWeights)
    }

    @Test fun trendCoversEightWeeks() {
        val data = AppData()
            .logWeight(today.minusWeeks(9), 90.0)
            .logWeight(today.minusWeeks(8), 79.8)
            .logWeight(today.minusWeeks(1), 78.9)
            .logWeight(today, 78.4)
        val trend = data.weightTrend(today)!!
        assertEquals(78.4, trend.latest.kg, 0.0)
        assertEquals(3, trend.points.size)
        assertEquals("−1.4 kg", trend.changeText(WeightUnit.KG))
        assertEquals("−3.1 lb", trend.changeText(WeightUnit.LB))
    }

    @Test fun trendNeedsTwoPointsToShowAChange() {
        assertNull(AppData().weightTrend(today))
        assertNull(AppData().logWeight(today, 78.0).weightTrend(today)!!.changeText(WeightUnit.KG))
        val old = AppData().logWeight(today.minusWeeks(20), 80.0).weightTrend(today)!!
        assertEquals(80.0, old.latest.kg, 0.0)
        assertTrue(old.points.isEmpty())
        val same = AppData().logWeight(day(1), 78.0).logWeight(today, 78.04).weightTrend(today)!!
        assertEquals("0.0 kg", same.changeText(WeightUnit.KG))
    }

    @Test fun weightsShowOneDecimalInEitherUnit() {
        assertEquals("80.0", bodyText(80.0, WeightUnit.KG))
        assertEquals("172.8", bodyText(WeightUnit.LB.toKg(172.8), WeightUnit.LB))
    }

    @Test fun weightsSurviveExportAndImport() {
        val data = AppData().logWeight(day(2), WeightUnit.LB.toKg(172.8)).logWeight(today, 78.4)
        val csv = exportWeightCsv(data)
        val result = importCsv(AppData(), csv, zone)
        assertTrue(result.weighIns)
        assertEquals(2, result.added)
        assertEquals("172.8", bodyText(result.data.bodyWeights.first().kg, WeightUnit.LB))
        assertEquals(78.4, result.data.bodyWeights.last().kg, 0.0)

        val again = importCsv(data.logWeight(today, 77.0), csv, zone)
        assertEquals(0, again.added)
        assertEquals(2, again.skipped)
        assertEquals(77.0, again.data.bodyWeights.last().kg, 0.0)
    }
}

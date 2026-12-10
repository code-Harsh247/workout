package com.harsh.workout.core

import java.math.BigDecimal
import java.math.RoundingMode
import java.time.LocalDate

/** One weigh-in, stored in kg. There is at most one per day. */
data class BodyWeight(val date: LocalDate, val kg: Double)

const val TREND_WEEKS = 8L

/** Saves the weight for a day, replacing any earlier value for that day. */
fun AppData.logWeight(date: LocalDate, kg: Double): AppData =
    copy(bodyWeights = (bodyWeights.filter { it.date != date } + BodyWeight(date, kg)).sortedBy { it.date })

fun AppData.removeWeight(date: LocalDate): AppData = copy(bodyWeights = bodyWeights.filter { it.date != date })

fun AppData.weightOn(date: LocalDate): BodyWeight? = bodyWeights.firstOrNull { it.date == date }

/** Body weight always shows one decimal: 78.4, 80.0. */
fun bodyText(kg: Double, unit: WeightUnit): String = oneDecimal(unit.fromKg(kg)).toPlainString()

private fun oneDecimal(value: Double): BigDecimal = BigDecimal.valueOf(value).setScale(1, RoundingMode.HALF_UP)

data class WeightTrend(
    val latest: BodyWeight,
    /** The weigh-ins of the last [TREND_WEEKS] weeks, oldest first. */
    val points: List<BodyWeight>,
)

fun AppData.weightTrend(today: LocalDate): WeightTrend? {
    val latest = bodyWeights.lastOrNull() ?: return null
    val from = today.minusWeeks(TREND_WEEKS)
    return WeightTrend(latest, bodyWeights.filter { it.date >= from && it.date <= today })
}

/**
 * Latest minus the oldest weigh-in of the window, as text such as "−1.4 kg". Null with fewer than two.
 * It is worked out from the rounded values so it always agrees with the numbers shown.
 */
fun WeightTrend.changeText(unit: WeightUnit): String? {
    if (points.size < 2) return null
    val change = oneDecimal(unit.fromKg(points.last().kg)) - oneDecimal(unit.fromKg(points.first().kg))
    val sign = when {
        change.signum() < 0 -> "−"
        change.signum() > 0 -> "+"
        else -> ""
    }
    return "$sign${change.abs().toPlainString()} ${unit.label}"
}

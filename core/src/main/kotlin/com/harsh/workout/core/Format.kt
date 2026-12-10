package com.harsh.workout.core

import java.math.BigDecimal
import java.math.RoundingMode
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToLong

/** Up to two decimals, without trailing zeros: 62.5, 70, 1.25. */
fun num(value: Double): String =
    BigDecimal.valueOf(value).setScale(2, RoundingMode.HALF_UP).stripTrailingZeros().toPlainString()

fun weightText(kg: Double, unit: WeightUnit): String = num(unit.fromKg(kg))

fun thousands(value: Double): String = String.format(Locale.US, "%,d", value.roundToLong())

fun secondsText(seconds: Int): String =
    if (seconds < 60) "${seconds}s" else String.format(Locale.US, "%d:%02d", seconds / 60, seconds % 60)

/** Running clock for the live workout. */
fun clockText(millis: Long): String {
    val total = millis.coerceAtLeast(0) / 1000
    val hours = total / 3600
    val minutes = total % 3600 / 60
    val seconds = total % 60
    return if (hours > 0) String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
    else String.format(Locale.US, "%02d:%02d", minutes, seconds)
}

/** "62.5×8", "8 reps" or "1:30". */
fun setShort(kind: Kind, set: SetEntry, unit: WeightUnit): String = when (kind) {
    Kind.WEIGHTED -> "${weightText(set.weight ?: 0.0, unit)}×${set.reps ?: 0}"
    Kind.BODYWEIGHT -> "${set.reps ?: 0} reps"
    Kind.TIMED -> secondsText(set.seconds ?: 0)
}

/** "62.5 × 8", "8 reps" or "1:30". */
fun setSpaced(kind: Kind, set: SetEntry, unit: WeightUnit): String =
    if (kind == Kind.WEIGHTED) "${weightText(set.weight ?: 0.0, unit)} × ${set.reps ?: 0}"
    else setShort(kind, set, unit)

/** "70 kg × 5", "8 reps" or "1:30". */
fun setLong(kind: Kind, set: SetEntry, unit: WeightUnit): String =
    if (kind == Kind.WEIGHTED) "${weightText(set.weight ?: 0.0, unit)} ${unit.label} × ${set.reps ?: 0}"
    else setShort(kind, set, unit)

fun plural(count: Int, word: String): String = "$count $word${if (count == 1) "" else "s"}"

private fun pattern(value: String) = DateTimeFormatter.ofPattern(value, Locale.ENGLISH)

private val dayMonth = pattern("EEE, d MMM")
private val dayMonthPlain = pattern("EEE d MMM")
private val longDay = pattern("EEEE, d MMMM")
private val shortMonthDay = pattern("MMM d")
private val time = pattern("h:mm")
private val half = pattern("a")

/** "Tue, 8 Dec" */
fun LocalDate.dayText(): String = format(dayMonth)

/** "Tue 8 Dec" */
fun LocalDate.dayTextPlain(): String = format(dayMonthPlain)

/** "Tuesday, 8 December" */
fun LocalDate.longText(): String = format(longDay)

/** "Dec 8" */
fun LocalDate.monthDayText(): String = format(shortMonthDay)

/** "6:12 – 7:06 pm" */
fun timeRange(start: Long, end: Long, zone: ZoneId): String {
    val a = Instant.ofEpochMilli(start).atZone(zone)
    val b = Instant.ofEpochMilli(end).atZone(zone)
    val halfA = a.format(half).lowercase()
    val halfB = b.format(half).lowercase()
    val first = if (halfA == halfB) a.format(time) else "${a.format(time)} $halfA"
    return "$first – ${b.format(time)} $halfB"
}

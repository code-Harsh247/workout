package com.harsh.workout.core

import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException
import java.util.Locale

private val stamp = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss", Locale.US)

private val columns = listOf(
    "workout_start", "workout_end", "workout_name", "workout_note",
    "exercise", "muscle", "equipment", "kind", "exercise_note",
    "set", "weight_kg", "reps", "seconds",
)

private fun quote(value: String): String =
    if (value.any { it == ',' || it == '"' || it == '\n' || it == '\r' }) "\"${value.replace("\"", "\"\"")}\""
    else value

/** One row per set of every finished workout. */
fun exportCsv(data: AppData, zone: ZoneId): String = buildString {
    appendLine(columns.joinToString(","))
    fun time(millis: Long) = Instant.ofEpochMilli(millis).atZone(zone).toLocalDateTime().format(stamp)
    for (workout in data.finished) {
        for (entry in workout.entries) {
            val exercise = data.exercise(entry.exerciseId)
            entry.sets.filter { it.done }.forEachIndexed { index, set ->
                val row = listOf(
                    time(workout.startedAt), time(workout.endedAt ?: workout.startedAt), workout.name,
                    workout.note.orEmpty(), exercise.name, exercise.muscle, exercise.equipment,
                    exercise.kind.name.lowercase(), entry.note.orEmpty(), (index + 1).toString(),
                    set.weight?.let { num(it) }.orEmpty(), set.reps?.toString().orEmpty(),
                    set.seconds?.toString().orEmpty(),
                )
                appendLine(row.joinToString(",") { quote(it) })
            }
        }
    }
}

/** RFC 4180 style parsing: quoted fields may hold delimiters, quotes and newlines. */
fun parseCsv(text: String, delimiter: Char = ','): List<List<String>> {
    val rows = ArrayList<List<String>>()
    var row = ArrayList<String>()
    val field = StringBuilder()
    var quoted = false
    var i = 0
    fun endRow() {
        row.add(field.toString())
        field.clear()
        if (row.any { it.isNotEmpty() }) rows.add(row)
        row = ArrayList()
    }
    while (i < text.length) {
        val c = text[i]
        when {
            quoted && c == '"' && text.getOrNull(i + 1) == '"' -> { field.append('"'); i++ }
            c == '"' && (quoted || field.isEmpty()) -> quoted = !quoted
            !quoted && c == delimiter -> { row.add(field.toString()); field.clear() }
            !quoted && c == '\n' -> endRow()
            !quoted && c == '\r' -> Unit
            else -> field.append(c)
        }
        i++
    }
    endRow()
    return rows
}

data class ImportResult(val data: AppData, val added: Int, val skipped: Int)

class ImportException(message: String) : Exception(message)

private class ImportRow(
    val start: Long,
    val end: Long?,
    val workoutName: String,
    val workoutNote: String?,
    val exercise: String,
    val muscle: String?,
    val equipment: String?,
    val kind: Kind?,
    val exerciseNote: String?,
    val weightKg: Double?,
    val reps: Int?,
    val seconds: Int?,
)

private val timePatterns = listOf(
    "yyyy-MM-dd HH:mm:ss", "yyyy-MM-dd HH:mm", "yyyy-MM-dd'T'HH:mm:ss", "d MMM yyyy, HH:mm",
).map { DateTimeFormatter.ofPattern(it, Locale.ENGLISH) }

private fun parseTime(value: String, zone: ZoneId): Long? {
    for (format in timePatterns) {
        try {
            return LocalDateTime.parse(value.trim(), format).atZone(zone).toInstant().toEpochMilli()
        } catch (_: DateTimeParseException) {
            // try the next pattern
        }
    }
    return null
}

/** "1h 2m", "45m" or "50s", as written by Strong. */
private fun parseDuration(value: String): Long? {
    val parts = Regex("(\\d+)\\s*([hms])").findAll(value).toList()
    if (parts.isEmpty()) return null
    return parts.sumOf {
        val n = it.groupValues[1].toLong()
        when (it.groupValues[2]) {
            "h" -> n * 3_600_000
            "m" -> n * 60_000
            else -> n * 1000
        }
    }
}

/**
 * Reads this app's own export, and the CSV exports of Strong and Hevy. Workouts that are already
 * here (same start minute and name) are skipped.
 */
fun importCsv(data: AppData, text: String, zone: ZoneId): ImportResult {
    val clean = text.removePrefix("﻿")
    val header = clean.lineSequence().firstOrNull().orEmpty()
    val delimiter = if (header.count { it == ';' } > header.count { it == ',' }) ';' else ','
    val table = parseCsv(clean, delimiter)
    if (table.size < 2) throw ImportException("The file has no rows.")
    val index = table.first().mapIndexed { i, name -> name.trim().lowercase() to i }.toMap()

    fun List<String>.get(name: String): String? =
        index[name]?.let { getOrNull(it) }?.trim()?.ifEmpty { null }

    fun List<String>.number(name: String): Double? = get(name)?.replace(',', '.')?.toDoubleOrNull()

    fun List<String>.positive(name: String): Int? = number(name)?.toInt()?.takeIf { it > 0 }

    val read: (List<String>) -> ImportRow? = when {
        "workout_start" in index && "exercise" in index -> { r ->
            val start = r.get("workout_start")?.let { parseTime(it, zone) }
            val name = r.get("exercise")
            if (start == null || name == null) null else ImportRow(
                start, r.get("workout_end")?.let { parseTime(it, zone) },
                r.get("workout_name") ?: "Workout", r.get("workout_note"), name,
                r.get("muscle"), r.get("equipment"),
                r.get("kind")?.let { k -> Kind.entries.firstOrNull { it.name.equals(k, true) } },
                r.get("exercise_note"), r.number("weight_kg"), r.positive("reps"), r.positive("seconds"),
            )
        }
        "date" in index && "exercise name" in index -> { r -> // Strong
            val start = r.get("date")?.let { parseTime(it, zone) }
            val name = r.get("exercise name")
            if (start == null || name == null) null else ImportRow(
                start, r.get("duration")?.let(::parseDuration)?.let { start + it },
                r.get("workout name") ?: "Workout", r.get("workout notes"), name, null, null, null,
                r.get("notes"), r.number("weight")?.let { data.settings.unit.toKg(it) },
                r.positive("reps"), r.positive("seconds"),
            )
        }
        "start_time" in index && "exercise_title" in index -> { r -> // Hevy
            val start = r.get("start_time")?.let { parseTime(it, zone) }
            val name = r.get("exercise_title")
            if (start == null || name == null) null else ImportRow(
                start, r.get("end_time")?.let { parseTime(it, zone) },
                r.get("title") ?: "Workout", r.get("description"), name, null, null, null,
                r.get("exercise_notes"),
                r.number("weight_kg") ?: r.number("weight_lbs")?.let { WeightUnit.LB.toKg(it) },
                r.positive("reps"), r.positive("duration_seconds"),
            )
        }
        else -> throw ImportException("This CSV layout isn't recognised.")
    }

    val rows = table.drop(1).mapNotNull(read).filter { it.reps != null || it.seconds != null }
    if (rows.isEmpty()) throw ImportException("No sets could be read from the file.")

    var result = data
    val ids = HashMap<String, Long>()
    for ((name, sets) in rows.groupBy { it.exercise.lowercase() }) {
        val first = sets.first()
        val kind = first.kind ?: when {
            sets.all { it.reps == null } -> Kind.TIMED
            sets.all { (it.weightKg ?: 0.0) <= 0.0 } -> Kind.BODYWEIGHT
            else -> Kind.WEIGHTED
        }
        val (next, id) = result.addExercise(first.exercise, first.equipment ?: "Other", first.muscle ?: "Other", kind)
        result = next
        ids[name] = id
    }

    val existing = data.workouts.mapTo(HashSet()) { it.startedAt / 60_000 to it.name }
    var added = 0
    var skipped = 0
    for ((key, group) in rows.groupBy { it.start to it.workoutName }) {
        val (start, name) = key
        if (!existing.add(start / 60_000 to name)) {
            skipped++
            continue
        }
        val entries = group.groupBy { ids.getValue(it.exercise.lowercase()) }.map { (exerciseId, sets) ->
            val kind = result.exercise(exerciseId).kind
            Entry(
                exerciseId,
                sets.map {
                    SetEntry(
                        weight = if (kind == Kind.WEIGHTED) it.weightKg ?: 0.0 else null,
                        reps = if (kind != Kind.TIMED) it.reps else null,
                        seconds = if (kind == Kind.TIMED) it.seconds else null,
                        done = true,
                    )
                },
                sets.firstNotNullOfOrNull { it.exerciseNote },
            )
        }
        val workout = Workout(
            id = result.nextWorkoutId(),
            routineId = result.routines.firstOrNull { it.name.equals(name, true) }?.id,
            name = name,
            startedAt = start,
            endedAt = group.firstNotNullOfOrNull { it.end } ?: start,
            note = group.firstNotNullOfOrNull { it.workoutNote },
            entries = entries,
        )
        result = result.copy(workouts = result.workouts + workout)
        added++
    }
    return ImportResult(result, added, skipped)
}

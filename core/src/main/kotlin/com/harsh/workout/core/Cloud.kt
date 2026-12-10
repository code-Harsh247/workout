package com.harsh.workout.core

import java.time.DayOfWeek
import java.time.LocalDate

/*
 * What an account holds in the cloud, one document per thing. Only these travel: your own
 * exercises (the built-in ones are the same everywhere), routines, finished workouts, weigh-ins and
 * settings. A workout still being logged stays on its phone.
 */

enum class CloudKind(val collection: String) {
    EXERCISE("exercises"),
    ROUTINE("routines"),
    WORKOUT("workouts"),
    WEIGHT("weights"),
    SETTINGS("settings"),
}

data class CloudKey(val kind: CloudKind, val id: String)

/** [fields] is null when the document has been deleted. */
data class CloudDoc(val key: CloudKey, val fields: Map<String, Any?>?)

private const val SETTINGS_ID = "main"

private fun key(kind: CloudKind, id: Any) = CloudKey(kind, id.toString())

private fun Exercise.fields() = mapOf<String, Any?>(
    "name" to name, "equipment" to equipment, "muscle" to muscle, "kind" to kind.name,
)

private fun Routine.fields() = mapOf<String, Any?>(
    "name" to name,
    "items" to items.map {
        mapOf(
            "exercise" to it.exerciseId, "sets" to it.sets.toLong(),
            "min" to it.repMin.toLong(), "max" to it.repMax.toLong(),
        )
    },
)

private fun Workout.fields() = mapOf<String, Any?>(
    "routine" to routineId,
    "name" to name,
    "start" to startedAt,
    "end" to endedAt,
    "note" to note,
    "entries" to entries.map { entry ->
        mapOf(
            "exercise" to entry.exerciseId,
            "note" to entry.note,
            "sets" to entry.sets.map {
                mapOf(
                    "weight" to it.weight, "reps" to it.reps?.toLong(),
                    "seconds" to it.seconds?.toLong(), "done" to it.done,
                )
            },
        )
    },
)

private fun BodyWeight.fields() = mapOf<String, Any?>("kg" to kg)

private fun Settings.fields() = mapOf<String, Any?>(
    "name" to name,
    "unit" to unit.name,
    "weightStep" to weightStep,
    "schedule" to schedule.entries.associate { it.key.name to it.value },
    "weekStart" to weekStart.name,
    "accent" to accent.name,
)

private fun AppData.ownExercises() = exercises.filter { it.id !in libraryExerciseIds }

/** Everything this data should have in the cloud. */
fun AppData.cloudDocs(): List<CloudDoc> =
    ownExercises().map { CloudDoc(key(CloudKind.EXERCISE, it.id), it.fields()) } +
        routines.map { CloudDoc(key(CloudKind.ROUTINE, it.id), it.fields()) } +
        finished.map { CloudDoc(key(CloudKind.WORKOUT, it.id), it.fields()) } +
        bodyWeights.map { CloudDoc(key(CloudKind.WEIGHT, it.date), it.fields()) } +
        CloudDoc(key(CloudKind.SETTINGS, SETTINGS_ID), settings.fields())

private fun <T> differences(
    kind: CloudKind,
    old: List<T>,
    new: List<T>,
    id: (T) -> Any,
    fields: (T) -> Map<String, Any?>,
): List<CloudDoc> {
    if (old === new) return emptyList()
    val before = old.associateBy(id)
    val after = new.associateBy(id)
    return after.filter { before[it.key] != it.value }.map { CloudDoc(key(kind, it.key), fields(it.value)) } +
        before.keys.filter { it !in after }.map { CloudDoc(key(kind, it), null) }
}

/** The documents to write so the cloud follows a change made on this phone. */
fun cloudChanges(old: AppData, new: AppData): List<CloudDoc> {
    if (old === new) return emptyList()
    val settings =
        if (old.settings == new.settings) emptyList()
        else listOf(CloudDoc(key(CloudKind.SETTINGS, SETTINGS_ID), new.settings.fields()))
    return differences(CloudKind.EXERCISE, old.ownExercises(), new.ownExercises(), { it.id }, { it.fields() }) +
        differences(CloudKind.ROUTINE, old.routines, new.routines, { it.id }, { it.fields() }) +
        differences(CloudKind.WORKOUT, old.finished, new.finished, { it.id }, { it.fields() }) +
        differences(CloudKind.WEIGHT, old.bodyWeights, new.bodyWeights, { it.date }, { it.fields() }) +
        settings
}

/* Reading back. A document that can't be understood is skipped rather than breaking the app. */

private fun Map<*, *>.text(name: String) = this[name] as? String
private fun Map<*, *>.long(name: String) = (this[name] as? Number)?.toLong()
private fun Map<*, *>.int(name: String) = (this[name] as? Number)?.toInt()
private fun Map<*, *>.double(name: String) = (this[name] as? Number)?.toDouble()
private fun Map<*, *>.maps(name: String) = (this[name] as? List<*>).orEmpty().filterIsInstance<Map<*, *>>()

private inline fun <reified T : Enum<T>> Map<*, *>.choice(name: String): T? =
    enumValues<T>().firstOrNull { it.name == this[name] }

private fun exercise(id: Long, map: Map<String, Any?>): Exercise? = Exercise(
    id,
    map.text("name") ?: return null,
    map.text("equipment") ?: "Other",
    map.text("muscle") ?: "Other",
    map.choice<Kind>("kind") ?: return null,
)

private fun routine(id: Long, map: Map<String, Any?>): Routine? = Routine(
    id,
    map.text("name") ?: return null,
    map.maps("items").mapNotNull {
        RoutineItem(
            it.long("exercise") ?: return@mapNotNull null,
            it.int("sets") ?: 3, it.int("min") ?: 8, it.int("max") ?: 12,
        )
    },
)

private fun workout(id: Long, map: Map<String, Any?>): Workout? = Workout(
    id = id,
    routineId = map.long("routine"),
    name = map.text("name") ?: return null,
    startedAt = map.long("start") ?: return null,
    endedAt = map.long("end") ?: return null,
    note = map.text("note"),
    entries = map.maps("entries").mapNotNull { entry ->
        Entry(
            entry.long("exercise") ?: return@mapNotNull null,
            entry.maps("sets").map {
                SetEntry(it.double("weight"), it.int("reps"), it.int("seconds"), it["done"] == true)
            },
            entry.text("note"),
        )
    },
)

private fun settings(map: Map<String, Any?>, current: Settings) = Settings(
    name = map.text("name") ?: current.name,
    unit = map.choice<WeightUnit>("unit") ?: current.unit,
    weightStep = map.double("weightStep") ?: current.weightStep,
    schedule = (map["schedule"] as? Map<*, *>)?.entries?.mapNotNull { (day, routine) ->
        val weekday = DayOfWeek.entries.firstOrNull { it.name == day } ?: return@mapNotNull null
        weekday to ((routine as? Number)?.toLong() ?: return@mapNotNull null)
    }?.toMap() ?: current.schedule,
    weekStart = map.choice<DayOfWeek>("weekStart") ?: current.weekStart,
    accent = map.choice<Accent>("accent") ?: current.accent,
)

/** Adds, replaces or removes one thing; the list itself is returned when nothing changes. */
private fun <T, K> List<T>.with(id: K, value: T?, idOf: (T) -> K): List<T> {
    val index = indexOfFirst { idOf(it) == id }
    return when {
        value == null -> if (index < 0) this else filterIndexed { i, _ -> i != index }
        index < 0 -> this + value
        this[index] == value -> this
        else -> toMutableList().also { it[index] = value }
    }
}

/** Brings changes from the cloud into the data on this phone. */
fun AppData.applyCloud(docs: List<CloudDoc>): AppData {
    var exercises = exercises
    var routines = routines
    var workouts = workouts
    var weights = bodyWeights
    var settings = settings

    for ((key, fields) in docs) {
        if (key.kind == CloudKind.SETTINGS) {
            if (fields != null) settings = settings(fields, settings)
            continue
        }
        if (key.kind == CloudKind.WEIGHT) {
            val date = runCatching { LocalDate.parse(key.id) }.getOrNull() ?: continue
            val value = fields?.double("kg")?.let { BodyWeight(date, it) }
            if (fields != null && value == null) continue
            weights = weights.with(date, value) { it.date }
            continue
        }
        val id = key.id.toLongOrNull() ?: continue
        when (key.kind) {
            CloudKind.EXERCISE -> {
                if (id in libraryExerciseIds) continue
                val value = fields?.let { exercise(id, it) ?: continue }
                exercises = exercises.with(id, value) { it.id }
            }
            CloudKind.ROUTINE -> {
                val value = fields?.let { routine(id, it) ?: continue }
                routines = routines.with(id, value) { it.id }
            }
            CloudKind.WORKOUT -> {
                val value = fields?.let { workout(id, it) ?: continue }
                workouts = workouts.with(id, value) { it.id }
            }
            else -> Unit
        }
    }

    if (exercises === this.exercises && routines === this.routines && workouts === this.workouts &&
        weights === this.bodyWeights && settings == this.settings
    ) {
        return this
    }
    // Keep the same order a restart would give.
    return copy(
        exercises = if (exercises === this.exercises) exercises else exercises.sortedBy { it.id },
        routines = if (routines === this.routines) routines else routines.sortedBy { it.id },
        workouts = if (workouts === this.workouts) workouts else workouts.sortedBy { it.id },
        bodyWeights = if (weights === this.bodyWeights) weights else weights.sortedBy { it.date },
        settings = settings,
    )
}

data class Link(val data: AppData, val upload: List<CloudDoc>)

/**
 * Joins what is on this phone with what the account already holds, for the first sync. Nothing on
 * either side is lost; where both have the same day's weigh-in or settings, the account's wins.
 */
fun linkAccount(local: AppData, remote: List<CloudDoc>): Link {
    val numbered = local.withGlobalIds()
    // The same exercise made on two phones should stay one exercise.
    val theirs = remote.filter { it.key.kind == CloudKind.EXERCISE }
        .mapNotNull { doc -> doc.fields?.text("name")?.let { it.lowercase() to doc.key.id.toLong() } }
        .toMap()
    val same = numbered.ownExercises().mapNotNull { mine -> theirs[mine.name.lowercase()]?.let { mine.id to it } }
        .toMap()
    val merged = numbered.remapIds(exerciseIds = same)
        .let { data -> data.copy(exercises = data.exercises.distinctBy { it.id }) }
        .applyCloud(remote)
    val stored = remote.associate { it.key to it.fields }
    return Link(merged, merged.cloudDocs().filter { stored[it.key] != it.fields })
}

/** A phone with no one's data on it. */
fun emptyPhone(): AppData = AppData(exercises = exerciseLibrary())

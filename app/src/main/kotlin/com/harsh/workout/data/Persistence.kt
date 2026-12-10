package com.harsh.workout.data

import com.harsh.workout.core.Accent
import com.harsh.workout.core.AppData
import com.harsh.workout.core.BodyWeight
import com.harsh.workout.core.Entry
import com.harsh.workout.core.Exercise
import com.harsh.workout.core.Kind
import com.harsh.workout.core.Routine
import com.harsh.workout.core.RoutineItem
import com.harsh.workout.core.SetEntry
import com.harsh.workout.core.Settings
import com.harsh.workout.core.WeightUnit
import com.harsh.workout.core.Workout
import com.harsh.workout.core.exerciseLibrary
import java.time.DayOfWeek
import java.time.LocalDate

/** Loads everything at start-up, then writes only what changed. Call off the main thread. */
class Persistence(private val database: AppDatabase) {
    private val dao = database.dao()

    fun load(): AppData {
        if (dao.exercises().isEmpty()) {
            dao.putExercises(exerciseLibrary().map { it.toRow() })
        }
        val items = dao.routineItems().groupBy { it.routineId }
        val entries = dao.entries().groupBy { it.workoutId }
        val sets = dao.sets().groupBy { it.workoutId to it.entryPosition }
        return AppData(
            exercises = dao.exercises().map {
                Exercise(it.id, it.name, it.equipment, it.muscle, Kind.valueOf(it.kind))
            },
            routines = dao.routines().map { routine ->
                Routine(routine.id, routine.name, items[routine.id].orEmpty().map {
                    RoutineItem(it.exerciseId, it.sets, it.repMin, it.repMax)
                })
            },
            workouts = dao.workouts().map { w ->
                Workout(
                    w.id, w.routineId, w.name, w.startedAt, w.endedAt, w.note,
                    entries[w.id].orEmpty().map { e ->
                        Entry(e.exerciseId, sets[w.id to e.position].orEmpty().map {
                            SetEntry(it.weight, it.reps, it.seconds, it.done)
                        }, e.note)
                    },
                )
            },
            settings = readSettings(dao.settings().associate { it.key to it.value }),
            bodyWeights = dao.bodyWeights().map { BodyWeight(LocalDate.ofEpochDay(it.day), it.kg) },
        )
    }

    fun save(old: AppData, new: AppData) = database.runInTransaction {
        if (old.exercises !== new.exercises) {
            // Exercises go when an account signs out, or when they are renumbered for syncing.
            val kept = new.exercisesById
            old.exercises.filter { it.id !in kept }.forEach { dao.deleteExercise(it.id) }
            dao.putExercises(new.exercises.filter { old.exercisesById[it.id] != it }.map { it.toRow() })
        }
        if (old.routines !== new.routines) {
            val before = old.routines.associateBy { it.id }
            val after = new.routines.mapTo(HashSet()) { it.id }
            before.keys.filter { it !in after }.forEach {
                dao.deleteRoutine(it)
                dao.deleteRoutineItems(it)
            }
            new.routines.filter { before[it.id] != it }.forEach { routine ->
                dao.putRoutine(RoutineRow(routine.id, routine.name))
                dao.deleteRoutineItems(routine.id)
                dao.putRoutineItems(routine.items.mapIndexed { i, item ->
                    RoutineItemRow(routine.id, i, item.exerciseId, item.sets, item.repMin, item.repMax)
                })
            }
        }
        if (old.workouts !== new.workouts) {
            val before = old.workouts.associateBy { it.id }
            val after = new.workouts.mapTo(HashSet()) { it.id }
            before.keys.filter { it !in after }.forEach(::removeWorkout)
            new.workouts.filter { before[it.id] != it }.forEach(::writeWorkout)
        }
        if (old.settings != new.settings) dao.putSettings(writeSettings(new.settings))
        if (old.bodyWeights !== new.bodyWeights) {
            val before = old.bodyWeights.associateBy { it.date }
            val after = new.bodyWeights.mapTo(HashSet()) { it.date }
            before.keys.filter { it !in after }.forEach { dao.deleteBodyWeight(it.toEpochDay()) }
            dao.putBodyWeights(new.bodyWeights.filter { before[it.date] != it }.map {
                BodyWeightRow(it.date.toEpochDay(), it.kg)
            })
        }
    }

    private fun removeWorkout(id: Long) {
        dao.deleteWorkout(id)
        dao.deleteEntries(id)
        dao.deleteSets(id)
    }

    private fun writeWorkout(w: Workout) {
        removeWorkout(w.id)
        dao.putWorkout(WorkoutRow(w.id, w.routineId, w.name, w.startedAt, w.endedAt, w.note))
        dao.putEntries(w.entries.mapIndexed { i, e -> EntryRow(w.id, i, e.exerciseId, e.note) })
        dao.putSets(w.entries.flatMapIndexed { i, e ->
            e.sets.mapIndexed { j, s -> SetRow(w.id, i, j, s.weight, s.reps, s.seconds, s.done) }
        })
    }

    private fun Exercise.toRow() = ExerciseRow(id, name, equipment, muscle, kind.name)

    private fun readSettings(map: Map<String, String>): Settings {
        val defaults = Settings()
        return Settings(
            name = map["name"] ?: defaults.name,
            unit = WeightUnit.entries.firstOrNull { it.name == map["unit"] } ?: defaults.unit,
            weightStep = map["weightStep"]?.toDoubleOrNull() ?: defaults.weightStep,
            schedule = map["schedule"].orEmpty().split(',').filter { ':' in it }.associate {
                val (day, routine) = it.split(':')
                DayOfWeek.valueOf(day) to routine.toLong()
            },
            weekStart = DayOfWeek.entries.firstOrNull { it.name == map["weekStart"] } ?: defaults.weekStart,
            accent = Accent.entries.firstOrNull { it.name == map["accent"] } ?: defaults.accent,
        )
    }

    private fun writeSettings(s: Settings) = listOf(
        SettingRow("name", s.name),
        SettingRow("unit", s.unit.name),
        SettingRow("weightStep", s.weightStep.toString()),
        SettingRow("schedule", s.schedule.entries.joinToString(",") { "${it.key.name}:${it.value}" }),
        SettingRow("weekStart", s.weekStart.name),
        SettingRow("accent", s.accent.name),
    )
}

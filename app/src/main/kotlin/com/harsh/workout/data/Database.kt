package com.harsh.workout.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Entity(tableName = "exercises")
data class ExerciseRow(
    @PrimaryKey val id: Long,
    val name: String,
    val equipment: String,
    val muscle: String,
    val kind: String,
)

@Entity(tableName = "routines")
data class RoutineRow(@PrimaryKey val id: Long, val name: String)

@Entity(tableName = "routine_items", primaryKeys = ["routineId", "position"])
data class RoutineItemRow(
    val routineId: Long,
    val position: Int,
    val exerciseId: Long,
    val sets: Int,
    val repMin: Int,
    val repMax: Int,
)

@Entity(tableName = "workouts")
data class WorkoutRow(
    @PrimaryKey val id: Long,
    val routineId: Long?,
    val name: String,
    val startedAt: Long,
    val endedAt: Long?,
    val note: String?,
)

@Entity(tableName = "entries", primaryKeys = ["workoutId", "position"])
data class EntryRow(val workoutId: Long, val position: Int, val exerciseId: Long, val note: String?)

@Entity(tableName = "sets", primaryKeys = ["workoutId", "entryPosition", "position"])
data class SetRow(
    val workoutId: Long,
    val entryPosition: Int,
    val position: Int,
    val weight: Double?,
    val reps: Int?,
    val seconds: Int?,
    val done: Boolean,
)

@Entity(tableName = "settings")
data class SettingRow(@PrimaryKey val key: String, val value: String)

@Entity(tableName = "body_weights")
data class BodyWeightRow(
    /** Days since 1970-01-01, so there is one row per day. */
    @PrimaryKey val day: Long,
    val kg: Double,
)

@Dao
interface AppDao {
    @Query("SELECT * FROM exercises ORDER BY id") fun exercises(): List<ExerciseRow>
    @Query("SELECT * FROM routines ORDER BY id") fun routines(): List<RoutineRow>
    @Query("SELECT * FROM routine_items ORDER BY routineId, position") fun routineItems(): List<RoutineItemRow>
    @Query("SELECT * FROM workouts ORDER BY id") fun workouts(): List<WorkoutRow>
    @Query("SELECT * FROM entries ORDER BY workoutId, position") fun entries(): List<EntryRow>
    @Query("SELECT * FROM sets ORDER BY workoutId, entryPosition, position") fun sets(): List<SetRow>
    @Query("SELECT * FROM settings") fun settings(): List<SettingRow>
    @Query("SELECT * FROM body_weights ORDER BY day") fun bodyWeights(): List<BodyWeightRow>

    @Insert(onConflict = OnConflictStrategy.REPLACE) fun putExercises(rows: List<ExerciseRow>)
    @Insert(onConflict = OnConflictStrategy.REPLACE) fun putRoutine(row: RoutineRow)
    @Insert(onConflict = OnConflictStrategy.REPLACE) fun putRoutineItems(rows: List<RoutineItemRow>)
    @Insert(onConflict = OnConflictStrategy.REPLACE) fun putWorkout(row: WorkoutRow)
    @Insert(onConflict = OnConflictStrategy.REPLACE) fun putEntries(rows: List<EntryRow>)
    @Insert(onConflict = OnConflictStrategy.REPLACE) fun putSets(rows: List<SetRow>)
    @Insert(onConflict = OnConflictStrategy.REPLACE) fun putSettings(rows: List<SettingRow>)
    @Insert(onConflict = OnConflictStrategy.REPLACE) fun putBodyWeights(rows: List<BodyWeightRow>)

    @Query("DELETE FROM exercises WHERE id = :id") fun deleteExercise(id: Long)
    @Query("DELETE FROM routines WHERE id = :id") fun deleteRoutine(id: Long)
    @Query("DELETE FROM routine_items WHERE routineId = :id") fun deleteRoutineItems(id: Long)
    @Query("DELETE FROM workouts WHERE id = :id") fun deleteWorkout(id: Long)
    @Query("DELETE FROM entries WHERE workoutId = :id") fun deleteEntries(id: Long)
    @Query("DELETE FROM sets WHERE workoutId = :id") fun deleteSets(id: Long)
    @Query("DELETE FROM body_weights WHERE day = :day") fun deleteBodyWeight(day: Long)
}

/** Version 2 added body weight. Nothing already stored changes. */
private val addBodyWeights = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `body_weights` " +
                "(`day` INTEGER NOT NULL, `kg` REAL NOT NULL, PRIMARY KEY(`day`))",
        )
    }
}

@Database(
    entities = [
        ExerciseRow::class, RoutineRow::class, RoutineItemRow::class, WorkoutRow::class,
        EntryRow::class, SetRow::class, SettingRow::class, BodyWeightRow::class,
    ],
    version = 2,
    exportSchema = false,
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun dao(): AppDao

    companion object {
        fun open(context: Context): AppDatabase =
            Room.databaseBuilder(context.applicationContext, AppDatabase::class.java, "workout.db")
                .addMigrations(addBodyWeights)
                .build()
    }
}

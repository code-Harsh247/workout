package com.harsh.workout

import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.harsh.workout.cloud.Account
import com.harsh.workout.core.AppData
import com.harsh.workout.core.Records
import com.harsh.workout.core.Routine
import com.harsh.workout.core.dateOf
import java.time.LocalDate
import java.time.ZoneId

/**
 * The single in-memory copy of the data. Screens read it directly, so changes show at once;
 * saving to disk happens behind it.
 */
class AppStore(
    initial: AppData,
    val zone: ZoneId = ZoneId.systemDefault(),
    private val clock: () -> Long = System::currentTimeMillis,
) {
    var data by mutableStateOf(initial)
        private set

    val records: Records by derivedStateOf { Records.from(data.exercisesById, data.workouts) }

    /** The routine open in the editor, until it is saved or cancelled. */
    var routineDraft by mutableStateOf<Routine?>(null)

    /** Accounts and sync; null in a build without a Firebase project. */
    var account by mutableStateOf<Account?>(null)

    /** Whether the "Log body weight" sheet is open. */
    var weighing by mutableStateOf(false)

    fun update(change: (AppData) -> AppData) {
        data = change(data)
    }

    fun now(): Long = clock()

    fun today(): LocalDate = dateOf(now(), zone)

    fun date(millis: Long): LocalDate = dateOf(millis, zone)
}

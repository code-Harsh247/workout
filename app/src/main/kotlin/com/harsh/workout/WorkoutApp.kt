package com.harsh.workout

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import com.harsh.workout.cloud.firebaseAccount
import com.harsh.workout.data.AppDatabase
import com.harsh.workout.data.Persistence
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class WorkoutApp : Application() {
    /** Null for the first few milliseconds, while the database loads. */
    var store by mutableStateOf<AppStore?>(null)
        private set

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    override fun onCreate() {
        super.onCreate()
        scope.launch {
            val (persistence, loaded) = withContext(Dispatchers.IO) {
                val persistence = Persistence(AppDatabase.open(this@WorkoutApp))
                persistence to persistence.load()
            }
            val created = AppStore(loaded)
            created.account = firebaseAccount(this@WorkoutApp, created, scope)?.also { it.start() }
            store = created
            var saved = loaded
            snapshotFlow { created.data }.collect { next ->
                if (next !== saved) {
                    withContext(Dispatchers.IO) { persistence.save(saved, next) }
                    saved = next
                }
            }
        }
    }
}

package com.harsh.workout.cloud

import android.content.Context
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import com.harsh.workout.AppStore
import com.harsh.workout.core.CloudDoc
import com.harsh.workout.core.CloudKey
import com.harsh.workout.core.applyCloud
import com.harsh.workout.core.cloudChanges
import com.harsh.workout.core.emptyPhone
import com.harsh.workout.core.linkAccount
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout

sealed interface AccountState {
    data class SignedOut(val message: String? = null) : AccountState

    data class Working(val message: String) : AccountState

    data class SignedIn(
        val email: String,
        /** Something written here hasn't reached the server yet. */
        val waiting: Boolean = false,
        val problem: String? = null,
        /** Signing out now would lose changes, so the person has to agree. */
        val confirmSignOut: Boolean = false,
    ) : AccountState
}

private const val TIMEOUT = 30_000L

/** Signing in and out, and keeping this phone and the account the same while signed in. */
class Account(
    private val store: AppStore,
    private val signIn: SignIn,
    private val cloud: CloudStore,
    private val memory: LinkMemory,
    private val scope: CoroutineScope,
) {
    var state by mutableStateOf<AccountState>(AccountState.SignedOut())
        private set

    private var session: Session? = null

    private val busy get() = state is AccountState.Working

    /** Call once, when the app opens. */
    fun start() {
        val user = signIn.user
        if (user != null && memory.linkedUid == user.uid) {
            state = AccountState.SignedIn(user.email)
            session = Session(user)
        } else {
            // A sign-in that never finished is undone.
            if (user != null) scope.launch { signIn.signOut() }
            if (memory.linkedUid != null) state = AccountState.SignedOut("Sign in again to carry on syncing.")
        }
    }

    fun signIn(screen: Context) {
        if (busy || session != null) return
        state = AccountState.Working("Signing in…")
        scope.launch {
            try {
                link(screen)
            } catch (error: Exception) {
                if (error is CancellationException && error !is TimeoutCancellationException) throw error
                Log.w("Account", "Sign-in failed", error)
                signIn.signOut()
                state = AccountState.SignedOut("Couldn't sign in. Check your connection and try again.")
            }
        }
    }

    private suspend fun link(screen: Context) {
        val user = signIn.signIn(screen)
        if (user == null) {
            state = AccountState.SignedOut()
            return
        }
        if (!withTimeout(TIMEOUT) { cloud.isInvited(user.email) }) {
            signIn.signOut()
            state = AccountState.SignedOut("${user.email} isn't on the invite list yet. Ask the owner to add it.")
            return
        }
        val remote = withTimeout(TIMEOUT) { cloud.fetch(user.uid) }
        // Data left by a different account must never move into this one.
        val owner = memory.linkedUid
        if (owner != null && owner != user.uid) store.update { emptyPhone() }
        val link = linkAccount(store.data, remote)
        store.update { link.data }
        memory.linkedUid = user.uid
        state = AccountState.SignedIn(user.email)
        session = Session(user).also { it.send(link.upload) }
    }

    /** Clears this phone. Without [evenIfUnsent] it stops to ask when something hasn't synced. */
    fun signOut(evenIfUnsent: Boolean = false) {
        val current = state as? AccountState.SignedIn ?: return
        state = AccountState.Working("Signing out…")
        scope.launch {
            session?.push()
            // After a sync problem there is no telling what reached the server.
            if (!evenIfUnsent && (current.problem != null || !cloud.flush())) {
                state = current.copy(confirmSignOut = true)
                return@launch
            }
            forget()
            state = AccountState.SignedOut()
        }
    }

    fun staySignedIn() {
        val current = state as? AccountState.SignedIn ?: return
        state = current.copy(confirmSignOut = false)
    }

    /** Removes the account and everything in it, here and in the cloud. */
    fun delete(screen: Context) {
        val current = state as? AccountState.SignedIn ?: return
        val user = signIn.user ?: return
        state = AccountState.Working("Deleting your account…")
        scope.launch {
            try {
                if (!signIn.confirm(screen)) {
                    state = current
                    return@launch
                }
                // Stop first, or the deletions would be copied onto the phone while they happen.
                session?.close()
                session = null
                withTimeout(TIMEOUT) { cloud.deleteAll(user.uid) }
                signIn.deleteUser()
                forget()
                state = AccountState.SignedOut("Your account and its data were deleted.")
            } catch (error: Exception) {
                if (error is CancellationException && error !is TimeoutCancellationException) throw error
                Log.w("Account", "Delete failed", error)
                state = AccountState.SignedIn(
                    user.email,
                    problem = "Couldn't delete the account. Check your connection and try again.",
                )
                if (session == null) session = Session(user)
            }
        }
    }

    private suspend fun forget() {
        // Sync stops before the phone is emptied, so emptying it never deletes anything in the cloud.
        session?.close()
        session = null
        signIn.signOut()
        runCatching { cloud.clear() }
        memory.linkedUid = null
        store.update { emptyPhone() }
    }

    private inner class Session(private val user: CloudUser) {
        /** The data as the cloud knows it; anything different is still to be sent. */
        private var baseline = store.data
        private val unsent = HashMap<CloudKey, Int>()
        private var closed = false
        private val sending = scope.launch { snapshotFlow { store.data }.collect { push() } }
        private val listening = cloud.listen(user.uid, ::receive, ::stopped)

        fun push() {
            val next = store.data
            if (closed || next === baseline) return
            val changes = cloudChanges(baseline, next)
            baseline = next
            send(changes)
        }

        fun send(changes: List<CloudDoc>) {
            if (changes.isEmpty()) return
            changes.forEach { unsent[it.key] = (unsent[it.key] ?: 0) + 1 }
            report()
            cloud.write(user.uid, changes) { error ->
                if (error != null) {
                    stopped(error)
                } else {
                    changes.forEach {
                        val left = (unsent[it.key] ?: 1) - 1
                        if (left <= 0) unsent.remove(it.key) else unsent[it.key] = left
                    }
                    report()
                }
            }
        }

        private fun receive(docs: List<CloudDoc>) {
            if (closed) return
            push()
            // What is still on its way from this phone is newer than anything arriving for it. This also
            // stops a refused write from removing the thing from the phone.
            val incoming = docs.filter { it.key !in unsent }
            store.update { it.applyCloud(incoming) }
            baseline = store.data
        }

        private fun stopped(error: Throwable) {
            if (closed) return
            Log.w("Account", "Sync stopped", error)
            close()
            val current = state as? AccountState.SignedIn ?: return
            state = current.copy(
                problem = "Sync stopped. Your data is still on this phone. Reopen the app to try again.",
            )
        }

        private fun report() {
            val current = state as? AccountState.SignedIn ?: return
            val waiting = unsent.isNotEmpty()
            if (current.waiting != waiting) state = current.copy(waiting = waiting)
        }

        fun close() {
            if (closed) return
            closed = true
            sending.cancel()
            listening.close()
        }
    }
}

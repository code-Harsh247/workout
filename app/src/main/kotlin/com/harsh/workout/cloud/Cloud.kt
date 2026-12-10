package com.harsh.workout.cloud

import android.content.Context
import com.harsh.workout.core.CloudDoc

/* What the account screen and sync need from Firebase. Tests put a pretend cloud behind these. */

data class CloudUser(val uid: String, val email: String)

interface SignIn {
    val user: CloudUser?

    /** Shows the Google account chooser. Null when the person backs out. */
    suspend fun signIn(screen: Context): CloudUser?

    /** Asks again, which is required before deleting an account. False when the person backs out. */
    suspend fun confirm(screen: Context): Boolean

    suspend fun deleteUser()

    suspend fun signOut()
}

interface CloudStore {
    suspend fun isInvited(email: String): Boolean

    /** Everything in the account, straight from the server. Throws when it can't be reached. */
    suspend fun fetch(uid: String): List<CloudDoc>

    /** Kept on the phone at once and sent when there is a connection. [done] gets the server's answer. */
    fun write(uid: String, docs: List<CloudDoc>, done: (Throwable?) -> Unit)

    /** Reports documents as they change anywhere. Close the result to stop. */
    fun listen(uid: String, onChange: (List<CloudDoc>) -> Unit, onError: (Throwable) -> Unit): AutoCloseable

    /** True once everything written has reached the server; false if it still hasn't after a short wait. */
    suspend fun flush(): Boolean

    suspend fun deleteAll(uid: String)

    /** Forgets this phone's copy, so the next person using it can't see it. */
    suspend fun clear()
}

/** Remembers whose data is on this phone. */
interface LinkMemory {
    var linkedUid: String?
}

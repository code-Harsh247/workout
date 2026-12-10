package com.harsh.workout

import android.content.Context
import com.harsh.workout.cloud.Account
import com.harsh.workout.cloud.CloudStore
import com.harsh.workout.cloud.CloudUser
import com.harsh.workout.cloud.LinkMemory
import com.harsh.workout.cloud.SignIn
import com.harsh.workout.core.CloudDoc
import com.harsh.workout.core.CloudKey
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers

/** Behaves like Firestore as far as sync can tell: shared documents, and listeners told of changes. */
class FakeServer {
    val invited = mutableSetOf("sam@example.com", "alex@example.com")
    val revoked = mutableSetOf<String>()
    private val users = HashMap<String, LinkedHashMap<CloudKey, Map<String, Any?>>>()
    private val listeners = mutableListOf<Pair<String, (List<CloudDoc>) -> Unit>>()

    fun documents(uid: String) = users.getOrPut(uid) { LinkedHashMap() }

    fun apply(uid: String, docs: List<CloudDoc>) {
        val stored = documents(uid)
        for ((key, fields) in docs) if (fields == null) stored.remove(key) else stored[key] = fields
        listeners.filter { it.first == uid }.forEach { it.second(docs) }
    }

    fun listen(uid: String, onChange: (List<CloudDoc>) -> Unit): AutoCloseable {
        val entry = uid to onChange
        listeners += entry
        onChange(documents(uid).map { CloudDoc(it.key, it.value) })
        return AutoCloseable { listeners.remove(entry) }
    }
}

/** One phone's connection. */
class FakeCloud(private val server: FakeServer) : CloudStore {
    private val queue = mutableListOf<() -> Unit>()
    var online = true
        set(value) {
            field = value
            if (value) queue.toList().also { queue.clear() }.forEach { it() }
        }

    override suspend fun isInvited(email: String) = email in server.invited

    override suspend fun fetch(uid: String) = server.documents(uid).map { CloudDoc(it.key, it.value) }

    override fun write(uid: String, docs: List<CloudDoc>, done: (Throwable?) -> Unit) {
        val send = {
            if (uid in server.revoked) {
                done(IllegalStateException("PERMISSION_DENIED"))
            } else {
                server.apply(uid, docs)
                done(null)
            }
        }
        if (online) send() else queue += send
    }

    override fun listen(uid: String, onChange: (List<CloudDoc>) -> Unit, onError: (Throwable) -> Unit) =
        server.listen(uid, onChange)

    override suspend fun flush() = queue.isEmpty()

    override suspend fun deleteAll(uid: String) =
        server.apply(uid, server.documents(uid).keys.toList().map { CloudDoc(it, null) })

    override suspend fun clear() = queue.clear()
}

class FakeSignIn(private val email: String) : SignIn {
    override var user: CloudUser? = null
    var deleted = false

    override suspend fun signIn(screen: Context): CloudUser =
        CloudUser(email.substringBefore('@'), email).also { user = it }

    override suspend fun confirm(screen: Context) = true

    override suspend fun deleteUser() {
        deleted = true
        user = null
    }

    override suspend fun signOut() {
        user = null
    }
}

class FakeMemory : LinkMemory {
    override var linkedUid: String? = null
}

fun account(store: AppStore, signIn: SignIn, cloud: CloudStore, memory: LinkMemory) =
    Account(store, signIn, cloud, memory, CoroutineScope(Dispatchers.Unconfined))

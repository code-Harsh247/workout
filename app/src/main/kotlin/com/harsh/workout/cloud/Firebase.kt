package com.harsh.workout.cloud

import android.annotation.SuppressLint
import android.content.Context
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import com.google.android.gms.tasks.Tasks
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.AuthCredential
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.firestore.DocumentChange
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Source
import com.harsh.workout.AppStore
import com.harsh.workout.core.CloudDoc
import com.harsh.workout.core.CloudKey
import com.harsh.workout.core.CloudKind
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull

/** The real account, or null when the app was built without a Firebase project. */
@SuppressLint("DiscouragedApi")
fun firebaseAccount(context: Context, store: AppStore, scope: CoroutineScope): Account? {
    if (FirebaseApp.getApps(context).isEmpty()) return null
    // Written by the Google services plugin; looked up by name so the app builds without it.
    val id = context.resources.getIdentifier("default_web_client_id", "string", context.packageName)
    if (id == 0) return null
    val preferences = context.getSharedPreferences("cloud", Context.MODE_PRIVATE)
    val memory = object : LinkMemory {
        override var linkedUid: String?
            get() = preferences.getString("linked_uid", null)
            set(value) = preferences.edit().putString("linked_uid", value).apply()
    }
    return Account(store, FirebaseSignIn(context, context.getString(id)), FirestoreStore(), memory, scope)
}

private class FirebaseSignIn(private val context: Context, private val webClientId: String) : SignIn {
    private val auth = FirebaseAuth.getInstance()

    override val user: CloudUser?
        get() = auth.currentUser?.let { CloudUser(it.uid, it.email.orEmpty()) }

    private suspend fun google(screen: Context): AuthCredential? {
        val request = GetCredentialRequest.Builder()
            .addCredentialOption(GetSignInWithGoogleOption.Builder(webClientId).build())
            .build()
        val credential = try {
            CredentialManager.create(screen).getCredential(screen, request).credential
        } catch (_: GetCredentialCancellationException) {
            return null
        }
        check(
            credential is CustomCredential &&
                credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL,
        ) { "Unexpected kind of sign-in" }
        return GoogleAuthProvider.getCredential(GoogleIdTokenCredential.createFrom(credential.data).idToken, null)
    }

    override suspend fun signIn(screen: Context): CloudUser? {
        val credential = google(screen) ?: return null
        auth.signInWithCredential(credential).await()
        return user
    }

    override suspend fun confirm(screen: Context): Boolean {
        val credential = google(screen) ?: return false
        auth.currentUser!!.reauthenticate(credential).await()
        return true
    }

    override suspend fun deleteUser() {
        auth.currentUser?.delete()?.await()
    }

    override suspend fun signOut() {
        auth.signOut()
        // So the next sign-in asks which Google account to use.
        runCatching { CredentialManager.create(context).clearCredentialState(ClearCredentialStateRequest()) }
    }
}

private class FirestoreStore : CloudStore {
    // Asked for each time: clear() shuts one down and the next call starts afresh.
    private val db get() = FirebaseFirestore.getInstance()

    private fun collection(uid: String, kind: CloudKind) =
        db.collection("users").document(uid).collection(kind.collection)

    override suspend fun isInvited(email: String): Boolean =
        db.collection("invites").document(email.lowercase()).get(Source.SERVER).await().exists()

    override suspend fun fetch(uid: String): List<CloudDoc> = CloudKind.entries.flatMap { kind ->
        collection(uid, kind).get(Source.SERVER).await().documents.map { CloudDoc(CloudKey(kind, it.id), it.data) }
    }

    override fun write(uid: String, docs: List<CloudDoc>, done: (Throwable?) -> Unit) {
        // A batch holds at most 500 writes.
        val commits = docs.chunked(400).map { chunk ->
            val batch = db.batch()
            for ((key, fields) in chunk) {
                val document = collection(uid, key.kind).document(key.id)
                if (fields == null) batch.delete(document) else batch.set(document, fields)
            }
            batch.commit()
        }
        Tasks.whenAll(commits).addOnCompleteListener { done(it.exception) }
    }

    override fun listen(
        uid: String,
        onChange: (List<CloudDoc>) -> Unit,
        onError: (Throwable) -> Unit,
    ): AutoCloseable {
        val registrations = CloudKind.entries.map { kind ->
            collection(uid, kind).addSnapshotListener { snapshot, error ->
                if (error != null) {
                    onError(error)
                    return@addSnapshotListener
                }
                val changes = snapshot?.documentChanges.orEmpty().map {
                    val removed = it.type == DocumentChange.Type.REMOVED
                    CloudDoc(CloudKey(kind, it.document.id), if (removed) null else it.document.data)
                }
                if (changes.isNotEmpty()) onChange(changes)
            }
        }
        return AutoCloseable { registrations.forEach { it.remove() } }
    }

    override suspend fun flush(): Boolean =
        withTimeoutOrNull(5_000) { db.waitForPendingWrites().await() } != null

    override suspend fun deleteAll(uid: String) {
        for (kind in CloudKind.entries) {
            val documents = collection(uid, kind).get(Source.SERVER).await().documents
            documents.chunked(400).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { batch.delete(it.reference) }
                batch.commit().await()
            }
        }
    }

    override suspend fun clear() {
        val old = db
        old.terminate().await()
        old.clearPersistence().await()
    }
}

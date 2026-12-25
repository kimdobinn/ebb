package dev.ebb.calendar

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.edit
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.ClearCredentialException
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import com.google.android.gms.tasks.Task
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenParsingException
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseException
import com.google.firebase.FirebaseOptions
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.firestore.DocumentChange
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.MetadataChanges
import com.google.firebase.firestore.QuerySnapshot
import com.google.firebase.firestore.Source
import com.minimo.launcher.BuildConfig
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import timber.log.Timber
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

/**
 * Keeps the calendar the same as Glance's, through the same Firebase project and account
 * (docs/FIREBASE.md in kimdobinn/glance has the rules every client follows).
 *
 * It only talks to the account while the calendar is on screen, and shortly after: ebb is always
 * running, so listening all the time would cost battery for a page nobody is looking at. Changes
 * made here wait in the phone's own copy and in Firestore's write queue until they get through.
 */
class CalendarSync(
    private val context: Context,
    private val store: CalendarStore,
    private val settings: CalendarSettings,
    private val scope: CoroutineScope,
    private val preferences: SharedPreferences
) : UploadSink {
    sealed interface Status {
        data object Unavailable : Status
        data object SignedOut : Status
        data object Syncing : Status
        data object Offline : Status
        data class UpToDate(val time: LocalTime) : Status
        data class Failed(val message: String) : Status
    }

    var status by mutableStateOf(
        when {
            !isConfigured -> Status.Unavailable
            // Firebase starts with the calendar; until then, what was true last time.
            preferences.getBoolean(KEY_SIGNED_IN, false) -> Status.Syncing
            else -> Status.SignedOut
        }
    )
        private set
    var email by mutableStateOf<String?>(null)
        private set
    var isSigningIn by mutableStateOf(false)
        private set
    var signInError by mutableStateOf<String?>(null)
        private set

    /** Signed in with another account than last time: whether to merge or replace is asked. */
    var askAboutAccount by mutableStateOf(false)
        private set

    private var app: FirebaseApp? = null
    private val auth get() = app?.let(FirebaseAuth::getInstance)
    private val db get() = app?.let(FirebaseFirestore::getInstance)

    private var shown = false
    private var session: Session? = null
    private var stopJob: Job? = null
    private var retryJob: Job? = null

    private class Session(val uid: String) {
        val listeners = mutableListOf<ListenerRegistration>()

        /** Collections compared with the server since the session began. */
        val compared = mutableSetOf<SyncCollection>()
        var writing = 0
    }

    // The calendar page

    /** The calendar came on screen, or left it. */
    fun setShown(value: Boolean) {
        if (shown == value) return
        shown = value
        stopJob?.cancel()
        if (value) {
            scope.launch {
                store.loaded.await()
                begin()
            }
        } else {
            store.commitAllEdits()
            store.flush()
            sendWaiting(all = true)
            stopJob = scope.launch {
                delay(LINGER)
                end()
            }
        }
    }

    private fun begin() {
        if (!isConfigured || !shown) return
        val user = firebase()?.let(FirebaseAuth::getInstance)?.currentUser
        if (user == null) {
            signedOut()
            return
        }
        email = user.email
        preferences.edit { putBoolean(KEY_SIGNED_IN, true) }
        if (session?.uid == user.uid) return
        end()
        val last = preferences.getString(KEY_LAST_USER, null)
        if (last != null && last != user.uid && !store.data.isEmpty) {
            askAboutAccount = true
            return
        }
        listen(user.uid)
    }

    private fun end() {
        retryJob?.cancel()
        session?.listeners?.forEach { it.remove() }
        session = null
        store.sink = null
        waiting.clear()
        sendJob?.cancel()
    }

    /** Started on first use: Home never needs it. */
    private fun firebase(): FirebaseApp? {
        app?.let { return it }
        app = FirebaseApp.getApps(context).firstOrNull { it.name == FirebaseApp.DEFAULT_APP_NAME }
            ?: FirebaseApp.initializeApp(
                context,
                FirebaseOptions.Builder()
                    .setApplicationId(BuildConfig.FIREBASE_APP_ID)
                    .setApiKey(BuildConfig.FIREBASE_API_KEY)
                    .setProjectId(BuildConfig.FIREBASE_PROJECT_ID)
                    .build()
            )
        return app
    }

    // Account

    /** [activity] shows Google's account sheet. */
    fun signIn(activity: Context) {
        if (!isConfigured || isSigningIn) return
        isSigningIn = true
        signInError = null
        scope.launch {
            try {
                val option = GetSignInWithGoogleOption.Builder(BuildConfig.GOOGLE_WEB_CLIENT_ID).build()
                val credential = CredentialManager.create(activity).getCredential(
                    activity, GetCredentialRequest.Builder().addCredentialOption(option).build()
                ).credential
                if (credential !is CustomCredential ||
                    credential.type != GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
                ) {
                    signInError = "Google didn't return an account. Please try again."
                    return@launch
                }
                val token = GoogleIdTokenCredential.createFrom(credential.data).idToken
                firebase()
                auth?.signInWithCredential(GoogleAuthProvider.getCredential(token, null))?.await()
                begin()
            } catch (_: GetCredentialCancellationException) {
                // Closed by the user.
            } catch (error: GetCredentialException) {
                Timber.e(error)
                signInError = "Couldn't sign in: ${error.message ?: error.type}"
            } catch (error: GoogleIdTokenParsingException) {
                Timber.e(error)
                signInError = "Google's answer couldn't be read. Please try again."
            } catch (error: FirebaseException) {
                Timber.e(error)
                signInError = "Couldn't sign in: ${error.message}"
            } finally {
                isSigningIn = false
            }
        }
    }

    /** The calendar stays on this phone. */
    fun signOut() {
        store.commitAllEdits()
        sendWaiting(all = true)
        end()
        askAboutAccount = false
        auth?.signOut()
        signedOut()
        scope.launch {
            try {
                CredentialManager.create(context)
                    .clearCredentialState(ClearCredentialStateRequest())
            } catch (error: ClearCredentialException) {
                Timber.w(error)
            }
        }
    }

    private fun signedOut() {
        email = null
        status = Status.SignedOut
        preferences.edit { putBoolean(KEY_SIGNED_IN, false) }
    }

    /** Answers [askAboutAccount]: merge both calendars, or use only the account's. */
    fun useAccount(merge: Boolean) {
        val uid = auth?.currentUser?.uid ?: return
        askAboutAccount = false
        if (merge) return listen(uid)
        status = Status.Syncing
        scope.launch {
            try {
                val records = SyncCollection.entries.flatMap { collection ->
                    collection(uid, collection)!!.get(Source.SERVER).await().let { read(it, collection) }
                }
                store.replaceAll(records)
                listen(uid)
            } catch (error: FirebaseException) {
                fail(error)
                askAboutAccount = true
            }
        }
    }

    fun syncNow() {
        sendWaiting(all = true)
        end()
        begin()
    }

    // From the account

    private fun collection(uid: String, collection: SyncCollection) =
        db?.collection("users/$uid/${collection.path}")

    private fun listen(uid: String) {
        val session = Session(uid)
        this.session = session
        status = Status.Syncing
        store.sink = this
        for (collection in SyncCollection.entries) {
            // With metadata changes, so the moment the server has confirmed the list is known.
            collection(uid, collection)
                ?.addSnapshotListener(MetadataChanges.INCLUDE) { snapshot, error ->
                    if (this.session !== session) return@addSnapshotListener
                    if (error != null) fail(error) else snapshot?.let { received(session, collection, it) }
                }?.let(session.listeners::add)
        }
        db?.document("users/$uid/settings/shared")?.addSnapshotListener { snapshot, _ ->
            if (this.session !== session || snapshot?.exists() != true) return@addSnapshotListener
            if (snapshot.getBoolean("deleted") == true) return@addSnapshotListener
            snapshot.getString("settings")?.let(settings::setAccountLook)
        }?.let(session.listeners::add)
    }

    private fun received(session: Session, collection: SyncCollection, snapshot: QuerySnapshot) {
        val fromServer = !snapshot.metadata.isFromCache
        if (fromServer && collection !in session.compared) {
            // The whole collection as the server has it: merge it, and send what it lacks.
            session.compared += collection
            store.mergeRemote(read(snapshot, collection), keepReplaced = true)
            val there = snapshot.documents.mapTo(HashSet()) { it.id }
            store.data.of(collection).filter { it.id !in there }.forEach(::upsert)
            sendWaiting(all = true)
            if (session.compared.size == SyncCollection.entries.size) {
                preferences.edit { putString(KEY_LAST_USER, session.uid) }
            }
        } else if (collection in session.compared) {
            val changes = snapshot.documentChanges.filter { !it.document.metadata.hasPendingWrites() }
            store.mergeRemote(
                remote = changes.filter { it.type != DocumentChange.Type.REMOVED }
                    .mapNotNull { Record.from(collection, it.document.id, it.document.data) },
                removedHistory = if (collection != SyncCollection.History) emptySet()
                else changes.filter { it.type == DocumentChange.Type.REMOVED }
                    .mapTo(HashSet()) { it.document.id }
            )
        }
        updateStatus(session, offline = !fromServer)
    }

    // This phone's writes that have not reached the server yet are already in the store.
    private fun read(snapshot: QuerySnapshot, collection: SyncCollection): List<Record> =
        snapshot.documents.filter { !it.metadata.hasPendingWrites() }
            .mapNotNull { Record.from(collection, it.id, it.data.orEmpty()) }

    private fun updateStatus(session: Session, offline: Boolean = false) {
        status = when {
            offline && session.compared.size == SyncCollection.entries.size -> Status.Offline
            session.compared.size < SyncCollection.entries.size -> Status.Syncing
            session.writing > 0 || waiting.isNotEmpty() -> Status.Syncing
            else -> Status.UpToDate(LocalTime.now())
        }
    }

    // To the account

    private class Waiting(val record: Record?, val since: Long, var due: Long)

    // The newest version of each changed document; a null record deletes it (pruned history).
    private val waiting = LinkedHashMap<RecordKey, Waiting>()
    private var sendJob: Job? = null

    override fun upsert(record: Record) = enqueue(record.key, record)
    override fun deleteHistory(id: String) = enqueue(RecordKey(SyncCollection.History, id), null)

    private fun enqueue(key: RecordKey, record: Record?) {
        val session = session ?: return
        if (key.id.isEmpty() || '/' in key.id) return
        val now = System.currentTimeMillis()
        val since = waiting[key]?.since ?: now
        // Soon after the last change, but regularly while someone keeps typing.
        waiting[key] = Waiting(record, since, minOf(now + SEND_DELAY, since + SEND_LIMIT))
        if (sendJob?.isActive != true) sendJob = scope.launch {
            while (waiting.isNotEmpty()) {
                val next = waiting.values.minOf { it.due } - System.currentTimeMillis()
                if (next > 0) delay(next.milliseconds)
                sendWaiting(all = false)
            }
        }
        updateStatus(session)
    }

    private fun sendWaiting(all: Boolean) {
        val session = session ?: return
        val db = db ?: return
        val now = System.currentTimeMillis()
        val due = waiting.filterValues { all || it.due <= now }
        due.keys.forEach(waiting::remove)
        due.entries.chunked(MAX_BATCH).forEach { chunk ->
            val batch = db.batch()
            chunk.forEach { (key, value) ->
                val document = db.document("users/${session.uid}/${key.collection.path}/${key.id}")
                if (value.record == null) batch.delete(document)
                else batch.set(document, value.record.fields())
            }
            session.writing++
            // Offline, Firestore keeps the batch and sends it later, even after a restart.
            batch.commit().addOnCompleteListener { task ->
                session.writing--
                if (this.session !== session) return@addOnCompleteListener
                task.exception?.let(::fail) ?: updateStatus(session)
            }
        }
    }

    private fun fail(error: Exception) {
        Timber.e(error)
        val code = (error as? FirebaseFirestoreException)?.code
        status = when (code) {
            FirebaseFirestoreException.Code.UNAVAILABLE -> Status.Offline
            FirebaseFirestoreException.Code.PERMISSION_DENIED,
            FirebaseFirestoreException.Code.UNAUTHENTICATED ->
                Status.Failed("The account didn't allow it. Sign out and in again.")

            FirebaseFirestoreException.Code.RESOURCE_EXHAUSTED ->
                Status.Failed("The free sync limit is used up for today.")

            else -> Status.Failed(error.message ?: "Unknown error")
        }
        // A listener that failed is gone, so start over in a while.
        retryJob?.cancel()
        retryJob = scope.launch {
            delay(RETRY)
            if (shown) {
                session?.listeners?.forEach { it.remove() }
                session = null
                begin()
            }
        }
    }

    companion object {
        /** False in a build without app/google-services.json; the calendar is then this phone's own. */
        val isConfigured: Boolean get() = BuildConfig.FIREBASE_APP_ID.isNotEmpty()

        private const val KEY_LAST_USER = "last_user"
        private const val KEY_SIGNED_IN = "signed_in"
        private const val SEND_DELAY = 1500L
        private const val SEND_LIMIT = 10_000L
        private const val MAX_BATCH = 400
        private val LINGER = 30.seconds
        private val RETRY = 60.seconds
    }
}

/** The status in words, for the calendar's settings. */
val CalendarSync.Status.text: String
    get() = when (this) {
        CalendarSync.Status.Unavailable -> "This build can't sync"
        CalendarSync.Status.SignedOut -> "Not signed in"
        CalendarSync.Status.Syncing -> "Syncing…"
        CalendarSync.Status.Offline -> "Offline. Changes are kept and sent later."
        is CalendarSync.Status.UpToDate ->
            "Up to date (${time.format(DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT))})"

        is CalendarSync.Status.Failed -> message
    }

private suspend fun <T> Task<T>.await(): T = suspendCancellableCoroutine { continuation ->
    addOnCompleteListener { task ->
        val error = task.exception
        if (error != null) continuation.resumeWithException(error)
        else if (task.isCanceled) continuation.cancel()
        else continuation.resume(task.result)
    }
}

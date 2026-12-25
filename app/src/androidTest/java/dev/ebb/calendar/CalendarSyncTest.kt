package dev.ebb.calendar

import android.content.Context
import androidx.core.content.edit
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.google.android.gms.tasks.Tasks
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.time.LocalDate

/**
 * Two devices on one account, against the Firebase emulators with Glance's rules. Skipped unless
 * run with `-e firebaseEmulator true` while `firebase emulators:start --project demo-ebb` runs.
 */
@RunWith(AndroidJUnit4::class)
class CalendarSyncTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context = instrumentation.targetContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val preferences = context.getSharedPreferences("sync-test", Context.MODE_PRIVATE)
    private val file = File(context.cacheDir, "sync-test.json")
    private val day = LocalDate.of(2026, 12, 25)
    private lateinit var mac: FirebaseFirestore
    private lateinit var uid: String

    private fun app(name: String): FirebaseApp =
        FirebaseApp.getApps(context).firstOrNull { it.name == name } ?: FirebaseApp.initializeApp(
            context,
            FirebaseOptions.Builder().setApplicationId("1:1:android:1").setApiKey("fake")
                .setProjectId("demo-ebb").build(),
            name
        ).also {
            FirebaseAuth.getInstance(it).useEmulator(HOST, 9099)
            FirebaseFirestore.getInstance(it).useEmulator(HOST, 8080)
        }

    @Before
    fun setUp() {
        assumeTrue(InstrumentationRegistry.getArguments().getString("firebaseEmulator") == "true")
        file.delete()
        preferences.edit(commit = true) { clear() }
        val credential = GoogleAuthProvider.getCredential(
            """{"sub":"${System.nanoTime()}","email":"test@example.com","email_verified":true}""", null
        )
        val phone = FirebaseAuth.getInstance(app(FirebaseApp.DEFAULT_APP_NAME))
        uid = Tasks.await(phone.signInWithCredential(credential)).user!!.uid
        Tasks.await(FirebaseAuth.getInstance(app("mac")).signInWithCredential(credential))
        mac = FirebaseFirestore.getInstance(app("mac"))
    }

    @After
    fun tearDown() = scope.cancel()

    private suspend fun waitFor(what: String, check: suspend () -> Boolean) = try {
        withTimeout(15_000) { while (!check()) delay(50) }
    } catch (_: kotlinx.coroutines.TimeoutCancellationException) {
        throw AssertionError("Timed out: $what")
    }

    private suspend fun macWrites(record: Record) = withContext(Dispatchers.IO) {
        Tasks.await(mac.document("users/$uid/${record.collection.path}/${record.id}").set(record.fields()))
    }

    private suspend fun macReads(record: RecordKey): Fields? = withContext(Dispatchers.IO) {
        Tasks.await(mac.document("users/$uid/${record.collection.path}/${record.id}").get()).data
    }

    @Test
    fun phoneAndMac_endUpTheSame() = runBlocking(Dispatchers.Main) {
        val old = day.minusDays(1)
        val store = CalendarStore(CalendarFile(file, scope), "android-test", scope)
        val settings = CalendarSettings(preferences)
        val sync = CalendarSync(context, store, settings, scope, preferences)
        store.loaded.await()
        store.setText(old, "typed before signing in")
        store.commitEdits(old)
        macWrites(DayNote(day, "from the Mac", "#FFB3B3", updatedAt = 10, deviceId = "mac-b"))
        macWrites(TodoSticky("s1", "진짜 최대한 빨리", "#FF5F57", 0.5, 1, 1, false, "mac-b"))
        withContext(Dispatchers.IO) {
            Tasks.await(
                mac.document("users/$uid/settings/shared").set(
                    mapOf(
                        "settings" to """{"tileColor":"#51555C","tileGap":5,"rows":6}""",
                        "updatedAt" to 1L, "deleted" to false, "deviceId" to "mac-b"
                    )
                )
            )
        }

        // Both sides get what the other had.
        sync.setShown(true)
        waitFor("the Mac's day") { store.note(day)?.text == "from the Mac" }
        assertEquals("#FFB3B3", store.note(day)?.color)
        waitFor("the sticky") { store.stickies.map { it.name } == listOf("진짜 최대한 빨리") }
        waitFor("the phone's day") {
            macReads(RecordKey(SyncCollection.Days, old.toString()))?.get("text") == "typed before signing in"
        }
        waitFor("the look") { settings.look.tileColor == "#51555C" && settings.look.rows == 6 }
        waitFor("up to date") { sync.status is CalendarSync.Status.UpToDate }

        // Changes while both are open.
        store.setText(day, "from the Mac\nand the phone")
        store.commitEdits(day)
        waitFor("the edit") {
            macReads(RecordKey(SyncCollection.Days, day.toString())) == store.note(day)?.fields()
        }
        val newer = System.currentTimeMillis() + 60_000
        macWrites(DayNote(day, "edited on the Mac", updatedAt = newer, deviceId = "mac-b"))
        waitFor("the live change") { store.note(day)?.text == "edited on the Mac" }

        // A deletion on the Mac, and one here.
        macWrites(DayNote(old, updatedAt = newer, deleted = true, deviceId = "mac-b"))
        waitFor("the deletion") { store.note(old) == null }
        store.setText(day, "")
        store.commitEdits(day)
        waitFor("the deletion here") {
            macReads(RecordKey(SyncCollection.Days, day.toString()))?.get("deleted") == true
        }

        // The last edit goes out when the calendar is left, not only after the usual wait.
        store.setText(day, "leaving")
        sync.setShown(false)
        waitFor("the last edit") {
            macReads(RecordKey(SyncCollection.Days, day.toString()))?.get("text") == "leaving"
        }

        // Another account must ask first.
        assertEquals(uid, preferences.getString("last_user", null))
        assertTrue(!sync.askAboutAccount)
    }

    private companion object {
        const val HOST = "10.0.2.2"
    }
}

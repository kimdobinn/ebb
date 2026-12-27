package dev.ebb.standby

import android.app.KeyguardManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ActivityInfo
import android.content.pm.ServiceInfo
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.util.Log
import com.minimo.launcher.R
import com.minimo.launcher.ui.main.MainActivity
import androidx.core.app.ServiceCompat
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlin.math.abs

/**
 * Starts StandBy without a charger: each time the screen comes on, if the phone is locked, it
 * watches the accelerometer for a second, and if the phone is lying still on its long edge it
 * opens StandBy over the lock screen.
 *
 * It looks only when the screen wakes (lifting the phone onto a stand, a tap, a notification),
 * never while the phone sleeps, so it costs no battery in between. Android only delivers
 * "screen on" to a running app, hence the foreground service.
 */
@AndroidEntryPoint
class TriggerService : Service() {
    @Inject
    lateinit var store: StandByStore

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val handler = Handler(Looper.getMainLooper())
    private var sampling: SensorEventListener? = null

    private val screenOn = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) = onWake()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        val manager = getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL, "StandBy", NotificationManager.IMPORTANCE_MIN).apply {
                description = "Shown while StandBy waits for the phone to be put down in landscape."
                setShowBadge(false)
            },
        )
        val settings = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        val notification = Notification.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_standby)
            .setContentTitle("StandBy starts in landscape")
            .setContentText("When the phone wakes locked and on its side.")
            .setContentIntent(settings)
            .setOngoing(true)
            .build()
        ServiceCompat.startForeground(
            this, NOTIFICATION_ID, notification,
            if (Build.VERSION.SDK_INT >= 34) ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE else 0
        )
        registerReceiver(screenOn, IntentFilter(Intent.ACTION_SCREEN_ON))
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int = START_STICKY

    override fun onDestroy() {
        unregisterReceiver(screenOn)
        stopSampling()
        handler.removeCallbacksAndMessages(null)
        scope.cancel()
        super.onDestroy()
    }

    private fun onWake() {
        if (StandByActivity.showing || sampling != null) return
        if (!getSystemService(KeyguardManager::class.java).isKeyguardLocked) return
        scope.launch {
            val settings = store.settings.first()
            val battery = Battery.now(this@TriggerService)
            if (!settings.autoStart) return@launch
            if (!battery.charging && battery.percent <= settings.minBatteryPercent) return@launch
            sample()
        }
    }

    /** Watches the accelerometer for a moment and starts StandBy if the phone rests in landscape. */
    private fun sample() {
        val sensors = getSystemService(SensorManager::class.java)
        val accelerometer = sensors.getDefaultSensor(Sensor.TYPE_ACCELEROMETER) ?: return
        val samples = ArrayList<FloatArray>()
        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) { samples += event.values.clone() }
            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }
        sampling = listener
        sensors.registerListener(listener, accelerometer, SensorManager.SENSOR_DELAY_GAME)
        handler.postDelayed({
            stopSampling()
            if (Posture.restsInLandscape(samples)) launch(Posture.landscape(samples)) else Log.i(TAG, "Woke, but not resting in landscape (${samples.size} samples)")
        }, SAMPLE_MS)
    }

    private fun stopSampling() {
        sampling?.let { getSystemService(SensorManager::class.java).unregisterListener(it) }
        sampling = null
    }

    private fun launch(orientation: Int) {
        if (StandByActivity.showing || !getSystemService(KeyguardManager::class.java).isKeyguardLocked) return
        Log.i(TAG, "Resting in landscape: starting StandBy")
        // Straight away where Android lets a background app open an activity ("Appear on top");
        // otherwise as a full-screen notification, which Android opens itself on a locked phone.
        runCatching { startActivity(StandByActivity.intent(this, auto = true, orientation).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
        handler.postDelayed({ if (!StandByActivity.showing) LaunchNotification.show(this, orientation) }, FALLBACK_AFTER_MS)
    }

    companion object {
        private const val TAG = "StandByTrigger"
        private const val CHANNEL = "trigger"
        private const val NOTIFICATION_ID = 1
        private const val SAMPLE_MS = 900L
        private const val FALLBACK_AFTER_MS = 1200L

        /** Runs the service while "start automatically" is on, and stops it otherwise. */
        fun sync(context: Context, enabled: Boolean) {
            val intent = Intent(context, TriggerService::class.java)
            if (enabled) {
                runCatching { context.startForegroundService(intent) }.onFailure { Log.w(TAG, "Couldn't start", it) }
            } else {
                context.stopService(intent)
            }
        }
    }
}

object Posture {
    /**
     * True when the readings (m/s² along the phone's x, y, z) show it lying still on a long edge:
     * gravity mostly along x, little along y, and hardly changing over the sample.
     */
    fun restsInLandscape(samples: List<FloatArray>): Boolean {
        if (samples.size < 5) return false
        val mean = FloatArray(3) { axis -> samples.map { it[axis] }.average().toFloat() }
        val still = samples.all { s -> (0..2).all { abs(s[it] - mean[it]) < STILL_WITHIN } }
        return still && abs(mean[0]) >= SIDEWAYS_AT_LEAST && abs(mean[1]) <= UPRIGHT_AT_MOST
    }

    /** Which way up that landscape is: x points out of the phone's right edge, positive when it is up. */
    fun landscape(samples: List<FloatArray>): Int =
        if (samples.sumOf { it[0].toDouble() } >= 0) ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
        else ActivityInfo.SCREEN_ORIENTATION_REVERSE_LANDSCAPE

    private const val SIDEWAYS_AT_LEAST = 6.0f
    private const val UPRIGHT_AT_MOST = 4.0f
    private const val STILL_WITHIN = 1.2f
}

/** The full-screen notification that opens StandBy on a locked phone. */
object LaunchNotification {
    private const val CHANNEL = "launch"
    private const val ID = 2

    fun show(context: Context, orientation: Int) {
        val manager = context.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL, "Open StandBy", NotificationManager.IMPORTANCE_HIGH).apply {
                description = "Opens StandBy over the lock screen."
                setSound(null, null)
                enableVibration(false)
                setShowBadge(false)
            },
        )
        val open = PendingIntent.getActivity(
            context, 1, StandByActivity.intent(context, auto = true, orientation).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = Notification.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_standby)
            .setContentTitle("StandBy")
            .setContentText("Tap to open.")
            .setCategory(Notification.CATEGORY_ALARM)
            .setContentIntent(open)
            .setFullScreenIntent(open, true)
            .setAutoCancel(true)
            .setTimeoutAfter(10_000)
            .build()
        runCatching { manager.notify(ID, notification) }
    }

    fun cancel(context: Context) {
        context.getSystemService(NotificationManager::class.java).cancel(ID)
    }
}

/** Brings the trigger back after a restart or an update. */
@AndroidEntryPoint
class StandByBootReceiver : BroadcastReceiver() {
    @Inject
    lateinit var store: StandByStore

    override fun onReceive(context: Context, intent: Intent) {
        val pending = goAsync()
        CoroutineScope(Dispatchers.Main.immediate).launch {
            try {
                if (store.settings.first().autoStart) TriggerService.sync(context.applicationContext, true)
            } finally {
                pending.finish()
            }
        }
    }
}

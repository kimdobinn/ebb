package dev.ebb.standby

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.core.view.WindowCompat
import dagger.hilt.android.AndroidEntryPoint
import dev.ebb.calendar.CalendarStore
import javax.inject.Inject
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat

/**
 * StandBy as an activity: full screen, landscape, over the lock screen, with the screen kept on.
 * Started from settings, or by [TriggerService] when the phone wakes
 * locked in landscape — then it also goes away by itself once you leave it.
 */
@AndroidEntryPoint
class StandByActivity : ComponentActivity(), StandByHost {
    @Inject
    lateinit var store: StandByStore

    @Inject
    lateinit var calendar: CalendarStore

    private var auto = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        auto = intent.getBooleanExtra(EXTRA_AUTO, false)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        WindowInsetsControllerCompat(window, window.decorView).apply {
            hide(WindowInsetsCompat.Type.systemBars())
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }
        setContent { StandByRoot(store, calendar, host = this) }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        auto = auto && intent.getBooleanExtra(EXTRA_AUTO, false)
    }

    override fun onStart() {
        super.onStart()
        showing = true
        LaunchNotification.cancel(this)
    }

    override fun onStop() {
        super.onStop()
        showing = false
        // Started by itself, it doesn't wait behind the lock screen or another app.
        if (auto && !isChangingConfigurations) finish()
    }

    override fun setBrightness(level: Float?) {
        window.setBrightness(level)
    }

    override fun close() {
        window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        finish()
    }

    companion object {
        private const val EXTRA_AUTO = "auto"

        /** Whether StandBy is on screen right now. */
        @Volatile
        var showing = false
            private set

        fun intent(context: Context, auto: Boolean = false): Intent =
            Intent(context, StandByActivity::class.java).putExtra(EXTRA_AUTO, auto)
    }
}

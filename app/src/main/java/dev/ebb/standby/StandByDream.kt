package dev.ebb.standby

import dagger.hilt.android.AndroidEntryPoint
import dev.ebb.calendar.CalendarStore
import javax.inject.Inject
import android.service.dreams.DreamService
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner

/**
 * StandBy as Android's screen saver, which the system starts while the phone charges.
 *
 * Compose needs a lifecycle, a saved-state registry and a view-model store on the view tree; an
 * activity supplies them, a DreamService doesn't, so this service is all three: created with the
 * service, resumed while dreaming, destroyed with it.
 */
@AndroidEntryPoint
class StandByDream : DreamService(), LifecycleOwner, SavedStateRegistryOwner, ViewModelStoreOwner, StandByHost {
    @Inject
    lateinit var store: StandByStore

    @Inject
    lateinit var calendar: CalendarStore

    private val lifecycleRegistry = LifecycleRegistry(this)
    private val savedState = SavedStateRegistryController.create(this)

    override val lifecycle: Lifecycle get() = lifecycleRegistry
    override val savedStateRegistry: SavedStateRegistry get() = savedState.savedStateRegistry
    override val viewModelStore = ViewModelStore()

    override fun onCreate() {
        super.onCreate()
        savedState.performRestore(null)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_CREATE)
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        // Interactive: touches are ours (swipes between pages) instead of ending the screen saver.
        isInteractive = true
        isFullscreen = true
        isScreenBright = true
        val owner = this
        setContentView(
            ComposeView(this).apply {
                setViewTreeLifecycleOwner(owner)
                setViewTreeSavedStateRegistryOwner(owner)
                setViewTreeViewModelStoreOwner(owner)
                setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
                setContent {
                    val settings by store.settings.collectAsState(initial = null)
                    settings?.let {
                        Turned(it.dreamLandscape, it.flipped) {
                            StandByRoot(store, calendar, host = owner, window = window, onTurn = {
                                store.update { s -> s.copy(dreamLandscape = !s.dreamLandscape) }
                            })
                        }
                    }
                }
            },
        )
    }

    override fun onDreamingStarted() {
        super.onDreamingStarted()
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)
    }

    override fun onDreamingStopped() {
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_STOP)
        super.onDreamingStopped()
    }

    override fun onDestroy() {
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_DESTROY)
        viewModelStore.clear()
        super.onDestroy()
    }

    override fun close() = finish()
}

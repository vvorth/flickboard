package se.nullable.flickboard.util

import android.annotation.SuppressLint
import android.os.Build
import android.window.BackEvent
import android.window.OnBackAnimationCallback
import android.window.OnBackInvokedCallback
import androidx.activity.BackEventCompat
import androidx.activity.OnBackPressedCallback
import androidx.activity.OnBackPressedDispatcher
import androidx.annotation.RequiresApi
import androidx.navigationevent.NavigationEvent
import androidx.navigationevent.NavigationEventDispatcher
import androidx.navigationevent.NavigationEventInput

/**
 * An [OnBackInvokedCallback] that forwards to [OnBackPressedDispatcher].
 *
 * This is basically equivalent to what [OnBackPressedDispatcher.setOnBackInvokedDispatcher] uses
 * internally, but allows us to control when and how it's registered.
 */
@RequiresApi(Build.VERSION_CODES.TIRAMISU)
fun onBackPressedDispatcherWrapperCallback(onBackPressedDispatcher: OnBackPressedDispatcher): OnBackInvokedCallback =
    when {
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE ->
            object : OnBackAnimationCallback {
                override fun onBackInvoked() {
                    onBackPressedDispatcher.onBackPressed()
                }

                @SuppressLint("VisibleForTests")
                override fun onBackStarted(backEvent: BackEvent) {
                    onBackPressedDispatcher.dispatchOnBackStarted(BackEventCompat(backEvent))
                }

                @SuppressLint("VisibleForTests")
                override fun onBackProgressed(backEvent: BackEvent) {
                    onBackPressedDispatcher.dispatchOnBackProgressed(BackEventCompat(backEvent))
                }

                @SuppressLint("VisibleForTests")
                override fun onBackCancelled() {
                    onBackPressedDispatcher.dispatchOnBackCancelled()
                }
            }

        else -> OnBackInvokedCallback(onBackPressedDispatcher::onBackPressed)
    }

/**
 * Forwards back events from an [OnBackPressedDispatcher] to a [NavigationEventDispatcher].
 *
 * Compose Navigation (2.10+) only listens to a [NavigationEventDispatcher].
 * [androidx.activity.ComponentActivity] shares one with its [OnBackPressedDispatcher], but that
 * link is internal to androidx.activity, so services have to bridge it themselves.
 *
 * The callback is only enabled while the [NavigationEventDispatcher] has enabled handlers, so
 * back still dismisses the keyboard when there is nothing to navigate back from.
 */
class OnBackPressedNavigationEventInput(onBackPressedDispatcher: OnBackPressedDispatcher) :
    NavigationEventInput() {
    private val callback = object : OnBackPressedCallback(false) {
        override fun handleOnBackStarted(backEvent: BackEventCompat) {
            dispatchOnBackStarted(backEvent.toNavigationEvent())
        }

        override fun handleOnBackProgressed(backEvent: BackEventCompat) {
            dispatchOnBackProgressed(backEvent.toNavigationEvent())
        }

        override fun handleOnBackCancelled() {
            dispatchOnBackCancelled()
        }

        override fun handleOnBackPressed() {
            dispatchOnBackCompleted()
        }
    }

    init {
        onBackPressedDispatcher.addCallback(callback)
    }

    override fun onHasEnabledHandlersChanged(hasEnabledHandlers: Boolean) {
        callback.isEnabled = hasEnabledHandlers
    }
}

// BackEventCompat.EDGE_* and NavigationEvent.EDGE_* share the same values
private fun BackEventCompat.toNavigationEvent() = NavigationEvent(
    swipeEdge = swipeEdge,
    progress = progress,
    touchX = touchX,
    touchY = touchY,
    frameTimeMillis = frameTimeMillis,
)

package fr.multinfc.cartes.ui

import android.nfc.NdefMessage
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import fr.multinfc.cartes.nfc.NfcController
import fr.multinfc.cartes.nfc.NfcEvent
import fr.multinfc.cartes.nfc.NfcMode

@Composable
fun NfcSession(
    mode: NfcMode,
    enabled: Boolean,
    message: NdefMessage?,
    onEvent: (NfcEvent) -> Unit,
) {
    val activity = LocalContext.current.findActivity()
    val messageState by rememberUpdatedState(message)
    val onEventState by rememberUpdatedState(onEvent)

    DisposableEffect(mode, enabled, activity) {
        if (!enabled) {
            onDispose { }
        } else {
            val controller = NfcController(
                activity = activity,
                messageProvider = { messageState },
                onEvent = { onEventState(it) },
            )
            val observer = LifecycleEventObserver { _, event ->
                when (event) {
                    Lifecycle.Event.ON_RESUME -> controller.start(mode)
                    Lifecycle.Event.ON_PAUSE -> controller.stop()
                    else -> Unit
                }
            }
            activity.lifecycle.addObserver(observer)
            if (activity.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
                controller.start(mode)
            }
            activity.keepScreenOn(true)
            onDispose {
                activity.lifecycle.removeObserver(observer)
                controller.stop()
                activity.keepScreenOn(false)
            }
        }
    }
}

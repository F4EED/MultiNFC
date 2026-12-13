package fr.multinfc.cartes.ui.share

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import fr.multinfc.cartes.CartesApp
import fr.multinfc.cartes.nfc.NfcEvent
import fr.multinfc.cartes.nfc.NfcMode
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class ShareChannel { NFC, QR }

class ShareViewModel(app: Application) : AndroidViewModel(app) {
    private val repository = (app as CartesApp).repository

    val cards = repository.observeCards().stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5_000),
        emptyList(),
    )
    val active = combine(repository.observeCards(), repository.observeActiveId()) { list, id ->
        list.firstOrNull { it.id == id }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    var channel by mutableStateOf(ShareChannel.NFC)
        private set
    var mode by mutableStateOf(NfcMode.EMIT)
        private set
    var status by mutableStateOf<String?>(null)
        private set
    var statusIsError by mutableStateOf(false)
        private set

    fun selectChannel(next: ShareChannel) {
        channel = next
        status = null
        statusIsError = false
    }

    fun selectMode(next: NfcMode) {
        mode = next
        status = null
        statusIsError = false
    }

    fun showQr(id: Long, onReady: () -> Unit) {
        channel = ShareChannel.QR
        status = null
        statusIsError = false
        viewModelScope.launch {
            val ready = repository.activate(id)
            if (!ready) {
                status = "Cette carte est trop vide pour être partagée."
                statusIsError = true
            }
            onReady()
        }
    }

    fun selectCard(id: Long) {
        viewModelScope.launch {
            val ready = repository.activate(id)
            status = if (ready) null else "Cette carte est trop vide pour être partagée."
            statusIsError = !ready
        }
    }

    fun onNfc(event: NfcEvent) {
        if (channel != ShareChannel.NFC) return
        when (event) {
            NfcEvent.Unavailable -> show("Cet appareil n'a pas de puce NFC.", error = true)
            NfcEvent.Disabled -> show("Le NFC est désactivé.", error = true)
            NfcEvent.Emitting, NfcEvent.WaitingWrite, NfcEvent.WaitingRead -> show(null, error = false)
            NfcEvent.Written -> show("La carte est enregistrée sur le tag.", error = false)
            is NfcEvent.Failed -> show(event.message, error = true)
            is NfcEvent.Received -> Unit
        }
    }

    private fun show(message: String?, error: Boolean) {
        status = message
        statusIsError = error
    }
}

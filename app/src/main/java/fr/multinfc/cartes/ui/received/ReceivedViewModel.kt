package fr.multinfc.cartes.ui.received

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import fr.multinfc.cartes.CartesApp
import fr.multinfc.cartes.data.CardCategory
import fr.multinfc.cartes.data.CardContent
import fr.multinfc.cartes.nfc.NfcEvent
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class ImportDraft(
    val receivedId: Long,
    val content: CardContent,
    val labelTouched: Boolean = false,
)

class ReceivedViewModel(app: Application) : AndroidViewModel(app) {
    private val repository = (app as CartesApp).repository

    val received = repository.observeReceived().stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5_000),
        emptyList(),
    )

    var status by mutableStateOf<String?>(null)
        private set
    var statusIsError by mutableStateOf(false)
        private set
    var draft by mutableStateOf<ImportDraft?>(null)
        private set

    fun onNfc(event: NfcEvent) {
        when (event) {
            NfcEvent.Unavailable -> show("Cet appareil n'a pas de puce NFC.", error = true)
            NfcEvent.Disabled -> show("Le NFC est désactivé.", error = true)
            NfcEvent.WaitingRead, NfcEvent.Emitting, NfcEvent.WaitingWrite -> show(null, error = false)
            NfcEvent.Written -> Unit
            is NfcEvent.Failed -> show(event.message, error = true)
            is NfcEvent.Received -> viewModelScope.launch {
                repository.saveReceived(event.vcard)
                show("Carte reçue et enregistrée sur cet appareil.", error = false)
            }
        }
    }

    fun delete(id: Long) {
        viewModelScope.launch { repository.deleteReceived(id) }
    }

    fun startImport(id: Long) {
        viewModelScope.launch {
            val loaded = repository.receivedContent(id) ?: return@launch
            draft = ImportDraft(receivedId = id, content = loaded.second)
        }
    }

    fun updateDraft(content: CardContent, labelTouched: Boolean = draft?.labelTouched == true) {
        val current = draft ?: return
        draft = current.copy(content = content, labelTouched = labelTouched)
    }

    fun changeDraftCategory(category: CardCategory) {
        val current = draft ?: return
        viewModelScope.launch {
            val label = if (current.labelTouched) {
                current.content.label
            } else {
                category.nextLabel(repository.labels(category))
            }
            draft = current.copy(content = current.content.copy(category = category, label = label))
        }
    }

    fun confirmImport(onDone: () -> Unit) {
        val current = draft ?: return
        if (current.content.label.isBlank()) {
            show("Indiquez un libellé pour enregistrer cette carte.", error = true)
            return
        }
        viewModelScope.launch {
            repository.importReceived(current.receivedId, current.content)
            draft = null
            show("Carte ajoutée à vos cartes.", error = false)
            onDone()
        }
    }

    fun dismissDraft() {
        draft = null
    }

    private fun show(message: String?, error: Boolean) {
        status = message
        statusIsError = error
    }
}

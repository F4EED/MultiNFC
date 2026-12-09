package fr.multinfc.cartes.ui.home

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import fr.multinfc.cartes.CartesApp
import fr.multinfc.cartes.data.BusinessCard
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class CardsViewModel(app: Application) : AndroidViewModel(app) {
    private val repository = (app as CartesApp).repository

    val cards = repository.observeCards().stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5_000),
        emptyList(),
    )
    val activeId = repository.observeActiveId().stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5_000),
        null,
    )

    fun delete(id: Long) {
        viewModelScope.launch { repository.delete(id) }
    }

    fun share(card: BusinessCard, onReady: () -> Unit, onError: (String) -> Unit) {
        viewModelScope.launch {
            if (repository.activate(card.id)) onReady()
            else onError("Complétez la carte avant de la partager.")
        }
    }
}

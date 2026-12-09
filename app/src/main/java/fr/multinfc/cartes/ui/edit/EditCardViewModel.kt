package fr.multinfc.cartes.ui.edit

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import fr.multinfc.cartes.CartesApp
import fr.multinfc.cartes.data.BusinessCard
import fr.multinfc.cartes.data.CardCategory
import fr.multinfc.cartes.data.CardContent
import fr.multinfc.cartes.data.toEntity
import kotlinx.coroutines.launch

data class EditForm(
    val category: CardCategory = CardCategory.PERSONAL,
    val label: String = "",
    val labelIsGenerated: Boolean = false,
    val firstName: String = "",
    val lastName: String = "",
    val organization: String = "",
    val jobTitle: String = "",
    val phone: String = "",
    val phone2: String = "",
    val email: String = "",
    val website: String = "",
    val street: String = "",
    val postalCode: String = "",
    val city: String = "",
    val country: String = "",
    val note: String = "",
) {
    fun toContent(): CardContent = CardContent(
        category = category,
        label = label.trim(),
        firstName = firstName.trim(),
        lastName = lastName.trim(),
        organization = organization.trim(),
        jobTitle = jobTitle.trim(),
        phone = phone.trim(),
        phone2 = phone2.trim(),
        email = email.trim(),
        website = website.trim(),
        street = street.trim(),
        postalCode = postalCode.trim(),
        city = city.trim(),
        country = country.trim(),
        note = note.trim(),
    )

    companion object {
        fun from(card: BusinessCard) = EditForm(
            category = card.category,
            label = card.label,
            firstName = card.firstName,
            lastName = card.lastName,
            organization = card.organization,
            jobTitle = card.jobTitle,
            phone = card.phone,
            phone2 = card.phone2,
            email = card.email,
            website = card.website,
            street = card.street,
            postalCode = card.postalCode,
            city = card.city,
            country = card.country,
            note = card.note,
        )
    }
}

class EditCardViewModel(
    app: Application,
    savedStateHandle: SavedStateHandle,
) : AndroidViewModel(app) {
    private val repository = (app as CartesApp).repository
    private val cardId = savedStateHandle.get<Long>("id") ?: 0L
    private val initialCategory = savedStateHandle.get<String>("category")
        ?.let { runCatching { CardCategory.valueOf(it) }.getOrNull() }
        ?: CardCategory.PERSONAL

    var form by mutableStateOf(EditForm())
        private set
    var ready by mutableStateOf(false)
        private set
    var missing by mutableStateOf(false)
        private set
    var error by mutableStateOf<String?>(null)
        private set
    var saving by mutableStateOf(false)
        private set
    private var baseline = EditForm()

    val isNew: Boolean = cardId == 0L
    val dirty: Boolean get() = ready && !missing && form != baseline

    init {
        viewModelScope.launch { load() }
    }

    private suspend fun load() {
        if (isNew) {
            val created = EditForm(
                category = initialCategory,
                label = initialCategory.nextLabel(repository.labels(initialCategory)),
                labelIsGenerated = true,
            )
            form = created
            baseline = created
        } else {
            val card = repository.get(cardId)
            if (card == null) {
                missing = true
            } else {
                val loaded = EditForm.from(card)
                form = loaded
                baseline = loaded
            }
        }
        ready = true
    }

    fun onCategory(category: CardCategory) {
        viewModelScope.launch {
            val generated = form.labelIsGenerated || form.label.isBlank()
            val label = if (generated) category.nextLabel(repository.labels(category)) else form.label
            form = form.copy(category = category, label = label, labelIsGenerated = generated)
            error = null
        }
    }

    fun update(transform: (EditForm) -> EditForm) {
        form = transform(form)
        error = null
    }

    fun onLabel(value: String) {
        form = form.copy(label = value, labelIsGenerated = false)
        error = null
    }

    fun save(onSaved: (Long) -> Unit) {
        val current = form
        val problem = when {
            current.label.isBlank() -> "Indiquez un libellé, par exemple Perso 1."
            current.email.isNotBlank() && "@" !in current.email -> "L'adresse e-mail semble incomplète."
            !current.toContent().canShare() -> "Ajoutez au moins un nom, un organisme, un téléphone ou un e-mail."
            else -> null
        }
        if (problem != null) {
            error = problem
            return
        }
        if (saving) return
        saving = true
        viewModelScope.launch {
            val id = repository.save(current.toContent().toEntity(id = cardId))
            baseline = current
            saving = false
            onSaved(id)
        }
    }

    fun delete(onDeleted: () -> Unit) {
        if (isNew || saving) return
        saving = true
        viewModelScope.launch {
            repository.delete(cardId)
            saving = false
            onDeleted()
        }
    }
}

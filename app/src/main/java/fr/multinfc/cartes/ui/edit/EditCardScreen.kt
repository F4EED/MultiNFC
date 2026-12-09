package fr.multinfc.cartes.ui.edit

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import fr.multinfc.cartes.data.CardCategory
import fr.multinfc.cartes.ui.ChoiceRow
import fr.multinfc.cartes.ui.activityViewModel
import fr.multinfc.cartes.ui.share.ShareViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditCardScreen(onBack: () -> Unit, onOpenShare: () -> Unit) {
    val viewModel: EditCardViewModel = viewModel()
    val shareViewModel: ShareViewModel = activityViewModel()
    var confirmLeave by rememberSaveable { mutableStateOf(false) }
    var confirmDelete by rememberSaveable { mutableStateOf(false) }
    val leave = {
        if (viewModel.dirty) confirmLeave = true else onBack()
    }
    BackHandler(enabled = viewModel.dirty, onBack = { confirmLeave = true })

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    titleContentColor = MaterialTheme.colorScheme.primary,
                ),
                title = { Text(if (viewModel.isNew) "Nouvelle carte" else "Modifier la carte") },
                navigationIcon = {
                    IconButton(onClick = leave) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Retour")
                    }
                },
            )
        },
    ) { padding ->
        when {
            !viewModel.ready -> {
                Column(
                    Modifier
                        .fillMaxSize()
                        .padding(padding),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) { CircularProgressIndicator() }
            }
            viewModel.missing -> {
                Column(
                    Modifier
                        .fillMaxSize()
                        .padding(padding)
                        .padding(24.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text("Cette carte n'existe plus.", style = MaterialTheme.typography.titleMedium)
                    Button(onClick = onBack) { Text("Retour aux cartes") }
                }
            }
            else -> {
                Editor(
                    form = viewModel.form,
                    saving = viewModel.saving,
                    error = viewModel.error,
                    isNew = viewModel.isNew,
                    onCategory = viewModel::onCategory,
                    onLabel = viewModel::onLabel,
                    onChange = viewModel::update,
                    onSave = { viewModel.save { onBack() } },
                    onShowQr = {
                        viewModel.save { id -> shareViewModel.showQr(id, onOpenShare) }
                    },
                    onDelete = { confirmDelete = true },
                    modifier = Modifier.padding(padding),
                )
            }
        }
    }

    if (confirmLeave) {
        AlertDialog(
            onDismissRequest = { confirmLeave = false },
            title = { Text("Quitter sans enregistrer ?") },
            text = { Text("Les modifications en cours seront perdues.") },
            confirmButton = {
                TextButton(onClick = { confirmLeave = false; onBack() }) { Text("Quitter") }
            },
            dismissButton = {
                TextButton(onClick = { confirmLeave = false }) { Text("Continuer") }
            },
        )
    }
    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Supprimer cette carte ?") },
            text = { Text("« ${viewModel.form.label} » sera effacée de cet appareil.") },
            confirmButton = {
                TextButton(onClick = { viewModel.delete(onBack) }) { Text("Supprimer") }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) { Text("Annuler") }
            },
        )
    }
}

@Composable
private fun Editor(
    form: EditForm,
    saving: Boolean,
    error: String?,
    isNew: Boolean,
    onCategory: (CardCategory) -> Unit,
    onLabel: (String) -> Unit,
    onChange: ((EditForm) -> EditForm) -> Unit,
    onSave: () -> Unit,
    onShowQr: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier
            .fillMaxSize()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            "Le libellé sert à les distinguer : Perso 1, Pro 4, Asso 2…",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        ChoiceRow(
            options = CardCategory.entries.map { it.title },
            selected = CardCategory.entries.indexOf(form.category),
            onSelect = { onCategory(CardCategory.entries[it]) },
        )
        Field(form.label, "Libellé", onLabel, capitalization = KeyboardCapitalization.Words)
        SectionLabel("Identité")
        Field(form.firstName, "Prénom", { onChange { form -> form.copy(firstName = it) } }, KeyboardCapitalization.Words)
        Field(form.lastName, "Nom", { onChange { form -> form.copy(lastName = it) } }, KeyboardCapitalization.Words)
        Field(form.organization, "Organisme", { onChange { form -> form.copy(organization = it) } }, KeyboardCapitalization.Words)
        Field(form.jobTitle, "Fonction", { onChange { form -> form.copy(jobTitle = it) } }, KeyboardCapitalization.Sentences)
        SectionLabel("Coordonnées")
        Field(form.phone, "Téléphone", { onChange { form -> form.copy(phone = it) } }, keyboard = KeyboardType.Phone, capitalization = KeyboardCapitalization.None)
        Field(form.phone2, "Autre téléphone", { onChange { form -> form.copy(phone2 = it) } }, keyboard = KeyboardType.Phone, capitalization = KeyboardCapitalization.None)
        Field(form.email, "E-mail", { onChange { form -> form.copy(email = it) } }, keyboard = KeyboardType.Email, capitalization = KeyboardCapitalization.None)
        Field(form.website, "Site web", { onChange { form -> form.copy(website = it) } }, keyboard = KeyboardType.Uri, capitalization = KeyboardCapitalization.None)
        SectionLabel("Adresse")
        Field(form.street, "Rue", { onChange { form -> form.copy(street = it) } })
        Field(form.postalCode, "Code postal", { onChange { form -> form.copy(postalCode = it) } }, keyboard = KeyboardType.Number, capitalization = KeyboardCapitalization.None)
        Field(form.city, "Ville", { onChange { form -> form.copy(city = it) } }, KeyboardCapitalization.Words)
        Field(form.country, "Pays", { onChange { form -> form.copy(country = it) } }, KeyboardCapitalization.Words)
        Field(
            value = form.note,
            label = "Note",
            onValueChange = { onChange { form -> form.copy(note = it) } },
            singleLine = false,
        )
        if (error != null) {
            Text(error, color = MaterialTheme.colorScheme.error)
        }
        Button(
            onClick = onSave,
            enabled = !saving,
            modifier = Modifier.fillMaxWidth(),
        ) { Text(if (isNew) "Créer la carte" else "Enregistrer") }
        OutlinedButton(
            onClick = onShowQr,
            enabled = !saving,
            modifier = Modifier.fillMaxWidth(),
        ) { Text("Afficher le QR code") }
        if (!isNew) {
            TextButton(
                onClick = onDelete,
                enabled = !saving,
                modifier = Modifier.fillMaxWidth(),
            ) { Text("Supprimer", color = MaterialTheme.colorScheme.error) }
        }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(top = 4.dp),
    )
}

@Composable
private fun Field(
    value: String,
    label: String,
    onValueChange: (String) -> Unit,
    capitalization: KeyboardCapitalization = KeyboardCapitalization.Sentences,
    keyboard: KeyboardType = KeyboardType.Text,
    singleLine: Boolean = true,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        modifier = Modifier.fillMaxWidth(),
        singleLine = singleLine,
        minLines = if (singleLine) 1 else 3,
        keyboardOptions = KeyboardOptions(
            keyboardType = keyboard,
            capitalization = capitalization,
            imeAction = if (singleLine) ImeAction.Next else ImeAction.Default,
        ),
    )
}

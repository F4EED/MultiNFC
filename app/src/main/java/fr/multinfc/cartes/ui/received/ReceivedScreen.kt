package fr.multinfc.cartes.ui.received

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import fr.multinfc.cartes.data.CardCategory
import fr.multinfc.cartes.data.ReceivedCard
import fr.multinfc.cartes.data.VCardCodec
import fr.multinfc.cartes.nfc.NfcEvent
import fr.multinfc.cartes.nfc.NfcMode
import fr.multinfc.cartes.ui.ChoiceRow
import fr.multinfc.cartes.ui.NfcSession
import fr.multinfc.cartes.ui.NfcWaves
import fr.multinfc.cartes.ui.ScreenHeading
import fr.multinfc.cartes.ui.activityViewModel
import fr.multinfc.cartes.ui.addToContacts
import fr.multinfc.cartes.ui.openNfcSettings
import fr.multinfc.cartes.ui.rememberConfirmHaptic
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun ReceivedScreen() {
    val viewModel: ReceivedViewModel = activityViewModel()
    val received by viewModel.received.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val haptic = rememberConfirmHaptic()
    var pendingDelete by remember { mutableStateOf<ReceivedCard?>(null) }
    val nfcOff = viewModel.statusIsError && viewModel.status == "Le NFC est désactivé."

    NfcSession(
        mode = NfcMode.RECEIVE,
        enabled = true,
        message = null,
        onEvent = { event ->
            if (event is NfcEvent.Received) haptic()
            viewModel.onNfc(event)
        },
    )

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        item {
            ScreenHeading(
                title = "Reçues",
                subtitle = "Pour garder une carte dans multiNFC : lisez un badge, ou un téléphone qui émet.",
            )
        }
        item {
            NfcWaves(active = !viewModel.statusIsError)
            Text(
                text = viewModel.status ?: "En attente d'une carte…",
                textAlign = TextAlign.Center,
                color = if (viewModel.statusIsError) {
                    MaterialTheme.colorScheme.error
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
            )
            if (nfcOff) {
                Button(onClick = { context.openNfcSettings() }) { Text("Activer le NFC") }
            }
        }
        if (received.isEmpty()) {
            item {
                Text(
                    "Les cartes lues apparaîtront ici, uniquement sur cet appareil.",
                    modifier = Modifier.fillMaxWidth(),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        } else {
            items(received, key = { it.id }) { card ->
                ReceivedRow(
                    card = card,
                    onSave = { viewModel.startImport(card.id) },
                    onContacts = {
                        val parsed = VCardCodec.parse(card.rawVCard)
                        context.addToContacts(
                            parsed.toContent(
                                category = VCardCodec.categoryFromHint(parsed.categoryHint)
                                    ?: CardCategory.PERSONAL,
                                label = parsed.label.ifBlank { card.displayName },
                            ),
                        )
                    },
                    onDelete = { pendingDelete = card },
                )
            }
        }
    }

    viewModel.draft?.let { draft ->
        AlertDialog(
            onDismissRequest = viewModel::dismissDraft,
            title = { Text("Enregistrer dans mes cartes") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(draft.content.displayName())
                    ChoiceRow(
                        options = CardCategory.entries.map { it.title },
                        selected = CardCategory.entries.indexOf(draft.content.category),
                        onSelect = { viewModel.changeDraftCategory(CardCategory.entries[it]) },
                    )
                    OutlinedTextField(
                        value = draft.content.label,
                        onValueChange = { label ->
                            viewModel.updateDraft(draft.content.copy(label = label), labelTouched = true)
                        },
                        label = { Text("Libellé") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { viewModel.confirmImport {} }) { Text("Enregistrer") }
            },
            dismissButton = {
                TextButton(onClick = viewModel::dismissDraft) { Text("Annuler") }
            },
        )
    }

    pendingDelete?.let { card ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text("Supprimer la carte reçue ?") },
            text = { Text("« ${card.displayName} » sera retirée de la liste des cartes reçues.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.delete(card.id)
                        pendingDelete = null
                    },
                ) { Text("Supprimer") }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) { Text("Annuler") }
            },
        )
    }
}

@Composable
private fun ReceivedRow(
    card: ReceivedCard,
    onSave: () -> Unit,
    onContacts: () -> Unit,
    onDelete: () -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
    ) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
            Text(card.displayName, style = MaterialTheme.typography.titleMedium)
            if (card.organization.isNotBlank()) {
                Text(card.organization, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            val contact = listOf(card.phone, card.email).filter { it.isNotBlank() }.joinToString(" · ")
            if (contact.isNotBlank()) Text(contact)
            Text(
                formatWhen(card.receivedAt),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row {
                TextButton(onClick = onSave) { Text("Enregistrer") }
                TextButton(onClick = onContacts) { Text("Contacts") }
                TextButton(onClick = onDelete) {
                    Text("Supprimer", color = MaterialTheme.colorScheme.error)
                }
            }
        }
    }
}

private fun formatWhen(epochMillis: Long): String =
    DateTimeFormatter.ofPattern("d MMMM yyyy 'à' HH:mm", Locale.FRANCE)
        .format(Instant.ofEpochMilli(epochMillis).atZone(ZoneId.systemDefault()))

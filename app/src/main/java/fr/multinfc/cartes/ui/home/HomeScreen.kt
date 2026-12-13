package fr.multinfc.cartes.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Surface
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import fr.multinfc.cartes.data.BusinessCard
import fr.multinfc.cartes.data.CardCategory
import fr.multinfc.cartes.ui.ChoiceRow
import fr.multinfc.cartes.ui.ScreenHeading
import fr.multinfc.cartes.ui.activityViewModel
import fr.multinfc.cartes.ui.share.ShareChannel
import fr.multinfc.cartes.ui.share.ShareViewModel
import fr.multinfc.cartes.ui.theme.NameStyle
import fr.multinfc.cartes.ui.theme.accent
import kotlinx.coroutines.launch

@Composable
fun HomeScreen(
    onCreate: (CardCategory) -> Unit,
    onEdit: (Long) -> Unit,
    onShare: () -> Unit,
    onAbout: () -> Unit,
) {
    val viewModel: CardsViewModel = activityViewModel()
    val shareViewModel: ShareViewModel = activityViewModel()
    val cards by viewModel.cards.collectAsStateWithLifecycle()
    val activeId by viewModel.activeId.collectAsStateWithLifecycle()
    var filter by remember { mutableStateOf<CardCategory?>(null) }
    var pendingDelete by remember { mutableStateOf<BusinessCard?>(null) }
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = { SnackbarHost(snackbar) },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { onCreate(filter ?: CardCategory.PERSONAL) },
                icon = { Icon(Icons.Filled.Add, contentDescription = null) },
                text = { Text("Nouvelle carte") },
            )
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 104.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Top,
                ) {
                    ScreenHeading(
                        title = "Cartes",
                        subtitle = "Personnelles, professionnelles et associatives, sur cet appareil.",
                        modifier = Modifier.weight(1f),
                    )
                    IconButton(onClick = onAbout) {
                        Icon(Icons.Filled.Info, contentDescription = "À propos")
                    }
                }
                Spacer(Modifier.height(14.dp))
                ChoiceRow(
                    options = listOf("Toutes") + CardCategory.entries.map { it.title },
                    selected = filter?.let { CardCategory.entries.indexOf(it) + 1 } ?: 0,
                    onSelect = { index ->
                        filter = if (index == 0) null else CardCategory.entries[index - 1]
                    },
                )
            }

            if (cards.isEmpty()) {
                item {
                    EmptyCards(onCreate = { onCreate(CardCategory.PERSONAL) })
                }
            } else {
                CardCategory.entries.forEach { category ->
                    if (filter != null && filter != category) return@forEach
                    val section = cards.filter { it.category == category }
                    item(key = "header-$category") {
                        SectionTitle(category, section.size)
                    }
                    if (section.isEmpty()) {
                        item(key = "empty-$category") {
                            TextButton(onClick = { onCreate(category) }) {
                                Text("Créer ${category.prefix} 1")
                            }
                        }
                    } else {
                        items(section, key = { it.id }) { card ->
                            CardRow(
                                card = card,
                                active = card.id == activeId,
                                onEdit = { onEdit(card.id) },
                                onShareNfc = {
                                    viewModel.share(
                                        card = card,
                                        onReady = {
                                            shareViewModel.selectChannel(ShareChannel.NFC)
                                            onShare()
                                        },
                                        onError = { message ->
                                            scope.launch { snackbar.showSnackbar(message) }
                                        },
                                    )
                                },
                                onShareQr = {
                                    viewModel.share(
                                        card = card,
                                        onReady = {
                                            shareViewModel.selectChannel(ShareChannel.QR)
                                            onShare()
                                        },
                                        onError = { message ->
                                            scope.launch { snackbar.showSnackbar(message) }
                                        },
                                    )
                                },
                                onDelete = { pendingDelete = card },
                            )
                        }
                    }
                }
            }
        }
    }

    pendingDelete?.let { card ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text("Supprimer cette carte ?") },
            text = {
                Text("« ${card.label} » sera effacée de cet appareil. Cette action est définitive.")
            },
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
private fun SectionTitle(category: CardCategory, count: Int) {
    Text(
        "${category.title.uppercase()}  ·  $count",
        style = MaterialTheme.typography.labelMedium,
        letterSpacing = 1.1.sp,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(top = 6.dp),
    )
}

@Composable
private fun EmptyCards(onCreate: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 28.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text("Aucune carte pour le moment", style = NameStyle)
        Text(
            "Créez Perso 1, Pro 2, Asso 3… puis partagez la carte choisie par NFC ou par QR code.",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        TextButton(onClick = onCreate) { Text("Créer Perso 1") }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CardRow(
    card: BusinessCard,
    active: Boolean,
    onEdit: () -> Unit,
    onShareNfc: () -> Unit,
    onShareQr: () -> Unit,
    onDelete: () -> Unit,
) {
    val content = card.toContent()
    val accent = card.category.accent()
    Surface(
        onClick = onEdit,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = 1.dp,
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
    ) {
        Column {
            Row {
                Box(
                    Modifier
                        .padding(start = 14.dp, top = 16.dp)
                        .width(3.dp)
                        .height(36.dp)
                        .background(accent, RoundedCornerShape(2.dp)),
                )
                Column(
                    Modifier
                        .weight(1f)
                        .padding(start = 14.dp, end = 16.dp, top = 14.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            card.label.uppercase(),
                            style = MaterialTheme.typography.labelMedium,
                            letterSpacing = 0.8.sp,
                            color = accent,
                        )
                        if (active) {
                            Text(
                                "   PRÊTE",
                                style = MaterialTheme.typography.labelMedium,
                                letterSpacing = 0.8.sp,
                                color = MaterialTheme.colorScheme.secondary,
                            )
                        }
                    }
                    Text(content.displayName(), style = NameStyle)
                    val role = content.roleLine()
                    if (role.isNotBlank()) {
                        Text(role, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    val contact = content.contactLine()
                    if (contact.isNotBlank()) {
                        Text(contact, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
            HorizontalDivider(
                modifier = Modifier.padding(top = 12.dp),
                color = MaterialTheme.colorScheme.outline,
            )
            Row(Modifier.padding(horizontal = 4.dp)) {
                TextButton(onClick = onShareNfc) { Text("NFC") }
                TextButton(onClick = onShareQr) { Text("QR code") }
                TextButton(onClick = onEdit) { Text("Modifier") }
                TextButton(onClick = onDelete) {
                    Text("Supprimer", color = MaterialTheme.colorScheme.error)
                }
            }
        }
    }
}

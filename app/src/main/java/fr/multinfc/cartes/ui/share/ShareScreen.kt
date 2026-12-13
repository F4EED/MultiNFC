package fr.multinfc.cartes.ui.share

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import fr.multinfc.cartes.data.BusinessCard
import fr.multinfc.cartes.data.VCardCodec
import fr.multinfc.cartes.nfc.NfcEvent
import fr.multinfc.cartes.nfc.NfcMode
import fr.multinfc.cartes.nfc.toNdefMessage
import fr.multinfc.cartes.ui.NfcSession
import fr.multinfc.cartes.ui.NfcWaves
import fr.multinfc.cartes.ui.QrCodeImage
import fr.multinfc.cartes.ui.ScreenHeading
import fr.multinfc.cartes.ui.SegmentedControl
import fr.multinfc.cartes.ui.activityViewModel
import fr.multinfc.cartes.ui.openNfcSettings
import fr.multinfc.cartes.ui.rememberConfirmHaptic
import fr.multinfc.cartes.ui.theme.NameStyle
import fr.multinfc.cartes.ui.theme.accent

@Composable
fun ShareScreen(onCreate: () -> Unit) {
    val viewModel: ShareViewModel = activityViewModel()
    val cards by viewModel.cards.collectAsStateWithLifecycle()
    val active by viewModel.active.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val haptic = rememberConfirmHaptic()
    val content = active?.toContent()
    val shareable = content?.canShare() == true
    val message = remember(active) {
        content?.takeIf { it.canShare() }?.let { runCatching { it.toNdefMessage() }.getOrNull() }
    }
    val vcard = remember(content) { content?.let(VCardCodec::toVCard) }
    val nfcOff = viewModel.channel == ShareChannel.NFC &&
        viewModel.statusIsError &&
        viewModel.status == "Le NFC est désactivé."

    NfcSession(
        mode = viewModel.mode,
        enabled = viewModel.channel == ShareChannel.NFC && message != null,
        message = message,
        onEvent = { event ->
            if (event is NfcEvent.Written) haptic()
            viewModel.onNfc(event)
        },
    )

    val listState = rememberLazyListState()
    LaunchedEffect(viewModel.channel, active?.id) {
        listState.animateScrollToItem(0)
    }

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            ScreenHeading(
                title = "Partager",
                subtitle = "Choisissez NFC ou QR code, puis la carte à présenter.",
            )
        }
        item {
            SegmentedControl(
                options = listOf("NFC", "QR code"),
                selected = if (viewModel.channel == ShareChannel.NFC) 0 else 1,
                onSelect = { viewModel.selectChannel(if (it == 0) ShareChannel.NFC else ShareChannel.QR) },
            )
        }

        if (cards.isEmpty()) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Créez d'abord une carte.")
                    TextButton(onClick = onCreate) { Text("Nouvelle carte") }
                }
            }
        } else {
            if (viewModel.channel == ShareChannel.QR) {
                item {
                    if (shareable && vcard != null) {
                        QrPanel(vcard)
                    } else {
                        Text("Choisissez une carte ci-dessous pour afficher son QR code.")
                    }
                }
            }
            if (shareable && viewModel.channel == ShareChannel.NFC) {
                item { NfcPanel(viewModel, nfcOff) { context.openNfcSettings() } }
            }
            if (active != null) {
                item { VisitingCard(active!!) }
            }
            if (!shareable && content != null) {
                item {
                    Text(
                        "Ajoutez un nom, un organisme, un téléphone ou un e-mail avant de partager.",
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
            item {
                Text(
                    "Choisir une carte",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            items(cards, key = { it.id }) { card ->
                SelectableCard(
                    card = card,
                    selected = card.id == active?.id,
                    onClick = { viewModel.selectCard(card.id) },
                )
            }
        }
    }
}

@Composable
private fun NfcPanel(viewModel: ShareViewModel, nfcOff: Boolean, onEnableNfc: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        SegmentedControl(
            options = listOf("Téléphone", "Tag NFC"),
            selected = if (viewModel.mode == NfcMode.EMIT) 0 else 1,
            onSelect = { viewModel.selectMode(if (it == 0) NfcMode.EMIT else NfcMode.WRITE) },
        )
        NfcWaves(
            active = !viewModel.statusIsError,
            modifier = Modifier.size(112.dp),
        )
        Text(
            text = when {
                viewModel.status != null -> viewModel.status!!
                viewModel.mode == NfcMode.EMIT ->
                    "Gardez cet écran allumé. L'autre téléphone n'a pas besoin de multiNFC : NFC activé, écran déverrouillé, puis les deux se touchent. Il propose d'enregistrer le contact."
                else -> "Maintenez la carte ou le tag NFC au dos du téléphone, sans bouger, jusqu'à la confirmation. Un tag vierge est formaté automatiquement."
            },
            textAlign = TextAlign.Center,
            style = MaterialTheme.typography.bodyMedium,
            color = if (viewModel.statusIsError) {
                MaterialTheme.colorScheme.error
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
        )
        if (nfcOff) {
            Button(onClick = onEnableNfc) { Text("Activer le NFC") }
        }
    }
}

@Composable
private fun QrPanel(vcard: String) {
    val failed = remember(vcard) { runCatching { fr.multinfc.cartes.data.QrEncoder.encode(vcard) }.isFailure }
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (failed) {
            Text(
                "Cette carte est trop longue pour un QR code. Raccourcissez la note ou l'adresse.",
                color = MaterialTheme.colorScheme.error,
                textAlign = TextAlign.Center,
            )
        } else {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = Color.White,
                shadowElevation = 1.dp,
                modifier = Modifier.border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(16.dp)),
            ) {
                QrCodeImage(
                    data = vcard,
                    modifier = Modifier
                        .padding(16.dp)
                        .size(248.dp),
                )
            }
            Text(
                "Faites scanner ce code. Il contient la carte au format vCard, lisible par l'appareil photo.",
                textAlign = TextAlign.Center,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun VisitingCard(card: BusinessCard) {
    val content = card.toContent()
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = 1.dp,
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
    ) {
        Column {
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(5.dp)
                    .background(card.category.accent()),
            )
            Column(Modifier.padding(horizontal = 20.dp, vertical = 18.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    card.category.title.uppercase(),
                    color = card.category.accent(),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 1.2.sp,
                )
                Text(content.displayName(), style = NameStyle, color = MaterialTheme.colorScheme.onSurface)
                val role = content.roleLine()
                if (role.isNotBlank()) {
                    Text(role, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                val contact = content.contactLine()
                if (contact.isNotBlank()) Text(contact, style = MaterialTheme.typography.bodyMedium)
                Text(card.label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun SelectableCard(
    card: BusinessCard,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val content = card.toContent()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .border(
                width = if (selected) 1.5.dp else 1.dp,
                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                shape = RoundedCornerShape(12.dp),
            )
            .background(if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .padding(end = 12.dp)
                .size(width = 3.dp, height = 28.dp)
                .background(card.category.accent(), RoundedCornerShape(2.dp)),
        )
        Column {
            Text(content.displayName(), style = MaterialTheme.typography.titleSmall)
            Text(card.label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

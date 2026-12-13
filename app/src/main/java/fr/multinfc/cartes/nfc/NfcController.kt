package fr.multinfc.cartes.nfc

import android.app.Activity
import android.nfc.NdefMessage
import android.nfc.NfcAdapter
import android.nfc.cardemulation.CardEmulation
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import fr.multinfc.cartes.data.CardContent
import fr.multinfc.cartes.data.toType4File

enum class NfcMode { EMIT, WRITE, RECEIVE }

sealed interface NfcEvent {
    data object Unavailable : NfcEvent
    data object Disabled : NfcEvent
    data object Emitting : NfcEvent
    data object WaitingWrite : NfcEvent
    data object WaitingRead : NfcEvent
    data object Written : NfcEvent
    data class Received(val vcard: String) : NfcEvent
    data class Failed(val message: String) : NfcEvent
}

class NfcController(
    private val activity: Activity,
    private val messageProvider: () -> NdefMessage?,
    private val onEvent: (NfcEvent) -> Unit,
) {
    private val adapter: NfcAdapter? = NfcAdapter.getDefaultAdapter(activity)
    private val main = Handler(Looper.getMainLooper())
    private var mode = NfcMode.EMIT
    private var listenOnly = false
    private var lastSignature = ""
    private var lastAt = 0L

    fun start(mode: NfcMode) {
        this.mode = mode
        val nfc = adapter
        if (nfc == null) {
            onEvent(NfcEvent.Unavailable)
            return
        }
        if (!nfc.isEnabled) {
            onEvent(NfcEvent.Disabled)
            return
        }
        when (mode) {
            NfcMode.EMIT -> {
                stopReader(nfc)
                listenAsCard(nfc)
                val emulation = CardEmulation.getInstance(nfc)
                val component = android.content.ComponentName(activity, NfcCardService::class.java)
                val started = runCatching { emulation.setPreferredService(activity, component) }.getOrDefault(false)
                onEvent(
                    if (started) {
                        NfcEvent.Emitting
                    } else {
                        NfcEvent.Failed("Impossible d'activer l'émission NFC.")
                    },
                )
            }
            NfcMode.WRITE, NfcMode.RECEIVE -> {
                stopReader(nfc)
                releaseListenMode(nfc)
                runCatching { CardEmulation.getInstance(nfc).unsetPreferredService(activity) }
                val polling = NfcAdapter.FLAG_READER_NFC_A or
                    NfcAdapter.FLAG_READER_NFC_B or
                    NfcAdapter.FLAG_READER_NFC_F
                val flags = if (mode == NfcMode.RECEIVE) {
                    polling or NfcAdapter.FLAG_READER_NFC_V or NfcAdapter.FLAG_READER_SKIP_NDEF_CHECK
                } else {
                    polling
                }
                val options = Bundle().apply {
                    putInt(
                        NfcAdapter.EXTRA_READER_PRESENCE_CHECK_DELAY,
                        if (mode == NfcMode.WRITE) 2500 else 300,
                    )
                }
                val started = runCatching {
                    nfc.enableReaderMode(activity, { tag -> handleTag(tag) }, flags, options)
                }.isSuccess
                onEvent(
                    when {
                        !started -> NfcEvent.Failed("Impossible d'activer la lecture des tags NFC.")
                        mode == NfcMode.WRITE -> NfcEvent.WaitingWrite
                        else -> NfcEvent.WaitingRead
                    },
                )
            }
        }
    }

    fun stop() {
        val nfc = adapter ?: return
        releaseListenMode(nfc)
        runCatching { CardEmulation.getInstance(nfc).unsetPreferredService(activity) }
        stopReader(nfc)
    }

    private fun listenAsCard(nfc: NfcAdapter) {
        listenOnly = false
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.VANILLA_ICE_CREAM) return
        val started = runCatching {
            nfc.setDiscoveryTechnology(
                activity,
                NfcAdapter.FLAG_READER_DISABLE,
                NfcAdapter.FLAG_LISTEN_NFC_PASSIVE_A or NfcAdapter.FLAG_LISTEN_NFC_PASSIVE_B,
            )
        }.isSuccess
        listenOnly = started
    }

    private fun releaseListenMode(nfc: NfcAdapter) {
        listenOnly = false
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.VANILLA_ICE_CREAM) return
        runCatching { nfc.resetDiscoveryTechnology(activity) }
    }

    private fun stopReader(nfc: NfcAdapter) {
        runCatching { nfc.disableReaderMode(activity) }
    }

    private fun handleTag(tag: android.nfc.Tag) {
        val outcome = try {
            when (mode) {
                NfcMode.WRITE -> {
                    val message = messageProvider()
                    if (message == null) {
                        TagOutcome.Failure("Aucune carte sélectionnée.")
                    } else {
                        TagIo.write(tag, message)
                    }
                }
                NfcMode.RECEIVE -> TagIo.read(tag)
                NfcMode.EMIT -> return
            }
        } catch (_: Exception) {
            TagOutcome.Failure("Opération NFC interrompue. Réessayez.")
        }
        val signature = when (outcome) {
            TagOutcome.Written -> "written"
            is TagOutcome.VCardFound -> outcome.vcard
            is TagOutcome.Failure -> "fail:${outcome.message}"
        }
        val now = System.currentTimeMillis()
        val quietPeriod = if (outcome is TagOutcome.Failure) 700L else 2500L
        if (signature == lastSignature && now - lastAt < quietPeriod) return
        lastSignature = signature
        lastAt = now
        val event = when (outcome) {
            TagOutcome.Written -> NfcEvent.Written
            is TagOutcome.VCardFound -> NfcEvent.Received(outcome.vcard)
            is TagOutcome.Failure -> NfcEvent.Failed(outcome.message)
        }
        main.post { onEvent(event) }
    }
}

fun CardContent.toNdefMessage(): NdefMessage {
    val file = toType4File()
    return NdefMessage(file.copyOfRange(2, file.size))
}

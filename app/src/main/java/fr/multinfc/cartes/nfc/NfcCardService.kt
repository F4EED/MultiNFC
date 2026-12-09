package fr.multinfc.cartes.nfc

import android.nfc.cardemulation.HostApduService
import android.os.Bundle
import fr.multinfc.cartes.data.ActiveCardStore
import fr.multinfc.cartes.data.NdefBytes
import kotlin.math.min

/**
 * Émule un tag NFC Forum Type 4 en lecture seule.
 * L'autre téléphone lit ce tag avec son NFC et propose d'enregistrer le contact.
 */
class NfcCardService : HostApduService() {
    private var selected = Selected.NONE

    override fun processCommandApdu(commandApdu: ByteArray?, extras: Bundle?): ByteArray {
        if (commandApdu == null || commandApdu.size < 4) return SW_WRONG_LENGTH
        return try {
            when (commandApdu[1].toInt() and 0xFF) {
                INS_SELECT -> select(commandApdu)
                INS_READ -> read(commandApdu)
                else -> SW_INS_NOT_SUPPORTED
            }
        } catch (_: Exception) {
            SW_UNKNOWN
        }
    }

    override fun onDeactivated(reason: Int) {
        selected = Selected.NONE
    }

    private fun select(apdu: ByteArray): ByteArray {
        if (apdu.size < 5) return SW_WRONG_LENGTH
        val length = apdu[4].toInt() and 0xFF
        if (apdu.size < 5 + length) return SW_WRONG_LENGTH
        val data = apdu.copyOfRange(5, 5 + length)
        return when (apdu[2].toInt() and 0xFF) {
            0x04 -> {
                selected = Selected.NONE
                if (data.contentEquals(NDEF_AID)) SW_OK else SW_FILE_NOT_FOUND
            }
            0x00 -> {
                selected = when {
                    data.contentEquals(CC_FILE) -> Selected.CC
                    data.contentEquals(NDEF_FILE) -> Selected.NDEF
                    else -> Selected.NONE
                }
                when {
                    selected == Selected.NONE -> SW_FILE_NOT_FOUND
                    selected == Selected.NDEF && ActiveCardStore.ndefFile(this) == null -> {
                        selected = Selected.NONE
                        SW_FILE_NOT_FOUND
                    }
                    else -> SW_OK
                }
            }
            else -> SW_WRONG_PARAMS
        }
    }

    private fun read(apdu: ByteArray): ByteArray {
        val file = when (selected) {
            Selected.CC -> {
                val ndef = ActiveCardStore.ndefFile(this) ?: return SW_FILE_NOT_FOUND
                NdefBytes.capabilityContainer(ndef.size)
            }
            Selected.NDEF -> ActiveCardStore.ndefFile(this) ?: return SW_FILE_NOT_FOUND
            Selected.NONE -> return SW_FILE_NOT_FOUND
        }
        val offset = ((apdu[2].toInt() and 0xFF) shl 8) or (apdu[3].toInt() and 0xFF)
        if (offset < 0 || offset >= file.size) return SW_WRONG_OFFSET
        val requested = when {
            apdu.size <= 4 -> file.size - offset
            else -> {
                val raw = apdu[4].toInt() and 0xFF
                if (raw == 0) 256 else raw
            }
        }
        val length = min(requested, file.size - offset)
        return file.copyOfRange(offset, offset + length) + SW_OK
    }

    private enum class Selected { NONE, CC, NDEF }

    private companion object {
        const val INS_SELECT = 0xA4
        const val INS_READ = 0xB0

        val NDEF_AID = byteArrayOf(
            0xD2.toByte(), 0x76, 0x00, 0x00, 0x85.toByte(), 0x01, 0x01,
        )
        val CC_FILE = byteArrayOf(0xE1.toByte(), 0x03)
        val NDEF_FILE = byteArrayOf(0xE1.toByte(), 0x04)

        val SW_OK = byteArrayOf(0x90.toByte(), 0x00)
        val SW_FILE_NOT_FOUND = byteArrayOf(0x6A.toByte(), 0x82.toByte())
        val SW_WRONG_LENGTH = byteArrayOf(0x67.toByte(), 0x00)
        val SW_WRONG_PARAMS = byteArrayOf(0x6A.toByte(), 0x86.toByte())
        val SW_WRONG_OFFSET = byteArrayOf(0x6B.toByte(), 0x00)
        val SW_INS_NOT_SUPPORTED = byteArrayOf(0x6D.toByte(), 0x00)
        val SW_UNKNOWN = byteArrayOf(0x6F.toByte(), 0x00)
    }
}

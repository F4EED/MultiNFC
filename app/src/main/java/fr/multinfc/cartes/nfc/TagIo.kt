package fr.multinfc.cartes.nfc

import android.nfc.FormatException
import android.nfc.NdefMessage
import android.nfc.Tag
import android.nfc.tech.IsoDep
import android.nfc.tech.Ndef
import android.nfc.tech.NdefFormatable
import java.io.ByteArrayOutputStream
import java.io.IOException

sealed interface TagOutcome {
    data object Written : TagOutcome
    data class VCardFound(val vcard: String) : TagOutcome
    data class Failure(val message: String) : TagOutcome
}

object TagIo {
    fun write(tag: Tag, message: NdefMessage): TagOutcome {
        val ndef = Ndef.get(tag)
        if (ndef != null) {
            return try {
                ndef.connect()
                when {
                    !ndef.isWritable -> TagOutcome.Failure("Ce tag est protégé en écriture.")
                    ndef.maxSize < message.byteArrayLength ->
                        TagOutcome.Failure("Ce tag est trop petit pour cette carte. Raccourcissez la note ou l'adresse.")
                    else -> {
                        ndef.writeNdefMessage(message)
                        TagOutcome.Written
                    }
                }
            } catch (_: FormatException) {
                TagOutcome.Failure("La carte ne peut pas être encodée sur ce tag.")
            } catch (_: IOException) {
                TagOutcome.Failure("Le tag a été retiré trop tôt. Maintenez-le encore une seconde.")
            } finally {
                runCatching { ndef.close() }
            }
        }

        val formatable = NdefFormatable.get(tag) ?: return TagOutcome.Failure("Ce tag NFC n'est pas inscriptible.")
        return try {
            formatable.connect()
            formatable.format(message)
            TagOutcome.Written
        } catch (_: FormatException) {
            TagOutcome.Failure("Impossible de formater ce tag.")
        } catch (_: IOException) {
            TagOutcome.Failure("Le tag a été retiré trop tôt. Maintenez-le encore une seconde.")
        } finally {
            runCatching { formatable.close() }
        }
    }

    fun read(tag: Tag): TagOutcome {
        val fromNdef = readNdefTech(tag)
        if (fromNdef != null) return TagOutcome.VCardFound(fromNdef)
        val fromIso = readType4(tag)
        if (fromIso != null) return TagOutcome.VCardFound(fromIso)
        return TagOutcome.Failure("Aucune carte de visite sur ce support.")
    }

    private fun readNdefTech(tag: Tag): String? {
        val ndef = Ndef.get(tag) ?: return null
        return try {
            ndef.connect()
            val message = runCatching { ndef.ndefMessage }.getOrNull() ?: ndef.cachedNdefMessage
            message?.let(::extractVCard)
        } catch (_: IOException) {
            ndef.cachedNdefMessage?.let(::extractVCard)
        } finally {
            runCatching { ndef.close() }
        }
    }

    private fun readType4(tag: Tag): String? {
        val iso = IsoDep.get(tag) ?: return null
        iso.timeout = 1500
        return try {
            iso.connect()
            if (!isSuccess(iso.transceive(SELECT_APP))) return null
            if (!isSuccess(iso.transceive(SELECT_CC))) return null
            val container = readBinary(iso, 0, 15) ?: return null
            if (container.size < 15) return null
            val selectFile = byteArrayOf(
                0x00, 0xA4.toByte(), 0x00, 0x0C, 0x02, container[9], container[10],
            )
            if (!isSuccess(iso.transceive(selectFile))) return null
            val lengthBytes = readBinary(iso, 0, 2) ?: return null
            if (lengthBytes.size < 2) return null
            val length = ((lengthBytes[0].toInt() and 0xFF) shl 8) or (lengthBytes[1].toInt() and 0xFF)
            if (length <= 0 || length > 8192) return null
            val message = readBinary(iso, 2, length) ?: return null
            extractVCard(NdefMessage(message))
        } catch (_: Exception) {
            null
        } finally {
            runCatching { iso.close() }
        }
    }

    private fun readBinary(iso: IsoDep, offset: Int, length: Int): ByteArray? {
        val out = ByteArrayOutputStream()
        var done = 0
        while (done < length) {
            val chunk = minOf(240, length - done)
            val position = offset + done
            val apdu = byteArrayOf(
                0x00,
                0xB0.toByte(),
                ((position ushr 8) and 0xFF).toByte(),
                (position and 0xFF).toByte(),
                chunk.toByte(),
            )
            val response = iso.transceive(apdu)
            if (!isSuccess(response)) return null
            val dataLength = response.size - 2
            if (dataLength <= 0) return null
            out.write(response, 0, dataLength)
            done += dataLength
        }
        return out.toByteArray()
    }

    private fun extractVCard(message: NdefMessage): String? {
        for (record in message.records) {
            val payload = record.payload ?: continue
            val text = runCatching { payload.toString(Charsets.UTF_8) }.getOrNull() ?: continue
            if (text.contains("BEGIN:VCARD", ignoreCase = true)) return text.trim()
            val type = record.type?.toString(Charsets.US_ASCII).orEmpty()
            if (type.contains("vcard", ignoreCase = true) && text.isNotBlank()) return text.trim()
        }
        return null
    }

    private fun isSuccess(response: ByteArray): Boolean {
        if (response.size < 2) return false
        val sw1 = response[response.size - 2]
        val sw2 = response[response.size - 1]
        return sw1 == 0x90.toByte() && sw2 == 0x00.toByte()
    }

    private val SELECT_APP = byteArrayOf(
        0x00, 0xA4.toByte(), 0x04, 0x00, 0x07,
        0xD2.toByte(), 0x76, 0x00, 0x00, 0x85.toByte(), 0x01, 0x01,
        0x00,
    )
    private val SELECT_CC = byteArrayOf(
        0x00, 0xA4.toByte(), 0x00, 0x0C, 0x02, 0xE1.toByte(), 0x03,
    )
}

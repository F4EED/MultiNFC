package fr.multinfc.cartes.nfc

import android.nfc.FormatException
import android.nfc.NdefMessage
import android.nfc.Tag
import android.nfc.tech.IsoDep
import android.nfc.tech.MifareClassic
import android.nfc.tech.MifareUltralight
import android.nfc.tech.Ndef
import android.nfc.tech.NdefFormatable
import android.nfc.tech.NfcA
import fr.multinfc.cartes.data.NdefBytes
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
            val written = writeExisting(ndef, message)
            if (written != null) return written
        }
        val formatable = NdefFormatable.get(tag)
        if (formatable != null) {
            val formatted = formatBlank(formatable, message)
            if (formatted != null) return formatted
        }
        writeType2(tag, message.toByteArray())?.let { return it }
        val classic = tag.techList.any { it.endsWith(MifareClassic::class.java.simpleName) }
        return if (classic) {
            TagOutcome.Failure("Ce téléphone ne peut pas programmer une Mifare Classic. Utilisez un tag NTAG ou NDEF.")
        } else {
            TagOutcome.Failure("Ce tag n'est pas inscriptible. Utilisez une carte ou un tag NTAG vierge ou réinscriptible.")
        }
    }

    private fun writeExisting(ndef: Ndef, message: NdefMessage): TagOutcome? {
        return try {
            var rejected: TagOutcome.Failure? = null
            val done = ioRetry {
                runCatching { ndef.close() }
                ndef.connect()
                when {
                    !ndef.isWritable -> {
                        rejected = TagOutcome.Failure("Ce tag est protégé en écriture.")
                        true
                    }
                    ndef.maxSize < message.byteArrayLength -> {
                        rejected = TagOutcome.Failure(
                            "Ce tag est trop petit pour cette carte. Raccourcissez la note ou l'adresse.",
                        )
                        true
                    }
                    else -> {
                        ndef.writeNdefMessage(message)
                        true
                    }
                }
            }
            if (!done) return null
            rejected ?: TagOutcome.Written
        } catch (_: FormatException) {
            TagOutcome.Failure("La carte ne peut pas être encodée sur ce tag.")
        } catch (_: IOException) {
            null
        } finally {
            runCatching { ndef.close() }
        }
    }

    private fun formatBlank(formatable: NdefFormatable, message: NdefMessage): TagOutcome? {
        return try {
            val done = ioRetry {
                runCatching { formatable.close() }
                formatable.connect()
                formatable.format(message)
                true
            }
            if (done) TagOutcome.Written else null
        } catch (_: FormatException) {
            TagOutcome.Failure("Impossible de formater ce tag.")
        } catch (_: IOException) {
            null
        } finally {
            runCatching { formatable.close() }
        }
    }

    private fun writeType2(tag: Tag, ndef: ByteArray): TagOutcome? {
        val classicOnly = tag.techList.any { it.endsWith(MifareClassic::class.java.simpleName) } &&
            MifareUltralight.get(tag) == null
        if (classicOnly) return null
        val ultralight = MifareUltralight.get(tag)
        if (ultralight != null) {
            return writePages(
                connect = {
                    ultralight.connect()
                    ultralight.timeout = 3000
                },
                close = { ultralight.close() },
                readFour = { page -> ultralight.readPages(page) },
                writeOne = { page, data -> ultralight.writePage(page, data) },
                version = { runCatching { ultralight.transceive(byteArrayOf(0x60)) }.getOrNull() },
                ndef = ndef,
            )
        }
        val nfcA = NfcA.get(tag) ?: return null
        if (IsoDep.get(tag) != null) return null
        return writePages(
            connect = {
                nfcA.connect()
                nfcA.timeout = 3000
            },
            close = { nfcA.close() },
            readFour = { page -> nfcA.transceive(byteArrayOf(0x30, page.toByte())) },
            writeOne = { page, data ->
                val response = nfcA.transceive(
                    byteArrayOf(0xA2.toByte(), page.toByte(), data[0], data[1], data[2], data[3]),
                )
                if (response.isEmpty() || (response[0].toInt() and 0xFF) != 0x0A) {
                    throw IOException("write rejected")
                }
            },
            version = { runCatching { nfcA.transceive(byteArrayOf(0x60)) }.getOrNull() },
            ndef = ndef,
        )
    }

    private fun writePages(
        connect: () -> Unit,
        close: () -> Unit,
        readFour: (Int) -> ByteArray,
        writeOne: (Int, ByteArray) -> Unit,
        version: () -> ByteArray?,
        ndef: ByteArray,
    ): TagOutcome {
        return try {
            connect()
            val header = readFour(3)
            if (header.size < 4) return heldTooBriefly()
            val formatted = (header[0].toInt() and 0xFF) == 0xE1
            if (formatted && (header[3].toInt() and 0xFF) == 0x0F) {
                return TagOutcome.Failure("Ce tag est protégé en écriture.")
            }
            val capacity = when {
                formatted -> (header[2].toInt() and 0xFF) * 8
                else -> ntagCapacity(version()) ?: 144
            }
            val tlv = NdefBytes.ndefTlv(ndef)
            if (tlv.size > capacity) {
                return TagOutcome.Failure(
                    "Ce tag est trop petit pour cette carte. Raccourcissez la note ou l'adresse.",
                )
            }
            val padded = tlv.copyOf(tlv.size + (4 - tlv.size % 4) % 4)
            var page = 4
            var offset = 0
            while (offset < padded.size) {
                writeOne(page, padded.copyOfRange(offset, offset + 4))
                page += 1
                offset += 4
            }
            if (!formatted) {
                val units = (capacity / 8).coerceIn(1, 255)
                writeOne(3, byteArrayOf(0xE1.toByte(), 0x10, units.toByte(), 0x00))
            }
            val check = readFour(4)
            if (check.size < 4 || !check.copyOf(4).contentEquals(padded.copyOf(4))) {
                return heldTooBriefly()
            }
            TagOutcome.Written
        } catch (_: IOException) {
            heldTooBriefly()
        } finally {
            runCatching { close() }
        }
    }

    private fun ntagCapacity(version: ByteArray?): Int? {
        if (version == null || version.size < 7) return null
        return when (version[6].toInt() and 0xFF) {
            0x0F -> 144
            0x11 -> 504
            0x13 -> 888
            else -> null
        }
    }

    private fun heldTooBriefly(): TagOutcome.Failure {
        return TagOutcome.Failure(
            "L'écriture a échoué. Maintenez le tag immobile au dos du téléphone, ou utilisez un tag NTAG non verrouillé.",
        )
    }

    private fun ioRetry(block: () -> Boolean): Boolean {
        var last: IOException? = null
        repeat(3) { attempt ->
            try {
                return block()
            } catch (error: IOException) {
                last = error
                if (attempt < 2) Thread.sleep(80)
            }
        }
        last?.let { throw it }
        return false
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

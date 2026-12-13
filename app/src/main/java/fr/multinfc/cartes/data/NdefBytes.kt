package fr.multinfc.cartes.data

import java.io.ByteArrayOutputStream

object NdefBytes {
    const val MIME = "text/x-vcard"

    fun mimeMessage(mime: String, payload: ByteArray): ByteArray {
        val type = mime.toByteArray(Charsets.US_ASCII)
        require(type.size in 1..255)
        val out = ByteArrayOutputStream()
        val shortRecord = payload.size < 256
        out.write(if (shortRecord) 0xD2 else 0xC2)
        out.write(type.size)
        if (shortRecord) {
            out.write(payload.size)
        } else {
            out.write((payload.size ushr 24) and 0xFF)
            out.write((payload.size ushr 16) and 0xFF)
            out.write((payload.size ushr 8) and 0xFF)
            out.write(payload.size and 0xFF)
        }
        out.write(type)
        out.write(payload)
        return out.toByteArray()
    }

    fun ndefTlv(message: ByteArray): ByteArray {
        val length = message.size
        val prefix = if (length < 255) {
            byteArrayOf(0x03, length.toByte())
        } else {
            byteArrayOf(
                0x03,
                0xFF.toByte(),
                ((length ushr 8) and 0xFF).toByte(),
                (length and 0xFF).toByte(),
            )
        }
        return prefix + message + byteArrayOf(0xFE.toByte())
    }

    fun type4File(ndefMessage: ByteArray): ByteArray {
        require(ndefMessage.size <= 0xFFFE)
        val size = ndefMessage.size
        return byteArrayOf(
            ((size ushr 8) and 0xFF).toByte(),
            (size and 0xFF).toByte(),
        ) + ndefMessage
    }

    fun capabilityContainer(ndefFileSize: Int): ByteArray {
        val size = ndefFileSize.coerceIn(0, 0xFFFF)
        return byteArrayOf(
            0x00, 0x0F,
            0x20,
            0x00, 0xF6.toByte(),
            0x00, 0x34,
            0x04,
            0x06,
            0xE1.toByte(), 0x04,
            ((size ushr 8) and 0xFF).toByte(),
            (size and 0xFF).toByte(),
            0x00,
            0xFF.toByte(),
        )
    }
}

fun CardContent.toType4File(): ByteArray {
    val payload = VCardCodec.toVCard(this).toByteArray(Charsets.UTF_8)
    return NdefBytes.type4File(NdefBytes.mimeMessage(NdefBytes.MIME, payload))
}

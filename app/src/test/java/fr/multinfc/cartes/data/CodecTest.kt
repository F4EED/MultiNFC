package fr.multinfc.cartes.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class VCardCodecTest {
    @Test
    fun roundTripKeepsIdentityAndEscapedText() {
        val card = CardContent(
            category = CardCategory.PROFESSIONAL,
            label = "Pro 1",
            firstName = "Ada",
            lastName = "Lovelace",
            organization = "Engines, Inc.",
            jobTitle = "Ingénieure",
            phone = "+33601020304",
            phone2 = "+33102030405",
            email = "ada@example.com",
            website = "example.com",
            street = "1 rue du Code",
            postalCode = "75001",
            city = "Paris",
            country = "France",
            note = "Ligne 1\nLigne 2",
        )

        val parsed = VCardCodec.parse(VCardCodec.toVCard(card))

        assertEquals("Ada", parsed.firstName)
        assertEquals("Lovelace", parsed.lastName)
        assertEquals("Engines, Inc.", parsed.organization)
        assertEquals("Ingénieure", parsed.jobTitle)
        assertEquals("+33601020304", parsed.phone)
        assertEquals("+33102030405", parsed.phone2)
        assertEquals("ada@example.com", parsed.email)
        assertEquals("https://example.com", parsed.website)
        assertEquals("1 rue du Code", parsed.street)
        assertEquals("Paris", parsed.city)
        assertEquals("75001", parsed.postalCode)
        assertEquals("France", parsed.country)
        assertEquals("Pro 1", parsed.label)
        assertEquals("Ligne 1\nLigne 2", parsed.note)
        assertEquals(CardCategory.PROFESSIONAL, VCardCodec.categoryFromHint(parsed.categoryHint))
    }

    @Test
    fun organizationSemicolonStaysInTheName() {
        val card = CardContent(
            category = CardCategory.ASSOCIATIVE,
            label = "Asso 2",
            organization = "Alpha; Beta",
            email = "bureau@asso.fr",
        )
        val parsed = VCardCodec.parse(VCardCodec.toVCard(card))
        assertEquals("Alpha; Beta", parsed.organization)
        assertTrue(parsed.fullName.contains("Alpha"))
    }
}

class CardLabelTest {
    @Test
    fun nextLabelSkipsNamesAlreadyUsed() {
        val existing = listOf("Perso 1", "perso 2", "Pro 1")
        assertEquals("Perso 3", CardCategory.PERSONAL.nextLabel(existing))
        assertEquals("Pro 2", CardCategory.PROFESSIONAL.nextLabel(existing))
        assertEquals("Asso 1", CardCategory.ASSOCIATIVE.nextLabel(existing))
    }
}

class NdefBytesTest {
    @Test
    fun shortRecordAndType4File() {
        val payload = "BEGIN:VCARD".toByteArray()
        val message = NdefBytes.mimeMessage("text/vcard", payload)
        assertEquals(0xD2, message[0].toInt() and 0xFF)
        assertEquals("text/vcard".length, message[1].toInt() and 0xFF)
        val file = NdefBytes.type4File(message)
        val declared = ((file[0].toInt() and 0xFF) shl 8) or (file[1].toInt() and 0xFF)
        assertEquals(message.size, declared)
        val container = NdefBytes.capabilityContainer(file.size)
        assertEquals(15, container.size)
        assertEquals(0xE1.toByte(), container[9])
        assertEquals(0x04.toByte(), container[10])
    }

    @Test
    fun tlvUsesShortLengthThenTerminator() {
        val tlv = NdefBytes.ndefTlv(byteArrayOf(0x01, 0x02))
        assertEquals(0x03, tlv[0].toInt() and 0xFF)
        assertEquals(2, tlv[1].toInt() and 0xFF)
        assertEquals(0xFE, tlv.last().toInt() and 0xFF)
        assertEquals(5, tlv.size)
    }

    @Test
    fun tlvUsesThreeByteLengthAbove254() {
        val tlv = NdefBytes.ndefTlv(ByteArray(255) { 0x11 })
        assertEquals(0x03, tlv[0].toInt() and 0xFF)
        assertEquals(0xFF, tlv[1].toInt() and 0xFF)
        assertEquals(0x00, tlv[2].toInt() and 0xFF)
        assertEquals(0xFF, tlv[3].toInt() and 0xFF)
        assertEquals(0xFE, tlv.last().toInt() and 0xFF)
    }

    @Test
    fun longPayloadUsesFourByteLength() {
        val message = NdefBytes.mimeMessage("text/vcard", ByteArray(300) { 'A'.code.toByte() })
        assertEquals(0xC2, message[0].toInt() and 0xFF)
    }
}

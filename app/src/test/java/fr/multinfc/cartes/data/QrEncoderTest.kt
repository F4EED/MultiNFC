package fr.multinfc.cartes.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class QrEncoderTest {
    @Test
    fun vCardBecomesASquareCode() {
        val card = CardContent(
            category = CardCategory.PROFESSIONAL,
            label = "Pro 1",
            firstName = "Camille",
            lastName = "Martin",
            organization = "Atelier Nord",
            jobTitle = "Directrice",
            phone = "+33601020304",
            email = "camille@atelier.fr",
        )
        val matrix = QrEncoder.encode(VCardCodec.toVCard(card))
        assertTrue(matrix.width >= 21)
        assertEquals(matrix.width, matrix.height)
        var dark = 0
        for (y in 0 until matrix.height) {
            for (x in 0 until matrix.width) {
                if (matrix.get(x, y)) dark++
            }
        }
        assertTrue(dark > 20)
    }
}

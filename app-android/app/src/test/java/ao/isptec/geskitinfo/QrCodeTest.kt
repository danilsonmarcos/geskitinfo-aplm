package ao.isptec.geskitinfo

import ao.isptec.geskitinfo.loan.QrCode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class QrCodeTest {

    /** Exemplo publicado do cálculo de um QR 1-M: serve de prova independente do nosso código. */
    @Test
    fun `codifica HELLO WORLD como no exemplo de referencia`() {
        val data = QrCode.dataBytes("HELLO WORLD")
        assertEquals(listOf(32, 91, 11, 120, 209, 114, 220, 77, 67, 64, 236, 17, 236, 17, 236, 17), data)
        assertEquals(listOf(196, 35, 39, 119, 235, 215, 231, 226, 93, 23), QrCode.correctionBytes(data))
    }

    @Test
    fun `aceita ate 20 caracteres e recusa o que nao cabe`() {
        assertEquals(16, QrCode.dataBytes("A".repeat(20)).size)
        for (text in listOf("", "A".repeat(21), "ped-2026")) {
            assertThrows(IllegalArgumentException::class.java) { QrCode.matrix(text) }
        }
    }
}

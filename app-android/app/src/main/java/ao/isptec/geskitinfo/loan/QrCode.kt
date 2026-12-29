package ao.isptec.geskitinfo.loan

import android.graphics.Bitmap
import android.graphics.Color

/**
 * Gera códigos QR, sem bibliotecas. Só cobre o que os nossos códigos precisam: a versão 1 (21x21),
 * em modo alfanumérico e com correcção de erros M, onde cabem 20 letras maiúsculas, algarismos e "-".
 */
object QrCode {
    const val SIZE = 21
    private const val MAX_LENGTH = 20
    private const val DATA_BYTES = 16
    private const val CORRECTION_BYTES = 10
    private const val QUIET_ZONE = 4 // margem branca que a norma exige
    private const val ALPHABET = "0123456789ABCDEFGHIJKLMNOPQRSTUVWXYZ $%*+-./:"

    /** Correcção M com a máscara 0, já com a protecção de erros da norma. */
    private const val FORMAT = 0b101010000010010

    /** Imagem com um pixel por módulo ampliada [scale] vezes, para os quadrados ficarem nítidos. */
    fun bitmap(text: String, scale: Int): Bitmap {
        val modules = matrix(text)
        val side = SIZE + 2 * QUIET_ZONE
        val pixels = IntArray(side * side) { i ->
            val dark = modules.getOrNull(i / side - QUIET_ZONE)?.getOrNull(i % side - QUIET_ZONE) ?: false
            if (dark) Color.BLACK else Color.WHITE
        }
        val small = Bitmap.createBitmap(pixels, side, side, Bitmap.Config.ARGB_8888)
        return Bitmap.createScaledBitmap(small, side * scale, side * scale, false)
    }

    /** Linhas de módulos; verdadeiro é preto. */
    fun matrix(text: String): Array<BooleanArray> {
        val data = dataBytes(text)
        val bits = (data + correctionBytes(data)).flatMap { byte -> (7 downTo 0).map { byte shr it and 1 == 1 } }
        val dark = Array(SIZE) { BooleanArray(SIZE) }
        val reserved = Array(SIZE) { BooleanArray(SIZE) }
        fun set(row: Int, column: Int, value: Boolean) {
            dark[row][column] = value
            reserved[row][column] = true
        }
        drawPatterns(::set)
        drawFormat(::set)

        // Os dados sobem e descem em colunas de dois módulos, da direita para a esquerda
        var next = 0
        var upwards = true
        for (right in listOf(20, 18, 16, 14, 12, 10, 8, 5, 3, 1)) { // salta a coluna 6
            for (step in 0 until SIZE) {
                val row = if (upwards) SIZE - 1 - step else step
                for (column in right downTo right - 1) {
                    if (reserved[row][column]) continue
                    val mask = (row + column) % 2 == 0
                    dark[row][column] = bits[next++] != mask
                }
            }
            upwards = !upwards
        }
        return dark
    }

    /** Os três quadrados dos cantos, com a sua margem, e as duas linhas tracejadas que os ligam. */
    private fun drawPatterns(set: (Int, Int, Boolean) -> Unit) {
        for (i in 0 until SIZE) {
            set(6, i, i % 2 == 0)
            set(i, 6, i % 2 == 0)
        }
        for ((top, left) in listOf(0 to 0, 0 to SIZE - 7, SIZE - 7 to 0)) {
            for (row in -1..7) for (column in -1..7) {
                if (top + row !in 0 until SIZE || left + column !in 0 until SIZE) continue
                val distance = maxOf(kotlin.math.abs(row - 3), kotlin.math.abs(column - 3))
                set(top + row, left + column, distance != 2 && distance != 4)
            }
        }
    }

    /** Diz ao leitor que correcção e máscara se usaram; vai repetido, para resistir a danos. */
    private fun drawFormat(set: (Int, Int, Boolean) -> Unit) {
        for (i in 0..14) {
            val bit = FORMAT shr i and 1 == 1
            when {
                i < 6 -> set(i, 8, bit)
                i < 8 -> set(i + 1, 8, bit)
                i == 8 -> set(8, 7, bit)
                else -> set(8, 14 - i, bit)
            }
            if (i < 8) set(8, SIZE - 1 - i, bit) else set(SIZE - 15 + i, 8, bit)
        }
        set(SIZE - 8, 8, true)
    }

    /** O texto em bits: modo, comprimento, pares de caracteres em 11 bits e enchimento até 16 bytes. */
    internal fun dataBytes(text: String): List<Int> {
        require(text.length in 1..MAX_LENGTH && text.all { it in ALPHABET }) { "Código impossível de mostrar em QR" }
        val bits = StringBuilder("0010").append(binary(text.length, 9))
        for (pair in text.chunked(2)) {
            val first = ALPHABET.indexOf(pair[0])
            bits.append(if (pair.length == 2) binary(first * 45 + ALPHABET.indexOf(pair[1]), 11) else binary(first, 6))
        }
        bits.append("0".repeat(minOf(4, DATA_BYTES * 8 - bits.length)))
        while (bits.length % 8 != 0) bits.append('0')
        val bytes = bits.chunked(8).map { it.toInt(2) }
        return bytes + List(DATA_BYTES - bytes.size) { if (it % 2 == 0) 0xEC else 0x11 }
    }

    /** Reed-Solomon: o resto da divisão dos dados pelo polinómio gerador. */
    internal fun correctionBytes(data: List<Int>): List<Int> {
        var generator = listOf(1)
        var root = 1
        repeat(CORRECTION_BYTES) {
            val shifted = generator + 0
            val scaled = listOf(0) + generator.map { multiply(it, root) }
            generator = shifted.zip(scaled) { a, b -> a xor b }
            root = multiply(root, 2)
        }
        val rest = (data + List(CORRECTION_BYTES) { 0 }).toMutableList()
        for (i in data.indices) {
            val factor = rest[i]
            generator.forEachIndexed { j, value -> rest[i + j] = rest[i + j] xor multiply(value, factor) }
        }
        return rest.takeLast(CORRECTION_BYTES)
    }

    /** Multiplicação no corpo finito de 256 elementos usado pelos códigos QR. */
    private fun multiply(a: Int, b: Int): Int {
        var result = 0
        for (i in 7 downTo 0) {
            result = result shl 1
            if (result and 0x100 != 0) result = result xor 0x11D
            if (b shr i and 1 == 1) result = result xor a
        }
        return result
    }

    private fun binary(value: Int, length: Int) = value.toString(2).padStart(length, '0')
}

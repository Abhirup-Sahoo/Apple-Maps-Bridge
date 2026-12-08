package com.example.engine

import android.graphics.Bitmap
import java.nio.charset.StandardCharsets

/**
 * Pure Kotlin ISO/IEC 18004 QR Code generator (Byte mode, ECC Level M, Versions 1..10).
 * Operates completely offline with zero third-party native dependencies.
 */
object QrCodeGenerator {

    // Total data codewords & ECC codewords per block for Versions 1..10 at Level M
    // Format: intArrayOf(version, totalCodewords, ecCodewordsPerBlock, numBlocksGroup1, dataCodewordsGroup1)
    private val VERSION_SPECS = listOf(
        Spec(1, 26, 10, 1, 16),
        Spec(2, 44, 16, 1, 28),
        Spec(3, 70, 26, 1, 44),
        Spec(4, 100, 18, 2, 32),
        Spec(5, 134, 24, 2, 43),
        Spec(6, 172, 16, 4, 27),
        Spec(7, 196, 18, 4, 31),
        Spec(8, 242, 22, 2, 38, 2, 39),
        Spec(9, 292, 22, 3, 36, 2, 37),
        Spec(10, 346, 26, 4, 43, 1, 44)
    )

    private data class Spec(
        val version: Int,
        val totalCodewords: Int,
        val ecPerBlock: Int,
        val blocks1: Int,
        val data1: Int,
        val blocks2: Int = 0,
        val data2: Int = 0
    ) {
        val totalDataCodewords: Int get() = blocks1 * data1 + blocks2 * data2
    }

    private val ALIGNMENT_POSITIONS = mapOf(
        1 to intArrayOf(),
        2 to intArrayOf(6, 18),
        3 to intArrayOf(6, 22),
        4 to intArrayOf(6, 26),
        5 to intArrayOf(6, 30),
        6 to intArrayOf(6, 34),
        7 to intArrayOf(6, 22, 38),
        8 to intArrayOf(6, 24, 42),
        9 to intArrayOf(6, 26, 46),
        10 to intArrayOf(6, 28, 50)
    )

    private val GF_EXP = IntArray(512)
    private val GF_LOG = IntArray(256)

    init {
        var x = 1
        for (i in 0 until 255) {
            GF_EXP[i] = x
            GF_LOG[x] = i
            x = x shl 1
            if (x and 0x100 != 0) {
                x = x xor 0x11D
            }
        }
        for (i in 255 until 512) {
            GF_EXP[i] = GF_EXP[i - 255]
        }
    }

    fun generateBitmap(
        content: String,
        sizePx: Int = 560,
        foregroundColor: Int = 0xFF14171D.toInt(),
        backgroundColor: Int = 0xFFFFFFFF.toInt()
    ): Bitmap? {
        val matrix = generateMatrix(content) ?: return null
        val modules = matrix.size
        val quietZone = 4
        val totalModules = modules + quietZone * 2
        val scale = (sizePx / totalModules).coerceAtLeast(1)
        val dim = totalModules * scale
        val pixels = IntArray(dim * dim) { backgroundColor }

        for (r in 0 until modules) {
            for (c in 0 until modules) {
                if (matrix[r][c]) {
                    val startY = (r + quietZone) * scale
                    val startX = (c + quietZone) * scale
                    for (dy in 0 until scale) {
                        val rowOffset = (startY + dy) * dim + startX
                        for (dx in 0 until scale) {
                            pixels[rowOffset + dx] = foregroundColor
                        }
                    }
                }
            }
        }
        return Bitmap.createBitmap(pixels, dim, dim, Bitmap.Config.ARGB_8888)
    }

    fun generateMatrix(content: String): Array<BooleanArray>? {
        if (content.isEmpty()) return null
        val bytes = content.toByteArray(StandardCharsets.UTF_8)

        // Choose smallest version (1..10) that fits Byte mode at Level M
        val spec = VERSION_SPECS.firstOrNull { spec ->
            val charCountBits = if (spec.version <= 9) 8 else 16
            val neededBits = 4 + charCountBits + bytes.size * 8
            neededBits <= spec.totalDataCodewords * 8
        } ?: return null

        val dataCodewords = encodeDataCodewords(bytes, spec)
        val finalStream = interleaveWithEcc(dataCodewords, spec)

        val size = spec.version * 4 + 17
        val modules = Array(size) { BooleanArray(size) }
        val isFunction = Array(size) { BooleanArray(size) }

        placeFunctionPatterns(modules, isFunction, spec.version, size)
        placeDataBits(modules, isFunction, finalStream, size)

        // Evaluate masks 0..7 and select lowest penalty
        var bestMask = 0
        var bestPenalty = Int.MAX_VALUE
        for (mask in 0..7) {
            val candidate = Array(size) { r -> modules[r].clone() }
            applyMask(candidate, isFunction, mask, size)
            placeFormatInfo(candidate, mask, size)
            val penalty = computePenalty(candidate, size)
            if (penalty < bestPenalty) {
                bestPenalty = penalty
                bestMask = mask
            }
        }

        applyMask(modules, isFunction, bestMask, size)
        placeFormatInfo(modules, bestMask, size)
        return modules
    }

    private fun encodeDataCodewords(bytes: ByteArray, spec: Spec): IntArray {
        val bits = ArrayList<Int>(spec.totalDataCodewords * 8)
        fun appendBits(value: Int, count: Int) {
            for (i in count - 1 downTo 0) {
                bits.add((value ushr i) and 1)
            }
        }

        // Mode indicator: 0100 (Byte)
        appendBits(0b0100, 4)
        val countBits = if (spec.version <= 9) 8 else 16
        appendBits(bytes.size, countBits)
        for (b in bytes) {
            appendBits(b.toInt() and 0xFF, 8)
        }

        val maxBits = spec.totalDataCodewords * 8
        val terminator = (maxBits - bits.size).coerceAtMost(4)
        appendBits(0, terminator)
        while (bits.size % 8 != 0) {
            bits.add(0)
        }

        val result = IntArray(spec.totalDataCodewords)
        var idx = 0
        var bIdx = 0
        while (bIdx < bits.size && idx < result.size) {
            var v = 0
            for (k in 0 until 8) {
                v = (v shl 1) or bits[bIdx + k]
            }
            result[idx++] = v
            bIdx += 8
        }

        var padToggle = true
        while (idx < result.size) {
            result[idx++] = if (padToggle) 0xEC else 0x11
            padToggle = !padToggle
        }
        return result
    }

    private fun interleaveWithEcc(data: IntArray, spec: Spec): IntArray {
        val dataBlocks = ArrayList<IntArray>()
        val eccBlocks = ArrayList<IntArray>()
        var offset = 0
        for (i in 0 until spec.blocks1) {
            val block = data.copyOfRange(offset, offset + spec.data1)
            offset += spec.data1
            dataBlocks.add(block)
            eccBlocks.add(computeReedSolomon(block, spec.ecPerBlock))
        }
        for (i in 0 until spec.blocks2) {
            val block = data.copyOfRange(offset, offset + spec.data2)
            offset += spec.data2
            dataBlocks.add(block)
            eccBlocks.add(computeReedSolomon(block, spec.ecPerBlock))
        }

        val out = ArrayList<Int>(spec.totalCodewords)
        val maxDataLen = maxOf(spec.data1, spec.data2)
        for (i in 0 until maxDataLen) {
            for (block in dataBlocks) {
                if (i < block.size) out.add(block[i])
            }
        }
        for (i in 0 until spec.ecPerBlock) {
            for (ecc in eccBlocks) {
                out.add(ecc[i])
            }
        }
        return out.toIntArray()
    }

    private fun computeReedSolomon(data: IntArray, ecCount: Int): IntArray {
        var gen = intArrayOf(1)
        for (i in 0 until ecCount) {
            gen = polyMultiply(gen, intArrayOf(1, GF_EXP[i]))
        }
        val rem = IntArray(ecCount)
        for (b in data) {
            val factor = b xor rem[0]
            System.arraycopy(rem, 1, rem, 0, ecCount - 1)
            rem[ecCount - 1] = 0
            if (factor != 0) {
                for (j in 0 until ecCount) {
                    rem[j] = rem[j] xor gfMul(gen[j + 1], factor)
                }
            }
        }
        return rem
    }

    private fun polyMultiply(a: IntArray, b: IntArray): IntArray {
        val res = IntArray(a.size + b.size - 1)
        for (i in a.indices) {
            for (j in b.indices) {
                res[i + j] = res[i + j] xor gfMul(a[i], b[j])
            }
        }
        return res
    }

    private fun gfMul(x: Int, y: Int): Int {
        if (x == 0 || y == 0) return 0
        return GF_EXP[GF_LOG[x] + GF_LOG[y]]
    }

    private fun placeFunctionPatterns(
        modules: Array<BooleanArray>,
        isFunction: Array<BooleanArray>,
        version: Int,
        size: Int
    ) {
        fun drawFinder(top: Int, left: Int) {
            for (dy in -1..7) {
                for (dx in -1..7) {
                    val r = top + dy
                    val c = left + dx
                    if (r !in 0 until size || c !in 0 until size) continue
                    val dist = maxOf(kotlin.math.abs(dy - 3), kotlin.math.abs(dx - 3))
                    val dark = dist != 2 && dist != 4
                    modules[r][c] = dark
                    isFunction[r][c] = true
                }
            }
        }
        drawFinder(0, 0)
        drawFinder(0, size - 7)
        drawFinder(size - 7, 0)

        // Timing patterns
        for (i in 8 until size - 8) {
            val dark = (i % 2 == 0)
            if (!isFunction[6][i]) {
                modules[6][i] = dark
                isFunction[6][i] = true
            }
            if (!isFunction[i][6]) {
                modules[i][6] = dark
                isFunction[i][6] = true
            }
        }

        // Alignment patterns
        val align = ALIGNMENT_POSITIONS[version] ?: intArrayOf()
        for (r in align) {
            for (c in align) {
                if (isFunction[r][c]) continue
                for (dy in -2..2) {
                    for (dx in -2..2) {
                        val dist = maxOf(kotlin.math.abs(dy), kotlin.math.abs(dx))
                        modules[r + dy][c + dx] = (dist != 1)
                        isFunction[r + dy][c + dx] = true
                    }
                }
            }
        }

        // Reserve format info areas & dark module
        for (i in 0..8) {
            if (i < size) {
                isFunction[8][i] = true
                isFunction[i][8] = true
            }
        }
        for (i in 0..7) {
            isFunction[8][size - 1 - i] = true
            isFunction[size - 1 - i][8] = true
        }
        modules[size - 8][8] = true
        isFunction[size - 8][8] = true

        // Reserve version info for version >= 7
        if (version >= 7) {
            val rem = computeVersionInfoBits(version)
            for (i in 0 until 18) {
                val bit = ((rem ushr i) and 1) != 0
                val r = i / 3
                val c = size - 11 + (i % 3)
                modules[r][c] = bit
                isFunction[r][c] = true
                modules[c][r] = bit
                isFunction[c][r] = true
            }
        }
    }

    private fun computeVersionInfoBits(version: Int): Int {
        var rem = version
        for (i in 0 until 12) {
            rem = (rem shl 1) xor ((rem ushr 11) * 0x1F25)
        }
        return (version shl 12) or rem
    }

    private fun placeDataBits(
        modules: Array<BooleanArray>,
        isFunction: Array<BooleanArray>,
        codewords: IntArray,
        size: Int
    ) {
        var bitIdx = 0
        val totalBits = codewords.size * 8
        var right = size - 1
        while (right >= 1) {
            if (right == 6) right = 5
            for (vert in 0 until size) {
                val upward = ((right + 1) and 2) == 0
                val r = if (upward) size - 1 - vert else vert
                for (dx in 0..1) {
                    val c = right - dx
                    if (!isFunction[r][c]) {
                        val bit = if (bitIdx < totalBits) {
                            ((codewords[bitIdx ushr 3] ushr (7 - (bitIdx and 7))) and 1) != 0
                        } else {
                            false
                        }
                        modules[r][c] = bit
                        bitIdx++
                    }
                }
            }
            right -= 2
        }
    }

    private fun applyMask(
        modules: Array<BooleanArray>,
        isFunction: Array<BooleanArray>,
        mask: Int,
        size: Int
    ) {
        for (r in 0 until size) {
            for (c in 0 until size) {
                if (isFunction[r][c]) continue
                val invert = when (mask) {
                    0 -> (r + c) % 2 == 0
                    1 -> r % 2 == 0
                    2 -> c % 3 == 0
                    3 -> (r + c) % 3 == 0
                    4 -> (r / 2 + c / 3) % 2 == 0
                    5 -> (r * c) % 2 + (r * c) % 3 == 0
                    6 -> ((r * c) % 2 + (r * c) % 3) % 2 == 0
                    7 -> ((r + c) % 2 + (r * c) % 3) % 2 == 0
                    else -> false
                }
                if (invert) modules[r][c] = !modules[r][c]
            }
        }
    }

    private fun placeFormatInfo(modules: Array<BooleanArray>, mask: Int, size: Int) {
        // Error correction level M = 00
        val data = (0b00 shl 3) or mask
        var rem = data
        for (i in 0 until 10) {
            rem = (rem shl 1) xor ((rem ushr 9) * 0x537)
        }
        val bits = ((data shl 10) or rem) xor 0x5412

        for (i in 0..5) {
            modules[8][i] = ((bits ushr i) and 1) != 0
        }
        modules[8][7] = ((bits ushr 6) and 1) != 0
        modules[8][8] = ((bits ushr 7) and 1) != 0
        modules[7][8] = ((bits ushr 8) and 1) != 0
        for (i in 9 until 15) {
            modules[14 - i][8] = ((bits ushr i) and 1) != 0
        }

        for (i in 0..7) {
            modules[size - 1 - i][8] = ((bits ushr i) and 1) != 0
        }
        for (i in 8 until 15) {
            modules[8][size - 15 + i] = ((bits ushr i) and 1) != 0
        }
        modules[size - 8][8] = true
    }

    private fun computePenalty(modules: Array<BooleanArray>, size: Int): Int {
        var penalty = 0
        // Rule 1: 5+ consecutive same-color modules in row/col
        for (r in 0 until size) {
            var runLen = 1
            for (c in 1 until size) {
                if (modules[r][c] == modules[r][c - 1]) {
                    runLen++
                    if (runLen == 5) penalty += 3
                    else if (runLen > 5) penalty += 1
                } else {
                    runLen = 1
                }
            }
        }
        for (c in 0 until size) {
            var runLen = 1
            for (r in 1 until size) {
                if (modules[r][c] == modules[r - 1][c]) {
                    runLen++
                    if (runLen == 5) penalty += 3
                    else if (runLen > 5) penalty += 1
                } else {
                    runLen = 1
                }
            }
        }
        // Rule 2: 2x2 blocks
        for (r in 0 until size - 1) {
            for (c in 0 until size - 1) {
                val color = modules[r][c]
                if (color == modules[r][c + 1] &&
                    color == modules[r + 1][c] &&
                    color == modules[r + 1][c + 1]
                ) {
                    penalty += 3
                }
            }
        }
        return penalty
    }
}

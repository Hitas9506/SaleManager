package com.example.salemanager.domain

/**
 * Generates EMVCo-compliant VietQR (NAPAS) payloads and renders QR Code matrices
 * completely offline in pure Kotlin without external dependencies.
 */
object VietQr {

    fun buildPayload(
        bankBin: String,
        accountNumber: String,
        amount: Long,
        note: String = "Thanh toan Sale Manager",
    ): String {
        val bin = bankBin.filter(Char::isDigit).take(6)
        val acct = accountNumber.trim().replace(" ", "")
        require(bin.length == 6) { "Mã BIN ngân hàng phải gồm 6 chữ số" }
        require(acct.isNotEmpty()) { "Số tài khoản không được trống" }

        val beneficiary = tlv("00", bin) + tlv("01", acct)
        val merchantAccount = tlv("00", "A000000727") + tlv("01", beneficiary) + tlv("02", "QRIBFTTA")

        val sb = StringBuilder()
        sb.append(tlv("00", "01")) // Payload Format Indicator
        sb.append(tlv("01", if (amount > 0L) "12" else "11")) // Dynamic vs Static QR
        sb.append(tlv("38", merchantAccount)) // NAPAS VietQR
        sb.append(tlv("53", "704")) // VND
        if (amount > 0L) {
            sb.append(tlv("54", amount.toString()))
        }
        sb.append(tlv("58", "VN"))
        val cleanNote = sanitizeNote(note)
        if (cleanNote.isNotEmpty()) {
            sb.append(tlv("62", tlv("08", cleanNote)))
        }
        sb.append("6304")
        val crc = crc16CcittFalse(sb.toString().toByteArray(Charsets.US_ASCII))
        sb.append(crc.toString(16).uppercase().padStart(4, '0'))
        return sb.toString()
    }

    internal fun crc16CcittFalse(bytes: ByteArray): Int {
        var crc = 0xFFFF
        for (b in bytes) {
            crc = crc xor ((b.toInt() and 0xFF) shl 8)
            repeat(8) {
                crc = if ((crc and 0x8000) != 0) {
                    ((crc shl 1) xor 0x1021) and 0xFFFF
                } else {
                    (crc shl 1) and 0xFFFF
                }
            }
        }
        return crc and 0xFFFF
    }

    private fun tlv(tag: String, value: String): String =
        tag + value.length.toString().padStart(2, '0') + value

    private fun sanitizeNote(raw: String): String {
        val folded = TextFold.fold(raw)
        val filtered = buildString {
            for (ch in folded) {
                if (ch in 'a'..'z' || ch in '0'..'9' || ch == ' ') append(ch)
            }
        }.trim().replace(Regex("\\s+"), " ")
        return filtered.take(25)
    }
}

/**
 * Pure-Kotlin ISO/IEC 18004 QR Code encoder (Byte mode, Error Correction Level L, Versions 1..10).
 */
object QrCodeEncoder {

    private data class VersionSpec(
        val version: Int,
        val totalDataCodewords: Int,
        val ecPerBlock: Int,
        val group1Blocks: Int,
        val group1Data: Int,
        val group2Blocks: Int = 0,
        val group2Data: Int = 0,
        val alignments: IntArray = intArrayOf(),
    )

    // ISO/IEC 18004 Table 9 for EC Level L (Versions 1..10)
    private val SPECS = listOf(
        VersionSpec(1, 19, 7, 1, 19, alignments = intArrayOf()),
        VersionSpec(2, 34, 10, 1, 34, alignments = intArrayOf(6, 18)),
        VersionSpec(3, 55, 15, 1, 55, alignments = intArrayOf(6, 22)),
        VersionSpec(4, 80, 20, 1, 80, alignments = intArrayOf(6, 26)),
        VersionSpec(5, 108, 26, 1, 108, alignments = intArrayOf(6, 30)),
        VersionSpec(6, 136, 18, 2, 68, alignments = intArrayOf(6, 34)),
        VersionSpec(7, 156, 20, 2, 78, alignments = intArrayOf(6, 22, 38)),
        VersionSpec(8, 194, 24, 2, 97, alignments = intArrayOf(6, 24, 42)),
        VersionSpec(9, 232, 30, 2, 116, alignments = intArrayOf(6, 26, 46)),
        VersionSpec(10, 274, 18, 2, 68, 2, 69, alignments = intArrayOf(6, 28, 50)),
    )

    fun encode(text: String): Array<BooleanArray> {
        val dataBytes = text.toByteArray(Charsets.UTF_8)
        val spec = SPECS.firstOrNull { s ->
            val countBits = if (s.version <= 9) 8 else 16
            val neededBits = 4 + countBits + dataBytes.size * 8
            neededBits <= s.totalDataCodewords * 8
        } ?: error("QR payload quá dài (${dataBytes.size} bytes)")

        val dataCodewords = encodeDataCodewords(dataBytes, spec)
        val allCodewords = interleaveWithEc(dataCodewords, spec)
        val size = spec.version * 4 + 17

        val modules = Array(size) { BooleanArray(size) }
        val isFunction = Array(size) { BooleanArray(size) }

        drawFunctionPatterns(modules, isFunction, spec)
        placeDataBits(modules, isFunction, allCodewords)

        // Apply Mask 0: (r + c) % 2 == 0
        val mask = 0
        for (r in 0 until size) {
            for (c in 0 until size) {
                if (!isFunction[r][c] && ((r + c) % 2 == 0)) {
                    modules[r][c] = !modules[r][c]
                }
            }
        }
        drawFormatBits(modules, ecLevelBits = 0b01, mask = mask)
        if (spec.version >= 7) {
            drawVersionBits(modules, spec.version)
        }
        return modules
    }

    private fun encodeDataCodewords(bytes: ByteArray, spec: VersionSpec): ByteArray {
        val bits = mutableListOf<Int>()
        fun appendBits(value: Int, count: Int) {
            for (i in count - 1 downTo 0) {
                bits.add((value ushr i) and 1)
            }
        }
        // Mode indicator: Byte = 0100
        appendBits(0b0100, 4)
        // Character count indicator
        val countBits = if (spec.version <= 9) 8 else 16
        appendBits(bytes.size, countBits)
        // Payload bytes
        for (b in bytes) {
            appendBits(b.toInt() and 0xFF, 8)
        }
        val capacityBits = spec.totalDataCodewords * 8
        // Terminator up to 4 zeros
        val terminator = minOf(4, capacityBits - bits.size)
        repeat(terminator) { bits.add(0) }
        // Pad to byte boundary
        while (bits.size % 8 != 0) bits.add(0)

        val out = ByteArray(spec.totalDataCodewords)
        var byteIdx = 0
        var i = 0
        while (i < bits.size) {
            var v = 0
            for (k in 0 until 8) {
                v = (v shl 1) or bits[i + k]
            }
            out[byteIdx++] = v.toByte()
            i += 8
        }
        val padBytes = intArrayOf(0xEC, 0x11)
        var p = 0
        while (byteIdx < out.size) {
            out[byteIdx++] = padBytes[p % 2].toByte()
            p++
        }
        return out
    }

    private fun interleaveWithEc(data: ByteArray, spec: VersionSpec): ByteArray {
        val dataBlocks = mutableListOf<ByteArray>()
        val ecBlocks = mutableListOf<ByteArray>()
        val gen = rsGeneratorPoly(spec.ecPerBlock)
        var offset = 0

        repeat(spec.group1Blocks) {
            val block = data.copyOfRange(offset, offset + spec.group1Data)
            offset += spec.group1Data
            dataBlocks.add(block)
            ecBlocks.add(rsComputeRemainder(block, gen))
        }
        repeat(spec.group2Blocks) {
            val block = data.copyOfRange(offset, offset + spec.group2Data)
            offset += spec.group2Data
            dataBlocks.add(block)
            ecBlocks.add(rsComputeRemainder(block, gen))
        }

        val result = ArrayList<Byte>(data.size + (spec.group1Blocks + spec.group2Blocks) * spec.ecPerBlock)
        val maxDataLen = dataBlocks.maxOf { it.size }
        for (i in 0 until maxDataLen) {
            for (b in dataBlocks) {
                if (i < b.size) result.add(b[i])
            }
        }
        for (i in 0 until spec.ecPerBlock) {
            for (ec in ecBlocks) {
                result.add(ec[i])
            }
        }
        return result.toByteArray()
    }

    private fun gfMultiply(x: Int, y: Int): Int {
        var z = 0
        for (i in 7 downTo 0) {
            z = (z shl 1) xor ((z ushr 7) * 0x11D)
            z = z xor (((y ushr i) and 1) * x)
        }
        return z
    }

    private fun rsGeneratorPoly(degree: Int): ByteArray {
        val result = ByteArray(degree)
        result[degree - 1] = 1
        var root = 1
        for (i in 0 until degree) {
            for (j in 0 until degree) {
                result[j] = gfMultiply(result[j].toInt() and 0xFF, root).toByte()
                if (j + 1 < degree) {
                    result[j] = (result[j].toInt() xor (result[j + 1].toInt() and 0xFF)).toByte()
                }
            }
            root = gfMultiply(root, 0x02)
        }
        return result
    }

    private fun rsComputeRemainder(data: ByteArray, gen: ByteArray): ByteArray {
        val rem = ByteArray(gen.size)
        for (b in data) {
            val factor = (b.toInt() xor rem[0].toInt()) and 0xFF
            System.arraycopy(rem, 1, rem, 0, rem.size - 1)
            rem[rem.size - 1] = 0
            for (i in rem.indices) {
                rem[i] = (rem[i].toInt() xor gfMultiply(gen[i].toInt() and 0xFF, factor)).toByte()
            }
        }
        return rem
    }

    private fun drawFunctionPatterns(
        modules: Array<BooleanArray>,
        isFunction: Array<BooleanArray>,
        spec: VersionSpec,
    ) {
        val size = modules.size
        fun setFunc(r: Int, c: Int, dark: Boolean) {
            if (r in 0 until size && c in 0 until size) {
                modules[r][c] = dark
                isFunction[r][c] = true
            }
        }

        // Timing patterns
        for (i in 0 until size) {
            setFunc(6, i, i % 2 == 0)
            setFunc(i, 6, i % 2 == 0)
        }

        // Finder patterns + 1-module white separators
        fun drawFinder(centerR: Int, centerC: Int) {
            for (dr in -4..4) {
                for (dc in -4..4) {
                    val dist = maxOf(kotlin.math.abs(dr), kotlin.math.abs(dc))
                    val dark = dist != 2 && dist != 4
                    setFunc(centerR + dr, centerC + dc, dark)
                }
            }
        }
        drawFinder(3, 3)
        drawFinder(3, size - 4)
        drawFinder(size - 4, 3)

        // Alignment patterns
        val coords = spec.alignments
        for (i in coords.indices) {
            for (j in coords.indices) {
                val r = coords[i]
                val c = coords[j]
                // Skip corners occupied by finder patterns
                if ((i == 0 && j == 0) ||
                    (i == 0 && j == coords.lastIndex) ||
                    (i == coords.lastIndex && j == 0)
                ) {
                    continue
                }
                for (dr in -2..2) {
                    for (dc in -2..2) {
                        val dist = maxOf(kotlin.math.abs(dr), kotlin.math.abs(dc))
                        setFunc(r + dr, c + dc, dist != 1)
                    }
                }
            }
        }

        // Reserve format info strips (actual bits written after masking)
        for (i in 0..8) {
            if (i != 6) {
                setFunc(8, i, false)
                setFunc(i, 8, false)
            }
        }
        for (i in 0..7) {
            setFunc(8, size - 1 - i, false)
            setFunc(size - 1 - i, 8, false)
        }
        // Dark module
        setFunc(size - 8, 8, true)

        // Reserve version info strips for V7+
        if (spec.version >= 7) {
            for (i in 0 until 6) {
                for (j in 0 until 3) {
                    setFunc(i, size - 11 + j, false)
                    setFunc(size - 11 + j, i, false)
                }
            }
        }
    }

    private fun placeDataBits(
        modules: Array<BooleanArray>,
        isFunction: Array<BooleanArray>,
        codewords: ByteArray,
    ) {
        val size = modules.size
        var bitIndex = 0
        val totalBits = codewords.size * 8
        var right = size - 1
        var upward = true

        while (right >= 1) {
            if (right == 6) right-- // Skip vertical timing column
            for (vert in 0 until size) {
                val r = if (upward) size - 1 - vert else vert
                for (j in 0..1) {
                    val c = right - j
                    if (!isFunction[r][c]) {
                        val dark = if (bitIndex < totalBits) {
                            val b = codewords[bitIndex / 8].toInt() and 0xFF
                            ((b ushr (7 - (bitIndex % 8))) and 1) != 0
                        } else {
                            false
                        }
                        modules[r][c] = dark
                        bitIndex++
                    }
                }
            }
            upward = !upward
            right -= 2
        }
    }

    private fun drawFormatBits(modules: Array<BooleanArray>, ecLevelBits: Int, mask: Int) {
        val size = modules.size
        val data = (ecLevelBits shl 3) or mask
        var rem = data
        repeat(10) {
            rem = (rem shl 1) xor ((rem ushr 9) * 0x537)
        }
        val bits = ((data shl 10) or rem) xor 0x5412

        fun bit(i: Int): Boolean = ((bits ushr i) and 1) != 0

        // Copy 1: around top-left finder
        for (i in 0..5) modules[i][8] = bit(i)
        modules[7][8] = bit(6)
        modules[8][8] = bit(7)
        modules[8][7] = bit(8)
        for (i in 9..14) modules[8][14 - i] = bit(i)

        // Copy 2: bottom-left & top-right
        for (i in 0..7) modules[8][size - 1 - i] = bit(i)
        for (i in 8..14) modules[size - 15 + i][8] = bit(i)
        modules[size - 8][8] = true
    }

    private fun drawVersionBits(modules: Array<BooleanArray>, version: Int) {
        val size = modules.size
        var rem = version
        repeat(12) {
            rem = (rem shl 1) xor ((rem ushr 11) * 0x1F25)
        }
        val bits = (version shl 12) or rem
        for (i in 0 until 18) {
            val dark = ((bits ushr i) and 1) != 0
            val a = size - 11 + (i % 3)
            val b = i / 3
            modules[a][b] = dark
            modules[b][a] = dark
        }
    }
}

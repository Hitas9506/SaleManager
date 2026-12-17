package com.example.salemanager.data.excel

import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory
import java.io.ByteArrayInputStream
import java.io.InputStream
import java.math.BigDecimal
import java.util.zip.ZipInputStream

object XlsxReader {
    fun read(input: InputStream): List<List<String>> {
        var sharedXml: ByteArray? = null
        var sheetXml: ByteArray? = null

        ZipInputStream(input).use { zip ->
            while (true) {
                val entry = zip.nextEntry ?: break
                when (entry.name) {
                    "xl/sharedStrings.xml" -> sharedXml = zip.readBytes()
                    "xl/worksheets/sheet1.xml" -> sheetXml = zip.readBytes()
                }
                zip.closeEntry()
            }
        }

        val sheetBytes = sheetXml ?: return emptyList()
        val shared = sharedXml?.let(::parseSharedStrings) ?: emptyList()
        return parseSheet(sheetBytes, shared)
    }

    private fun newParser(bytes: ByteArray): XmlPullParser =
        XmlPullParserFactory.newInstance().apply { isNamespaceAware = false }.newPullParser().apply {
            setInput(ByteArrayInputStream(bytes), "UTF-8")
        }

    private fun parseSharedStrings(bytes: ByteArray): List<String> {
        val parser = newParser(bytes)
        val result = mutableListOf<String>()
        var inSi = false
        val current = StringBuilder()

        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            when (event) {
                XmlPullParser.START_TAG -> when (parser.name) {
                    "si" -> {
                        inSi = true
                        current.clear()
                    }
                    "t" -> if (inSi) current.append(parser.nextText())
                }
                XmlPullParser.END_TAG -> if (parser.name == "si" && inSi) {
                    result += current.toString()
                    inSi = false
                }
            }
            event = parser.next()
        }
        return result
    }

    private fun parseSheet(bytes: ByteArray, shared: List<String>): List<List<String>> {
        val parser = newParser(bytes)
        val rows = mutableListOf<List<String>>()
        var currentRowIdx = 0
        var rowCells = sortedMapOf<Int, String>()
        var cellCol = -1
        var cellType = ""
        var inInline = false
        var cellVal = ""

        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            when (event) {
                XmlPullParser.START_TAG -> when (parser.name) {
                    "row" -> {
                        val rAttr = parser.getAttributeValue(null, "r")?.toIntOrNull()
                        val targetIdx = rAttr ?: (currentRowIdx + 1)
                        while (rows.size < targetIdx - 1) {
                            rows.add(emptyList())
                        }
                        currentRowIdx = targetIdx
                        rowCells = sortedMapOf()
                    }
                    "c" -> {
                        val ref = parser.getAttributeValue(null, "r").orEmpty()
                        cellCol = colIndexFromRef(ref).let { if (it >= 0) it else (rowCells.lastKeyOrNull()?.plus(1) ?: 0) }
                        cellType = parser.getAttributeValue(null, "t").orEmpty()
                        cellVal = ""
                    }
                    "is" -> inInline = true
                    "t" -> if (inInline) cellVal += parser.nextText()
                    "v" -> cellVal = parser.nextText()
                }
                XmlPullParser.END_TAG -> when (parser.name) {
                    "is" -> inInline = false
                    "c" -> if (cellCol >= 0) {
                        val resolved = when (cellType) {
                            "s" -> cellVal.toIntOrNull()?.let { shared.getOrNull(it) }.orEmpty()
                            "inlineStr", "str", "b", "e" -> cellVal
                            else -> formatNumeric(cellVal)
                        }
                        if (resolved.isNotEmpty()) {
                            rowCells[cellCol] = resolved
                        }
                        cellCol = -1
                    }
                    "row" -> {
                        val maxCol = rowCells.lastKeyOrNull() ?: -1
                        val list = if (maxCol < 0) {
                            emptyList()
                        } else {
                            List(maxCol + 1) { idx -> rowCells[idx].orEmpty() }
                        }
                        rows.add(list)
                    }
                }
            }
            event = parser.next()
        }
        return rows
    }

    private fun java.util.SortedMap<Int, String>.lastKeyOrNull(): Int? =
        if (isEmpty()) null else lastKey()

    private fun colIndexFromRef(ref: String): Int {
        var col = 0
        var seen = false
        for (ch in ref) {
            if (ch in 'A'..'Z') {
                col = col * 26 + (ch - 'A' + 1)
                seen = true
            } else if (ch in 'a'..'z') {
                col = col * 26 + (ch - 'a' + 1)
                seen = true
            } else {
                break
            }
        }
        return if (seen) col - 1 else -1
    }

    private fun formatNumeric(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return ""
        return try {
            val bd = BigDecimal(trimmed).stripTrailingZeros()
            if (bd.compareTo(BigDecimal.ZERO) == 0) "0" else bd.toPlainString()
        } catch (_: NumberFormatException) {
            trimmed
        }
    }
}

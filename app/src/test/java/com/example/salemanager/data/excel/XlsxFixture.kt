package com.example.salemanager.data.excel

import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

object XlsxFixture {
    fun build(rows: List<List<Any?>>): ByteArray {
        val strings = mutableListOf<String>()
        val stringIdx = linkedMapOf<String, Int>()
        fun intern(s: String): Int = stringIdx.getOrPut(s) {
            strings.add(s)
            strings.lastIndex
        }

        val sheetXml = buildString {
            append("""<?xml version="1.0" encoding="UTF-8"?><worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main"><sheetData>""")
            rows.forEachIndexed { rIdx, row ->
                val rNum = rIdx + 1
                append("""<row r="$rNum">""")
                row.forEachIndexed { cIdx, v ->
                    if (v != null) {
                        val ref = "${colLetter(cIdx)}$rNum"
                        when (v) {
                            is Number -> append("""<c r="$ref"><v>$v</v></c>""")
                            else -> append("""<c r="$ref" t="s"><v>${intern(v.toString())}</v></c>""")
                        }
                    }
                }
                append("</row>")
            }
            append("</sheetData></worksheet>")
        }

        val sharedXml = buildString {
            append("""<?xml version="1.0" encoding="UTF-8"?><sst xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">""")
            for (s in strings) {
                append("<si><t>${escapeXml(s)}</t></si>")
            }
            append("</sst>")
        }

        return zip(sharedXml, sheetXml)
    }

    fun buildRaw(cells: List<Pair<String, String>>): ByteArray {
        val sheetXml = buildString {
            append("""<?xml version="1.0" encoding="UTF-8"?><worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main"><sheetData><row r="1">""")
            for ((ref, rawVal) in cells) {
                append("""<c r="$ref"><v>$rawVal</v></c>""")
            }
            append("</row></sheetData></worksheet>")
        }
        return zip("""<?xml version="1.0" encoding="UTF-8"?><sst xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main"/>""", sheetXml)
    }

    private fun zip(sharedXml: String, sheetXml: String): ByteArray {
        val out = ByteArrayOutputStream()
        ZipOutputStream(out).use { z ->
            z.putNextEntry(ZipEntry("xl/sharedStrings.xml"))
            z.write(sharedXml.toByteArray(Charsets.UTF_8))
            z.closeEntry()
            z.putNextEntry(ZipEntry("xl/worksheets/sheet1.xml"))
            z.write(sheetXml.toByteArray(Charsets.UTF_8))
            z.closeEntry()
        }
        return out.toByteArray()
    }

    private fun colLetter(index: Int): String {
        var n = index
        return buildString {
            do {
                append(('A' + (n % 26)))
                n = n / 26 - 1
            } while (n >= 0)
        }.reversed()
    }

    private fun escapeXml(s: String): String =
        s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
}

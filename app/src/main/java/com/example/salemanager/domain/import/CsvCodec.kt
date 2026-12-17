package com.example.salemanager.domain.import

class CsvFormatException(message: String) : IllegalArgumentException(message)

/**
 * RFC-4180 CSV parser & writer ported from tdtstudentflow with UTF-8 BOM support
 * and natural Vietnamese parse errors.
 */
object CsvCodec {
    const val UTF8_BOM: Char = '\uFEFF'

    fun parse(source: String?): List<List<String>> {
        var input = source.orEmpty()
        if (input.isNotEmpty() && input[0] == UTF8_BOM) {
            input = input.substring(1)
        }
        val rows = mutableListOf<List<String>>()
        var row = mutableListOf<String>()
        val field = StringBuilder()
        var quoted = false
        var quoteClosed = false
        var fieldStarted = false
        var line = 1

        var index = 0
        while (index < input.length) {
            val ch = input[index]
            if (quoted) {
                if (ch == '"') {
                    if (index + 1 < input.length && input[index + 1] == '"') {
                        field.append('"')
                        index++
                    } else {
                        quoted = false
                        quoteClosed = true
                    }
                } else {
                    field.append(ch)
                    if (ch == '\n') line++
                }
                index++
                continue
            }

            if (quoteClosed && ch != ',' && ch != '\r' && ch != '\n') {
                throw CsvFormatException("Ký tự xuất hiện sau dấu ngoặc kép đóng tại dòng $line")
            }

            when (ch) {
                '"' -> {
                    if (fieldStarted || field.isNotEmpty()) {
                        throw CsvFormatException("Dấu ngoặc kép không hợp lệ tại dòng $line")
                    }
                    quoted = true
                    fieldStarted = true
                }
                ',' -> {
                    row.add(field.toString())
                    field.setLength(0)
                    fieldStarted = false
                    quoteClosed = false
                }
                '\r', '\n' -> {
                    row.add(field.toString())
                    addIfNotBlank(rows, row)
                    row = mutableListOf()
                    field.setLength(0)
                    fieldStarted = false
                    quoteClosed = false
                    if (ch == '\r' && index + 1 < input.length && input[index + 1] == '\n') {
                        index++
                    }
                    line++
                }
                else -> {
                    field.append(ch)
                    fieldStarted = true
                }
            }
            index++
        }

        if (quoted) {
            throw CsvFormatException("Trường có dấu ngoặc kép chưa đóng ở cuối file")
        }
        if (fieldStarted || field.isNotEmpty() || row.isNotEmpty()) {
            row.add(field.toString())
            addIfNotBlank(rows, row)
        }
        return rows
    }

    fun write(rows: List<List<String>>, includeBom: Boolean = true): String {
        val out = StringBuilder()
        if (includeBom) out.append(UTF8_BOM)
        rows.forEachIndexed { rowIdx, row ->
            if (rowIdx > 0) out.append("\r\n")
            row.forEachIndexed { fieldIdx, cell ->
                if (fieldIdx > 0) out.append(',')
                out.append(escape(cell))
            }
        }
        return out.toString()
    }

    private fun escape(raw: String): String {
        val mustQuote = raw.indexOf(',') >= 0 ||
            raw.indexOf('"') >= 0 ||
            raw.indexOf('\r') >= 0 ||
            raw.indexOf('\n') >= 0
        if (!mustQuote) return raw
        return "\"" + raw.replace("\"", "\"\"") + "\""
    }

    private fun addIfNotBlank(rows: MutableList<List<String>>, row: List<String>) {
        if (row.any { it.trim().isNotEmpty() }) {
            rows.add(row.toList())
        }
    }
}

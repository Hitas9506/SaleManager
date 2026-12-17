package com.example.salemanager.domain

import java.text.Normalizer

object TextFold {
    fun fold(s: String): String {
        if (s.isEmpty()) return ""
        var hasNonAscii = false
        for (i in 0 until s.length) {
            if (s[i].code >= 128) {
                hasNonAscii = true
                break
            }
        }
        val source = if (hasNonAscii) Normalizer.normalize(s, Normalizer.Form.NFD) else s
        val sb = StringBuilder(source.length)
        var pendingSpace = false
        for (i in 0 until source.length) {
            val ch = source[i]
            if (hasNonAscii && Character.getType(ch) == Character.NON_SPACING_MARK.toInt()) continue
            if (ch.isWhitespace()) {
                if (sb.isNotEmpty()) pendingSpace = true
                continue
            }
            if (pendingSpace) {
                sb.append(' ')
                pendingSpace = false
            }
            val mapped = when {
                ch == 'đ' || ch == 'Đ' -> 'd'
                ch in 'A'..'Z' -> (ch.code + 32).toChar()
                ch.code < 128 -> ch
                else -> ch.lowercaseChar()
            }
            sb.append(mapped)
        }
        return sb.toString()
    }
}

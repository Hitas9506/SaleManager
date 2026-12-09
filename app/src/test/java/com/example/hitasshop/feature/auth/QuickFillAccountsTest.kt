package com.example.hitasshop.feature.auth

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class QuickFillAccountsTest {
    @Test
    fun `blank email or password offers nothing`() {
        assertTrue(QuickFillAccounts.from("", "x").isEmpty())
        assertTrue(QuickFillAccounts.from("a@b.c", "").isEmpty())
    }

    @Test
    fun `both values offer family quick login account`() {
        assertEquals(
            listOf(QuickFill("Gia đình", "a@b.c", "x")),
            QuickFillAccounts.from(" a@b.c ", "x"),
        )
    }

    @Test
    fun `resolve prefers saved device credentials and falls back to build config`() {
        assertEquals(
            QuickFill("Gia đình", "saved@home.vn", "pass1"),
            QuickFillAccounts.resolve("saved@home.vn", "pass1", "build@home.vn", "pass2"),
        )
        assertEquals(
            QuickFill("Gia đình", "build@home.vn", "pass2"),
            QuickFillAccounts.resolve("", "", "build@home.vn", "pass2"),
        )
        assertNull(QuickFillAccounts.resolve("", "", "", ""))
    }
}

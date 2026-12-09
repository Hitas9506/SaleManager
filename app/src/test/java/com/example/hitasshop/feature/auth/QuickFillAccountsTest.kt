package com.example.hitasshop.feature.auth

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class QuickFillAccountsTest {
    @Test fun `release build never offers quick fill`() {
        assertTrue(QuickFillAccounts.from(false, "a@b.c", "x").isEmpty())
    }

    @Test fun `debug with blank values offers nothing`() {
        assertTrue(QuickFillAccounts.from(true, "", "x").isEmpty())
        assertTrue(QuickFillAccounts.from(true, "a@b.c", "").isEmpty())
    }

    @Test fun `debug with both values offers one account`() {
        assertEquals(
            listOf(QuickFill("Demo", "a@b.c", "x")),
            QuickFillAccounts.from(true, "a@b.c", "x"),
        )
    }
}

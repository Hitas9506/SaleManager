package com.example.salemanager.core

import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Test

class StorePathsRulesTest {
    @Test fun `every store collection has an explicit rule`() {
        val rules = File("../firestore.rules").readText()
        val p = StorePaths("x")
        listOf(p.products, p.customers, p.suppliers, p.sales, p.purchases, p.payments, p.movements, p.members)
            .map { it.substringAfterLast('/') }
            .forEach { assertTrue("Missing explicit rule for $it", rules.contains("match /$it/")) }
    }
}

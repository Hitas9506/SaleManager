package com.example.salemanager.data.firestore

import com.example.salemanager.data.firestore.Mappers.toDetailsMap
import com.example.salemanager.data.firestore.Mappers.toMap
import com.example.salemanager.domain.Fixtures
import org.junit.Assert.assertEquals
import org.junit.Test

class MappersTest {
    @Test
    fun `product mapper tolerates missing and unknown fields`() {
        val p = Mappers.toProduct("old", mapOf("name" to "Cũ", "legacy" to true))
        assertEquals("old", p.id)
        assertEquals("Cũ", p.name)
        assertEquals(0L, p.stockBase)
        assertEquals(emptyList<Any>(), p.units)
    }

    @Test
    fun `product roundtrip preserves fields and sets schemaVersion 1`() {
        val orig = Fixtures.wire().copy(aliases = listOf("dd 2.5"))
        val map = orig.toMap()
        assertEquals(1, map["schemaVersion"])
        assertEquals(orig, Mappers.toProduct(orig.id, map))
    }

    @Test
    fun `product without aliases field reads as empty list`() {
        val p = Mappers.toProduct("p1", mapOf("name" to "Cũ"))
        assertEquals(emptyList<String>(), p.aliases)
    }

    @Test
    fun `product toDetailsMap includes aliases so updateDetails persists them`() {
        val p = Fixtures.wire().copy(aliases = listOf("dd 2.5", "dây nguồn"))
        val details = p.toDetailsMap()
        assertEquals(listOf("dd 2.5", "dây nguồn"), details["aliases"])
    }
}

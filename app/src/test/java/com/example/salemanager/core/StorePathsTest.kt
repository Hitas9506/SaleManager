package com.example.salemanager.core

import com.example.salemanager.domain.model.UserProfile
import com.example.salemanager.domain.model.UserRole
import org.junit.Assert.assertEquals
import org.junit.Test

class StorePathsTest {
    @Test
    fun `paths live under the store`() {
        val p = StorePaths("family")
        assertEquals("stores/family/products", p.products)
        assertEquals("stores/family/members", p.members)
        assertEquals("stores/family/events", p.events)
    }

    @Test
    fun `dynamic StorePaths switches isolated collections when StoreSession switches user`() {
        val session = StoreSession()
        val paths = StorePaths { session.currentStoreId }

        session.update(UserProfile("u1", "a@shop.com", "A", "Shop A", "u1", role = UserRole.ADMIN))
        assertEquals("stores/u1/products", paths.products)
        assertEquals("stores/u1/sales", paths.sales)

        session.update(UserProfile("u2", "b@shop.com", "B", "Shop B", "u2", role = UserRole.MEMBER))
        assertEquals("stores/u2/products", paths.products)
        assertEquals("stores/u2/sales", paths.sales)
    }
}

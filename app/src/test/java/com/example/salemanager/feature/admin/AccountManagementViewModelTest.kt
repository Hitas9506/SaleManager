package com.example.salemanager.feature.admin

import com.example.salemanager.core.StoreSession
import com.example.salemanager.data.memory.InMemoryStore
import com.example.salemanager.domain.model.UserRole
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class AccountManagementViewModelTest {
    private val dispatcher = UnconfinedTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `admin creates, filters, locks, edits, and deletes members while protecting self`() = runTest {
        val store = InMemoryStore()
        val session = StoreSession()
        val admin = store.createOrClaimProfile("uid_admin", "admin@shop.com", "Quản trị", "Cửa hàng Tổng")
        session.update(admin)

        val vm = AccountManagementViewModel(store, session, dispatcher)
        assertEquals(1, vm.state.value.totalCount)

        val created = vm.createMember("mem@shop.com", "123456", "Anh Bình", "Cửa hàng Bình").getOrThrow()
        assertEquals(UserRole.MEMBER, created.role)
        assertEquals(2, vm.state.value.totalCount)
        assertEquals(2, vm.state.value.activeCount)

        // Cannot lock or delete Admin
        assertTrue(vm.toggleActive(admin).isFailure)
        assertTrue(vm.deleteUser(admin).isFailure)

        // Lock member
        assertTrue(vm.toggleActive(created).isSuccess)
        assertEquals(1, vm.state.value.lockedCount)
        assertFalse(store.getProfile(created.uid)!!.active)

        // Edit member info
        assertTrue(vm.updateUserInfo(created.uid, "Anh Bình Mới", "Cửa hàng Bình Pro").isSuccess)
        vm.setQuery("binh pro")
        assertEquals(1, vm.state.value.users.size)
        vm.setQuery("")

        // Delete member
        assertTrue(vm.deleteUser(created).isSuccess)
        assertEquals(1, vm.state.value.totalCount)

        // Admin creating member with Admin's storeKey shares Admin's storeId
        val sharedMember = vm.createMember(
            email = "staff@shop.com",
            password = "123456",
            displayName = "Nhân viên 1",
            storeName = "",
            joinStoreKey = admin.storeKey,
        ).getOrThrow()
        assertEquals(admin.storeId, sharedMember.storeId)
        assertEquals(admin.storeName, sharedMember.storeName)
        assertEquals(UserRole.MEMBER, sharedMember.role)
    }
}

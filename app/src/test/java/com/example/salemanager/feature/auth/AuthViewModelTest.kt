package com.example.salemanager.feature.auth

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
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class FakeAuthGateway(
    private val signInResult: Result<String> = Result.success("uid_1"),
    private val registerUidProvider: () -> String = { "uid_reg_${++regCounter}" },
    initialUid: String? = null,
    initialEmail: String? = null,
) : AuthGateway {
    var calls = 0
        private set
    private var signedInUid: String? = initialUid
    private var signedInEmail: String? = initialEmail

    override suspend fun signIn(email: String, password: String): Result<String> {
        calls++
        signInResult.onSuccess {
            signedInUid = it
            signedInEmail = email
        }
        return signInResult
    }

    override suspend fun register(email: String, password: String): Result<String> {
        calls++
        val uid = registerUidProvider()
        signedInUid = uid
        signedInEmail = email
        return Result.success(uid)
    }

    override suspend fun sendPasswordReset(email: String): Result<Unit> {
        calls++
        return Result.success(Unit)
    }

    override fun currentUid(): String? = signedInUid

    override fun currentEmail(): String? = signedInEmail

    override fun signOut() {
        signedInUid = null
        signedInEmail = null
    }

    companion object {
        private var regCounter = 0
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
class AuthViewModelTest {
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
    fun `blank email is rejected without calling the gateway`() = runTest {
        val gw = FakeAuthGateway()
        val vm = AuthViewModel(gw, InMemoryStore(), StoreSession(), InMemoryAuthSessionCache())
        vm.signIn("  ", "secret")
        assertTrue(vm.state.value is AuthState.Error)
        assertEquals(0, gw.calls)
    }

    @Test
    fun `first registered user claims ADMIN and subsequent users are MEMBER with isolated storeId`() = runTest {
        val store = InMemoryStore()
        val session = StoreSession()
        val cache = InMemoryAuthSessionCache()
        val vm1 = AuthViewModel(FakeAuthGateway(registerUidProvider = { "uid_admin" }), store, session, cache)
        vm1.register("admin@shop.com", "123456", "123456", "Chủ Admin", "Cửa hàng A")
        val adminState = vm1.state.value as AuthState.SignedIn
        assertEquals(UserRole.ADMIN, adminState.profile.role)
        assertEquals("uid_admin", adminState.profile.storeId)
        assertEquals("uid_admin", session.currentStoreId)

        vm1.signOut()
        assertNull(session.currentUser.value)
        assertEquals(AuthState.Idle, vm1.state.value)
        assertNull(cache.loadProfile("uid_admin"))

        val vm2 = AuthViewModel(FakeAuthGateway(registerUidProvider = { "uid_member" }), store, session, cache)
        vm2.register("member@shop.com", "123456", "123456", "Khách B", "Cửa hàng B")
        val memberState = vm2.state.value as AuthState.SignedIn
        assertEquals(UserRole.MEMBER, memberState.profile.role)
        assertEquals("uid_member", memberState.profile.storeId)
        assertEquals("uid_member", session.currentStoreId)
    }

    @Test
    fun `locked account is blocked from signing in`() = runTest {
        val store = InMemoryStore()
        val session = StoreSession()
        store.createOrClaimProfile("uid_admin", "admin@shop.com", "Admin", "Shop Admin")
        store.createOrClaimProfile("uid_locked", "locked@shop.com", "Locked", "Shop Locked")
        store.setUserActive("uid_locked", false)

        val gw = FakeAuthGateway(signInResult = Result.success("uid_locked"))
        val vm = AuthViewModel(gw, store, session, InMemoryAuthSessionCache())
        vm.signIn("locked@shop.com", "123456")

        assertTrue(vm.state.value is AuthState.Error)
        assertNull(session.currentUser.value)
        assertNull(gw.currentUid())
    }

    @Test
    fun `member registering with valid Store Key shares the same storeId and storeName as Admin`() = runTest {
        val store = InMemoryStore()
        val session = StoreSession()
        val vmAdmin = AuthViewModel(FakeAuthGateway(registerUidProvider = { "uid_admin" }), store, session, InMemoryAuthSessionCache())
        vmAdmin.register("admin@shop.com", "123456", "123456", "Chủ Admin", "Cửa hàng Thái Tuấn")
        val adminProfile = (vmAdmin.state.value as AuthState.SignedIn).profile
        assertTrue(adminProfile.storeKey.startsWith("SM-"))

        vmAdmin.signOut()

        // Invalid key is rejected without calling gateway.register
        val badGw = FakeAuthGateway(registerUidProvider = { "uid_bad" })
        val vmBad = AuthViewModel(badGw, store, session, InMemoryAuthSessionCache())
        vmBad.register("staff@shop.com", "123456", "123456", "Nhân viên", "", joinStoreKey = "SM-NOPE99")
        assertTrue(vmBad.state.value is AuthState.Error)
        assertEquals(0, badGw.calls)

        // Valid key joins Admin's store database
        val vmStaff = AuthViewModel(FakeAuthGateway(registerUidProvider = { "uid_staff" }), store, session, InMemoryAuthSessionCache())
        vmStaff.register("staff@shop.com", "123456", "123456", "Nhân viên 1", "", joinStoreKey = adminProfile.storeKey.lowercase())
        val staffProfile = (vmStaff.state.value as AuthState.SignedIn).profile
        assertEquals(UserRole.MEMBER, staffProfile.role)
        assertEquals(adminProfile.storeId, staffProfile.storeId)
        assertEquals(adminProfile.storeName, staffProfile.storeName)
        assertEquals(adminProfile.storeKey, staffProfile.storeKey)
        assertEquals(adminProfile.storeId, session.currentStoreId)
    }

    @Test
    fun `remembered session auto-restores SignedIn on relaunch without returning to Login`() = runTest {
        val store = InMemoryStore()
        val cache = InMemoryAuthSessionCache()
        val session1 = StoreSession()
        val gw1 = FakeAuthGateway(registerUidProvider = { "uid_admin" })
        val vm1 = AuthViewModel(gw1, store, session1, cache)
        vm1.register("admin@shop.com", "123456", "123456", "Chủ Admin", "Cửa hàng Thái Tuấn", rememberSession = true)
        assertTrue(vm1.state.value is AuthState.SignedIn)
        assertTrue(cache.isRemembered())

        // Simulate app restart with persisted Firebase auth uid and session cache
        val session2 = StoreSession()
        val gw2 = FakeAuthGateway(initialUid = "uid_admin", initialEmail = "admin@shop.com")
        val vm2 = AuthViewModel(gw2, store, session2, cache)
        val restored = vm2.state.value as AuthState.SignedIn
        assertEquals("uid_admin", restored.profile.uid)
        assertEquals("uid_admin", session2.currentStoreId)
    }

    @Test
    fun `unremembered session signs out on relaunch`() = runTest {
        val store = InMemoryStore()
        val cache = InMemoryAuthSessionCache()
        val session1 = StoreSession()
        val gw1 = FakeAuthGateway(registerUidProvider = { "uid_admin" })
        val vm1 = AuthViewModel(gw1, store, session1, cache)
        vm1.register("admin@shop.com", "123456", "123456", "Chủ Admin", "Cửa hàng A", rememberSession = false)
        assertTrue(vm1.state.value is AuthState.SignedIn)

        // Simulate app restart: Firebase still has uid, but rememberSession was false
        val session2 = StoreSession()
        val gw2 = FakeAuthGateway(initialUid = "uid_admin", initialEmail = "admin@shop.com")
        val vm2 = AuthViewModel(gw2, store, session2, cache)
        assertEquals(AuthState.Idle, vm2.state.value)
        assertNull(gw2.currentUid())
        assertNull(session2.currentUser.value)
    }
}

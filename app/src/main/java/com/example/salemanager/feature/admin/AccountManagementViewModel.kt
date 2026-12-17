package com.example.salemanager.feature.admin

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.salemanager.core.StoreSession
import com.example.salemanager.domain.TextFold
import com.example.salemanager.domain.model.UserProfile
import com.example.salemanager.domain.model.UserRole
import com.example.salemanager.domain.repo.UserAccountRepository
import com.example.salemanager.feature.auth.AuthViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

data class AccountManagementUiState(
    val users: List<UserProfile> = emptyList(),
    val query: String = "",
    val totalCount: Int = 0,
    val activeCount: Int = 0,
    val lockedCount: Int = 0,
    val currentAdminUid: String = "",
    val currentAdminStoreKey: String = "",
)

@HiltViewModel
class AccountManagementViewModel(
    private val userAccounts: UserAccountRepository,
    private val storeSession: StoreSession,
    computeDispatcher: CoroutineDispatcher,
) : ViewModel() {

    @Inject
    constructor(
        userAccounts: UserAccountRepository,
        storeSession: StoreSession,
    ) : this(userAccounts, storeSession, Dispatchers.Default)

    private val query = MutableStateFlow("")

    val state: StateFlow<AccountManagementUiState> = combine(
        userAccounts.observeAllUsers(),
        query,
        storeSession.currentUser,
    ) { allUsers, q, current ->
        val folded = TextFold.fold(q)
        val filtered = allUsers
            .asSequence()
            .filter { u ->
                folded.isEmpty() ||
                    TextFold.fold(u.email).contains(folded) ||
                    TextFold.fold(u.displayName).contains(folded) ||
                    TextFold.fold(u.storeName).contains(folded)
            }
            .sortedWith(
                compareByDescending<UserProfile> { it.role == UserRole.ADMIN }
                    .thenByDescending { it.createdAt },
            )
            .toList()

        AccountManagementUiState(
            users = filtered,
            query = q,
            totalCount = allUsers.size,
            activeCount = allUsers.count { it.active },
            lockedCount = allUsers.count { !it.active },
            currentAdminUid = current?.uid.orEmpty(),
            currentAdminStoreKey = current?.storeKey.orEmpty(),
        )
    }.distinctUntilChanged()
        .flowOn(computeDispatcher)
        .stateIn(viewModelScope, SharingStarted.Eagerly, AccountManagementUiState())

    fun setQuery(q: String) {
        query.value = q
    }

    suspend fun createMember(
        email: String,
        password: String,
        displayName: String,
        storeName: String,
        joinStoreKey: String = "",
    ): Result<UserProfile> {
        val cleanEmail = email.trim()
        val cleanStore = storeName.trim()
        val cleanKey = joinStoreKey.trim().uppercase().replace(" ", "")
        if (cleanKey.isEmpty() && cleanStore.isEmpty()) {
            return Result.failure(IllegalArgumentException("Vui lòng nhập tên cửa hàng hoặc mã cửa hàng."))
        }
        if (cleanEmail.isEmpty() || !cleanEmail.contains('@')) {
            return Result.failure(IllegalArgumentException("Email không hợp lệ."))
        }
        if (password.length < 6) {
            return Result.failure(IllegalArgumentException("Mật khẩu cần tối thiểu 6 ký tự."))
        }
        return userAccounts.createMemberAccount(cleanEmail, password, displayName.trim(), cleanStore, cleanKey)
            .recoverCatching { throw IllegalStateException(AuthViewModel.mapAuthError(it)) }
    }

    suspend fun toggleActive(user: UserProfile): Result<Unit> {
        if (user.role == UserRole.ADMIN || user.uid == storeSession.currentUser.value?.uid) {
            return Result.failure(IllegalStateException("Không thể khóa tài khoản quản trị viên."))
        }
        return runCatching { userAccounts.setUserActive(user.uid, !user.active) }
    }

    suspend fun updateUserInfo(uid: String, displayName: String, storeName: String): Result<Unit> {
        if (storeName.trim().isEmpty()) {
            return Result.failure(IllegalArgumentException("Tên cửa hàng không được trống."))
        }
        return runCatching {
            userAccounts.updateUserInfo(uid, displayName.trim(), storeName.trim())
            val current = storeSession.currentUser.value
            if (current != null && current.uid == uid) {
                storeSession.update(current.copy(displayName = displayName.trim(), storeName = storeName.trim()))
            }
        }
    }

    suspend fun sendPasswordReset(email: String): Result<Unit> =
        userAccounts.sendPasswordReset(email)

    suspend fun deleteUser(user: UserProfile): Result<Unit> {
        if (user.role == UserRole.ADMIN || user.uid == storeSession.currentUser.value?.uid) {
            return Result.failure(IllegalStateException("Không thể xóa tài khoản quản trị viên."))
        }
        return runCatching { userAccounts.deleteUserProfile(user.uid, user.storeId) }
    }
}

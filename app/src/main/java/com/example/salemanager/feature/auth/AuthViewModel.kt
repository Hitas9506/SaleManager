package com.example.salemanager.feature.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.salemanager.core.StoreSession
import com.example.salemanager.domain.model.UserProfile
import com.example.salemanager.domain.repo.UserAccountRepository
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.auth.FirebaseAuthWeakPasswordException
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

interface AuthGateway {
    suspend fun signIn(email: String, password: String): Result<String>
    suspend fun register(email: String, password: String): Result<String>
    suspend fun sendPasswordReset(email: String): Result<Unit>
    fun currentUid(): String?
    fun currentEmail(): String?
    fun isSignedIn(): Boolean = currentUid() != null
    fun signOut()
}

sealed interface AuthState {
    data object Idle : AuthState
    data object Restoring : AuthState
    data object Loading : AuthState
    data class SignedIn(val profile: UserProfile) : AuthState
    data class Error(val message: String) : AuthState
    data class Info(val message: String) : AuthState
}

@HiltViewModel
class AuthViewModel @Inject constructor(
    private val gateway: AuthGateway,
    private val userAccounts: UserAccountRepository,
    private val storeSession: StoreSession,
    private val sessionCache: AuthSessionCache,
) : ViewModel() {

    private val _state = MutableStateFlow<AuthState>(AuthState.Idle)
    val state: StateFlow<AuthState> = _state.asStateFlow()

    init {
        val uid = gateway.currentUid()
        if (uid != null) {
            if (!sessionCache.isRemembered()) {
                sessionCache.clearProfile()
                storeSession.clear()
                gateway.signOut()
                _state.value = AuthState.Idle
            } else {
                val cached = sessionCache.loadProfile(uid)
                if (cached != null && cached.active) {
                    storeSession.update(cached)
                    _state.value = AuthState.SignedIn(cached)
                    refreshProfileSilently(uid, gateway.currentEmail().orEmpty())
                } else {
                    _state.value = AuthState.Restoring
                    restoreSession(uid, gateway.currentEmail().orEmpty())
                }
            }
        }
    }

    private fun refreshProfileSilently(uid: String, email: String) {
        viewModelScope.launch {
            runCatching {
                val base = userAccounts.getProfile(uid)
                    ?: userAccounts.createOrClaimProfile(
                        uid = uid,
                        email = email,
                        displayName = email.substringBefore('@'),
                        storeName = "",
                    )
                userAccounts.ensureStoreKey(base)
            }.onSuccess { fresh ->
                if (!fresh.active) {
                    sessionCache.clearProfile()
                    storeSession.clear()
                    _state.value = AuthState.Error("Tài khoản của bạn đang bị khóa. Vui lòng liên hệ quản trị viên.")
                    gateway.signOut()
                } else {
                    sessionCache.saveProfile(fresh)
                    storeSession.update(fresh)
                    if (_state.value is AuthState.SignedIn) {
                        _state.value = AuthState.SignedIn(fresh)
                    }
                }
            }
        }
    }

    private fun restoreSession(uid: String, email: String) {
        viewModelScope.launch {
            runCatching {
                val base = userAccounts.getProfile(uid)
                    ?: userAccounts.createOrClaimProfile(
                        uid = uid,
                        email = email,
                        displayName = email.substringBefore('@'),
                        storeName = "",
                    )
                userAccounts.ensureStoreKey(base)
            }.fold(
                onSuccess = { profile -> applySignedInProfile(profile) },
                onFailure = { err ->
                    sessionCache.clearProfile()
                    storeSession.clear()
                    _state.value = AuthState.Error(mapAuthError(err))
                    gateway.signOut()
                },
            )
        }
    }

    fun signIn(email: String, password: String, rememberSession: Boolean = true) {
        val trimmed = email.trim()
        if (trimmed.isEmpty() || password.isEmpty()) {
            _state.value = AuthState.Error("Vui lòng nhập đầy đủ email và mật khẩu.")
            return
        }
        sessionCache.setRemembered(rememberSession)
        _state.value = AuthState.Loading
        viewModelScope.launch {
            gateway.signIn(trimmed, password).fold(
                onSuccess = { uid ->
                    runCatching {
                        val base = userAccounts.getProfile(uid)
                            ?: userAccounts.createOrClaimProfile(
                                uid = uid,
                                email = trimmed,
                                displayName = trimmed.substringBefore('@'),
                                storeName = "",
                            )
                        userAccounts.ensureStoreKey(base)
                    }.fold(
                        onSuccess = { profile -> applySignedInProfile(profile) },
                        onFailure = { err ->
                            sessionCache.clearProfile()
                            storeSession.clear()
                            _state.value = AuthState.Error(mapAuthError(err))
                            gateway.signOut()
                        },
                    )
                },
                onFailure = { err ->
                    _state.value = AuthState.Error(mapAuthError(err))
                },
            )
        }
    }

    fun register(
        email: String,
        password: String,
        confirmPassword: String,
        displayName: String,
        storeName: String,
        joinStoreKey: String = "",
        rememberSession: Boolean = true,
    ) {
        val trimmedEmail = email.trim()
        val trimmedName = displayName.trim()
        val trimmedStore = storeName.trim()
        val normalizedKey = joinStoreKey.trim().uppercase().replace(" ", "")
        when {
            normalizedKey.isEmpty() && trimmedStore.isEmpty() -> {
                _state.value = AuthState.Error("Vui lòng nhập tên cửa hàng hoặc nhập mã cửa hàng muốn tham gia.")
                return
            }
            trimmedEmail.isEmpty() || !trimmedEmail.contains('@') -> {
                _state.value = AuthState.Error("Vui lòng nhập email hợp lệ.")
                return
            }
            password.length < 6 -> {
                _state.value = AuthState.Error("Mật khẩu cần tối thiểu 6 ký tự.")
                return
            }
            password != confirmPassword -> {
                _state.value = AuthState.Error("Mật khẩu nhập lại không khớp.")
                return
            }
        }
        sessionCache.setRemembered(rememberSession)
        _state.value = AuthState.Loading
        viewModelScope.launch {
            if (normalizedKey.isNotEmpty()) {
                val found = runCatching { userAccounts.lookupStoreKey(normalizedKey) }.getOrNull()
                if (found == null) {
                    _state.value = AuthState.Error("Mã cửa hàng $normalizedKey không tồn tại. Vui lòng kiểm tra lại.")
                    return@launch
                }
            }
            gateway.register(trimmedEmail, password).fold(
                onSuccess = { uid ->
                    runCatching {
                        userAccounts.createOrClaimProfile(
                            uid = uid,
                            email = trimmedEmail,
                            displayName = trimmedName.ifBlank { trimmedEmail.substringBefore('@') },
                            storeName = trimmedStore,
                            joinStoreKey = normalizedKey,
                        )
                    }.fold(
                        onSuccess = { profile -> applySignedInProfile(profile) },
                        onFailure = { err ->
                            sessionCache.clearProfile()
                            storeSession.clear()
                            _state.value = AuthState.Error(mapAuthError(err))
                            gateway.signOut()
                        },
                    )
                },
                onFailure = { err ->
                    _state.value = AuthState.Error(mapAuthError(err))
                },
            )
        }
    }

    fun sendPasswordReset(email: String) {
        val trimmed = email.trim()
        if (trimmed.isEmpty() || !trimmed.contains('@')) {
            _state.value = AuthState.Error("Vui lòng nhập email hợp lệ để đặt lại mật khẩu.")
            return
        }
        _state.value = AuthState.Loading
        viewModelScope.launch {
            gateway.sendPasswordReset(trimmed).fold(
                onSuccess = {
                    _state.value = AuthState.Info("Đã gửi liên kết đặt lại mật khẩu tới $trimmed. Vui lòng kiểm tra hộp thư.")
                },
                onFailure = { err ->
                    _state.value = AuthState.Error(mapAuthError(err))
                },
            )
        }
    }

    fun clearMessage() {
        if (_state.value is AuthState.Error || _state.value is AuthState.Info) {
            _state.value = AuthState.Idle
        }
    }

    fun signOut() {
        sessionCache.clearProfile()
        storeSession.clear()
        _state.value = AuthState.Idle
        gateway.signOut()
    }

    private fun applySignedInProfile(profile: UserProfile) {
        if (!profile.active) {
            sessionCache.clearProfile()
            storeSession.clear()
            _state.value = AuthState.Error("Tài khoản của bạn đang bị khóa. Vui lòng liên hệ quản trị viên.")
            gateway.signOut()
            return
        }
        sessionCache.saveProfile(profile)
        storeSession.update(profile)
        _state.value = AuthState.SignedIn(profile)
    }

    companion object {
        fun mapAuthError(err: Throwable): String = when (err) {
            is FirebaseAuthInvalidCredentialsException -> "Email hoặc mật khẩu không đúng."
            is FirebaseAuthInvalidUserException -> "Tài khoản không tồn tại hoặc đã bị vô hiệu hóa."
            is FirebaseAuthUserCollisionException -> "Email này đã được đăng ký. Hãy đăng nhập hoặc dùng email khác."
            is FirebaseAuthWeakPasswordException -> "Mật khẩu quá yếu, cần tối thiểu 6 ký tự."
            is FirebaseNetworkException -> "Không có kết nối mạng. Vui lòng kiểm tra kết nối và thử lại."
            else -> {
                val msg = err.message.orEmpty()
                when {
                    msg.contains("PERMISSION_DENIED", ignoreCase = true) ->
                        "Không có quyền truy cập dữ liệu. Vui lòng kiểm tra cấu hình Firestore."
                    msg.contains("network", ignoreCase = true) ->
                        "Không có kết nối mạng. Vui lòng thử lại."
                    msg.isNotBlank() && !msg.contains("Exception") && !msg.contains("com.google") -> msg
                    else -> "Thao tác không thành công. Vui lòng thử lại."
                }
            }
        }
    }
}

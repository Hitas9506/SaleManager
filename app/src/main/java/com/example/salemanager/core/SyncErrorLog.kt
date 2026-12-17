package com.example.salemanager.core

import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

object SyncErrorLog {
    private val _errors = MutableStateFlow<List<String>>(emptyList())
    val errors: StateFlow<List<String>> = _errors.asStateFlow()

    fun report(operation: String, error: Throwable) {
        val msg = when {
            error is FirebaseFirestoreException &&
                error.code == FirebaseFirestoreException.Code.PERMISSION_DENIED ->
                "Không có quyền đồng bộ $operation lên máy chủ."
            else ->
                "Đồng bộ $operation thất bại: ${error.localizedMessage ?: "Lỗi kết nối"}"
        }
        _errors.update { (it + msg).takeLast(10) }
    }

    fun dismissLatest() {
        _errors.update { if (it.isEmpty()) it else it.dropLast(1) }
    }

    fun clear() {
        _errors.value = emptyList()
    }
}

package com.example.salemanager

import android.annotation.SuppressLint
import android.content.Context
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.appcheck.appCheck
import com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory

object AppCheckInstaller {
    @SuppressLint("ApplySharedPref")
    fun install(context: Context) {
        val presetToken = BuildConfig.APP_CHECK_DEBUG_TOKEN.trim()
        if (presetToken.isNotEmpty()) {
            val key = runCatching { FirebaseApp.getInstance().persistenceKey }.getOrNull()
            if (!key.isNullOrBlank()) {
                context
                    .getSharedPreferences("com.google.firebase.appcheck.debug.store.$key", Context.MODE_PRIVATE)
                    .edit()
                    .putString("com.google.firebase.appcheck.debug.DEBUG_SECRET", presetToken)
                    .commit()
            }
        }
        Firebase.appCheck.installAppCheckProviderFactory(
            DebugAppCheckProviderFactory.getInstance(),
        )
    }
}

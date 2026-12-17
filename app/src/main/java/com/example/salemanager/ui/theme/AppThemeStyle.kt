package com.example.salemanager.ui.theme

import android.content.Context
import androidx.compose.runtime.staticCompositionLocalOf

enum class AppThemeStyle(
    val key: String,
    val title: String,
    val subtitle: String,
) {
    LIQUID_GLASS(
        key = "liquid_glass",
        title = "Liquid Glass",
        subtitle = "Kính mờ trong suốt, chuyển sắc mềm",
    ),
    FLAT(
        key = "flat",
        title = "Flat (Phẳng)",
        subtitle = "Tối giản, sắc nét, không hiệu ứng mờ",
    ),
    ;

    companion object {
        fun fromKey(key: String?): AppThemeStyle =
            entries.firstOrNull { it.key == key } ?: FLAT
    }
}

object AppThemePrefs {
    private const val PREFS_NAME = "hitas_theme_prefs"
    private const val KEY_THEME_STYLE = "app_theme_style"

    fun load(context: Context): AppThemeStyle {
        val raw = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_THEME_STYLE, null)
        return AppThemeStyle.fromKey(raw)
    }

    fun save(context: Context, style: AppThemeStyle) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_THEME_STYLE, style.key)
            .apply()
    }
}

val LocalAppThemeStyle = staticCompositionLocalOf { AppThemeStyle.FLAT }
val LocalSetAppThemeStyle = staticCompositionLocalOf<(AppThemeStyle) -> Unit> { {} }

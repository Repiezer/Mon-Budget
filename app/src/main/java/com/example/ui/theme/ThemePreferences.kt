package com.example.ui.theme

import android.content.Context
import androidx.compose.ui.graphics.Color
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class AppColorTheme(
    val key: String,
    val label: String,
    val previewPrimary: Color,
    val previewSecondary: Color
) {
    AMETHYST(
        key = "amethyst",
        label = "Améthyste",
        previewPrimary = Color(0xFF6750A4),
        previewSecondary = Color(0xFFEADDFF)
    ),
    EMERALD(
        key = "emerald",
        label = "Émeraude",
        previewPrimary = Color(0xFF0F7659),
        previewSecondary = Color(0xFFCFF3E6)
    ),
    OCEAN(
        key = "ocean",
        label = "Océan",
        previewPrimary = Color(0xFF1A5FB4),
        previewSecondary = Color(0xFFD8E6FF)
    ),
    TERRACOTTA(
        key = "terracotta",
        label = "Terracotta",
        previewPrimary = Color(0xFFB84C2B),
        previewSecondary = Color(0xFFFFDBD0)
    ),
    SLATE(
        key = "slate",
        label = "Ardoise",
        previewPrimary = Color(0xFF334155),
        previewSecondary = Color(0xFFDFE6EE)
    );

    companion object {
        fun fromKey(key: String?): AppColorTheme =
            entries.firstOrNull { it.key == key } ?: AMETHYST
    }
}

object ThemePreferences {
    private const val PREFS_NAME = "app_appearance_prefs"
    private const val KEY_THEME = "selected_color_theme"

    private val _selectedTheme = MutableStateFlow(AppColorTheme.AMETHYST)
    val selectedTheme: StateFlow<AppColorTheme> = _selectedTheme.asStateFlow()

    @Volatile
    private var initialized = false

    fun init(context: Context) {
        if (initialized) return
        synchronized(this) {
            if (initialized) return
            val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val savedKey = prefs.getString(KEY_THEME, AppColorTheme.AMETHYST.key)
            _selectedTheme.value = AppColorTheme.fromKey(savedKey)
            initialized = true
        }
    }

    fun setTheme(context: Context, theme: AppColorTheme) {
        _selectedTheme.value = theme
        initialized = true
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_THEME, theme.key)
            .apply()
    }
}

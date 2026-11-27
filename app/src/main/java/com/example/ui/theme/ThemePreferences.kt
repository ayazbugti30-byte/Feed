package com.example.ui.theme

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class AppThemeMode {
  SYSTEM,
  LIGHT,
  DARK,
}

class ThemePreferences(context: Context) {
  private val prefs =
    context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

  private val _themeMode = MutableStateFlow(loadMode())
  val themeMode: StateFlow<AppThemeMode> = _themeMode.asStateFlow()

  private fun loadMode(): AppThemeMode {
    val saved = prefs.getString(KEY_THEME_MODE, AppThemeMode.SYSTEM.name)
    return AppThemeMode.entries.firstOrNull { it.name == saved } ?: AppThemeMode.SYSTEM
  }

  fun setThemeMode(mode: AppThemeMode) {
    prefs.edit().putString(KEY_THEME_MODE, mode.name).apply()
    _themeMode.value = mode
  }

  fun toggleLightDark(currentlyDark: Boolean) {
    setThemeMode(if (currentlyDark) AppThemeMode.LIGHT else AppThemeMode.DARK)
  }

  private companion object {
    const val PREFS_NAME = "chatfeed_ui_prefs"
    const val KEY_THEME_MODE = "theme_mode"
  }
}

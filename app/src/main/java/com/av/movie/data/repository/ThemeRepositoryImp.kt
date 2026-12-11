package com.av.movie.data.repository

import android.content.SharedPreferences
import com.av.movie.domain.model.AppThemeMode
import com.av.movie.domain.repository.ThemeRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject

class ThemeRepositoryImp @Inject constructor(
    private val prefs: SharedPreferences
) : ThemeRepository {

    private val _currentThemeMode = MutableStateFlow(
        AppThemeMode.fromCode(prefs.getString(KEY_APP_THEME_MODE, null))
    )
    override val currentThemeMode: StateFlow<AppThemeMode> = _currentThemeMode.asStateFlow()

    override fun setThemeMode(themeMode: AppThemeMode) {
        if (_currentThemeMode.value == themeMode) return
        prefs.edit()
            .putString(KEY_APP_THEME_MODE, themeMode.code)
            .apply()
        _currentThemeMode.value = themeMode
    }

    companion object {
        const val KEY_APP_THEME_MODE = "app_theme_mode"
    }
}
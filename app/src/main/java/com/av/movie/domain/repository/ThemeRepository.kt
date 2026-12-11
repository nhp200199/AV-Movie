package com.av.movie.domain.repository

import com.av.movie.domain.model.AppThemeMode
import kotlinx.coroutines.flow.StateFlow

interface ThemeRepository {
    val currentThemeMode: StateFlow<AppThemeMode>
    fun setThemeMode(themeMode: AppThemeMode)
}
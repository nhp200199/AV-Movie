package com.av.movie.presentation.screen.setting

import androidx.lifecycle.ViewModel
import com.av.avmovie.BuildConfig
import com.av.movie.domain.model.AppLanguage
import com.av.movie.domain.model.AppThemeMode
import com.av.movie.domain.repository.LanguageRepository
import com.av.movie.domain.repository.ThemeRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.StateFlow
import javax.inject.Inject

@HiltViewModel
class SettingViewModel internal constructor(
    private val languageRepository: LanguageRepository,
    private val themeRepository: ThemeRepository,
    val appVersion: String = BuildConfig.VERSION_NAME
) : ViewModel() {

    @Inject
    constructor(
        languageRepository: LanguageRepository,
        themeRepository: ThemeRepository
    ) : this(
        languageRepository = languageRepository,
        themeRepository = themeRepository,
        appVersion = BuildConfig.VERSION_NAME
    )

    val currentLanguage: StateFlow<AppLanguage> = languageRepository.currentLanguage
    val currentThemeMode: StateFlow<AppThemeMode> = themeRepository.currentThemeMode

    fun onLanguageSelected(language: AppLanguage) {
        languageRepository.setLanguage(language)
    }

    fun onThemeModeSelected(themeMode: AppThemeMode) {
        themeRepository.setThemeMode(themeMode)
    }
}
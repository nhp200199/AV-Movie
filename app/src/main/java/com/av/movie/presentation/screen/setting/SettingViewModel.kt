package com.av.movie.presentation.screen.setting

import androidx.lifecycle.ViewModel
import com.av.avmovie.BuildConfig
import com.av.movie.domain.model.AppLanguage
import com.av.movie.domain.repository.LanguageRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.StateFlow
import javax.inject.Inject

@HiltViewModel
class SettingViewModel internal constructor(
    private val languageRepository: LanguageRepository,
    val appVersion: String = BuildConfig.VERSION_NAME
) : ViewModel() {

    @Inject
    constructor(
        languageRepository: LanguageRepository
    ) : this(
        languageRepository = languageRepository,
        appVersion = BuildConfig.VERSION_NAME
    )

    val currentLanguage: StateFlow<AppLanguage> = languageRepository.currentLanguage

    fun onLanguageSelected(language: AppLanguage) {
        languageRepository.setLanguage(language)
    }
}
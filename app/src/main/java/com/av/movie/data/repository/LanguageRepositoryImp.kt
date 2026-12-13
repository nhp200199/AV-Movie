package com.av.movie.data.repository

import android.content.SharedPreferences
import com.av.movie.core.localization.AppLocaleManager
import com.av.movie.domain.model.AppLanguage
import com.av.movie.domain.repository.LanguageRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject

class LanguageRepositoryImp internal constructor(
    private val prefs: SharedPreferences,
    systemLanguageProvider: () -> String
) : LanguageRepository {

    @Inject
    constructor(
        prefs: SharedPreferences
    ) : this(
        prefs = prefs,
        systemLanguageProvider = AppLocaleManager::systemLanguageCode
    )

    private val _currentLanguage = MutableStateFlow(
        resolveInitialLanguage(prefs, systemLanguageProvider)
    )
    override val currentLanguage: StateFlow<AppLanguage> = _currentLanguage.asStateFlow()

    override fun setLanguage(language: AppLanguage) {
        if (_currentLanguage.value == language) return
        prefs.edit()
            .putString(AppLocaleManager.KEY_APP_LANGUAGE, language.code)
            .apply()
        _currentLanguage.value = language
    }

    private companion object {
        fun resolveInitialLanguage(
            prefs: SharedPreferences,
            systemLanguageProvider: () -> String
        ): AppLanguage {
            val savedCode = prefs.getString(AppLocaleManager.KEY_APP_LANGUAGE, null)
            return if (savedCode.isNullOrBlank()) {
                AppLanguage.fromSystemLanguage(systemLanguageProvider())
            } else {
                AppLanguage.fromCode(savedCode)
            }
        }
    }
}
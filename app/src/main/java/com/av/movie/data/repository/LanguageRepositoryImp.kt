package com.av.movie.data.repository

import android.content.SharedPreferences
import com.av.movie.core.localization.AppLocaleManager
import com.av.movie.domain.model.AppLanguage
import com.av.movie.domain.repository.LanguageRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject

class LanguageRepositoryImp @Inject constructor(
    private val prefs: SharedPreferences
) : LanguageRepository {

    private val _currentLanguage = MutableStateFlow(
        AppLanguage.fromCode(prefs.getString(AppLocaleManager.KEY_APP_LANGUAGE, null))
    )
    override val currentLanguage: StateFlow<AppLanguage> = _currentLanguage.asStateFlow()

    override fun setLanguage(language: AppLanguage) {
        if (_currentLanguage.value == language) return
        prefs.edit()
            .putString(AppLocaleManager.KEY_APP_LANGUAGE, language.code)
            .apply()
        _currentLanguage.value = language
    }
}

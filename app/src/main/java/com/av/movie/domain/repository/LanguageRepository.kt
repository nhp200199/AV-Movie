package com.av.movie.domain.repository

import com.av.movie.domain.model.AppLanguage
import kotlinx.coroutines.flow.StateFlow

interface LanguageRepository {
    val currentLanguage: StateFlow<AppLanguage>
    fun setLanguage(language: AppLanguage)
}

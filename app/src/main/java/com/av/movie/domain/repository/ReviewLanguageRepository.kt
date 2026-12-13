package com.av.movie.domain.repository

import com.av.movie.domain.model.ReviewLanguageMode
import kotlinx.coroutines.flow.StateFlow

interface ReviewLanguageRepository {
    val reviewLanguageMode: StateFlow<ReviewLanguageMode>
    fun setReviewLanguageMode(mode: ReviewLanguageMode)
    fun hasShownAllLanguagesPrompt(): Boolean
    fun markAllLanguagesPromptShown()
}
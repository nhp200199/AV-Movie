package com.av.movie.data.repository

import android.content.SharedPreferences
import com.av.movie.domain.model.ReviewLanguageMode
import com.av.movie.domain.repository.ReviewLanguageRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject

class ReviewLanguageRepositoryImp @Inject constructor(
    private val prefs: SharedPreferences
) : ReviewLanguageRepository {

    private val _reviewLanguageMode = MutableStateFlow(
        ReviewLanguageMode.fromCode(prefs.getString(KEY_REVIEW_LANGUAGE_MODE, null))
    )
    override val reviewLanguageMode: StateFlow<ReviewLanguageMode> = _reviewLanguageMode.asStateFlow()

    override fun setReviewLanguageMode(mode: ReviewLanguageMode) {
        if (_reviewLanguageMode.value == mode) return
        prefs.edit()
            .putString(KEY_REVIEW_LANGUAGE_MODE, mode.code)
            .apply()
        _reviewLanguageMode.value = mode
    }

    override fun hasShownAllLanguagesPrompt(): Boolean =
        prefs.getBoolean(KEY_ALL_LANGUAGES_PROMPT_SHOWN, false)

    override fun markAllLanguagesPromptShown() {
        if (hasShownAllLanguagesPrompt()) return
        prefs.edit()
            .putBoolean(KEY_ALL_LANGUAGES_PROMPT_SHOWN, true)
            .apply()
    }

    companion object {
        const val KEY_REVIEW_LANGUAGE_MODE = "review_language_mode"
        const val KEY_ALL_LANGUAGES_PROMPT_SHOWN = "review_all_languages_prompt_shown"
    }
}
package com.av.movie.domain.model

enum class ReviewLanguageMode(val code: String) {
    APP_LANGUAGE("app_language"),
    ALL_LANGUAGES("all_languages");

    companion object {
        val DEFAULT: ReviewLanguageMode = APP_LANGUAGE

        fun fromCode(code: String?): ReviewLanguageMode =
            entries.firstOrNull { it.code.equals(code?.trim(), ignoreCase = true) } ?: DEFAULT
    }
}
package com.av.movie.domain.model

enum class AppLanguage(val code: String) {
    VIETNAMESE("vi"),
    ENGLISH("en");

    companion object {
        val DEFAULT: AppLanguage = VIETNAMESE

        fun fromCode(code: String?): AppLanguage =
            entries.firstOrNull { it.code.equals(code?.trim(), ignoreCase = true) } ?: DEFAULT
    }
}

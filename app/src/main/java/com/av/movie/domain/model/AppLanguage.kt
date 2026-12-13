package com.av.movie.domain.model

enum class AppLanguage(val code: String) {
    VIETNAMESE("vi"),
    ENGLISH("en");

    companion object {
        val DEFAULT: AppLanguage = VIETNAMESE

        fun fromCode(code: String?): AppLanguage =
            entries.firstOrNull { it.code.equals(code?.trim(), ignoreCase = true) } ?: DEFAULT

        fun fromSystemLanguage(systemLanguageCode: String?): AppLanguage {
            val normalized = systemLanguageCode?.trim()?.lowercase().orEmpty()
            return if (normalized == "vi" || normalized.startsWith("vi-") || normalized.startsWith("vi_")) {
                VIETNAMESE
            } else {
                ENGLISH
            }
        }
    }
}
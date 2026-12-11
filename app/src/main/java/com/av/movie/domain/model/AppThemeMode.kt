package com.av.movie.domain.model

enum class AppThemeMode(val code: String) {
    LIGHT("light"),
    DARK("dark"),
    SYSTEM("system");

    fun resolveIsDarkTheme(isSystemInDarkTheme: Boolean): Boolean = when (this) {
        LIGHT -> false
        DARK -> true
        SYSTEM -> isSystemInDarkTheme
    }

    companion object {
        val DEFAULT: AppThemeMode = LIGHT

        fun fromCode(code: String?): AppThemeMode =
            entries.firstOrNull { it.code.equals(code?.trim(), ignoreCase = true) } ?: DEFAULT
    }
}
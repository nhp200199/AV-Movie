package com.av.movie.core.utils

import java.util.Locale

fun resolveLanguageDisplayName(
    languageCode: String,
    displayLocale: Locale,
    emptyFallback: String = "--"
): String {
    val trimmed = languageCode.trim().lowercase(Locale.ENGLISH)
    if (trimmed.isEmpty()) return emptyFallback
    val localeForLookup = when (trimmed) {
        "cn" -> Locale.forLanguageTag("yue")
        else -> Locale.forLanguageTag(trimmed)
    }
    val display = localeForLookup.getDisplayLanguage(displayLocale)
    return if (display.isBlank() || display.equals(trimmed, ignoreCase = true)) {
        trimmed.uppercase(Locale.ENGLISH)
    } else {
        display.replaceFirstChar { ch ->
            if (ch.isLowerCase()) ch.titlecase(displayLocale) else ch.toString()
        }
    }
}

fun resolveCountryDisplayName(
    countryCode: String,
    fallbackCountry: String = "",
    displayLocale: Locale,
    emptyFallback: String = "--"
): String {
    val normalizedCode = countryCode.trim().uppercase(Locale.ENGLISH)
    if (normalizedCode.length == 2 && normalizedCode.all { it.isLetter() }) {
        val display = Locale("", normalizedCode).getDisplayCountry(displayLocale)
        if (display.isNotBlank() && !display.equals(normalizedCode, ignoreCase = true)) {
            return display.replaceFirstChar { ch ->
                if (ch.isLowerCase()) ch.titlecase(displayLocale) else ch.toString()
            }
        }
    }

    val trimmedFallback = fallbackCountry.trim()
    if (trimmedFallback.length == 2 && trimmedFallback.all { it.isLetter() }) {
        val display = Locale("", trimmedFallback.uppercase(Locale.ENGLISH)).getDisplayCountry(displayLocale)
        if (display.isNotBlank() && !display.equals(trimmedFallback, ignoreCase = true)) {
            return display.replaceFirstChar { ch ->
                if (ch.isLowerCase()) ch.titlecase(displayLocale) else ch.toString()
            }
        }
    }

    return trimmedFallback.ifBlank { emptyFallback }
}
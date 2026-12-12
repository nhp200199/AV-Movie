package com.av.movie.core.analytics

import android.os.Bundle
import java.util.Locale

object AnalyticsParamSanitizer {
    const val MAX_NAME_LENGTH = 40
    const val MAX_STRING_VALUE_LENGTH = 100
    const val MAX_USER_PROPERTY_NAME_LENGTH = 24
    const val MAX_USER_PROPERTY_VALUE_LENGTH = 36

    private val NON_ALPHANUMERIC_REGEX = Regex("[^a-z0-9_]+")
    private val MULTI_UNDERSCORE_REGEX = Regex("_+")

    fun sanitizeName(raw: String, maxLength: Int = MAX_NAME_LENGTH): String {
        val normalized = raw
            .trim()
            .lowercase(Locale.ENGLISH)
            .replace(NON_ALPHANUMERIC_REGEX, "_")
            .replace(MULTI_UNDERSCORE_REGEX, "_")
            .trim('_')
        if (normalized.isEmpty()) return ""
        val withLeadingLetter = if (normalized.first().isLetter()) normalized else "e_$normalized"
        return withLeadingLetter.take(maxLength)
    }

    fun sanitizeParams(params: Map<String, Any>): Map<String, Any> {
        val sanitized = LinkedHashMap<String, Any>(params.size)
        for ((rawKey, rawValue) in params) {
            val key = sanitizeName(rawKey, MAX_NAME_LENGTH)
            if (key.isEmpty()) continue
            val value: Any = when (rawValue) {
                is Boolean -> rawValue.toString()
                is Int -> rawValue.toLong()
                is Long -> rawValue
                is Float -> if (rawValue.isFinite()) rawValue.toDouble() else 0.0
                is Double -> if (rawValue.isFinite()) rawValue else 0.0
                is String -> rawValue.take(MAX_STRING_VALUE_LENGTH)
                else -> rawValue.toString().take(MAX_STRING_VALUE_LENGTH)
            }
            sanitized[key] = value
        }
        return sanitized
    }

    fun toBundle(params: Map<String, Any>): Bundle {
        val sanitized = sanitizeParams(params)
        return Bundle(sanitized.size).apply {
            for ((key, value) in sanitized) {
                when (value) {
                    is Long -> putLong(key, value)
                    is Double -> putDouble(key, value)
                    is String -> putString(key, value)
                    else -> putString(key, value.toString().take(MAX_STRING_VALUE_LENGTH))
                }
            }
        }
    }
}
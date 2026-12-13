package com.av.movie.data.repository

import android.content.SharedPreferences
import com.av.movie.domain.model.ReviewLanguageMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ReviewLanguageRepositoryImpTest {

    @Test
    fun initialMode_defaultsToAppLanguageWhenPrefsEmpty() {
        val prefs = InMemorySharedPreferences()
        val repository = ReviewLanguageRepositoryImp(prefs)

        assertEquals(ReviewLanguageMode.APP_LANGUAGE, repository.reviewLanguageMode.value)
        assertFalse(repository.hasShownAllLanguagesPrompt())
    }

    @Test
    fun initialMode_readsPersistedValuesFromSharedPreferences() {
        val prefs = InMemorySharedPreferences(
            initial = mutableMapOf(
                ReviewLanguageRepositoryImp.KEY_REVIEW_LANGUAGE_MODE to ReviewLanguageMode.ALL_LANGUAGES.code,
                ReviewLanguageRepositoryImp.KEY_ALL_LANGUAGES_PROMPT_SHOWN to true
            )
        )
        val repository = ReviewLanguageRepositoryImp(prefs)

        assertEquals(ReviewLanguageMode.ALL_LANGUAGES, repository.reviewLanguageMode.value)
        assertTrue(repository.hasShownAllLanguagesPrompt())
    }

    @Test
    fun setReviewLanguageMode_persistsAndDeduplicatesWrites() {
        val prefs = InMemorySharedPreferences()
        val repository = ReviewLanguageRepositoryImp(prefs)

        repository.setReviewLanguageMode(ReviewLanguageMode.ALL_LANGUAGES)
        assertEquals(ReviewLanguageMode.ALL_LANGUAGES, repository.reviewLanguageMode.value)
        assertEquals("all_languages", prefs.getString(ReviewLanguageRepositoryImp.KEY_REVIEW_LANGUAGE_MODE, null))
        assertEquals(1, prefs.applyCount)

        // Setting the same value is a no-op
        repository.setReviewLanguageMode(ReviewLanguageMode.ALL_LANGUAGES)
        assertEquals(1, prefs.applyCount)

        repository.setReviewLanguageMode(ReviewLanguageMode.APP_LANGUAGE)
        assertEquals(ReviewLanguageMode.APP_LANGUAGE, repository.reviewLanguageMode.value)
        assertEquals("app_language", prefs.getString(ReviewLanguageRepositoryImp.KEY_REVIEW_LANGUAGE_MODE, null))
        assertEquals(2, prefs.applyCount)
    }

    @Test
    fun markAllLanguagesPromptShown_persistsFlagAndIsIdempotent() {
        val prefs = InMemorySharedPreferences()
        val repository = ReviewLanguageRepositoryImp(prefs)

        assertFalse(repository.hasShownAllLanguagesPrompt())

        repository.markAllLanguagesPromptShown()
        assertTrue(repository.hasShownAllLanguagesPrompt())
        assertTrue(prefs.getBoolean(ReviewLanguageRepositoryImp.KEY_ALL_LANGUAGES_PROMPT_SHOWN, false))
        assertEquals(1, prefs.applyCount)

        repository.markAllLanguagesPromptShown()
        assertEquals(1, prefs.applyCount)
    }

    private class InMemorySharedPreferences(
        initial: MutableMap<String, Any?> = mutableMapOf()
    ) : SharedPreferences {
        private val values = initial
        var applyCount: Int = 0
            private set

        override fun getAll(): MutableMap<String, *> = values.toMutableMap()
        override fun getString(key: String?, defValue: String?): String? =
            (values[key] as? String) ?: defValue
        @Suppress("UNCHECKED_CAST")
        override fun getStringSet(key: String?, defValues: MutableSet<String>?): MutableSet<String>? =
            (values[key] as? MutableSet<String>) ?: defValues
        override fun getInt(key: String?, defValue: Int): Int = (values[key] as? Int) ?: defValue
        override fun getLong(key: String?, defValue: Long): Long = (values[key] as? Long) ?: defValue
        override fun getFloat(key: String?, defValue: Float): Float = (values[key] as? Float) ?: defValue
        override fun getBoolean(key: String?, defValue: Boolean): Boolean = (values[key] as? Boolean) ?: defValue
        override fun contains(key: String?): Boolean = values.containsKey(key)

        override fun edit(): SharedPreferences.Editor = object : SharedPreferences.Editor {
            private val pending = mutableMapOf<String, Any?>()
            private val removals = mutableSetOf<String>()
            private var clearAll = false

            override fun putString(key: String?, value: String?): SharedPreferences.Editor = apply {
                if (key != null) pending[key] = value
            }
            override fun putStringSet(key: String?, values: MutableSet<String>?): SharedPreferences.Editor = apply {
                if (key != null) pending[key] = values?.toMutableSet()
            }
            override fun putInt(key: String?, value: Int): SharedPreferences.Editor = apply {
                if (key != null) pending[key] = value
            }
            override fun putLong(key: String?, value: Long): SharedPreferences.Editor = apply {
                if (key != null) pending[key] = value
            }
            override fun putFloat(key: String?, value: Float): SharedPreferences.Editor = apply {
                if (key != null) pending[key] = value
            }
            override fun putBoolean(key: String?, value: Boolean): SharedPreferences.Editor = apply {
                if (key != null) pending[key] = value
            }
            override fun remove(key: String?): SharedPreferences.Editor = apply {
                if (key != null) removals.add(key)
            }
            override fun clear(): SharedPreferences.Editor = apply {
                clearAll = true
            }
            override fun commit(): Boolean {
                flush()
                return true
            }
            override fun apply() {
                flush()
                applyCount++
            }

            private fun flush() {
                if (clearAll) values.clear()
                removals.forEach { values.remove(it) }
                pending.forEach { (k, v) ->
                    if (v == null) values.remove(k) else values[k] = v
                }
            }
        }

        override fun registerOnSharedPreferenceChangeListener(
            listener: SharedPreferences.OnSharedPreferenceChangeListener?
        ) = Unit

        override fun unregisterOnSharedPreferenceChangeListener(
            listener: SharedPreferences.OnSharedPreferenceChangeListener?
        ) = Unit
    }
}
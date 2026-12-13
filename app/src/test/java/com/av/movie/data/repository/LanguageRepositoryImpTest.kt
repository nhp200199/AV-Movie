package com.av.movie.data.repository

import android.content.SharedPreferences
import com.av.movie.core.localization.AppLocaleManager
import com.av.movie.domain.model.AppLanguage
import org.junit.Assert.assertEquals
import org.junit.Test

class LanguageRepositoryImpTest {

    @Test
    fun initialLanguage_usesSystemLanguageWhenPrefsEmpty() {
        val viRepo = LanguageRepositoryImp(
            prefs = InMemorySharedPreferences(),
            systemLanguageProvider = { "vi" }
        )
        assertEquals(AppLanguage.VIETNAMESE, viRepo.currentLanguage.value)

        val enRepo = LanguageRepositoryImp(
            prefs = InMemorySharedPreferences(),
            systemLanguageProvider = { "en" }
        )
        assertEquals(AppLanguage.ENGLISH, enRepo.currentLanguage.value)

        val otherRepo = LanguageRepositoryImp(
            prefs = InMemorySharedPreferences(),
            systemLanguageProvider = { "ja" }
        )
        assertEquals(AppLanguage.ENGLISH, otherRepo.currentLanguage.value)
    }

    @Test
    fun initialLanguage_readsPersistedLanguageOverSystemLanguage() {
        val prefs = InMemorySharedPreferences(
            initial = mutableMapOf(AppLocaleManager.KEY_APP_LANGUAGE to AppLanguage.ENGLISH.code)
        )
        val repository = LanguageRepositoryImp(
            prefs = prefs,
            systemLanguageProvider = { "vi" }
        )

        assertEquals(AppLanguage.ENGLISH, repository.currentLanguage.value)
    }

    @Test
    fun setLanguage_persistsToSharedPreferencesAndUpdatesStateFlow() {
        val prefs = InMemorySharedPreferences()
        val repository = LanguageRepositoryImp(
            prefs = prefs,
            systemLanguageProvider = { "vi" }
        )

        repository.setLanguage(AppLanguage.ENGLISH)

        assertEquals(AppLanguage.ENGLISH, repository.currentLanguage.value)
        assertEquals("en", prefs.getString(AppLocaleManager.KEY_APP_LANGUAGE, null))
        assertEquals(1, prefs.applyCount)

        // Setting the same language again is a no-op
        repository.setLanguage(AppLanguage.ENGLISH)
        assertEquals(1, prefs.applyCount)

        repository.setLanguage(AppLanguage.VIETNAMESE)
        assertEquals(AppLanguage.VIETNAMESE, repository.currentLanguage.value)
        assertEquals("vi", prefs.getString(AppLocaleManager.KEY_APP_LANGUAGE, null))
        assertEquals(2, prefs.applyCount)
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
package com.av.movie.data.repository

import android.content.SharedPreferences
import com.av.movie.domain.model.AppThemeMode
import com.av.movie.domain.model.VipAccessState
import com.av.movie.domain.model.VipFeature
import com.av.movie.domain.repository.VipRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import org.junit.Assert.assertEquals
import org.junit.Test

class ThemeRepositoryImpTest {

    @Test
    fun initialThemeMode_defaultsToLightWhenPrefsEmpty() {
        val prefs = InMemorySharedPreferences()
        val repository = ThemeRepositoryImp(prefs, FakeVipRepository(isVip = true))

        assertEquals(AppThemeMode.LIGHT, repository.currentThemeMode.value)
    }

    @Test
    fun initialThemeMode_readsPersistedThemeFromSharedPreferencesWhenVipEnabled() {
        val darkPrefs = InMemorySharedPreferences(
            initial = mutableMapOf(ThemeRepositoryImp.KEY_APP_THEME_MODE to AppThemeMode.DARK.code)
        )
        assertEquals(
            AppThemeMode.DARK,
            ThemeRepositoryImp(darkPrefs, FakeVipRepository(isVip = true)).currentThemeMode.value
        )

        val systemPrefs = InMemorySharedPreferences(
            initial = mutableMapOf(ThemeRepositoryImp.KEY_APP_THEME_MODE to AppThemeMode.SYSTEM.code)
        )
        assertEquals(
            AppThemeMode.SYSTEM,
            ThemeRepositoryImp(systemPrefs, FakeVipRepository(isVip = true)).currentThemeMode.value
        )
    }

    @Test
    fun setThemeMode_whenVipEnabled_persistsToSharedPreferencesAndUpdatesStateFlow() {
        val prefs = InMemorySharedPreferences()
        val repository = ThemeRepositoryImp(prefs, FakeVipRepository(isVip = true))

        repository.setThemeMode(AppThemeMode.DARK)

        assertEquals(AppThemeMode.DARK, repository.currentThemeMode.value)
        assertEquals("dark", prefs.getString(ThemeRepositoryImp.KEY_APP_THEME_MODE, null))
        assertEquals(1, prefs.applyCount)

        // Setting the same theme mode again is a no-op
        repository.setThemeMode(AppThemeMode.DARK)
        assertEquals(1, prefs.applyCount)

        repository.setThemeMode(AppThemeMode.SYSTEM)
        assertEquals(AppThemeMode.SYSTEM, repository.currentThemeMode.value)
        assertEquals("system", prefs.getString(ThemeRepositoryImp.KEY_APP_THEME_MODE, null))
        assertEquals(2, prefs.applyCount)

        repository.setThemeMode(AppThemeMode.LIGHT)
        assertEquals(AppThemeMode.LIGHT, repository.currentThemeMode.value)
        assertEquals("light", prefs.getString(ThemeRepositoryImp.KEY_APP_THEME_MODE, null))
        assertEquals(3, prefs.applyCount)
    }

    @Test
    fun initialThemeMode_whenNotVip_resetsPersistedDarkOrSystemToLightInPrefs() {
        val darkPrefs = InMemorySharedPreferences(
            initial = mutableMapOf(ThemeRepositoryImp.KEY_APP_THEME_MODE to AppThemeMode.DARK.code)
        )
        val darkRepo = ThemeRepositoryImp(darkPrefs, FakeVipRepository(isVip = false))

        assertEquals(AppThemeMode.LIGHT, darkRepo.currentThemeMode.value)
        assertEquals(AppThemeMode.LIGHT.code, darkPrefs.getString(ThemeRepositoryImp.KEY_APP_THEME_MODE, null))
        assertEquals(1, darkPrefs.applyCount)

        val systemPrefs = InMemorySharedPreferences(
            initial = mutableMapOf(ThemeRepositoryImp.KEY_APP_THEME_MODE to AppThemeMode.SYSTEM.code)
        )
        val systemRepo = ThemeRepositoryImp(systemPrefs, FakeVipRepository(isVip = false))

        assertEquals(AppThemeMode.LIGHT, systemRepo.currentThemeMode.value)
        assertEquals(AppThemeMode.LIGHT.code, systemPrefs.getString(ThemeRepositoryImp.KEY_APP_THEME_MODE, null))
        assertEquals(1, systemPrefs.applyCount)
    }

    @Test
    fun setThemeMode_whenNotVip_isIgnoredAndKeepsLight() {
        val prefs = InMemorySharedPreferences()
        val repository = ThemeRepositoryImp(prefs, FakeVipRepository(isVip = false))

        repository.setThemeMode(AppThemeMode.DARK)
        repository.setThemeMode(AppThemeMode.SYSTEM)

        assertEquals(AppThemeMode.LIGHT, repository.currentThemeMode.value)
        assertEquals(AppThemeMode.LIGHT.code, prefs.getString(ThemeRepositoryImp.KEY_APP_THEME_MODE, null))
    }

    @Test
    fun enforceEntitlement_whenVipRevoked_resetsThemeAndPrefsToLight() {
        val prefs = InMemorySharedPreferences(
            initial = mutableMapOf(ThemeRepositoryImp.KEY_APP_THEME_MODE to AppThemeMode.DARK.code)
        )
        val vipRepository = FakeVipRepository(isVip = true)
        val repository = ThemeRepositoryImp(prefs, vipRepository)
        assertEquals(AppThemeMode.DARK, repository.currentThemeMode.value)

        vipRepository.setVip(false)
        repository.enforceEntitlement()

        assertEquals(AppThemeMode.LIGHT, repository.currentThemeMode.value)
        assertEquals(AppThemeMode.LIGHT.code, prefs.getString(ThemeRepositoryImp.KEY_APP_THEME_MODE, null))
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

    private class FakeVipRepository(isVip: Boolean) : VipRepository {
        private val _isVip = MutableStateFlow(isVip)
        override val isVip: StateFlow<Boolean> = _isVip.asStateFlow()

        private val _accessState = MutableStateFlow(buildState(isVip))
        override val accessState: StateFlow<VipAccessState> = _accessState.asStateFlow()

        override fun hasAccess(feature: VipFeature): Boolean = _accessState.value.hasAccess(feature)

        override fun observeAccess(feature: VipFeature): Flow<Boolean> =
            accessState.map { it.hasAccess(feature) }

        fun setVip(enabled: Boolean) {
            _isVip.value = enabled
            _accessState.value = buildState(enabled)
        }

        private fun buildState(enabled: Boolean) = VipAccessState(
            isVip = enabled,
            grantedFeatures = if (enabled) VipFeature.entries.toSet() else emptySet()
        )
    }
}
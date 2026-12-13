package com.av.movie.data.repository

import android.content.SharedPreferences
import com.av.movie.domain.model.AppThemeMode
import com.av.movie.domain.model.VipFeature
import com.av.movie.domain.repository.ThemeRepository
import com.av.movie.domain.repository.VipRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject

class ThemeRepositoryImp @Inject constructor(
    private val prefs: SharedPreferences,
    private val vipRepository: VipRepository
) : ThemeRepository {

    private val _currentThemeMode = MutableStateFlow(resolveInitialThemeMode())
    override val currentThemeMode: StateFlow<AppThemeMode> = _currentThemeMode.asStateFlow()

    init {
        enforceEntitlement()
    }

    override fun setThemeMode(themeMode: AppThemeMode) {
        if (!vipRepository.hasAccess(VipFeature.THEME_SWITCHING)) {
            enforceEntitlement()
            return
        }
        if (_currentThemeMode.value == themeMode) return
        prefs.edit()
            .putString(KEY_APP_THEME_MODE, themeMode.code)
            .apply()
        _currentThemeMode.value = themeMode
    }

    /**
     * Resets stored theme preferences and active state back to [AppThemeMode.DEFAULT]
     * whenever the user lacks [VipFeature.THEME_SWITCHING] entitlement.
     */
    fun enforceEntitlement() {
        if (vipRepository.hasAccess(VipFeature.THEME_SWITCHING)) return
        if (prefs.getString(KEY_APP_THEME_MODE, null) != AppThemeMode.DEFAULT.code) {
            prefs.edit()
                .putString(KEY_APP_THEME_MODE, AppThemeMode.DEFAULT.code)
                .apply()
        }
        _currentThemeMode.value = AppThemeMode.DEFAULT
    }

    private fun resolveInitialThemeMode(): AppThemeMode {
        return if (vipRepository.hasAccess(VipFeature.THEME_SWITCHING)) {
            AppThemeMode.fromCode(prefs.getString(KEY_APP_THEME_MODE, null))
        } else {
            AppThemeMode.DEFAULT
        }
    }

    companion object {
        const val KEY_APP_THEME_MODE = "app_theme_mode"
    }
}
package com.av.movie.core.localization

import android.content.Context
import android.content.ContextWrapper
import android.content.res.AssetManager
import android.content.res.Configuration
import android.content.res.Resources
import android.os.LocaleList
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import com.av.movie.domain.model.AppLanguage
import java.util.Locale

object AppLocaleManager {
    const val APP_PREFS_NAME = "av_movie_prefs"
    const val KEY_APP_LANGUAGE = "app_language"

    fun systemLanguageCode(): String {
        val systemLocales = Resources.getSystem().configuration.locales
        return if (!systemLocales.isEmpty) {
            systemLocales[0].language
        } else {
            Locale.getDefault().language
        }
    }

    fun readPersistedLanguage(context: Context): AppLanguage {
        val prefs = context.getSharedPreferences(APP_PREFS_NAME, Context.MODE_PRIVATE)
        val savedCode = prefs.getString(KEY_APP_LANGUAGE, null)
        return if (savedCode.isNullOrBlank()) {
            AppLanguage.fromSystemLanguage(systemLanguageCode())
        } else {
            AppLanguage.fromCode(savedCode)
        }
    }

    fun applyLocaleToBaseContext(base: Context): Context {
        val language = readPersistedLanguage(base)
        val locale = Locale(language.code)
        Locale.setDefault(locale)
        val localizedConfig = Configuration(base.resources.configuration).apply {
            setLocales(LocaleList(locale))
        }
        return base.createConfigurationContext(localizedConfig)
    }

    fun createLocalizedConfigAndContext(
        base: Context,
        language: AppLanguage,
        baseConfig: Configuration = base.resources.configuration
    ): Pair<Configuration, Context> {
        val locale = Locale(language.code)
        Locale.setDefault(locale)
        val localizedConfig = Configuration(baseConfig).apply {
            setLocales(LocaleList(locale))
        }
        val configContext = base.createConfigurationContext(localizedConfig)
        return localizedConfig to LocalizedContextWrapper(base, configContext.resources)
    }
}

private class LocalizedContextWrapper(
    base: Context,
    private val localizedResources: Resources
) : ContextWrapper(base) {
    override fun getResources(): Resources = localizedResources
    override fun getAssets(): AssetManager = localizedResources.assets
}

@Composable
fun ProvideAppLocale(
    language: AppLanguage,
    content: @Composable () -> Unit
) {
    val baseContext = LocalContext.current
    val baseConfig = LocalConfiguration.current
    val (localizedConfig, localizedContext) = remember(baseContext, baseConfig, language) {
        AppLocaleManager.createLocalizedConfigAndContext(
            base = baseContext,
            language = language,
            baseConfig = baseConfig
        )
    }
    CompositionLocalProvider(
        LocalConfiguration provides localizedConfig,
        LocalContext provides localizedContext,
        content = content
    )
}
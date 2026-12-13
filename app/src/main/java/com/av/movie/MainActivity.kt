package com.av.movie

import android.content.Context
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.tooling.preview.Preview
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.av.movie.core.localization.AppLocaleManager
import com.av.movie.core.localization.ProvideAppLocale
import com.av.movie.domain.analytics.AnalyticsEvent
import com.av.movie.domain.analytics.AnalyticsTracker
import com.av.movie.domain.analytics.AnalyticsUserProperties
import com.av.movie.domain.repository.LanguageRepository
import com.av.movie.domain.repository.ThemeRepository
import com.av.movie.domain.repository.VipRepository
import com.av.movie.presentation.analytics.LocalAnalyticsTracker
import com.av.movie.presentation.components.LocalVipAccess
import com.av.movie.presentation.navigation.AVMovieNavGraph
import com.av.movie.ui.theme.AVMovieTheme
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    @Inject
    lateinit var languageRepository: LanguageRepository

    @Inject
    lateinit var themeRepository: ThemeRepository

    @Inject
    lateinit var analyticsTracker: AnalyticsTracker

    @Inject
    lateinit var vipRepository: VipRepository

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(AppLocaleManager.applyLocaleToBaseContext(newBase))
    }

    @OptIn(ExperimentalComposeUiApi::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) {
            val initialLanguage = languageRepository.currentLanguage.value.code
            val initialThemeMode = themeRepository.currentThemeMode.value.code
            analyticsTracker.setUserProperty(AnalyticsUserProperties.APP_LANGUAGE, initialLanguage)
            analyticsTracker.setUserProperty(AnalyticsUserProperties.THEME_MODE, initialThemeMode)
            analyticsTracker.track(
                AnalyticsEvent.AppOpen(
                    language = initialLanguage,
                    themeMode = initialThemeMode
                )
            )
        }
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )
        setContent {
            val currentLanguage by languageRepository.currentLanguage.collectAsStateWithLifecycle()
            val currentThemeMode by themeRepository.currentThemeMode.collectAsStateWithLifecycle()
            val vipAccess by vipRepository.accessState.collectAsStateWithLifecycle()
            val isDarkTheme = currentThemeMode.resolveIsDarkTheme(isSystemInDarkTheme())
            CompositionLocalProvider(
                LocalAnalyticsTracker provides analyticsTracker,
                LocalVipAccess provides vipAccess
            ) {
                ProvideAppLocale(language = currentLanguage) {
                    AVMovieTheme(darkTheme = isDarkTheme) {
                        Box(
                            modifier = Modifier.semantics {
                                testTagsAsResourceId = true
                            }
                        ) {
                            AVMovieNavGraph()
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun Greeting(name: String, modifier: Modifier = Modifier) {
    Text(
        text = "Hello $name!",
        modifier = modifier
    )
}

@Preview(showBackground = true)
@Composable
fun GreetingPreview() {
    AVMovieTheme {
        Greeting("Android")
    }
}
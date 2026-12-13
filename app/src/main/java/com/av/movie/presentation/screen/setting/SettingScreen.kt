package com.av.movie.presentation.screen.setting

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.av.avmovie.R
import com.av.movie.core.localization.ProvideCurrentAppLocale
import com.av.movie.domain.analytics.AnalyticsScreenNames
import com.av.movie.domain.model.AppLanguage
import com.av.movie.domain.model.AppThemeMode
import com.av.movie.domain.model.ReviewLanguageMode
import com.av.movie.presentation.analytics.TrackScreenView
import com.av.movie.presentation.testing.TestTags
import com.av.movie.ui.theme.AVMovieTheme
import com.av.movie.ui.theme.LocalAVMovieColors
import com.av.movie.ui.theme.UrbanistFontFamily

@Composable
fun SettingScreenVM(
    modifier: Modifier = Modifier,
    onFeedbackClick: () -> Unit = {},
    viewModel: SettingViewModel = hiltViewModel()
) {
    TrackScreenView(AnalyticsScreenNames.SETTING)
    val currentLanguage by viewModel.currentLanguage.collectAsStateWithLifecycle()
    val currentThemeMode by viewModel.currentThemeMode.collectAsStateWithLifecycle()
    val currentReviewLanguageMode by viewModel.currentReviewLanguageMode.collectAsStateWithLifecycle()
    val canChangeTheme by viewModel.canChangeTheme.collectAsStateWithLifecycle()

    SettingScreen(
        currentLanguage = currentLanguage,
        currentThemeMode = currentThemeMode,
        currentReviewLanguageMode = currentReviewLanguageMode,
        appVersion = viewModel.appVersion,
        onLanguageSelected = viewModel::onLanguageSelected,
        onThemeModeSelected = viewModel::onThemeModeSelected,
        onReviewLanguageModeSelected = viewModel::onReviewLanguageModeSelected,
        canChangeTheme = canChangeTheme,
        showFeedback = viewModel.isFeedbackEnabled,
        onFeedbackClick = onFeedbackClick,
        modifier = modifier
    )
}

private enum class SettingItemType {
    LANGUAGE,
    REVIEW_LANGUAGE,
    THEME,
    FEEDBACK,
    APP_VERSION
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingScreen(
    currentLanguage: AppLanguage,
    currentThemeMode: AppThemeMode,
    appVersion: String,
    onLanguageSelected: (AppLanguage) -> Unit,
    onThemeModeSelected: (AppThemeMode) -> Unit,
    modifier: Modifier = Modifier,
    currentReviewLanguageMode: ReviewLanguageMode = ReviewLanguageMode.DEFAULT,
    onReviewLanguageModeSelected: (ReviewLanguageMode) -> Unit = {},
    canChangeTheme: Boolean = false,
    showFeedback: Boolean = false,
    onFeedbackClick: () -> Unit = {}
) {
    var showLanguageSheet by remember { mutableStateOf(false) }
    var showReviewLanguageSheet by remember { mutableStateOf(false) }
    var showThemeSheet by remember { mutableStateOf(false) }
    val uriHandler = LocalUriHandler.current

    Column(
        modifier = modifier
            .testTag(TestTags.SETTING_SCREEN)
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        CenterAlignedTopAppBar(
            title = {
                Text(
                    text = stringResource(R.string.setting_title),
                    fontFamily = UrbanistFontFamily,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.testTag(TestTags.SETTING_TITLE)
                )
            },
            windowInsets = WindowInsets(0, 0, 0, 0),
            colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                containerColor = MaterialTheme.colorScheme.background,
                titleContentColor = MaterialTheme.colorScheme.onBackground
            )
        )

        Column(
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 16.dp)
        ) {
            if (showFeedback) {
                val topSectionItems = buildList {
                    add(SettingItemType.LANGUAGE)
                    add(SettingItemType.REVIEW_LANGUAGE)
                    if (canChangeTheme) add(SettingItemType.THEME)
                }
                SettingItemsSectionCard(
                    items = topSectionItems,
                    currentLanguage = currentLanguage,
                    currentReviewLanguageMode = currentReviewLanguageMode,
                    currentThemeMode = currentThemeMode,
                    appVersion = appVersion,
                    onLanguageClick = { showLanguageSheet = true },
                    onReviewLanguageClick = { showReviewLanguageSheet = true },
                    onThemeClick = { showThemeSheet = true },
                    onFeedbackClick = onFeedbackClick,
                    modifier = Modifier.testTag(TestTags.SETTING_SECTION_LANGUAGE)
                )

                SettingItemsSectionCard(
                    items = listOf(SettingItemType.FEEDBACK, SettingItemType.APP_VERSION),
                    currentLanguage = currentLanguage,
                    currentReviewLanguageMode = currentReviewLanguageMode,
                    currentThemeMode = currentThemeMode,
                    appVersion = appVersion,
                    onLanguageClick = { showLanguageSheet = true },
                    onReviewLanguageClick = { showReviewLanguageSheet = true },
                    onThemeClick = { showThemeSheet = true },
                    onFeedbackClick = onFeedbackClick,
                    modifier = Modifier.testTag(TestTags.SETTING_SECTION_GENERAL)
                )
            } else {
                // Release 1 combines all visible items into a single section card when Feedback is hidden.
                val unifiedItems = buildList {
                    add(SettingItemType.LANGUAGE)
                    add(SettingItemType.REVIEW_LANGUAGE)
                    if (canChangeTheme) add(SettingItemType.THEME)
                    add(SettingItemType.APP_VERSION)
                }
                SettingItemsSectionCard(
                    items = unifiedItems,
                    currentLanguage = currentLanguage,
                    currentReviewLanguageMode = currentReviewLanguageMode,
                    currentThemeMode = currentThemeMode,
                    appVersion = appVersion,
                    onLanguageClick = { showLanguageSheet = true },
                    onReviewLanguageClick = { showReviewLanguageSheet = true },
                    onThemeClick = { showThemeSheet = true },
                    onFeedbackClick = onFeedbackClick,
                    modifier = Modifier.testTag(TestTags.SETTING_SECTION_GENERAL)
                )
            }
        }

        TmdbAttributionFooter(
            onClick = { runCatching { uriHandler.openUri(TMDB_WEBSITE_URL) } },
            modifier = Modifier.testTag(TestTags.SETTING_TMDB_ATTRIBUTION_FOOTER)
        )
    }

    if (showLanguageSheet) {
        LanguagePickerBottomSheet(
            currentLanguage = currentLanguage,
            onSelectLanguage = onLanguageSelected,
            onDismiss = { showLanguageSheet = false }
        )
    }

    if (showReviewLanguageSheet) {
        ReviewLanguagePickerBottomSheet(
            currentMode = currentReviewLanguageMode,
            onSelectMode = onReviewLanguageModeSelected,
            onDismiss = { showReviewLanguageSheet = false }
        )
    }

    if (showThemeSheet && canChangeTheme) {
        ThemePickerBottomSheet(
            currentThemeMode = currentThemeMode,
            onSelectThemeMode = onThemeModeSelected,
            onDismiss = { showThemeSheet = false }
        )
    }
}

@Composable
private fun SettingItemsSectionCard(
    items: List<SettingItemType>,
    currentLanguage: AppLanguage,
    currentReviewLanguageMode: ReviewLanguageMode,
    currentThemeMode: AppThemeMode,
    appVersion: String,
    onLanguageClick: () -> Unit,
    onReviewLanguageClick: () -> Unit,
    onThemeClick: () -> Unit,
    onFeedbackClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    SettingsSectionCard(modifier = modifier) {
        items.forEachIndexed { index, item ->
            when (item) {
                SettingItemType.LANGUAGE -> SettingRowItem(
                    iconRes = R.drawable.ic_settings_language,
                    title = stringResource(R.string.setting_language_label),
                    trailingValue = null,
                    showChevron = true,
                    onClick = onLanguageClick,
                    modifier = Modifier.testTag(TestTags.SETTING_LANGUAGE_ITEM)
                )

                SettingItemType.REVIEW_LANGUAGE -> SettingRowItem(
                    iconRes = R.drawable.ic_settings_review_language,
                    title = stringResource(R.string.setting_review_language_label),
                    trailingValue = null,
                    showChevron = true,
                    onClick = onReviewLanguageClick,
                    modifier = Modifier.testTag(TestTags.SETTING_REVIEW_LANGUAGE_ITEM)
                )

                SettingItemType.THEME -> SettingRowItem(
                    iconRes = R.drawable.ic_settings_theme,
                    title = stringResource(R.string.setting_theme_label),
                    trailingValue = stringResource(currentThemeMode.labelRes()),
                    showChevron = true,
                    onClick = onThemeClick,
                    modifier = Modifier.testTag(TestTags.SETTING_THEME_ITEM)
                )

                SettingItemType.FEEDBACK -> SettingRowItem(
                    iconRes = R.drawable.ic_settings_feedback,
                    title = stringResource(R.string.setting_feedback_label),
                    trailingValue = null,
                    showChevron = true,
                    onClick = onFeedbackClick,
                    modifier = Modifier.testTag(TestTags.SETTING_FEEDBACK_ITEM)
                )

                SettingItemType.APP_VERSION -> SettingRowItem(
                    iconRes = R.drawable.ic_settings_version,
                    title = stringResource(R.string.setting_app_version_label),
                    trailingValue = appVersion,
                    showChevron = false,
                    onClick = null,
                    modifier = Modifier.testTag(TestTags.SETTING_APP_VERSION_ITEM)
                )
            }

            if (index < items.lastIndex) {
                HorizontalDivider(
                    thickness = 1.dp,
                    color = MaterialTheme.colorScheme.outline,
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
            }
        }
    }
}

@Composable
private fun SettingsSectionCard(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    val shape = RoundedCornerShape(16.dp)
    Surface(
        shape = shape,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, LocalAVMovieColors.current.accentGradient),
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            content = content
        )
    }
}

@Composable
private fun SettingRowItem(
    @DrawableRes iconRes: Int,
    title: String,
    trailingValue: String?,
    showChevron: Boolean,
    onClick: (() -> Unit)?,
    modifier: Modifier = Modifier
) {
    val rowModifier = modifier
        .fillMaxWidth()
        .heightIn(min = 56.dp)
        .let { base ->
            if (onClick != null) base.clickable(onClick = onClick) else base
        }
        .padding(horizontal = 16.dp, vertical = 14.dp)

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = rowModifier
    ) {
        Icon(
            painter = painterResource(id = iconRes),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.size(24.dp)
        )

        Spacer(modifier = Modifier.width(16.dp))

        Text(
            text = title,
            fontFamily = UrbanistFontFamily,
            fontSize = 16.sp,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )

        if (trailingValue != null) {
            Spacer(modifier = Modifier.width(12.dp))
            Text(
                text = trailingValue,
                fontFamily = UrbanistFontFamily,
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        if (showChevron) {
            Spacer(modifier = Modifier.width(8.dp))
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(22.dp)
            )
        }
    }
}

private const val TMDB_WEBSITE_URL = "https://www.themoviedb.org/"
private const val TMDB_LOGO_ASPECT_RATIO = 273.42f / 35.52f

@Composable
private fun TmdbAttributionFooter(
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 12.dp)
    ) {
        Image(
            painter = painterResource(id = R.drawable.ic_tmdb_logo),
            contentDescription = stringResource(R.string.setting_tmdb_logo_cd),
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .width(96.dp)
                .aspectRatio(TMDB_LOGO_ASPECT_RATIO)
        )

        Spacer(modifier = Modifier.width(12.dp))

        Text(
            text = stringResource(R.string.setting_tmdb_attribution_notice),
            fontFamily = UrbanistFontFamily,
            fontSize = 11.sp,
            lineHeight = 15.sp,
            fontWeight = FontWeight.Normal,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f)
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LanguagePickerBottomSheet(
    currentLanguage: AppLanguage,
    onSelectLanguage: (AppLanguage) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onSurface,
        modifier = modifier
    ) {
        ProvideCurrentAppLocale(modifier = Modifier.testTag(TestTags.SETTING_LANGUAGE_SHEET)) {
            LanguagePickerSheetContent(
                currentLanguage = currentLanguage,
                onSelectLanguage = { language ->
                    onSelectLanguage(language)
                    onDismiss()
                }
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ReviewLanguagePickerBottomSheet(
    currentMode: ReviewLanguageMode,
    onSelectMode: (ReviewLanguageMode) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onSurface,
        modifier = modifier
    ) {
        ProvideCurrentAppLocale(modifier = Modifier.testTag(TestTags.SETTING_REVIEW_LANGUAGE_SHEET)) {
            ReviewLanguagePickerSheetContent(
                currentMode = currentMode,
                onSelectMode = { mode ->
                    onSelectMode(mode)
                    onDismiss()
                }
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ThemePickerBottomSheet(
    currentThemeMode: AppThemeMode,
    onSelectThemeMode: (AppThemeMode) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onSurface,
        modifier = modifier
    ) {
        ProvideCurrentAppLocale(modifier = Modifier.testTag(TestTags.SETTING_THEME_SHEET)) {
            ThemePickerSheetContent(
                currentThemeMode = currentThemeMode,
                onSelectThemeMode = { themeMode ->
                    onSelectThemeMode(themeMode)
                    onDismiss()
                }
            )
        }
    }
}

@Composable
internal fun LanguagePickerSheetContent(
    currentLanguage: AppLanguage,
    onSelectLanguage: (AppLanguage) -> Unit,
    modifier: Modifier = Modifier
) {
    SettingsPickerSheetContent(
        titleRes = R.string.setting_language_picker_title,
        options = AppLanguage.entries,
        selectedOption = currentLanguage,
        labelResFor = { it.labelRes() },
        tagFor = { TestTags.settingLanguageOption(it.code) },
        onSelectOption = onSelectLanguage,
        modifier = modifier
    )
}

@Composable
internal fun ReviewLanguagePickerSheetContent(
    currentMode: ReviewLanguageMode,
    onSelectMode: (ReviewLanguageMode) -> Unit,
    modifier: Modifier = Modifier
) {
    SettingsPickerSheetContent(
        titleRes = R.string.setting_review_language_picker_title,
        options = ReviewLanguageMode.entries,
        selectedOption = currentMode,
        labelResFor = { it.labelRes() },
        tagFor = { TestTags.settingReviewLanguageOption(it.code) },
        onSelectOption = onSelectMode,
        modifier = modifier
    )
}

@Composable
internal fun ThemePickerSheetContent(
    currentThemeMode: AppThemeMode,
    onSelectThemeMode: (AppThemeMode) -> Unit,
    modifier: Modifier = Modifier
) {
    SettingsPickerSheetContent(
        titleRes = R.string.setting_theme_picker_title,
        options = AppThemeMode.entries,
        selectedOption = currentThemeMode,
        labelResFor = { it.labelRes() },
        tagFor = { TestTags.settingThemeOption(it.code) },
        onSelectOption = onSelectThemeMode,
        modifier = modifier
    )
}

@Composable
private fun <T> SettingsPickerSheetContent(
    @StringRes titleRes: Int,
    options: List<T>,
    selectedOption: T,
    labelResFor: (T) -> Int,
    tagFor: (T) -> String,
    onSelectOption: (T) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
    ) {
        Text(
            text = stringResource(titleRes),
            fontFamily = UrbanistFontFamily,
            fontSize = 19.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier
                .align(Alignment.CenterHorizontally)
                .padding(bottom = 14.dp)
        )

        HorizontalDivider(
            color = MaterialTheme.colorScheme.outline,
            modifier = Modifier.padding(horizontal = 20.dp)
        )

        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 16.dp)
        ) {
            options.forEach { option ->
                SettingsPickerOptionRow(
                    label = stringResource(labelResFor(option)),
                    isSelected = option == selectedOption,
                    onClick = { onSelectOption(option) },
                    modifier = Modifier.testTag(tagFor(option))
                )
            }
        }
    }
}

@Composable
private fun SettingsPickerOptionRow(
    label: String,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(12.dp)
    val accentColor = MaterialTheme.colorScheme.primary

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(
                color = if (isSelected) {
                    accentColor.copy(alpha = 0.12f)
                } else {
                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                }
            )
            .border(
                width = if (isSelected) 1.5.dp else 1.dp,
                color = if (isSelected) accentColor else MaterialTheme.colorScheme.outline,
                shape = shape
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp)
    ) {
        Text(
            text = label,
            fontFamily = UrbanistFontFamily,
            fontSize = 16.sp,
            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
            color = if (isSelected) accentColor else MaterialTheme.colorScheme.onSurface
        )

        if (isSelected) {
            Icon(
                imageVector = Icons.Filled.CheckCircle,
                contentDescription = stringResource(R.string.common_checked),
                tint = accentColor,
                modifier = Modifier.size(22.dp)
            )
        }
    }
}

@StringRes
private fun AppLanguage.labelRes(): Int = when (this) {
    AppLanguage.VIETNAMESE -> R.string.language_vietnamese
    AppLanguage.ENGLISH -> R.string.language_english
}

@StringRes
private fun AppThemeMode.labelRes(): Int = when (this) {
    AppThemeMode.LIGHT -> R.string.theme_light
    AppThemeMode.DARK -> R.string.theme_dark
    AppThemeMode.SYSTEM -> R.string.theme_system
}

@StringRes
private fun ReviewLanguageMode.labelRes(): Int = when (this) {
    ReviewLanguageMode.APP_LANGUAGE -> R.string.review_language_app
    ReviewLanguageMode.ALL_LANGUAGES -> R.string.review_language_all
}

@Preview(showBackground = true)
@Composable
private fun SettingScreenLightPreview() {
    AVMovieTheme(darkTheme = false) {
        SettingScreen(
            currentLanguage = AppLanguage.VIETNAMESE,
            currentThemeMode = AppThemeMode.LIGHT,
            appVersion = "1.0",
            canChangeTheme = false,
            showFeedback = false,
            onLanguageSelected = {},
            onThemeModeSelected = {}
        )
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF181A20)
@Composable
private fun SettingScreenDarkPreview() {
    AVMovieTheme(darkTheme = true) {
        SettingScreen(
            currentLanguage = AppLanguage.ENGLISH,
            currentThemeMode = AppThemeMode.DARK,
            appVersion = "1.0",
            canChangeTheme = true,
            showFeedback = false,
            onLanguageSelected = {},
            onThemeModeSelected = {}
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun LanguagePickerSheetLightPreview() {
    AVMovieTheme(darkTheme = false) {
        LanguagePickerSheetContent(
            currentLanguage = AppLanguage.VIETNAMESE,
            onSelectLanguage = {}
        )
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF1F222A)
@Composable
private fun LanguagePickerSheetDarkPreview() {
    AVMovieTheme(darkTheme = true) {
        LanguagePickerSheetContent(
            currentLanguage = AppLanguage.ENGLISH,
            onSelectLanguage = {}
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun ThemePickerSheetLightPreview() {
    AVMovieTheme(darkTheme = false) {
        ThemePickerSheetContent(
            currentThemeMode = AppThemeMode.LIGHT,
            onSelectThemeMode = {}
        )
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF1F222A)
@Composable
private fun ThemePickerSheetDarkPreview() {
    AVMovieTheme(darkTheme = true) {
        ThemePickerSheetContent(
            currentThemeMode = AppThemeMode.DARK,
            onSelectThemeMode = {}
        )
    }
}
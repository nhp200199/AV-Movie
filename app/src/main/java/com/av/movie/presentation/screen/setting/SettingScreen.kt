package com.av.movie.presentation.screen.setting

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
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
import com.av.movie.domain.model.AppLanguage
import com.av.movie.presentation.testing.TestTags
import com.av.movie.ui.theme.AVMovieTheme
import com.av.movie.ui.theme.BrandGradient
import com.av.movie.ui.theme.BrandPrimary
import com.av.movie.ui.theme.UrbanistFontFamily

@Composable
fun SettingScreenVM(
    modifier: Modifier = Modifier,
    onFeedbackClick: () -> Unit = {},
    viewModel: SettingViewModel = hiltViewModel()
) {
    val currentLanguage by viewModel.currentLanguage.collectAsStateWithLifecycle()

    SettingScreen(
        currentLanguage = currentLanguage,
        appVersion = viewModel.appVersion,
        onLanguageSelected = viewModel::onLanguageSelected,
        onFeedbackClick = onFeedbackClick,
        modifier = modifier
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingScreen(
    currentLanguage: AppLanguage,
    appVersion: String,
    onLanguageSelected: (AppLanguage) -> Unit,
    modifier: Modifier = Modifier,
    onFeedbackClick: () -> Unit = {}
) {
    var showLanguageSheet by remember { mutableStateOf(false) }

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
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 16.dp)
        ) {
            SettingsSectionCard(
                modifier = Modifier.testTag(TestTags.SETTING_SECTION_LANGUAGE)
            ) {
                SettingRowItem(
                    iconRes = R.drawable.ic_settings_language,
                    title = stringResource(R.string.setting_language_label),
                    trailingValue = stringResource(currentLanguage.labelRes()),
                    showChevron = true,
                    onClick = { showLanguageSheet = true },
                    modifier = Modifier.testTag(TestTags.SETTING_LANGUAGE_ITEM)
                )
            }

            SettingsSectionCard(
                modifier = Modifier.testTag(TestTags.SETTING_SECTION_GENERAL)
            ) {
                SettingRowItem(
                    iconRes = R.drawable.ic_settings_feedback,
                    title = stringResource(R.string.setting_feedback_label),
                    trailingValue = null,
                    showChevron = true,
                    onClick = onFeedbackClick,
                    modifier = Modifier.testTag(TestTags.SETTING_FEEDBACK_ITEM)
                )

                HorizontalDivider(
                    thickness = 1.dp,
                    color = MaterialTheme.colorScheme.outline,
                    modifier = Modifier.padding(horizontal = 16.dp)
                )

                SettingRowItem(
                    iconRes = R.drawable.ic_settings_version,
                    title = stringResource(R.string.setting_app_version_label),
                    trailingValue = appVersion,
                    showChevron = false,
                    onClick = null,
                    modifier = Modifier.testTag(TestTags.SETTING_APP_VERSION_ITEM)
                )
            }
        }
    }

    if (showLanguageSheet) {
        LanguagePickerBottomSheet(
            currentLanguage = currentLanguage,
            onSelectLanguage = onLanguageSelected,
            onDismiss = { showLanguageSheet = false }
        )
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
        border = BorderStroke(1.dp, BrandGradient),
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
        modifier = modifier.testTag(TestTags.SETTING_LANGUAGE_SHEET)
    ) {
        LanguagePickerSheetContent(
            currentLanguage = currentLanguage,
            onSelectLanguage = { language ->
                onSelectLanguage(language)
                onDismiss()
            }
        )
    }
}

@Composable
internal fun LanguagePickerSheetContent(
    currentLanguage: AppLanguage,
    onSelectLanguage: (AppLanguage) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
    ) {
        Text(
            text = stringResource(R.string.setting_language_picker_title),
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
            AppLanguage.entries.forEach { language ->
                LanguagePickerItem(
                    language = language,
                    isSelected = language == currentLanguage,
                    onClick = { onSelectLanguage(language) }
                )
            }
        }
    }
}

@Composable
private fun LanguagePickerItem(
    language: AppLanguage,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(12.dp)

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = modifier
            .testTag(TestTags.settingLanguageOption(language.code))
            .fillMaxWidth()
            .clip(shape)
            .background(
                color = if (isSelected) {
                    BrandPrimary.copy(alpha = 0.12f)
                } else {
                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                }
            )
            .border(
                width = if (isSelected) 1.5.dp else 1.dp,
                color = if (isSelected) BrandPrimary else MaterialTheme.colorScheme.outline,
                shape = shape
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp)
    ) {
        Text(
            text = stringResource(language.labelRes()),
            fontFamily = UrbanistFontFamily,
            fontSize = 16.sp,
            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
            color = if (isSelected) BrandPrimary else MaterialTheme.colorScheme.onSurface
        )

        if (isSelected) {
            Icon(
                imageVector = Icons.Filled.CheckCircle,
                contentDescription = stringResource(R.string.common_checked),
                tint = BrandPrimary,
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

@Preview(showBackground = true)
@Composable
private fun SettingScreenLightPreview() {
    AVMovieTheme(darkTheme = false) {
        SettingScreen(
            currentLanguage = AppLanguage.VIETNAMESE,
            appVersion = "1.0",
            onLanguageSelected = {}
        )
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF181A20)
@Composable
private fun SettingScreenDarkPreview() {
    AVMovieTheme(darkTheme = true) {
        SettingScreen(
            currentLanguage = AppLanguage.ENGLISH,
            appVersion = "1.0",
            onLanguageSelected = {}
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
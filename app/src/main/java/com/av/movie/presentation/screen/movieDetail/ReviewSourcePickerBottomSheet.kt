package com.av.movie.presentation.screen.movieDetail

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.av.avmovie.R
import com.av.movie.core.localization.ProvideCurrentAppLocale
import com.av.movie.core.utils.extractYouTubeVideoId
import com.av.movie.core.utils.getYouTubeThumbnailUrl
import com.av.movie.domain.model.ReviewLanguageSectionType
import com.av.movie.domain.model.ReviewSource
import com.av.movie.domain.model.ReviewSourceLanguageGroup
import com.av.movie.presentation.testing.TestTags
import com.av.movie.ui.theme.AVMovieTheme

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReviewSourcePickerBottomSheet(
    sources: List<ReviewSource>,
    selectedSourceId: String?,
    onSelectSource: (ReviewSource) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    languageGroups: List<ReviewSourceLanguageGroup> = emptyList()
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onSurface,
        modifier = modifier
    ) {
        ProvideCurrentAppLocale(modifier = Modifier.testTag(TestTags.MOVIE_DETAIL_REVIEW_PICKER_SHEET)) {
            ReviewSourcePickerSheetContent(
                sources = sources,
                languageGroups = languageGroups,
                selectedSourceId = selectedSourceId,
                onSelectSource = { source ->
                    onSelectSource(source)
                    onDismiss()
                }
            )
        }
    }
}

@Composable
internal fun ReviewSourcePickerSheetContent(
    sources: List<ReviewSource>,
    selectedSourceId: String?,
    onSelectSource: (ReviewSource) -> Unit,
    modifier: Modifier = Modifier,
    languageGroups: List<ReviewSourceLanguageGroup> = emptyList()
) {
    val effectiveGroups = if (languageGroups.isNotEmpty()) {
        languageGroups
    } else if (sources.isNotEmpty()) {
        listOf(
            ReviewSourceLanguageGroup(
                sectionType = ReviewLanguageSectionType.APP_LANGUAGE,
                languageCode = null,
                sources = sources
            )
        )
    } else {
        emptyList()
    }
    val showSectionHeaders = effectiveGroups.size > 1

    Column(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
    ) {
        Text(
            text = stringResource(R.string.review_source_picker_title),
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

        LazyColumn(
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            effectiveGroups.forEachIndexed { groupIndex, group ->
                if (showSectionHeaders) {
                    item(key = "header_${group.sectionType.name}_$groupIndex") {
                        Text(
                            text = group.resolveHeaderTitle(),
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(
                                top = if (groupIndex == 0) 0.dp else 8.dp
                            )
                        )
                    }
                }

                items(
                    items = group.sources,
                    key = { it.id }
                ) { source ->
                    ReviewSourcePickerItem(
                        source = source,
                        isSelected = source.id == selectedSourceId,
                        onClick = { onSelectSource(source) }
                    )
                }
            }
        }
    }
}

@Composable
private fun ReviewSourceLanguageGroup.resolveHeaderTitle(): String = when (languageCode) {
    "vi" -> stringResource(R.string.language_vietnamese)
    "en" -> stringResource(R.string.language_english)
    else -> stringResource(R.string.review_source_section_other_languages)
}

@Composable
private fun ReviewSourcePickerItem(
    source: ReviewSource,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(12.dp)
    val accentColor = MaterialTheme.colorScheme.primary
    val videoId = source.videoId.ifBlank { extractYouTubeVideoId(source.youtubeUrl).orEmpty() }
    val thumbnailUrl = source.thumbnailUrl.ifBlank { getYouTubeThumbnailUrl(videoId) }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = modifier
            .testTag(TestTags.movieDetailReviewSourceItem(source.id))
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
            .padding(10.dp)
    ) {
        val backdropPlaceholder = painterResource(id = R.drawable.placeholder_movie_backdrop)
        AsyncImage(
            model = thumbnailUrl,
            contentDescription = source.title,
            placeholder = backdropPlaceholder,
            error = backdropPlaceholder,
            fallback = backdropPlaceholder,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .width(112.dp)
                .aspectRatio(16f / 9f)
                .clip(RoundedCornerShape(8.dp))
        )

        Column(
            verticalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier.weight(1f)
        ) {
            Text(
                text = source.title,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = source.channelName,
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        if (isSelected) {
            Icon(
                imageVector = Icons.Filled.CheckCircle,
                contentDescription = stringResource(R.string.review_source_selected_cd),
                tint = accentColor,
                modifier = Modifier.size(22.dp)
            )
        }
    }
}

private val previewReviewSources = listOf(
    ReviewSource(
        id = "review_1",
        title = "Review Gladiator II: Phân tích cốt truyện & Điểm sáng",
        channelName = "Phê Phim",
        youtubeUrl = "https://www.youtube.com/watch?v=_ZBYN01c7OM",
        videoId = "_ZBYN01c7OM"
    ),
    ReviewSource(
        id = "review_2",
        title = "Đánh giá chi tiết Gladiator II — Có đáng xem?",
        channelName = "W2W Movie",
        youtubeUrl = "https://www.youtube.com/watch?v=uwd0uX0h1Mc",
        videoId = "uwd0uX0h1Mc"
    )
)

@Preview(showBackground = true)
@Composable
private fun ReviewSourcePickerSheetLightPreview() {
    AVMovieTheme(darkTheme = false) {
        ReviewSourcePickerSheetContent(
            sources = previewReviewSources,
            selectedSourceId = "review_1",
            onSelectSource = {}
        )
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF1F222A)
@Composable
private fun ReviewSourcePickerSheetDarkPreview() {
    AVMovieTheme(darkTheme = true) {
        ReviewSourcePickerSheetContent(
            sources = previewReviewSources,
            selectedSourceId = "review_2",
            onSelectSource = {}
        )
    }
}
package com.av.movie.presentation.screen.movieDetail

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.av.avmovie.R
import com.av.movie.domain.model.ReviewSource
import com.av.movie.presentation.testing.TestTags
import com.av.movie.ui.theme.AVMovieTheme
import com.av.movie.ui.theme.LocalAVMovieColors

@Composable
fun ReviewSourceSection(
    state: ReviewSourcesUiState,
    onChangeSourceClick: () -> Unit,
    modifier: Modifier = Modifier,
    onShowOtherLanguageReviewsClick: () -> Unit = {}
) {
    val selectedSource = state.selectedSource
    val shape = RoundedCornerShape(12.dp)

    Column(
        modifier = modifier
            .testTag(TestTags.MOVIE_DETAIL_REVIEW_SECTION)
            .fillMaxWidth()
    ) {
        Text(
            text = stringResource(R.string.review_source_title),
            fontSize = 15.sp,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onBackground
        )

        Spacer(modifier = Modifier.height(8.dp))

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .clip(shape)
                .background(MaterialTheme.colorScheme.surface)
                .border(
                    width = 1.dp,
                    brush = LocalAVMovieColors.current.accentGradient,
                    shape = shape
                )
                .padding(horizontal = 14.dp, vertical = 12.dp)
        ) {
            when {
                state.isLoading && selectedSource == null -> {
                    CircularProgressIndicator(
                        color = MaterialTheme.colorScheme.primary,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = stringResource(R.string.review_source_loading),
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                }

                selectedSource != null -> {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(3.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            text = selectedSource.title,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onBackground,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = selectedSource.channelName,
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    IconButton(
                        onClick = onChangeSourceClick,
                        modifier = Modifier
                            .testTag(TestTags.MOVIE_DETAIL_CHANGE_REVIEW_SOURCE_BUTTON)
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f))
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.List,
                            contentDescription = stringResource(R.string.review_source_switch_cd),
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                state.hasOtherLanguageSources -> {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            text = stringResource(R.string.review_source_other_languages_prompt),
                            fontSize = 13.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .testTag(TestTags.MOVIE_DETAIL_REVIEW_OTHER_LANGUAGES_BUTTON)
                                .clip(RoundedCornerShape(50))
                                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f))
                                .clickable(onClick = onShowOtherLanguageReviewsClick)
                                .padding(horizontal = 14.dp, vertical = 8.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.review_source_show_other_languages),
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }

                else -> {
                    Text(
                        text = stringResource(R.string.review_source_empty),
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun ReviewSourceSectionLightPreview() {
    AVMovieTheme(darkTheme = false) {
        ReviewSourceSection(
            state = ReviewSourcesUiState(
                sources = listOf(
                    ReviewSource(
                        id = "review_1",
                        title = "Review Gladiator II: Phân tích cốt truyện & Điểm sáng",
                        channelName = "Phê Phim",
                        youtubeUrl = "https://www.youtube.com/watch?v=_ZBYN01c7OM",
                        videoId = "_ZBYN01c7OM"
                    )
                ),
                selectedSourceId = "review_1"
            ),
            onChangeSourceClick = {},
            modifier = Modifier.padding(16.dp)
        )
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF181A20)
@Composable
private fun ReviewSourceSectionDarkPreview() {
    AVMovieTheme(darkTheme = true) {
        ReviewSourceSection(
            state = ReviewSourcesUiState(
                sources = listOf(
                    ReviewSource(
                        id = "review_1",
                        title = "Review Gladiator II: Phân tích cốt truyện & Điểm sáng điện ảnh",
                        channelName = "Phê Phim",
                        youtubeUrl = "https://www.youtube.com/watch?v=_ZBYN01c7OM",
                        videoId = "_ZBYN01c7OM"
                    )
                ),
                selectedSourceId = "review_1"
            ),
            onChangeSourceClick = {},
            modifier = Modifier.padding(16.dp)
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun ReviewSourceSectionEmptyPreview() {
    AVMovieTheme(darkTheme = false) {
        ReviewSourceSection(
            state = ReviewSourcesUiState(),
            onChangeSourceClick = {},
            modifier = Modifier.padding(16.dp)
        )
    }
}
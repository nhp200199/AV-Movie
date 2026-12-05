package com.av.movie.data.repository

import com.av.movie.core.utils.extractYouTubeVideoId
import com.av.movie.data.model.ResultData
import com.av.movie.domain.model.ReviewSource
import com.av.movie.domain.repository.ReviewRepository
import javax.inject.Inject

class MockReviewRepositoryImp @Inject constructor() : ReviewRepository {

    override suspend fun getReviewSources(
        movieId: Int,
        movieTitle: String
    ): ResultData<List<ReviewSource>, String> {
        val displayTitle = movieTitle.trim().ifEmpty { DEFAULT_MOVIE_TITLE }
        val sources = REVIEW_TEMPLATES.mapIndexed { index, template ->
            val resolvedVideoId = extractYouTubeVideoId(template.youtubeUrl) ?: template.videoId
            ReviewSource(
                id = "review_${movieId}_${index + 1}",
                title = template.titleFormatter(displayTitle),
                channelName = template.channelName,
                youtubeUrl = template.youtubeUrl,
                videoId = resolvedVideoId
            )
        }
        return ResultData.Success(sources)
    }

    private data class ReviewTemplate(
        val channelName: String,
        val videoId: String,
        val titleFormatter: (String) -> String
    ) {
        val youtubeUrl: String
            get() = "https://www.youtube.com/watch?v=$videoId"
    }

    private companion object {
        const val DEFAULT_MOVIE_TITLE = "bộ phim này"

        val REVIEW_TEMPLATES = listOf(
            ReviewTemplate(
                channelName = "Phê Phim",
                videoId = "_ZBYN01c7OM",
                titleFormatter = { title -> "Review $title: Phân tích cốt truyện & Điểm sáng" }
            ),
            ReviewTemplate(
                channelName = "W2W Movie",
                videoId = "uwd0uX0h1Mc",
                titleFormatter = { title -> "Đánh giá chi tiết $title — Có đáng xem?" }
            ),
            ReviewTemplate(
                channelName = "CineVerse VN",
                videoId = "gGmaZCZz48g",
                titleFormatter = { title -> "Giải mã kịch bản & Chi tiết ẩn trong $title" }
            ),
            ReviewTemplate(
                channelName = "Academy Conversations",
                videoId = "lLl6Bx8coJ4",
                titleFormatter = { title -> "$title: Góc nhìn đạo diễn & Hậu trường điện ảnh" }
            )
        )
    }
}
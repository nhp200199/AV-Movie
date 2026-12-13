package com.av.movie.data.mapper

import com.av.movie.core.utils.buildYouTubeWatchUrl
import com.av.movie.core.utils.extractYouTubeVideoId
import com.av.movie.data.model.MovieRecapResponseDTO
import com.av.movie.data.model.MovieRecapVideoDTO
import com.av.movie.domain.model.ReviewSource
import com.av.movie.domain.model.normalizeLanguageCode
import javax.inject.Inject

class MovieRecapDTO2ReviewSources @Inject constructor() :
    Mapper<MovieRecapResponseDTO, @JvmSuppressWildcards List<ReviewSource>> {

    override fun map(input: MovieRecapResponseDTO): List<ReviewSource> {
        return input.videos.orEmpty()
            .sortedWith(
                compareByDescending<MovieRecapVideoDTO> { it.isEmbeddable }
                    .thenBy { it.rank }
            )
            .mapNotNull { item ->
                val resolvedVideoId = item.youtubeVideoId.trim()
                    .ifEmpty { extractYouTubeVideoId(item.youtubeUrl).orEmpty() }
                val resolvedUrl = buildYouTubeWatchUrl(
                    videoId = resolvedVideoId,
                    youtubeUrl = item.youtubeUrl
                )
                if (resolvedVideoId.isEmpty() || resolvedUrl.isEmpty()) {
                    return@mapNotNull null
                }

                ReviewSource(
                    id = "review_${input.tmdbId}_${item.rank}_$resolvedVideoId",
                    title = item.title.trim().ifEmpty { resolvedVideoId },
                    channelName = item.channelTitle.trim(),
                    youtubeUrl = resolvedUrl,
                    videoId = resolvedVideoId,
                    thumbnailUrl = item.thumbnailUrl.trim(),
                    durationSeconds = item.durationSeconds,
                    isEmbeddable = item.isEmbeddable,
                    language = normalizeLanguageCode(
                        item.language.ifBlank { input.resolvedLanguage.orEmpty() }
                    )
                )
            }
    }
}
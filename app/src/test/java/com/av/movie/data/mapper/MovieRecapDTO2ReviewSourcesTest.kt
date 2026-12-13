package com.av.movie.data.mapper

import com.av.movie.data.model.MovieRecapResponseDTO
import com.av.movie.data.model.MovieRecapVideoDTO
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MovieRecapDTO2ReviewSourcesTest {

    private val mapper = MovieRecapDTO2ReviewSources()

    @Test
    fun map_sortsByRankAndRetainsNonEmbeddableVideos() {
        val dto = MovieRecapResponseDTO(
            tmdbId = 558449,
            status = "ready",
            resolvedLanguage = "vi",
            nextRetryAt = null,
            videos = listOf(
                MovieRecapVideoDTO(
                    rank = 2,
                    youtubeVideoId = "uwd0uX0h1Mc",
                    youtubeUrl = "https://www.youtube.com/watch?v=uwd0uX0h1Mc",
                    title = "Review Rank 2 (Non-embeddable)",
                    channelTitle = "Channel B",
                    thumbnailUrl = "https://i.ytimg.com/vi/uwd0uX0h1Mc/hqdefault.jpg",
                    durationSeconds = 920,
                    language = "vi",
                    viewCount = 120000L,
                    commentCount = 300L,
                    isEmbeddable = false
                ),
                MovieRecapVideoDTO(
                    rank = 1,
                    youtubeVideoId = "dQw4w9WgXcQ",
                    youtubeUrl = "https://www.youtube.com/watch?v=dQw4w9WgXcQ",
                    title = "Tóm Tắt Phim Võ Sĩ Giác Đấu 2",
                    channelTitle = "Tóm Tắt Phim Hay",
                    thumbnailUrl = "https://i.ytimg.com/vi/dQw4w9WgXcQ/hqdefault.jpg",
                    durationSeconds = 1045,
                    language = "vi",
                    viewCount = 452000L,
                    commentCount = 612L,
                    isEmbeddable = true
                )
            )
        )

        val result = mapper.map(dto)

        assertEquals(2, result.size)

        val first = result[0]
        assertEquals("review_558449_1_dQw4w9WgXcQ", first.id)
        assertEquals("Tóm Tắt Phim Võ Sĩ Giác Đấu 2", first.title)
        assertEquals("Tóm Tắt Phim Hay", first.channelName)
        assertEquals("https://www.youtube.com/watch?v=dQw4w9WgXcQ", first.youtubeUrl)
        assertEquals("dQw4w9WgXcQ", first.videoId)
        assertEquals("https://i.ytimg.com/vi/dQw4w9WgXcQ/hqdefault.jpg", first.thumbnailUrl)
        assertEquals(1045, first.durationSeconds)
        assertTrue(first.isEmbeddable)

        val second = result[1]
        assertEquals("review_558449_2_uwd0uX0h1Mc", second.id)
        assertEquals("uwd0uX0h1Mc", second.videoId)
        assertFalse(second.isEmbeddable)
    }

    @Test
    fun map_resolvesMissingVideoIdOrUrlAndSkipsUnusableItems() {
        val dto = MovieRecapResponseDTO(
            tmdbId = 101,
            status = "ready",
            resolvedLanguage = "en",
            nextRetryAt = null,
            videos = listOf(
                MovieRecapVideoDTO(
                    rank = 1,
                    youtubeVideoId = "",
                    youtubeUrl = "https://youtu.be/_ZBYN01c7OM",
                    title = "URL only",
                    channelTitle = "Channel 1",
                    thumbnailUrl = "",
                    durationSeconds = 500,
                    isEmbeddable = true
                ),
                MovieRecapVideoDTO(
                    rank = 2,
                    youtubeVideoId = "gGmaZCZz48g",
                    youtubeUrl = "",
                    title = "ID only",
                    channelTitle = "Channel 2",
                    thumbnailUrl = "",
                    durationSeconds = 600,
                    isEmbeddable = false
                ),
                MovieRecapVideoDTO(
                    rank = 3,
                    youtubeVideoId = "",
                    youtubeUrl = "",
                    title = "Broken item",
                    channelTitle = "Unknown",
                    thumbnailUrl = "",
                    durationSeconds = 0,
                    isEmbeddable = true
                )
            )
        )

        val result = mapper.map(dto)

        assertEquals(2, result.size)
        assertEquals("_ZBYN01c7OM", result[0].videoId)
        assertEquals("https://youtu.be/_ZBYN01c7OM", result[0].youtubeUrl)
        assertEquals("gGmaZCZz48g", result[1].videoId)
        assertEquals("https://www.youtube.com/watch?v=gGmaZCZz48g", result[1].youtubeUrl)
    }

    @Test
    fun map_returnsEmptyListWhenVideosIsNullOrEmpty() {
        val emptyDto = MovieRecapResponseDTO(
            tmdbId = 101,
            status = "ready",
            resolvedLanguage = null,
            nextRetryAt = null,
            videos = emptyList()
        )
        assertTrue(mapper.map(emptyDto).isEmpty())

        val nullVideosDto = emptyDto.copy(videos = null)
        assertTrue(mapper.map(nullVideosDto).isEmpty())
    }

    @Test
    fun map_prioritizesEmbeddableVideosFirstWhilePreservingBackendRank() {
        val dto = MovieRecapResponseDTO(
            tmdbId = 558449,
            status = "ready",
            resolvedLanguage = "vi",
            nextRetryAt = null,
            videos = listOf(
                MovieRecapVideoDTO(
                    rank = 1,
                    youtubeVideoId = "nonEmbed1",
                    youtubeUrl = "https://www.youtube.com/watch?v=nonEmbed1",
                    title = "Rank 1 Non-Embeddable",
                    channelTitle = "Ch1",
                    isEmbeddable = false
                ),
                MovieRecapVideoDTO(
                    rank = 4,
                    youtubeVideoId = "embed4",
                    youtubeUrl = "https://www.youtube.com/watch?v=embed4",
                    title = "Rank 4 Embeddable",
                    channelTitle = "Ch4",
                    isEmbeddable = true
                ),
                MovieRecapVideoDTO(
                    rank = 3,
                    youtubeVideoId = "nonEmbed3",
                    youtubeUrl = "https://www.youtube.com/watch?v=nonEmbed3",
                    title = "Rank 3 Non-Embeddable",
                    channelTitle = "Ch3",
                    isEmbeddable = false
                ),
                MovieRecapVideoDTO(
                    rank = 2,
                    youtubeVideoId = "embed2",
                    youtubeUrl = "https://www.youtube.com/watch?v=embed2",
                    title = "Rank 2 Embeddable",
                    channelTitle = "Ch2",
                    isEmbeddable = true
                )
            )
        )

        val result = mapper.map(dto)

        assertEquals(
            listOf("embed2", "embed4", "nonEmbed1", "nonEmbed3"),
            result.map { it.videoId }
        )
        assertEquals(listOf(true, true, false, false), result.map { it.isEmbeddable })
    }

    @Test
    fun map_whenNoVideoIsEmbeddable_preservesBackendRankOrder() {
        val dto = MovieRecapResponseDTO(
            tmdbId = 558449,
            status = "ready",
            resolvedLanguage = "vi",
            nextRetryAt = null,
            videos = listOf(
                MovieRecapVideoDTO(
                    rank = 3,
                    youtubeVideoId = "vid3",
                    youtubeUrl = "https://www.youtube.com/watch?v=vid3",
                    title = "Rank 3",
                    channelTitle = "Ch3",
                    isEmbeddable = false
                ),
                MovieRecapVideoDTO(
                    rank = 1,
                    youtubeVideoId = "vid1",
                    youtubeUrl = "https://www.youtube.com/watch?v=vid1",
                    title = "Rank 1",
                    channelTitle = "Ch1",
                    isEmbeddable = false
                ),
                MovieRecapVideoDTO(
                    rank = 2,
                    youtubeVideoId = "vid2",
                    youtubeUrl = "https://www.youtube.com/watch?v=vid2",
                    title = "Rank 2",
                    channelTitle = "Ch2",
                    isEmbeddable = false
                )
            )
        )

        val result = mapper.map(dto)

        assertEquals(listOf("vid1", "vid2", "vid3"), result.map { it.videoId })
        assertTrue(result.none { it.isEmbeddable })
    }

    @Test
    fun map_preservesNormalizedLanguageWithFallbackToResolvedLanguage() {
        val dto = MovieRecapResponseDTO(
            tmdbId = 558449,
            status = "ready",
            resolvedLanguage = "en-US",
            nextRetryAt = null,
            videos = listOf(
                MovieRecapVideoDTO(
                    rank = 1,
                    youtubeVideoId = "vidVi",
                    youtubeUrl = "https://www.youtube.com/watch?v=vidVi",
                    title = "VI Review",
                    channelTitle = "Phê Phim",
                    language = "vi-VN",
                    isEmbeddable = true
                ),
                MovieRecapVideoDTO(
                    rank = 2,
                    youtubeVideoId = "vidFallback",
                    youtubeUrl = "https://www.youtube.com/watch?v=vidFallback",
                    title = "EN Review",
                    channelTitle = "Channel EN",
                    language = "",
                    isEmbeddable = true
                )
            )
        )

        val result = mapper.map(dto)

        assertEquals(listOf("vi", "en"), result.map { it.language })
    }
}
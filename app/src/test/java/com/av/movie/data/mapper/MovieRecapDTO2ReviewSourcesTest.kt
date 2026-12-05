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
}
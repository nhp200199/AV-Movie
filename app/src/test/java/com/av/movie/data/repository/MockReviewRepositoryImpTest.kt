package com.av.movie.data.repository

import com.av.movie.core.utils.extractYouTubeVideoId
import com.av.movie.data.model.ResultData
import com.av.movie.domain.repository.ReviewRepository
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MockReviewRepositoryImpTest {

    @Test
    fun getReviewSources_returnsNonEmptyValidYouTubeSourcesCustomizedWithMovieTitle() = runBlocking {
        val repository: ReviewRepository = MockReviewRepositoryImp()

        val result = repository.getReviewSources(movieId = 558449, movieTitle = "Gladiator II")

        assertTrue(result is ResultData.Success)
        val sources = (result as ResultData.Success).data
        assertTrue("Expected 3 to 5 review sources", sources.size in 3..5)

        sources.forEach { source ->
            assertTrue(source.id.isNotBlank())
            assertTrue(source.title.isNotBlank())
            assertTrue(source.title.contains("Gladiator II"))
            assertTrue(source.channelName.isNotBlank())
            assertTrue(source.youtubeUrl.startsWith("https://"))
            assertTrue(source.videoId.isNotBlank())
            assertEquals(source.videoId, extractYouTubeVideoId(source.youtubeUrl))
        }

        assertEquals(sources.size, sources.map { it.id }.toSet().size)
    }

    @Test
    fun getReviewSources_handlesBlankMovieTitleGracefully() = runBlocking {
        val repository: ReviewRepository = MockReviewRepositoryImp()

        val result = repository.getReviewSources(movieId = 1, movieTitle = "   ")

        assertTrue(result is ResultData.Success)
        val sources = (result as ResultData.Success).data
        assertTrue(sources.isNotEmpty())
        sources.forEach { source ->
            assertTrue(source.title.isNotBlank())
            assertTrue(source.videoId.isNotBlank())
        }
    }
}
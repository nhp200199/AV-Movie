package com.av.movie.data.repository

import com.av.movie.data.api.MovieRecapApi
import com.av.movie.data.mapper.MovieRecapDTO2ReviewSources
import com.av.movie.data.model.MovieRecapResponseDTO
import com.av.movie.data.model.MovieRecapVideoDTO
import com.av.movie.data.model.ResolveMovieRecapRequestDTO
import com.av.movie.data.model.ResultData
import kotlinx.coroutines.runBlocking
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.Response
import java.io.IOException
import java.time.Instant

class ReviewRepositoryImpTest {

    private val mapper = MovieRecapDTO2ReviewSources()
    private val validConfig = SupabaseConfig(
        url = "https://demo.supabase.co",
        anonKey = "anon-key"
    )

    @Test
    fun shouldResolveRecap_handlesStatusAndNextRetryTimestamps() {
        val nowMillis = Instant.parse("2026-12-02T15:00:00Z").toEpochMilli()

        assertTrue(shouldResolveRecap(status = "unindexed", nextRetryAt = null, nowEpochMillis = nowMillis))
        assertTrue(shouldResolveRecap(status = "UNINDEXED", nextRetryAt = null, nowEpochMillis = nowMillis))
        assertFalse(shouldResolveRecap(status = "ready", nextRetryAt = null, nowEpochMillis = nowMillis))
        assertFalse(
            shouldResolveRecap(
                status = "failed",
                nextRetryAt = "2026-12-02T15:10:00Z",
                nowEpochMillis = nowMillis
            )
        )
        assertTrue(
            shouldResolveRecap(
                status = "failed",
                nextRetryAt = "2026-12-02T14:59:00Z",
                nowEpochMillis = nowMillis
            )
        )
        assertTrue(
            shouldResolveRecap(
                status = "ready",
                nextRetryAt = "2026-12-02T14:50:00+00:00",
                nowEpochMillis = nowMillis
            )
        )
        assertFalse(
            shouldResolveRecap(
                status = "ready",
                nextRetryAt = "not-a-timestamp",
                nowEpochMillis = nowMillis
            )
        )
    }

    @Test
    fun getReviewSources_returnsStep1SuccessWithoutCallingStep2WhenReady() = runBlocking {
        val fakeApi = FakeMovieRecapApi(
            step1Handler = {
                Response.success(
                    sampleResponse(
                        status = "ready",
                        videos = listOf(sampleVideoDto(rank = 1, videoId = "dQw4w9WgXcQ"))
                    )
                )
            }
        )
        val repository = ReviewRepositoryImp(fakeApi, mapper, validConfig)

        val result = repository.getReviewSources(movieId = 558449, movieTitle = "Gladiator II")

        assertTrue(result is ResultData.Success)
        val sources = (result as ResultData.Success).data
        assertEquals(1, sources.size)
        assertEquals("dQw4w9WgXcQ", sources.first().videoId)
        assertEquals(1, fakeApi.step1Calls)
        assertEquals(0, fakeApi.step2Calls)
    }

    @Test
    fun getReviewSources_returnsSuccessWithEmptyListWhenApiSucceedsWithNoVideos() = runBlocking {
        val fakeApiStep1Empty = FakeMovieRecapApi(
            step1Handler = {
                Response.success(sampleResponse(status = "ready", videos = emptyList()))
            }
        )
        val repo1 = ReviewRepositoryImp(fakeApiStep1Empty, mapper, validConfig)
        val result1 = repo1.getReviewSources(movieId = 558449, movieTitle = "Gladiator II")
        assertTrue(result1 is ResultData.Success)
        assertTrue((result1 as ResultData.Success).data.isEmpty())
        assertEquals(0, fakeApiStep1Empty.step2Calls)

        val fakeApiStep2Empty = FakeMovieRecapApi(
            step1Handler = {
                Response.success(sampleResponse(status = "unindexed", videos = emptyList()))
            },
            step2Handler = {
                Response.success(sampleResponse(status = "empty", videos = emptyList()))
            }
        )
        val repo2 = ReviewRepositoryImp(fakeApiStep2Empty, mapper, validConfig)
        val result2 = repo2.getReviewSources(movieId = 558449, movieTitle = "Gladiator II")
        assertTrue(result2 is ResultData.Success)
        assertTrue((result2 as ResultData.Success).data.isEmpty())
        assertEquals(1, fakeApiStep2Empty.step1Calls)
        assertEquals(1, fakeApiStep2Empty.step2Calls)
    }

    @Test
    fun getReviewSources_callsStep2WhenUnindexedOrNextRetryExpired() = runBlocking {
        val fakeUnindexed = FakeMovieRecapApi(
            step1Handler = {
                Response.success(sampleResponse(status = "unindexed", videos = emptyList()))
            },
            step2Handler = { req ->
                assertEquals(558449, req.tmdbId)
                Response.success(
                    sampleResponse(
                        status = "ready",
                        videos = listOf(sampleVideoDto(rank = 1, videoId = "_ZBYN01c7OM"))
                    )
                )
            }
        )
        val res1 = ReviewRepositoryImp(fakeUnindexed, mapper, validConfig)
            .getReviewSources(558449, "Gladiator II")
        assertTrue(res1 is ResultData.Success)
        assertEquals("_ZBYN01c7OM", (res1 as ResultData.Success).data.first().videoId)
        assertEquals(1, fakeUnindexed.step2Calls)

        val expiredTimestamp = Instant.now().minusSeconds(120).toString()
        val fakeExpired = FakeMovieRecapApi(
            step1Handler = {
                Response.success(
                    sampleResponse(
                        status = "stale",
                        nextRetryAt = expiredTimestamp,
                        videos = listOf(sampleVideoDto(rank = 1, videoId = "oldVideo1234"))
                    )
                )
            },
            step2Handler = {
                Response.success(
                    sampleResponse(
                        status = "ready",
                        videos = listOf(sampleVideoDto(rank = 1, videoId = "newVideo5678"))
                    )
                )
            }
        )
        val res2 = ReviewRepositoryImp(fakeExpired, mapper, validConfig)
            .getReviewSources(558449, "Gladiator II")
        assertTrue(res2 is ResultData.Success)
        assertEquals("newVideo5678", (res2 as ResultData.Success).data.first().videoId)
        assertEquals(1, fakeExpired.step2Calls)

        val futureTimestamp = Instant.now().plusSeconds(3600).toString()
        val fakeFuture = FakeMovieRecapApi(
            step1Handler = {
                Response.success(
                    sampleResponse(
                        status = "stale",
                        nextRetryAt = futureTimestamp,
                        videos = listOf(sampleVideoDto(rank = 1, videoId = "cachedVideo1"))
                    )
                )
            }
        )
        val res3 = ReviewRepositoryImp(fakeFuture, mapper, validConfig)
            .getReviewSources(558449, "Gladiator II")
        assertTrue(res3 is ResultData.Success)
        assertEquals("cachedVideo1", (res3 as ResultData.Success).data.first().videoId)
        assertEquals(0, fakeFuture.step2Calls)
    }

    @Test
    fun getReviewSources_fallsBackToStep1VideosWhenStep2FailsAndStep1IsNonEmpty() = runBlocking {
        val expiredTimestamp = Instant.now().minusSeconds(60).toString()
        val fakeApi = FakeMovieRecapApi(
            step1Handler = {
                Response.success(
                    sampleResponse(
                        status = "stale",
                        nextRetryAt = expiredTimestamp,
                        videos = listOf(sampleVideoDto(rank = 1, videoId = "fallback1234"))
                    )
                )
            },
            step2Handler = {
                throw IOException("Timeout")
            }
        )

        val result = ReviewRepositoryImp(fakeApi, mapper, validConfig)
            .getReviewSources(558449, "Gladiator II")

        assertTrue(result is ResultData.Success)
        assertEquals("fallback1234", (result as ResultData.Success).data.first().videoId)
    }

    @Test
    fun getReviewSources_returnsErrorsWhenApiFailsWithoutFallbackOrConfigIsMissing() = runBlocking {
        val unconfiguredRepo = ReviewRepositoryImp(
            FakeMovieRecapApi(),
            mapper,
            SupabaseConfig(url = "", anonKey = "")
        )
        val missingConfigResult = unconfiguredRepo.getReviewSources(558449, "Gladiator II")
        assertTrue(missingConfigResult is ResultData.OperationError)

        val step1ErrorApi = FakeMovieRecapApi(
            step1Handler = {
                Response.error(500, "{\"message\":\"Server error\"}".toResponseBody("application/json".toMediaType()))
            }
        )
        val step1ErrorResult = ReviewRepositoryImp(step1ErrorApi, mapper, validConfig)
            .getReviewSources(558449, "Gladiator II")
        assertTrue(step1ErrorResult is ResultData.ApiError)
        assertEquals(0, step1ErrorApi.step2Calls)

        val step2ErrorNoFallbackApi = FakeMovieRecapApi(
            step1Handler = {
                Response.success(sampleResponse(status = "unindexed", videos = emptyList()))
            },
            step2Handler = {
                Response.error(502, "{\"error\":\"Edge failed\"}".toResponseBody("application/json".toMediaType()))
            }
        )
        val step2ErrorResult = ReviewRepositoryImp(step2ErrorNoFallbackApi, mapper, validConfig)
            .getReviewSources(558449, "Gladiator II")
        assertTrue(step2ErrorResult is ResultData.ApiError)
    }

    private class FakeMovieRecapApi(
        private val step1Handler: suspend (Int) -> Response<MovieRecapResponseDTO> = {
            Response.success(MovieRecapResponseDTO())
        },
        private val step2Handler: suspend (ResolveMovieRecapRequestDTO) -> Response<MovieRecapResponseDTO> = {
            Response.success(MovieRecapResponseDTO())
        }
    ) : MovieRecapApi {
        var step1Calls = 0
        var step2Calls = 0

        override suspend fun getMovieRecap(tmdbId: Int): Response<MovieRecapResponseDTO> {
            step1Calls++
            return step1Handler(tmdbId)
        }

        override suspend fun resolveMovieRecap(
            request: ResolveMovieRecapRequestDTO
        ): Response<MovieRecapResponseDTO> {
            step2Calls++
            return step2Handler(request)
        }
    }

    private fun sampleResponse(
        status: String,
        nextRetryAt: String? = null,
        videos: List<MovieRecapVideoDTO>
    ) = MovieRecapResponseDTO(
        tmdbId = 558449,
        status = status,
        resolvedLanguage = "vi",
        nextRetryAt = nextRetryAt,
        videos = videos
    )

    private fun sampleVideoDto(rank: Int, videoId: String) = MovieRecapVideoDTO(
        rank = rank,
        youtubeVideoId = videoId,
        youtubeUrl = "https://www.youtube.com/watch?v=$videoId",
        title = "Review $videoId",
        channelTitle = "Review Channel",
        thumbnailUrl = "https://i.ytimg.com/vi/$videoId/hqdefault.jpg",
        durationSeconds = 900,
        isEmbeddable = true
    )
}
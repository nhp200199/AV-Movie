package com.av.movie.data.repository

import android.util.Log
import com.av.movie.core.network.UnknownException
import com.av.movie.data.api.MovieRecapApi
import com.av.movie.data.mapper.Mapper
import com.av.movie.data.model.MovieRecapResponseDTO
import com.av.movie.data.model.ResolveMovieRecapRequestDTO
import com.av.movie.data.model.ResultData
import com.av.movie.domain.model.ReviewSource
import com.av.movie.domain.repository.ReviewRepository
import kotlinx.coroutines.CancellationException
import retrofit2.Response
import java.io.IOException
import java.time.Instant
import java.time.OffsetDateTime
import javax.inject.Inject

data class SupabaseConfig(
    val url: String,
    val anonKey: String
)

internal fun shouldResolveRecap(
    status: String?,
    nextRetryAt: String?,
    nowEpochMillis: Long = System.currentTimeMillis()
): Boolean {
    if (status.equals(STATUS_UNINDEXED, ignoreCase = true)) {
        return true
    }
    val trimmedRetry = nextRetryAt?.trim().orEmpty()
    if (trimmedRetry.isEmpty()) {
        return false
    }
    val retryAtMillis = parseIsoTimestampMillis(trimmedRetry) ?: return false
    return nowEpochMillis >= retryAtMillis
}

private fun parseIsoTimestampMillis(timestamp: String): Long? {
    return runCatching { OffsetDateTime.parse(timestamp).toInstant().toEpochMilli() }
        .recoverCatching { Instant.parse(timestamp).toEpochMilli() }
        .getOrNull()
}

private const val STATUS_UNINDEXED = "unindexed"
private const val TAG = "ReviewRepositoryImp"

class ReviewRepositoryImp @Inject constructor(
    private val movieRecapApi: MovieRecapApi,
    private val mapper: Mapper<MovieRecapResponseDTO, @JvmSuppressWildcards List<ReviewSource>>,
    private val supabaseConfig: SupabaseConfig
) : ReviewRepository {

    override suspend fun getReviewSources(
        movieId: Int,
        movieTitle: String
    ): ResultData<List<ReviewSource>, String> {
        if (supabaseConfig.url.isBlank() || supabaseConfig.anonKey.isBlank()) {
            return ResultData.OperationError(
                IllegalStateException("Supabase configuration is missing in local.properties")
            )
        }

        val step1Result = executeRecapCall { movieRecapApi.getMovieRecap(movieId) }
        val step1Dto = when (step1Result) {
            is ResultData.Success -> step1Result.data
            is ResultData.ApiError -> return step1Result
            is ResultData.OperationError -> return step1Result
        }

        val step1Sources = mapper.map(step1Dto)
        if (!shouldResolveRecap(step1Dto.status, step1Dto.nextRetryAt)) {
            return ResultData.Success(step1Sources)
        }

        return when (
            val step2Result = executeRecapCall {
                movieRecapApi.resolveMovieRecap(ResolveMovieRecapRequestDTO(tmdbId = movieId))
            }
        ) {
            is ResultData.Success -> ResultData.Success(mapper.map(step2Result.data))
            is ResultData.ApiError,
            is ResultData.OperationError -> {
                if (step1Sources.isNotEmpty()) {
                    ResultData.Success(step1Sources)
                } else {
                    step2Result
                }
            }
        }
    }

    private suspend fun executeRecapCall(
        call: suspend () -> Response<MovieRecapResponseDTO>
    ): ResultData<MovieRecapResponseDTO, String> {
        return try {
            val response = call()
            if (response.isSuccessful) {
                val body = response.body()
                if (body != null) {
                    ResultData.Success(body)
                } else {
                    ResultData.OperationError(UnknownException(errorCode = "EMPTY_BODY"))
                }
            } else {
                val errorText = runCatching { response.errorBody()?.string() }
                    .getOrNull()
                    ?.takeIf { it.isNotBlank() }
                    ?: "HTTP ${response.code()}"
                logWarning("Supabase recap HTTP ${response.code()}: $errorText")
                ResultData.ApiError(body = errorText, statusCode = response.code())
            }
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (e: IOException) {
            logWarning("Supabase recap network error: ${e.message}")
            ResultData.OperationError(e)
        } catch (e: Exception) {
            logWarning("Supabase recap unexpected error: ${e.message}")
            ResultData.OperationError(e)
        }
    }

    private fun logWarning(message: String) {
        // Avoid crashing pure JVM unit tests where android.util.Log is unmocked.
        runCatching { Log.w(TAG, message) }
    }
}
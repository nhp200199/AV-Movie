package com.av.movie.core.network

/** Preserves the HTTP status code when an API failure is propagated as a [Throwable]. */
class ApiHttpException(
    val statusCode: Int?,
    val errorBody: String? = null
) : Exception(errorBody?.takeIf { it.isNotBlank() } ?: statusCode?.let { "HTTP $it" } ?: "API error")
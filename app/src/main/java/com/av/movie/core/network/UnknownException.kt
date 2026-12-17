package com.av.movie.core.network

class UnknownException(
    val errorCode: String = DEFAULT_ERROR_CODE,
    cause: Throwable? = null
) : Exception(cause) {
    companion object {
        const val DEFAULT_ERROR_CODE = "UNKNOWN"
    }
}
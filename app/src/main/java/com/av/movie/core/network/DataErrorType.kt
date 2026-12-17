package com.av.movie.core.network

import com.av.movie.data.model.ResultData
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flow
import java.io.IOException
import java.io.InterruptedIOException
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import javax.net.ssl.SSLException

enum class DataErrorType {
    NETWORK,
    API
}

private val HTTP_STATUS_REGEX = Regex("""^(?:HTTP\s+)?(\d{3})$""", RegexOption.IGNORE_CASE)

fun Throwable.toDataErrorType(): DataErrorType =
    if (this is NoNetworkConnectionException || cause is NoNetworkConnectionException) {
        DataErrorType.NETWORK
    } else {
        DataErrorType.API
    }

fun ResultData<*, *>.toDataErrorType(): DataErrorType? = when (this) {
    is ResultData.Success -> null
    is ResultData.ApiError -> DataErrorType.API
    is ResultData.OperationError -> exception.toDataErrorType()
}

fun Throwable.toErrorCode(): String = when (this) {
    is NoNetworkConnectionException -> "NO_NETWORK"
    is ApiHttpException -> statusCode?.toString() ?: "API_ERROR"
    is SocketTimeoutException, is InterruptedIOException -> "TIMEOUT"
    is UnknownHostException -> "DNS_ERROR"
    is ConnectException -> "CONNECT_ERROR"
    is SSLException -> "SSL_ERROR"
    is IOException -> cause?.takeIf { it !== this }?.toErrorCode() ?: "IO_ERROR"
    is UnknownException -> errorCode
    else -> cause?.takeIf { it !== this }?.toErrorCode() ?: UnknownException.DEFAULT_ERROR_CODE
}

fun ResultData<*, *>.toErrorCode(): String? = when (this) {
    is ResultData.Success -> null
    is ResultData.ApiError -> statusCode?.toString()
        ?: extractNumericStatusCode(body.toString())
        ?: "API_ERROR"

    is ResultData.OperationError -> exception.toErrorCode()
}

private fun extractNumericStatusCode(raw: String): String? =
    HTTP_STATUS_REGEX.matchEntire(raw.trim())?.groupValues?.getOrNull(1)

fun Flow<Boolean>.networkReconnections(): Flow<Unit> = flow {
    var previousConnected: Boolean? = null
    distinctUntilChanged().collect { isConnected ->
        val reconnected = previousConnected == false && isConnected
        previousConnected = isConnected
        if (reconnected) {
            emit(Unit)
        }
    }
}
package com.av.movie.core.network

import com.av.movie.data.model.ResultData
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.io.IOException
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import javax.net.ssl.SSLException

class DataErrorTypeTest {

    @Test
    fun throwableToDataErrorType_classifiesOfflineSeparatelyFromServerAndTimeoutErrors() {
        assertEquals(DataErrorType.NETWORK, NoNetworkConnectionException().toDataErrorType())
        assertEquals(
            DataErrorType.NETWORK,
            RuntimeException(NoNetworkConnectionException()).toDataErrorType()
        )
        assertEquals(DataErrorType.API, IOException("Connection reset").toDataErrorType())
        assertEquals(DataErrorType.API, SocketTimeoutException("Timeout").toDataErrorType())
        assertEquals(DataErrorType.API, UnknownHostException("api.themoviedb.org").toDataErrorType())
        assertEquals(DataErrorType.API, ConnectException("Failed to connect").toDataErrorType())
        assertEquals(DataErrorType.API, SSLException("Handshake failed").toDataErrorType())
        assertEquals(DataErrorType.API, ApiHttpException(503).toDataErrorType())
        assertEquals(DataErrorType.API, UnknownException().toDataErrorType())
        assertEquals(DataErrorType.API, IllegalStateException("Bad response").toDataErrorType())
    }

    @Test
    fun resultDataToDataErrorType_returnsExpectedErrorTypeOrNullForSuccess() {
        assertNull(ResultData.Success("ok").toDataErrorType())
        assertEquals(DataErrorType.API, ResultData.ApiError("404").toDataErrorType())
        assertEquals(
            DataErrorType.NETWORK,
            ResultData.OperationError(NoNetworkConnectionException()).toDataErrorType()
        )
        assertEquals(
            DataErrorType.API,
            ResultData.OperationError(IOException("Connection reset")).toDataErrorType()
        )
        assertEquals(
            DataErrorType.API,
            ResultData.OperationError(UnknownException()).toDataErrorType()
        )
    }

    @Test
    fun toErrorCode_returnsExpectedCodesForHttpAndTransportFailures() {
        assertNull(ResultData.Success("ok").toErrorCode())
        assertEquals("401", ResultData.ApiError("{\"status\":7}", statusCode = 401).toErrorCode())
        assertEquals("502", ResultData.ApiError("HTTP 502").toErrorCode())
        assertEquals("500", ResultData.ApiError("500").toErrorCode())
        assertEquals("API_ERROR", ResultData.ApiError("Server error").toErrorCode())

        assertEquals("NO_NETWORK", ResultData.OperationError(NoNetworkConnectionException()).toErrorCode())
        assertEquals("TIMEOUT", ResultData.OperationError(SocketTimeoutException()).toErrorCode())
        assertEquals("DNS_ERROR", ResultData.OperationError(UnknownHostException()).toErrorCode())
        assertEquals("CONNECT_ERROR", ResultData.OperationError(ConnectException()).toErrorCode())
        assertEquals("SSL_ERROR", ResultData.OperationError(SSLException("ssl")).toErrorCode())
        assertEquals("IO_ERROR", ResultData.OperationError(IOException("reset")).toErrorCode())
        assertEquals("503", ResultData.OperationError(ApiHttpException(503)).toErrorCode())
        assertEquals("EMPTY_BODY", ResultData.OperationError(UnknownException("EMPTY_BODY")).toErrorCode())
        assertEquals("UNKNOWN", ResultData.OperationError(IllegalStateException("boom")).toErrorCode())
    }

    @Test
    fun networkReconnections_emitsOnlyOnFalseToTrueTransitions() = runBlocking {
        assertEquals(
            listOf(Unit),
            flowOf(false, true).networkReconnections().toList()
        )
        assertEquals(
            listOf(Unit),
            flowOf(true, false, true).networkReconnections().toList()
        )
        assertEquals(
            emptyList<Unit>(),
            flowOf(true, true).networkReconnections().toList()
        )
        assertEquals(
            emptyList<Unit>(),
            flowOf(false, false).networkReconnections().toList()
        )
        assertEquals(
            listOf(Unit, Unit),
            flowOf(false, false, true, true, false, true).networkReconnections().toList()
        )
    }
}
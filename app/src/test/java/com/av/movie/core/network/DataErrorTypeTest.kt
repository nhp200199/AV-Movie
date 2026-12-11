package com.av.movie.core.network

import com.av.movie.data.model.ResultData
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.io.IOException
import java.net.SocketTimeoutException

class DataErrorTypeTest {

    @Test
    fun throwableToDataErrorType_classifiesNetworkAndApiErrors() {
        assertEquals(DataErrorType.NETWORK, NoNetworkConnectionException().toDataErrorType())
        assertEquals(DataErrorType.NETWORK, IOException("Connection reset").toDataErrorType())
        assertEquals(DataErrorType.NETWORK, SocketTimeoutException("Timeout").toDataErrorType())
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
            DataErrorType.NETWORK,
            ResultData.OperationError(IOException("offline")).toDataErrorType()
        )
        assertEquals(
            DataErrorType.API,
            ResultData.OperationError(UnknownException()).toDataErrorType()
        )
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
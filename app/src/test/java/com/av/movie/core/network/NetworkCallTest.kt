package com.av.movie.core.network

import com.av.movie.data.model.ResultData
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.ResponseBody
import okhttp3.ResponseBody.Companion.toResponseBody
import okio.Timeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.Call
import retrofit2.Callback
import retrofit2.Converter
import retrofit2.Response
import java.net.SocketTimeoutException
import java.net.UnknownHostException

class NetworkCallTest {

    private val stringConverter = Converter<ResponseBody, String> { it.string() }

    @Test
    fun enqueue_preservesHttpStatusCodeOnApiErrorWithBody() {
        val delegate = FakeCall<String>(
            onEnqueue = { callback ->
                callback.onResponse(
                    this,
                    Response.error(401, "{\"status\":7}".toResponseBody("application/json".toMediaType()))
                )
            }
        )

        val result = executeEnqueue(delegate)
        assertTrue(result is ResultData.ApiError)
        val apiError = result as ResultData.ApiError
        assertEquals(401, apiError.statusCode)
        assertEquals("401", apiError.toErrorCode())
        assertEquals(DataErrorType.API, apiError.toDataErrorType())
    }

    @Test
    fun enqueue_preservesHttpStatusCodeWhenErrorBodyEmpty() {
        val delegate = FakeCall<String>(
            onEnqueue = { callback ->
                callback.onResponse(
                    this,
                    Response.error(502, "".toResponseBody("text/plain".toMediaType()))
                )
            }
        )

        val result = executeEnqueue(delegate)
        assertTrue(result is ResultData.OperationError)
        val opError = result as ResultData.OperationError
        assertTrue(opError.exception is ApiHttpException)
        assertEquals("502", opError.toErrorCode())
        assertEquals(DataErrorType.API, opError.toDataErrorType())
    }

    @Test
    fun enqueue_preservesActualExceptionsOnFailure() {
        val offlineResult = executeEnqueue(
            FakeCall { it.onFailure(this, NoNetworkConnectionException()) }
        )
        assertEquals(DataErrorType.NETWORK, offlineResult.toDataErrorType())
        assertEquals("NO_NETWORK", offlineResult.toErrorCode())

        val timeoutResult = executeEnqueue(
            FakeCall { it.onFailure(this, SocketTimeoutException("timeout")) }
        )
        assertEquals(DataErrorType.API, timeoutResult.toDataErrorType())
        assertEquals("TIMEOUT", timeoutResult.toErrorCode())

        val dnsResult = executeEnqueue(
            FakeCall { it.onFailure(this, UnknownHostException("api.themoviedb.org")) }
        )
        assertEquals(DataErrorType.API, dnsResult.toDataErrorType())
        assertEquals("DNS_ERROR", dnsResult.toErrorCode())
    }

    private fun executeEnqueue(delegate: FakeCall<String>): ResultData<String, String> {
        var captured: ResultData<String, String>? = null
        NetworkCall(delegate, stringConverter).enqueue(object : Callback<ResultData<String, String>> {
            override fun onResponse(
                call: Call<ResultData<String, String>>,
                response: Response<ResultData<String, String>>
            ) {
                captured = response.body()
            }

            override fun onFailure(call: Call<ResultData<String, String>>, t: Throwable) {
                throw AssertionError("NetworkCall should wrap failures into Response.success", t)
            }
        })
        return requireNotNull(captured)
    }

    private class FakeCall<T>(
        private val onEnqueue: FakeCall<T>.(Callback<T>) -> Unit
    ) : Call<T> {
        override fun enqueue(callback: Callback<T>) = onEnqueue(callback)
        override fun clone(): Call<T> = FakeCall(onEnqueue)
        override fun execute(): Response<T> = throw UnsupportedOperationException()
        override fun isExecuted(): Boolean = false
        override fun cancel() = Unit
        override fun isCanceled(): Boolean = false
        override fun request(): Request = Request.Builder().url("https://api.themoviedb.org/3/test").build()
        override fun timeout(): Timeout = Timeout.NONE
    }
}
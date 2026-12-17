package com.av.movie.core.network

import com.av.movie.data.model.ResultData
import okhttp3.Request
import okhttp3.ResponseBody
import okio.Timeout
import retrofit2.Call
import retrofit2.Callback
import retrofit2.Converter
import retrofit2.Response

class NetworkCall<T: Any, E: Any>(
    private val delegate: Call<T>,
    private val errorConverter: Converter<ResponseBody, E>
) : Call<ResultData<T, E>> {
    override fun enqueue(callback: Callback<ResultData<T, E>>) {
         delegate.enqueue(object : Callback<T> {
            override fun onResponse(call: Call<T>, response: Response<T>) {
                val body = response.body()
                val code = response.code()
                val error = response.errorBody()

                if (response.isSuccessful) {
                    if (body != null) {
                        callback.onResponse(this@NetworkCall, Response.success(ResultData.Success(body)))
                    }
                    //`else` is optional here. Because there are cases where successful request
                    //does not return anything, just success code, eg: 201
                    else {
                        callback.onResponse(
                            this@NetworkCall,
                            Response.success(ResultData.OperationError(UnknownException(errorCode = "EMPTY_BODY")))
                        )
                    }
                } else {
                    val errorBody = when {
                        error == null -> null
                        error.contentLength() == 0L -> null
                        else -> try {
                            errorConverter.convert(error)
                        } catch (ex: Exception) {
                            null
                        }
                    }
                    if (errorBody != null) {
                        callback.onResponse(
                            this@NetworkCall,
                            Response.success(ResultData.ApiError(body = errorBody, statusCode = code))
                        )
                    } else {
                        callback.onResponse(
                            this@NetworkCall,
                            Response.success(ResultData.OperationError(ApiHttpException(statusCode = code)))
                        )
                    }
                }
            }

            override fun onFailure(call: Call<T>, t: Throwable) {
                val exception = when (t) {
                    is Exception -> t
                    else -> UnknownException(cause = t)
                }
                callback.onResponse(
                    this@NetworkCall,
                    Response.success(ResultData.OperationError(exception))
                )
            }

        })
    }

    override fun clone(): Call<ResultData<T, E>> {
        return NetworkCall(delegate.clone(), errorConverter)
    }

    override fun execute(): Response<ResultData<T, E>> = throw UnsupportedOperationException("MyCall doesn't support execute()")

    override fun isExecuted(): Boolean = delegate.isExecuted

    override fun cancel() = delegate.cancel()

    override fun isCanceled() = delegate.isCanceled

    override fun request(): Request = delegate.request()

    override fun timeout(): Timeout = delegate.timeout()
}
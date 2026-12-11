package com.av.movie.core.network

import com.av.movie.data.model.ResultData
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flow
import java.io.IOException

enum class DataErrorType {
    NETWORK,
    API
}

fun Throwable.toDataErrorType(): DataErrorType =
    if (this is NoNetworkConnectionException || this is IOException) {
        DataErrorType.NETWORK
    } else {
        DataErrorType.API
    }

fun ResultData<*, *>.toDataErrorType(): DataErrorType? = when (this) {
    is ResultData.Success -> null
    is ResultData.ApiError -> DataErrorType.API
    is ResultData.OperationError -> exception.toDataErrorType()
}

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
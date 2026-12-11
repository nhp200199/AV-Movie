package com.av.movie.core.network

import kotlinx.coroutines.flow.Flow

interface INetworkManager {
    fun isNetworkConnected(): Boolean
    fun observeIsNetworkConnected(): Flow<Boolean>
}
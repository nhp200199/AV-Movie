package com.av.movie.core.network

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged

class NetworkManager(private val context: Context) : INetworkManager {

    private val connectivityManager: ConnectivityManager
        get() = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager

    override fun isNetworkConnected(): Boolean {
        val manager = connectivityManager
        val network = manager.activeNetwork ?: return false
        val capabilities = manager.getNetworkCapabilities(network) ?: return false
        return hasSupportedTransport(capabilities)
    }

    override fun observeIsNetworkConnected(): Flow<Boolean> = callbackFlow {
        val manager = connectivityManager
        val lock = Any()
        val availableNetworks = mutableSetOf<Network>()

        val initialConnected = isNetworkConnected()
        if (initialConnected) {
            manager.activeNetwork?.let { network ->
                synchronized(lock) { availableNetworks.add(network) }
            }
        }
        trySend(initialConnected)

        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                synchronized(lock) { availableNetworks.add(network) }
                trySend(true)
            }

            override fun onCapabilitiesChanged(
                network: Network,
                networkCapabilities: NetworkCapabilities
            ) {
                val hasActive = synchronized(lock) {
                    if (hasSupportedTransport(networkCapabilities)) {
                        availableNetworks.add(network)
                    } else {
                        availableNetworks.remove(network)
                    }
                    availableNetworks.isNotEmpty()
                }
                trySend(hasActive)
            }

            override fun onLost(network: Network) {
                val hasActive = synchronized(lock) {
                    availableNetworks.remove(network)
                    availableNetworks.isNotEmpty()
                }
                trySend(hasActive)
            }

            override fun onUnavailable() {
                synchronized(lock) { availableNetworks.clear() }
                trySend(false)
            }
        }

        val registered = runCatching {
            manager.registerDefaultNetworkCallback(callback)
        }.isSuccess

        awaitClose {
            if (registered) {
                runCatching { manager.unregisterNetworkCallback(callback) }
            }
        }
    }.distinctUntilChanged()

    private fun hasSupportedTransport(capabilities: NetworkCapabilities): Boolean =
        capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ||
            capabilities.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) ||
            capabilities.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)
}
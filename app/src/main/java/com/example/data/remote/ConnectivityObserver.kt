package com.example.data.remote

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Observador leve de conectividade para retomar sincronização pendente do QR Friends
 * quando o aparelho volta a ficar online (minSdk 24+).
 */
class ConnectivityObserver(context: Context) {
  private val connectivityManager =
    runCatching { context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager }.getOrNull()

  private val _isOnline = MutableStateFlow(checkCurrentOnline())
  val isOnline: StateFlow<Boolean> = _isOnline.asStateFlow()

  private var callback: ConnectivityManager.NetworkCallback? = null

  fun startObserving(onRestored: () -> Unit) {
    val cm = connectivityManager ?: return
    if (callback != null) return
    val cb = object : ConnectivityManager.NetworkCallback() {
      override fun onAvailable(network: Network) {
        val wasOffline = !_isOnline.value
        _isOnline.value = true
        if (wasOffline) {
          onRestored()
        }
      }

      override fun onCapabilitiesChanged(network: Network, networkCapabilities: NetworkCapabilities) {
        val hasNet = networkCapabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        val wasOffline = !_isOnline.value
        _isOnline.value = hasNet
        if (wasOffline && hasNet) {
          onRestored()
        }
      }

      override fun onLost(network: Network) {
        _isOnline.value = checkCurrentOnline()
      }
    }
    runCatching {
      cm.registerDefaultNetworkCallback(cb)
      callback = cb
    }
  }

  fun stopObserving() {
    val cm = connectivityManager ?: return
    val cb = callback ?: return
    runCatching { cm.unregisterNetworkCallback(cb) }
    callback = null
  }

  private fun checkCurrentOnline(): Boolean {
    val cm = connectivityManager ?: return false
    return runCatching {
      val network = cm.activeNetwork ?: return@runCatching false
      val caps = cm.getNetworkCapabilities(network) ?: return@runCatching false
      caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }.getOrDefault(false)
  }
}

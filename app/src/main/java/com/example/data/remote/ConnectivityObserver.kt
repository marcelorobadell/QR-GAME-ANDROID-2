package com.example.data.remote

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** A rede precisa ter acesso à internet validado pelo Android, não apenas Wi-Fi conectado. */
object InternetAccessPolicy {
  fun permitsAccess(hasInternetCapability: Boolean, isValidated: Boolean): Boolean =
    hasInternetCapability && isValidated
}

class ConnectivityObserver(context: Context) {
  private val connectivityManager =
    runCatching { context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager }.getOrNull()

  private val _isOnline = MutableStateFlow(checkCurrentOnline())
  val isOnline: StateFlow<Boolean> = _isOnline.asStateFlow()

  private var callback: ConnectivityManager.NetworkCallback? = null
  @Volatile private var restoredAction: (() -> Unit)? = null

  fun startObserving(onRestored: () -> Unit) {
    restoredAction = onRestored
    val cm = connectivityManager ?: return
    if (callback != null) { refresh(); return }
    val cb = object : ConnectivityManager.NetworkCallback() {
      override fun onAvailable(network: Network) { refresh() }
      override fun onCapabilitiesChanged(network: Network, networkCapabilities: NetworkCapabilities) { refresh() }
      override fun onLost(network: Network) { refresh() }
    }
    runCatching {
      cm.registerDefaultNetworkCallback(cb)
      callback = cb
    }
    refresh()
  }

  /** Reavalia a rede padrão também ao retornar do segundo plano ou tocar em tentar novamente. */
  @Synchronized
  fun refresh(): Boolean {
    val online = checkCurrentOnline()
    val wasOffline = !_isOnline.value
    _isOnline.value = online
    if (wasOffline && online) restoredAction?.invoke()
    return online
  }

  fun stopObserving() {
    restoredAction = null
    val cb = callback ?: return
    runCatching { connectivityManager?.unregisterNetworkCallback(cb) }
    callback = null
  }

  private fun checkCurrentOnline(): Boolean {
    val cm = connectivityManager ?: return false
    return runCatching {
      val network = cm.activeNetwork ?: return@runCatching false
      val caps = cm.getNetworkCapabilities(network) ?: return@runCatching false
      InternetAccessPolicy.permitsAccess(
        caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET),
        caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED),
      )
    }.getOrDefault(false)
  }
}

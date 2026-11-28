package eat.nomad.app.ui

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** What the top badge shows. Mirrors the frontend's connection.ts contract. */
enum class ConnectionMode { CLOUD, ON_DEVICE, OFFLINE, SYNCING, CUSTOM }

data class ConnectionState(
    val mode: ConnectionMode,
    val label: String,
    val description: String,
    val icon: String = when (mode) {
        ConnectionMode.CLOUD -> "cloud"
        ConnectionMode.ON_DEVICE -> "wifi-off"
        ConnectionMode.OFFLINE -> "plane"
        ConnectionMode.SYNCING -> "refresh"
        ConnectionMode.CUSTOM -> "wifi-off"
    },
)

object ConnectionLabels {
    fun of(mode: ConnectionMode): ConnectionState = when (mode) {
        ConnectionMode.CLOUD -> ConnectionState(mode, "Cloud", "Using cloud AI")
        ConnectionMode.ON_DEVICE -> ConnectionState(mode, "On-device", "Online, using the on-device model")
        ConnectionMode.OFFLINE -> ConnectionState(mode, "Offline · on-device", "No internet, working on-device")
        ConnectionMode.SYNCING -> ConnectionState(mode, "Syncing", "Reconnecting to cloud")
        ConnectionMode.CUSTOM -> ConnectionState(mode, "Custom", "Backend-defined connection state")
    }
}

/** Backend-pushable badge state; UI observes this contract instead of probing network details. */
object ConnectionStatus {
    private val mutable = MutableStateFlow<ConnectionState?>(null)
    val state: StateFlow<ConnectionState?> = mutable

    fun set(next: ConnectionState?) {
        mutable.value = next
    }
}

/**
 * Badge routing rules, ported from the frontend's autoMode().
 * Pure function so it is unit-testable.
 */
fun autoMode(online: Boolean, cloudAllowed: Boolean, modelAvailable: Boolean): ConnectionMode =
    if (!online) ConnectionMode.OFFLINE
    else if (cloudAllowed && !modelAvailable) ConnectionMode.CLOUD
    else ConnectionMode.ON_DEVICE

/**
 * Live connectivity watcher. The badge combines this with the on-device model
 * status; a backend (hybrid AI) can also push an override after each answer.
 */
class NetworkWatcher(context: Context) {

    private val manager = context.getSystemService(ConnectivityManager::class.java)

    private val _online = MutableStateFlow(currentlyOnline())
    val online: StateFlow<Boolean> = _online

    private val callback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) {
            _online.value = true
        }

        override fun onLost(network: Network) {
            _online.value = currentlyOnline()
        }
    }

    fun start() {
        runCatching {
            val request = NetworkRequest.Builder()
                .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                .build()
            manager.registerNetworkCallback(request, callback)
        }
    }

    fun stop() {
        runCatching { manager.unregisterNetworkCallback(callback) }
    }

    private fun currentlyOnline(): Boolean {
        val network = manager.activeNetwork ?: return false
        val caps = manager.getNetworkCapabilities(network) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }
}

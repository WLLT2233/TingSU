package me.weishu.kernelsu.tingbridge.adb

import android.content.Context
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.util.Log
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.callbackFlow
import java.io.IOException
import java.net.BindException
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.NetworkInterface
import java.net.ServerSocket

internal const val ADB_PAIRING_SERVICE = "_adb-tls-pairing._tcp"
internal const val ADB_CONNECT_SERVICE = "_adb-tls-connect._tcp"
private const val TAG = "TingBridge"

// Adapted from RikkaApps/Shizuku's AdbMdns. Check the resolved address against
// local interfaces, then check that the port is in use on the loopback address.
// Never connect to an advertised address: ADB clients only use LOOPBACK.
@Suppress("DEPRECATION")
internal fun localAdbPorts(context: Context, type: String) = callbackFlow<Int?> {
    val nsd = context.getSystemService(NsdManager::class.java)
    val pending = linkedMapOf<String, NsdServiceInfo>()
    val resolving = mutableSetOf<String>()
    var published: String? = null
    val lock = Any()

    fun resolveNext() {
        if (resolving.isNotEmpty()) return
        val entry = pending.entries.firstOrNull() ?: return
        val name = entry.key
        val announced = entry.value
        resolving.add(name)
        try {
            nsd.resolveService(announced, object : NsdManager.ResolveListener {
                override fun onResolveFailed(info: NsdServiceInfo, errorCode: Int): Unit = synchronized(lock) {
                    Log.d(TAG, "Wireless debugging resolve failed ($type): $errorCode")
                    resolving.remove(name)
                    if (pending[name] === announced) pending.remove(name)
                    resolveNext()
                }

                override fun onServiceResolved(resolved: NsdServiceInfo): Unit = synchronized(lock) {
                    resolving.remove(name)
                    if (pending[name] === announced) {
                        pending.remove(name)
                        if (isLocalAdbService(resolved)) {
                            published = name
                            Log.d(TAG, "Found local wireless debugging service ($type)")
                            trySend(resolved.port)
                        }
                    }
                    resolveNext()
                }
            })
        } catch (e: RuntimeException) {
            close(e)
        }
    }

    val listener = object : NsdManager.DiscoveryListener {
        override fun onDiscoveryStarted(serviceType: String) = Unit
        override fun onDiscoveryStopped(serviceType: String) = Unit
        override fun onStartDiscoveryFailed(serviceType: String, errorCode: Int) {
            close(IOException("ADB discovery failed (Android NSD: $errorCode)"))
        }
        override fun onStopDiscoveryFailed(serviceType: String, errorCode: Int) = Unit
        override fun onServiceFound(info: NsdServiceInfo): Unit = synchronized(lock) {
            if (info.serviceName != published) {
                pending[info.serviceName] = info
                resolveNext()
            }
        }
        override fun onServiceLost(info: NsdServiceInfo) {
            synchronized(lock) {
                pending.remove(info.serviceName)
                if (info.serviceName == published) {
                    published = null
                    trySend(null)
                }
            }
        }
    }

    nsd.discoverServices(type, NsdManager.PROTOCOL_DNS_SD, listener)
    awaitClose {
        synchronized(lock) { pending.clear() }
        try {
            nsd.stopServiceDiscovery(listener)
        } catch (_: IllegalArgumentException) {
            // Android already removed the listener when discovery failed.
        }
    }
}

@Suppress("DEPRECATION")
private fun isLocalAdbService(info: NsdServiceInfo): Boolean = runCatching {
    val localAddresses = NetworkInterface.getNetworkInterfaces()?.asSequence()?.flatMap { it.inetAddresses.asSequence() }
        ?: emptySequence()
    matchesLocalAdbEndpoint(info.hostAddressesCompat(), localAddresses, info.port, ::loopbackPortInUse)
}.getOrDefault(false)

internal fun matchesLocalAdbEndpoint(
    addresses: List<InetAddress>,
    localAddresses: Sequence<InetAddress>,
    port: Int,
    loopbackPortInUse: (Int) -> Boolean,
): Boolean {
    if (port !in 1..65535 || addresses.isEmpty()) return false
    // Some vendors report a different scope name for the same IPv6 address.
    return localAddresses.any { local -> addresses.any { it.address.contentEquals(local.address) } } &&
        loopbackPortInUse(port)
}

private fun loopbackPortInUse(port: Int): Boolean =
    try {
        ServerSocket().use { it.bind(InetSocketAddress(LOOPBACK, port), 1) }
        false
    } catch (_: BindException) {
        true
    }

@Suppress("DEPRECATION")
private fun NsdServiceInfo.hostAddressesCompat(): List<InetAddress> =
    if (android.os.Build.VERSION.SDK_INT >= 34) hostAddresses.ifEmpty { listOfNotNull(host) }
    else listOfNotNull(host)

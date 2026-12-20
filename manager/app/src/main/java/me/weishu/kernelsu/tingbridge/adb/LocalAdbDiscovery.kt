package me.weishu.kernelsu.tingbridge.adb

import android.content.Context
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.callbackFlow
import java.io.IOException
import java.net.NetworkInterface

internal const val ADB_PAIRING_SERVICE = "_adb-tls-pairing._tcp"
internal const val ADB_CONNECT_SERVICE = "_adb-tls-connect._tcp"

// Like Shizuku, discover on the LAN, but connect only to the local Android
// device. No network host or address from an advertisement is used as a target.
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
                    resolving.remove(name)
                    if (pending[name] === announced) pending.remove(name)
                    resolveNext()
                }

                override fun onServiceResolved(resolved: NsdServiceInfo): Unit = synchronized(lock) {
                    resolving.remove(name)
                    if (pending[name] === announced) {
                        pending.remove(name)
                        val local = runCatching {
                            NetworkInterface.getNetworkInterfaces()?.asSequence()?.any { adapter ->
                                adapter.inetAddresses.asSequence().any { it == resolved.host }
                            } == true
                        }.getOrDefault(false)
                        if (local && resolved.port in 1..65535) {
                            published = name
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

package com.remote.haiertv.wifi

import android.content.Context
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.net.wifi.WifiManager
import android.os.Build
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.atomic.AtomicBoolean
import javax.inject.Inject

data class DiscoveredTv(val name: String, val host: String)

/** Finds Android TV / Google TV sets on the LAN through mDNS (_androidtvremote2._tcp). */
class TvDiscovery @Inject constructor(@ApplicationContext private val context: Context) {

    fun discover(): Flow<List<DiscoveredTv>> = callbackFlow {
        val nsd = context.getSystemService(Context.NSD_SERVICE) as NsdManager
        val wifi = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager
        val lock = wifi.createMulticastLock("haier-remote-mdns").apply { setReferenceCounted(false); acquire() }
        val found = LinkedHashMap<String, DiscoveredTv>()
        val queue = ConcurrentLinkedQueue<NsdServiceInfo>()
        val resolving = AtomicBoolean(false)
        trySend(emptyList())

        fun resolveNext() {
            if (!resolving.compareAndSet(false, true)) return
            val info = queue.poll() ?: run { resolving.set(false); return }
            @Suppress("DEPRECATION")
            nsd.resolveService(info, object : NsdManager.ResolveListener {
                override fun onResolveFailed(si: NsdServiceInfo, errorCode: Int) {
                    resolving.set(false); resolveNext()
                }
                override fun onServiceResolved(si: NsdServiceInfo) {
                    val host = if (Build.VERSION.SDK_INT >= 34) si.hostAddresses.firstOrNull()?.hostAddress
                    else si.host?.hostAddress
                    if (host != null) {
                        synchronized(found) {
                            found[host] = DiscoveredTv(si.serviceName ?: host, host)
                            trySend(found.values.toList())
                        }
                    }
                    resolving.set(false); resolveNext()
                }
            })
        }

        val listener = object : NsdManager.DiscoveryListener {
            override fun onDiscoveryStarted(serviceType: String) {}
            override fun onDiscoveryStopped(serviceType: String) {}
            override fun onStartDiscoveryFailed(serviceType: String, errorCode: Int) { close(IllegalStateException("Network scan failed ($errorCode)")) }
            override fun onStopDiscoveryFailed(serviceType: String, errorCode: Int) {}
            override fun onServiceFound(info: NsdServiceInfo) { queue.add(info); resolveNext() }
            override fun onServiceLost(info: NsdServiceInfo) {
                synchronized(found) {
                    found.entries.removeAll { it.value.name == info.serviceName }
                    trySend(found.values.toList())
                }
            }
        }
        nsd.discoverServices("_androidtvremote2._tcp", NsdManager.PROTOCOL_DNS_SD, listener)
        awaitClose {
            runCatching { nsd.stopServiceDiscovery(listener) }
            runCatching { lock.release() }
        }
    }
}

package com.ipvio.rcontrol.network

import android.content.Context
import android.net.ConnectivityManager
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.net.wifi.WifiManager
import com.ipvio.rcontrol.data.DiscoveredDevice
import com.ipvio.rcontrol.data.ScanEvent
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.Inet4Address
import java.net.InetSocketAddress
import java.net.NetworkInterface
import java.net.Socket
import java.util.concurrent.atomic.AtomicInteger

class LanScanner(private val context: Context) {

    private val priorityPorts = listOf(8765)
    private val fallbackPorts = (8766..8775).toList()

    /**
     * Hybrid LAN discovery:
     * 1. Probes any priority/last-known hosts first for near-instant feedback.
     * 2. Listens for mDNS/NSD (_http._tcp.) advertisements in parallel.
     * 3. Runs a bounded parallel TCP+HTTP /r fingerprint scan across the active /24 subnet.
     */
    fun scan(priorityHosts: List<String> = emptyList()): Flow<ScanEvent> = channelFlow {
        val seen = java.util.Collections.synchronizedSet(mutableSetOf<String>())
        val foundCount = AtomicInteger(0)

        val emitFound: suspend (DiscoveredDevice) -> Unit = { device ->
            if (seen.add(device.id)) {
                foundCount.incrementAndGet()
                send(ScanEvent.Found(device))
            }
        }

        // Start passive mDNS listener concurrently
        val mdnsJob = launch(Dispatchers.IO) {
            withTimeoutOrNull(4_500L) {
                discoverMdnsHttpHosts().collect { (host, port, name) ->
                    val probePort = if (port in 8765..8775) port else 8765
                    val hit = probeIpvio(host, probePort, timeoutMs = 450, source = "mDNS")
                    if (hit != null) {
                        emitFound(hit.copy(name = name.ifBlank { hit.name }))
                    }
                }
            }
        }

        // Step 1: Fast-path priority hosts (last known IP, saved devices)
        val cleanPriority = priorityHosts.map { it.trim() }.filter { it.isNotBlank() }.distinct()
        if (cleanPriority.isNotEmpty()) {
            coroutineScope {
                cleanPriority.map { host ->
                    async(Dispatchers.IO) {
                        for (port in priorityPorts + fallbackPorts) {
                            val hit = probeIpvio(host, port, timeoutMs = 450, source = "Saved")
                            if (hit != null) {
                                emitFound(hit)
                                break
                            }
                        }
                    }
                }.awaitAll()
            }
        }

        // Step 2: Parallel /24 subnet scan on primary port 8765
        val prefix = detectSubnetPrefix()
        val subnetHosts = (1..254).map { "$prefix$it" }.filterNot { it in cleanPriority }
        val total = subnetHosts.size
        val scanned = AtomicInteger(0)
        val semaphore = Semaphore(40)

        send(ScanEvent.Progress(0, total, prefix))

        coroutineScope {
            subnetHosts.map { host ->
                async(Dispatchers.IO) {
                    semaphore.withPermit {
                        val hit = probeIpvio(host, 8765, timeoutMs = 350, source = "LAN")
                        if (hit != null) {
                            emitFound(hit)
                        }
                        val done = scanned.incrementAndGet()
                        if (done % 12 == 0 || done == total) {
                            send(ScanEvent.Progress(done, total, prefix))
                        }
                    }
                }
            }.awaitAll()
        }

        mdnsJob.cancel()
        send(ScanEvent.Finished(foundCount.get()))
    }

    suspend fun probeIpvio(
        host: String,
        port: Int,
        timeoutMs: Int = 450,
        source: String = "LAN"
    ): DiscoveredDevice? = withContext(Dispatchers.IO) {
        val startNs = System.nanoTime()
        runCatching {
            Socket().use { socket ->
                socket.connect(InetSocketAddress(host, port), timeoutMs)
                socket.soTimeout = timeoutMs
                val req = "GET /r HTTP/1.1\r\nHost: $host:$port\r\nConnection: close\r\n\r\n"
                socket.getOutputStream().apply {
                    write(req.toByteArray(Charsets.US_ASCII))
                    flush()
                }
                val reader = BufferedReader(InputStreamReader(socket.getInputStream()))
                val statusLine = reader.readLine().orEmpty()
                if (!statusLine.startsWith("HTTP/")) return@withContext null

                val snippet = StringBuilder(statusLine).append('\n')
                var chars = 0
                while (chars < 2048) {
                    val line = reader.readLine() ?: break
                    snippet.append(line).append('\n')
                    chars += line.length
                }
                val lower = snippet.toString().lowercase()
                val looksLikeIpvio = lower.contains("ipvio") ||
                    lower.contains("/api/") ||
                    lower.contains("phone search") ||
                    lower.contains("remote") ||
                    (statusLine.contains("200") && lower.contains("code"))
                if (looksLikeIpvio) {
                    val rtt = ((System.nanoTime() - startNs) / 1_000_000L).coerceAtLeast(1L)
                    DiscoveredDevice(
                        host = host,
                        port = port,
                        latencyMs = rtt,
                        name = "IPVIO TV",
                        source = source
                    )
                } else {
                    null
                }
            }
        }.getOrNull()
    }

    private fun discoverMdnsHttpHosts(): Flow<Triple<String, Int, String>> = callbackFlow {
        val nsdManager = context.getSystemService(Context.NSD_SERVICE) as? NsdManager
        if (nsdManager == null) {
            close()
            return@callbackFlow
        }

        val discoveryListener = object : NsdManager.DiscoveryListener {
            override fun onDiscoveryStarted(regType: String) = Unit
            override fun onServiceFound(service: NsdServiceInfo) {
                runCatching {
                    @Suppress("DEPRECATION")
                    nsdManager.resolveService(service, object : NsdManager.ResolveListener {
                        override fun onResolveFailed(serviceInfo: NsdServiceInfo, errorCode: Int) = Unit
                        override fun onServiceResolved(serviceInfo: NsdServiceInfo) {
                            @Suppress("DEPRECATION")
                            val ip = serviceInfo.host?.hostAddress ?: return
                            if (ip.contains('.')) {
                                trySend(Triple(ip, serviceInfo.port, serviceInfo.serviceName.orEmpty()))
                            }
                        }
                    })
                }
            }

            override fun onServiceLost(service: NsdServiceInfo) = Unit
            override fun onDiscoveryStopped(serviceType: String) = Unit
            override fun onStartDiscoveryFailed(serviceType: String, errorCode: Int) {
                close()
            }

            override fun onStopDiscoveryFailed(serviceType: String, errorCode: Int) = Unit
        }

        val started = runCatching {
            nsdManager.discoverServices("_http._tcp.", NsdManager.PROTOCOL_DNS_SD, discoveryListener)
            true
        }.getOrDefault(false)

        if (!started) {
            close()
            return@callbackFlow
        }

        awaitClose {
            runCatching { nsdManager.stopServiceDiscovery(discoveryListener) }
        }
    }

    fun detectSubnetPrefix(): String {
        // 1. ConnectivityManager active network link addresses
        runCatching {
            val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            val network = cm?.activeNetwork
            val props = if (network != null) cm.getLinkProperties(network) else null
            val v4 = props?.linkAddresses
                ?.mapNotNull { it.address as? Inet4Address }
                ?.firstOrNull { !it.isLoopbackAddress && it.isSiteLocalAddress }
            if (v4 != null) {
                val host = v4.hostAddress.orEmpty()
                if (host.count { it == '.' } == 3) {
                    return host.substringBeforeLast('.') + "."
                }
            }
        }

        // 2. WifiManager fallback
        runCatching {
            val wm = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
            @Suppress("DEPRECATION")
            val ip = wm?.connectionInfo?.ipAddress ?: 0
            if (ip != 0) {
                val a = ip and 0xff
                val b = ip shr 8 and 0xff
                val c = ip shr 16 and 0xff
                return "$a.$b.$c."
            }
        }

        // 3. NetworkInterface fallback
        runCatching {
            val ifaces = NetworkInterface.getNetworkInterfaces()
            while (ifaces.hasMoreElements()) {
                val iface = ifaces.nextElement()
                if (!iface.isUp || iface.isLoopback) continue
                val addrs = iface.inetAddresses
                while (addrs.hasMoreElements()) {
                    val addr = addrs.nextElement()
                    if (addr is Inet4Address && !addr.isLoopbackAddress && addr.isSiteLocalAddress) {
                        val host = addr.hostAddress.orEmpty()
                        if (host.count { it == '.' } == 3) {
                            return host.substringBeforeLast('.') + "."
                        }
                    }
                }
            }
        }

        return "192.168.1."
    }
}

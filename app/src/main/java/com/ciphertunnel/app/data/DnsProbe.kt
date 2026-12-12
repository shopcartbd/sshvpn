package com.ciphertunnel.app.data

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.SocketTimeoutException
import java.util.concurrent.ThreadLocalRandom

data class DnsProbeResult(
    val endpoint: String?,
    val latencyMillis: Long?,
    val networkLabel: String,
    val message: String
)

object DnsProbe {
    private val publicResolvers = listOf(
        "58.145.191.174:53",
        "185.228.168.9:53",
        "[2404:1c40:1::6]:53",
        "1.1.1.1:53",
        "8.8.8.8:53",
        "9.9.9.9:53",
        "1.0.0.1:53",
        "8.8.4.4:53"
    )

    suspend fun detectBest(
        context: Context,
        tunnelDomain: String = "",
        onEvent: (String) -> Unit = {}
    ): DnsProbeResult = withContext(Dispatchers.IO) {
        val connectivity = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val activeNetwork = connectivity.activeNetwork
        val activeCapabilities = activeNetwork?.let(connectivity::getNetworkCapabilities)
        val network = if (
            activeNetwork != null &&
            activeCapabilities != null &&
            !activeCapabilities.hasTransport(NetworkCapabilities.TRANSPORT_VPN)
        ) {
            activeNetwork
        } else {
            connectivity.allNetworks
                .mapNotNull { candidate ->
                    val candidateCapabilities = connectivity.getNetworkCapabilities(candidate)
                        ?: return@mapNotNull null
                    if (candidateCapabilities.hasTransport(NetworkCapabilities.TRANSPORT_VPN)) {
                        return@mapNotNull null
                    }
                    candidate to candidateCapabilities
                }
                .sortedByDescending { (_, candidateCapabilities) ->
                    candidateCapabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
                }
                .firstOrNull()
                ?.first
        }
            ?: return@withContext DnsProbeResult(null, null, "Offline", "No network connection. Turn on Wi-Fi or mobile data.")
        val capabilities = connectivity.getNetworkCapabilities(network)
            ?: return@withContext DnsProbeResult(null, null, "Unknown network", "Network status is unavailable. Try again.")
        if (!capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)) {
            return@withContext DnsProbeResult(
                null,
                null,
                networkLabel(capabilities),
                "This network has no internet access. Check mobile data, your data balance, or Wi-Fi."
            )
        }

        val networkResolvers = connectivity.getLinkProperties(network)
            ?.dnsServers
            .orEmpty()
            .filter { it.address.size == 4 || it.address.size == 16 }
            .map { address ->
                val host = address.hostAddress ?: return@map null
                if (host.contains(':')) "[$host]:53" else "$host:53"
            }
            .filterNotNull()
        val candidates = (networkResolvers + publicResolvers).distinct()
        val queryName = tunnelDomain.trim().trimEnd('.')
            .takeIf(::isValidQueryName)
            ?: "example.com"
        onEvent(
            if (queryName == "example.com") {
                "Checking DNS resolvers with a standard test domain; enter the tunnel domain for a more relevant check."
            } else {
                "Checking DNS resolvers against the configured tunnel domain."
            }
        )
        val attempts = coroutineScope {
            candidates.map { candidate ->
                async {
                    onEvent("Testing DNS resolver $candidate")
                    val attempt = probe(network, candidate, queryName)
                    onEvent(
                        if (attempt.success == null) {
                            "$candidate: ${attempt.diagnostic}"
                        } else {
                            "DNS reply from $candidate in ${attempt.success.latencyMillis} ms"
                        }
                    )
                    attempt
                }
            }
                .awaitAll()
        }
        val best = attempts.mapNotNull { it.success }.minByOrNull { it.latencyMillis }
        val label = networkLabel(capabilities)
        if (best != null) {
            DnsProbeResult(best.endpoint, best.latencyMillis, label, "Fastest DNS on $label: ${best.latencyMillis} ms")
        } else {
            val isValidated = capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
            val message = if (isValidated) {
                "Internet is available on $label, but DNS probes did not reply. Your network may restrict direct DNS."
            } else {
                "No verified internet or DNS response on $label. Check data balance, mobile data, Wi-Fi, or sign in to the network."
            }
            DnsProbeResult(null, null, label, message)
        }
    }

    private fun networkLabel(capabilities: NetworkCapabilities): String = when {
        capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "Wi-Fi"
        capabilities.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "Mobile data"
        capabilities.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> "Ethernet"
        else -> "Current network"
    }

    private fun probe(network: android.net.Network, rawEndpoint: String, queryName: String): DnsProbeAttempt {
        val endpoint = DnsEndpoint.parse(rawEndpoint)
            ?: return DnsProbeAttempt(null, "Invalid resolver endpoint")
        val address = try {
            InetAddress.getByName(endpoint.host)
        } catch (e: Exception) {
            return DnsProbeAttempt(null, "Resolver address failed: ${e.message ?: "lookup failed"}")
        }
        val id = ThreadLocalRandom.current().nextInt(0, 65_536)
        val query = buildQuery(id, queryName)
        val socket = DatagramSocket()

        return try {
            network.bindSocket(socket)
            socket.soTimeout = 1_200
            socket.connect(InetSocketAddress(address, endpoint.port))
            val request = DatagramPacket(query, query.size)
            val responseBytes = ByteArray(512)
            val response = DatagramPacket(responseBytes, responseBytes.size)
            val startedAt = System.nanoTime()
            socket.send(request)
            socket.receive(response)
            val elapsed = ((System.nanoTime() - startedAt) / 1_000_000L).coerceAtLeast(1L)

            if (response.length < 12) return DnsProbeAttempt(null, "Invalid DNS response")
            val responseId = ((responseBytes[0].toInt() and 0xff) shl 8) or
                (responseBytes[1].toInt() and 0xff)
            val flags = ((responseBytes[2].toInt() and 0xff) shl 8) or
                (responseBytes[3].toInt() and 0xff)
            val questionCount = ((responseBytes[4].toInt() and 0xff) shl 8) or
                (responseBytes[5].toInt() and 0xff)
            val responseCode = flags and 0x000f
            if (
                responseId != id ||
                (flags and 0x8000) == 0 ||
                questionCount != 1
            ) {
                return DnsProbeAttempt(null, "Invalid DNS response")
            }
            if (responseCode != 0) {
                return DnsProbeAttempt(null, "DNS server returned RCODE=$responseCode")
            }
            DnsProbeAttempt(DnsProbeSuccess(endpoint.toString(), elapsed), "DNS reply received")
        } catch (_: SocketTimeoutException) {
            DnsProbeAttempt(null, "Timeout waiting for DNS response")
        } catch (e: Exception) {
            DnsProbeAttempt(null, e.message ?: e.javaClass.simpleName)
        } finally {
            socket.close()
        }
    }

    private fun buildQuery(id: Int, queryName: String): ByteArray {
        val bytes = ByteArrayOutputStream(64)
        bytes.write((id shr 8) and 0xff)
        bytes.write(id and 0xff)
        bytes.write(0x01)
        bytes.write(0x00)
        bytes.write(0x00); bytes.write(0x01)
        bytes.write(0x00); bytes.write(0x00)
        bytes.write(0x00); bytes.write(0x00)
        bytes.write(0x00); bytes.write(0x00)

        queryName.split('.').forEach { label ->
            val labelBytes = label.toByteArray(Charsets.US_ASCII)
            bytes.write(labelBytes.size)
            bytes.write(labelBytes)
        }
        bytes.write(0x00)
        bytes.write(0x00); bytes.write(0x01)
        bytes.write(0x00); bytes.write(0x01)
        return bytes.toByteArray()
    }

    private fun isValidQueryName(name: String): Boolean {
        if (name.length !in 1..253) return false
        val labelPattern = Regex("^[A-Za-z0-9](?:[A-Za-z0-9-]{0,61}[A-Za-z0-9])?$")
        val labels = name.split('.')
        return labels.size >= 2 && labels.all { it.length in 1..63 && labelPattern.matches(it) }
    }

    private data class DnsProbeSuccess(val endpoint: String, val latencyMillis: Long)
    private data class DnsProbeAttempt(val success: DnsProbeSuccess?, val diagnostic: String)
}

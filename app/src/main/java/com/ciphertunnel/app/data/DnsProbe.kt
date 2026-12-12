package com.ciphertunnel.app.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.util.concurrent.ThreadLocalRandom
import java.util.Locale

/** Measures real DNS UDP response time rather than relying on ICMP ping. */
data class DnsProbeResult(val endpoint: String, val latencyMillis: Long)

object DnsProbe {
    private val candidates: List<String> = buildList {
        val regionCandidates = when (Locale.getDefault().country.uppercase()) {
            "BD", "PK", "IN", "NP", "LK" -> listOf(
                "1.1.1.1:53",
                "8.8.8.8:53",
                "9.9.9.9:53",
                "1.0.0.1:53",
                "8.8.4.4:53"
            )
            else -> listOf(
                "8.8.8.8:53",
                "1.1.1.1:53",
                "9.9.9.9:53",
                "8.8.4.4:53",
                "1.0.0.1:53"
            )
        }
        addAll(regionCandidates)
    }

    suspend fun detectBest(): DnsProbeResult? = withContext(Dispatchers.IO) {
        coroutineScope {
            candidates.map { candidate ->
                async { probe(candidate) }
            }.awaitAll()
                .filterNotNull()
                .minByOrNull { it.latencyMillis }
        }
    }

    private fun probe(rawEndpoint: String): DnsProbeResult? {
        val endpoint = DnsEndpoint.parse(rawEndpoint) ?: return null
        val id = ThreadLocalRandom.current().nextInt(0, 65_536)
        val query = buildQuery(id)
        val socket = DatagramSocket()

        return try {
            socket.soTimeout = 1_400
            val address = InetAddress.getByName(endpoint.host)
            val request = DatagramPacket(query, query.size, address, endpoint.port)
            val responseBytes = ByteArray(512)
            val response = DatagramPacket(responseBytes, responseBytes.size)

            val startedAt = System.nanoTime()
            socket.send(request)
            socket.receive(response)
            val elapsed = ((System.nanoTime() - startedAt) / 1_000_000L).coerceAtLeast(1L)

            if (response.length < 12) return null
            val responseId = ((responseBytes[0].toInt() and 0xff) shl 8) or
                (responseBytes[1].toInt() and 0xff)
            val flags = ((responseBytes[2].toInt() and 0xff) shl 8) or
                (responseBytes[3].toInt() and 0xff)
            val isResponse = (flags and 0x8000) != 0
            val hasNoError = (flags and 0x000f) == 0

            if (responseId == id && isResponse && hasNoError) {
                DnsProbeResult(endpoint.toString(), elapsed)
            } else {
                null
            }
        } catch (_: Exception) {
            null
        } finally {
            socket.close()
        }
    }

    private fun buildQuery(id: Int): ByteArray {
        val bytes = ByteArrayOutputStream(64)
        bytes.write((id shr 8) and 0xff)
        bytes.write(id and 0xff)
        bytes.write(0x01) // recursion desired
        bytes.write(0x00)
        bytes.write(0x00); bytes.write(0x01) // one question
        bytes.write(0x00); bytes.write(0x00) // answer count
        bytes.write(0x00); bytes.write(0x00) // authority count
        bytes.write(0x00); bytes.write(0x00) // additional count

        "example.com".split('.').forEach { label ->
            val labelBytes = label.toByteArray(Charsets.US_ASCII)
            bytes.write(labelBytes.size)
            bytes.write(labelBytes)
        }
        bytes.write(0x00) // root label
        bytes.write(0x00); bytes.write(0x01) // A record
        bytes.write(0x00); bytes.write(0x01) // Internet class
        return bytes.toByteArray()
    }
}

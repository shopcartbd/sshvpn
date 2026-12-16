package com.ciphertunnel.app.data

import java.io.ByteArrayOutputStream
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetSocketAddress
import java.security.SecureRandom

/**
 * Step by step checks that run in Kotlin, before and without the VPN tunnel.
 *
 * Step 1: a resolver answers a plain DNS query at all.
 * Step 2: the resolver answers a TXT query under the tunnel zone, which is what DNSTT needs.
 * The Noise handshake itself runs inside the Go library and is reported by the tunnel logs.
 */
object DnsDiagnostics {
    private const val TYPE_TXT = 16
    private const val CLASS_IN = 1
    private val random = SecureRandom()

    data class Check(
        val endpoint: DnsEndpoint,
        val answered: Boolean,
        val rcode: Int?,
        val answerCount: Int,
        val latencyMillis: Long?,
        val message: String
    )

    /** Builds a DNS query packet with the recursion-desired flag set. */
    fun buildQuery(id: Int, name: String, type: Int): ByteArray {
        val out = ByteArrayOutputStream()
        writeU16(out, id)
        writeU16(out, 0x0100) // standard query, recursion desired
        writeU16(out, 1)      // QDCOUNT
        writeU16(out, 0)      // ANCOUNT
        writeU16(out, 0)      // NSCOUNT
        writeU16(out, 0)      // ARCOUNT
        for (label in name.trimEnd('.').split('.')) {
            val bytes = label.toByteArray(Charsets.US_ASCII)
            require(bytes.isNotEmpty() && bytes.size <= 63) { "Invalid DNS label '$label'." }
            out.write(bytes.size)
            out.write(bytes)
        }
        out.write(0)
        writeU16(out, type)
        writeU16(out, CLASS_IN)
        return out.toByteArray()
    }

    /** Returns the response code and answer count, or null if the packet is not a valid response for [id]. */
    fun parseResponse(packet: ByteArray, length: Int, id: Int): Pair<Int, Int>? {
        if (length < 12) return null
        val responseId = ((packet[0].toInt() and 0xFF) shl 8) or (packet[1].toInt() and 0xFF)
        if (responseId != id) return null
        val flags = ((packet[2].toInt() and 0xFF) shl 8) or (packet[3].toInt() and 0xFF)
        val isResponse = flags and 0x8000 != 0
        if (!isResponse) return null
        val rcode = flags and 0x000F
        val answers = ((packet[6].toInt() and 0xFF) shl 8) or (packet[7].toInt() and 0xFF)
        return rcode to answers
    }

    /** Sends one UDP query and waits for the matching response. Blocking; call from a background thread. */
    fun check(endpoint: DnsEndpoint, name: String, timeoutMillis: Int = 4_000): Check {
        val id = random.nextInt(0x10000)
        val query = try {
            buildQuery(id, name, TYPE_TXT)
        } catch (e: IllegalArgumentException) {
            return Check(endpoint, false, null, 0, null, e.message ?: "Invalid name")
        }
        val started = System.nanoTime()
        return try {
            DatagramSocket().use { socket ->
                socket.soTimeout = timeoutMillis
                socket.connect(InetSocketAddress(endpoint.host, endpoint.port))
                socket.send(DatagramPacket(query, query.size))
                val buffer = ByteArray(1500)
                val response = DatagramPacket(buffer, buffer.size)
                // Ignore stray packets until our id arrives; the socket timeout ends the loop.
                var parsed: Pair<Int, Int>? = null
                while (parsed == null) {
                    socket.receive(response)
                    parsed = parseResponse(buffer, response.length, id)
                }
                val elapsed = (System.nanoTime() - started) / 1_000_000
                val (rcode, answers) = checkNotNull(parsed)
                val message = when (rcode) {
                    0 -> if (answers > 0) "Answered with $answers record(s)." else "Answered, but with no records."
                    2 -> "Server failure (SERVFAIL). The zone is probably not delegated correctly."
                    3 -> "Name does not exist (NXDOMAIN). The zone is not delegated to this resolver's view."
                    5 -> "Refused by the resolver."
                    else -> "Resolver returned rcode $rcode."
                }
                Check(endpoint, true, rcode, answers, elapsed, message)
            }
        } catch (e: java.net.SocketTimeoutException) {
            Check(endpoint, false, null, 0, null, "No answer within ${timeoutMillis / 1000}s. The resolver is blocked or cannot reach the zone.")
        } catch (e: Exception) {
            Check(endpoint, false, null, 0, null, "Could not query: ${e.message ?: e.javaClass.simpleName}")
        }
    }

    /** A random label under the zone, so resolver caches cannot answer the check. */
    fun probeName(zone: String): String {
        val label = (1..10).map { "abcdefghijklmnopqrstuvwxyz0123456789"[random.nextInt(36)] }.joinToString("")
        return "$label.${zone.trim().trimEnd('.')}"
    }

    private fun writeU16(out: ByteArrayOutputStream, value: Int) {
        out.write((value shr 8) and 0xFF)
        out.write(value and 0xFF)
    }
}

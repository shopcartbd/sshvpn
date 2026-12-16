package com.ciphertunnel.app.data

/** A DNS resolver address as host and port. Pure Kotlin so it can be unit tested without Android. */
data class DnsEndpoint(val host: String, val port: Int) {
    override fun toString(): String = if (host.contains(':')) "[$host]:$port" else "$host:$port"

    fun isNumericIp(): Boolean {
        if (host.contains(':')) return host.matches(Regex("^[0-9A-Fa-f:.]+$"))
        val parts = host.split('.')
        return parts.size == 4 && parts.all { part ->
            part.isNotEmpty() && part.all(Char::isDigit) && (part.toIntOrNull() ?: 256) in 0..255
        }
    }

    val isIpv4: Boolean get() = !host.contains(':') && isNumericIp()

    companion object {
        fun parse(raw: String): DnsEndpoint? {
            val value = raw.trim()
            if (value.startsWith('[')) {
                val close = value.indexOf(']')
                if (close <= 1 || close + 1 >= value.length || value[close + 1] != ':') return null
                val host = value.substring(1, close)
                val port = value.substring(close + 2).toIntOrNull() ?: return null
                return if (port in 1..65535) DnsEndpoint(host, port) else null
            }

            val separator = value.lastIndexOf(':')
            if (separator <= 0 || separator == value.lastIndex) return null
            val host = value.substring(0, separator).trim()
            val port = value.substring(separator + 1).toIntOrNull() ?: return null
            if (host.isBlank() || host.any(Char::isWhitespace) || port !in 1..65535) return null
            // Unbracketed IPv6 is ambiguous in host:port notation; require [address]:port.
            if (host.contains(':')) return null
            return DnsEndpoint(host, port)
        }
    }
}

/**
 * A comma separated list of DNS resolvers, for example "8.8.8.8:53, 1.1.1.1".
 * The bundled DNSTT engine opens an IPv4 UDP socket, so only IPv4 resolvers are accepted.
 */
object DnsList {
    const val MAX_ENTRIES = 6
    const val DEFAULT_PORT = 53

    data class Result(val endpoints: List<DnsEndpoint>, val error: String?)

    fun parse(raw: String): Result {
        val tokens = raw.split(',', ';', '\n', '\t', ' ')
            .map { it.trim() }
            .filter { it.isNotEmpty() }
        if (tokens.isEmpty()) {
            return Result(
                emptyList(),
                "Enter at least one DNS resolver, for example 8.8.8.8:53. Separate several with commas."
            )
        }
        if (tokens.size > MAX_ENTRIES) {
            return Result(emptyList(), "Use at most $MAX_ENTRIES DNS resolvers.")
        }

        val endpoints = ArrayList<DnsEndpoint>()
        for (token in tokens) {
            val isIpv6 = token.startsWith('[') || token.count { it == ':' } > 1
            if (isIpv6) {
                return Result(
                    emptyList(),
                    "IPv6 resolver '$token' is not supported by the DNSTT engine yet. Use an IPv4 resolver."
                )
            }
            val withPort = if (token.contains(':')) token else "$token:$DEFAULT_PORT"
            val endpoint = DnsEndpoint.parse(withPort)
            if (endpoint == null || !endpoint.isIpv4) {
                return Result(
                    emptyList(),
                    "'$token' is not a valid IPv4 resolver. Example: 8.8.8.8:53"
                )
            }
            if (endpoints.none { it == endpoint }) endpoints.add(endpoint)
        }
        return Result(endpoints, null)
    }

    /** Canonical "host:port,host:port" text, or the trimmed input when it cannot be parsed. */
    fun normalize(raw: String): String {
        val result = parse(raw)
        return if (result.error == null) result.endpoints.joinToString(",") { it.toString() } else raw.trim()
    }

    fun format(endpoints: List<DnsEndpoint>): String = endpoints.joinToString(",") { it.toString() }
}

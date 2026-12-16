package com.ciphertunnel.app.data

import java.net.URLDecoder

/**
 * A parsed VLESS or Trojan share link. Pure Kotlin, so it can be unit tested without Android.
 * The engine that actually connects is not part of this file.
 */
data class V2RayLink(
    val protocol: Protocol,
    val secret: String,          // VLESS UUID or Trojan password
    val address: String,
    val port: Int,
    val security: String,        // "tls", "reality", "none"
    val sni: String,
    val transport: String,       // "tcp", "ws", "grpc"
    val path: String,
    val hostHeader: String,
    val name: String
) {
    enum class Protocol { VLESS, TROJAN }

    companion object {
        /** Returns the parsed link, or null with a reason in [errorOut] when it is not usable. */
        fun parse(raw: String, errorOut: MutableList<String>? = null): V2RayLink? {
            val text = raw.trim()
            val protocol = when {
                text.startsWith("vless://", ignoreCase = true) -> Protocol.VLESS
                text.startsWith("trojan://", ignoreCase = true) -> Protocol.TROJAN
                else -> {
                    errorOut?.add("Link must start with vless:// or trojan://")
                    return null
                }
            }

            val withoutScheme = text.substringAfter("://")
            val name = withoutScheme.substringAfter('#', "").let { URLDecoder.decode(it, "UTF-8") }
            val beforeName = withoutScheme.substringBefore('#')
            val query = beforeName.substringAfter('?', "")
            val authority = beforeName.substringBefore('?')

            val secret = authority.substringBefore('@', "")
            val hostPort = authority.substringAfter('@', "")
            if (secret.isBlank() || hostPort.isBlank()) {
                errorOut?.add("Link is missing its ID or password before the '@' sign.")
                return null
            }

            val address: String
            val port: Int
            if (hostPort.startsWith('[')) {
                val close = hostPort.indexOf(']')
                if (close < 0 || close + 2 > hostPort.length || hostPort[close + 1] != ':') {
                    errorOut?.add("IPv6 address in the link is malformed.")
                    return null
                }
                address = hostPort.substring(1, close)
                port = hostPort.substring(close + 2).toIntOrNull() ?: -1
            } else {
                address = hostPort.substringBeforeLast(':', "")
                port = hostPort.substringAfterLast(':', "").toIntOrNull() ?: -1
            }
            if (address.isBlank()) {
                errorOut?.add("Link is missing the server address.")
                return null
            }
            if (port !in 1..65535) {
                errorOut?.add("Link port must be between 1 and 65535.")
                return null
            }

            val params = parseQuery(query)
            val security = params["security"]?.lowercase() ?: "none"
            if (protocol == Protocol.TROJAN && security == "none") {
                errorOut?.add("Trojan links need TLS. Add security=tls to the link.")
                return null
            }

            return V2RayLink(
                protocol = protocol,
                secret = URLDecoder.decode(secret, "UTF-8"),
                address = address,
                port = port,
                security = security,
                sni = params["sni"] ?: params["host"] ?: "",
                transport = params["type"]?.lowercase() ?: "tcp",
                path = params["path"] ?: "",
                hostHeader = params["host"] ?: "",
                name = name
            )
        }

        private fun parseQuery(query: String): Map<String, String> {
            if (query.isBlank()) return emptyMap()
            return query.split('&')
                .mapNotNull { part ->
                    val key = part.substringBefore('=', "")
                    if (key.isBlank()) null
                    else key to URLDecoder.decode(part.substringAfter('=', ""), "UTF-8")
                }
                .toMap()
        }
    }
}

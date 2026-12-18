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
    val name: String,
    val alterId: Int = 0,        // VMess only
    val cipher: String = "auto"  // VMess only
) {
    enum class Protocol { VLESS, TROJAN, VMESS }

    companion object {
        /** Returns the parsed link, or null with a reason in [errorOut] when it is not usable. */
        fun parse(raw: String, errorOut: MutableList<String>? = null): V2RayLink? {
            val text = raw.trim()
            if (text.startsWith("vmess://", ignoreCase = true)) return parseVmess(text, errorOut)
            val protocol = when {
                text.startsWith("vless://", ignoreCase = true) -> Protocol.VLESS
                text.startsWith("trojan://", ignoreCase = true) -> Protocol.TROJAN
                else -> {
                    errorOut?.add("Link must start with vless://, trojan:// or vmess://")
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

        /**
         * VMess share links are "vmess://" + base64(JSON). The JSON is flat, so fields are read
         * with a small reader instead of a JSON library (keeps unit tests free of Android stubs).
         */
        private fun parseVmess(text: String, errorOut: MutableList<String>?): V2RayLink? {
            val encoded = text.substringAfter("://").substringBefore('#').trim()
            val json = try {
                val normalized = encoded.replace('-', '+').replace('_', '/')
                val padded = normalized + "=".repeat((4 - normalized.length % 4) % 4)
                String(java.util.Base64.getDecoder().decode(padded), Charsets.UTF_8)
            } catch (e: IllegalArgumentException) {
                errorOut?.add("VMess link is not valid base64.")
                return null
            }
            fun field(key: String): String? {
                Regex("\"$key\"\\s*:\\s*\"((?:[^\"\\\\]|\\\\.)*)\"").find(json)?.let {
                    return it.groupValues[1].replace("\\/", "/")
                }
                return Regex("\"$key\"\\s*:\\s*(-?\\d+)").find(json)?.groupValues?.get(1)
            }
            val address = field("add")?.trim().orEmpty()
            val port = field("port")?.toIntOrNull() ?: -1
            val id = field("id")?.trim().orEmpty()
            if (address.isBlank() || id.isBlank()) {
                errorOut?.add("VMess link is missing the server address or ID.")
                return null
            }
            if (port !in 1..65535) {
                errorOut?.add("VMess link port must be between 1 and 65535.")
                return null
            }
            val tls = (field("tls") ?: "").lowercase()
            val security = if (tls == "tls") "tls" else "none"
            val net = (field("net") ?: "tcp").lowercase().ifBlank { "tcp" }
            val host = field("host") ?: ""
            return V2RayLink(
                protocol = Protocol.VMESS,
                secret = id,
                address = address,
                port = port,
                security = security,
                sni = field("sni")?.takeIf { it.isNotBlank() } ?: host,
                transport = net,
                path = field("path") ?: "",
                hostHeader = host,
                name = field("ps") ?: "",
                alterId = field("aid")?.toIntOrNull() ?: 0,
                cipher = field("scy")?.takeIf { it.isNotBlank() } ?: "auto"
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

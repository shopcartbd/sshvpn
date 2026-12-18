package com.ciphertunnel.app.data

import java.net.URLDecoder
import java.net.URLEncoder
import java.util.Base64

/**
 * One proxy outbound: VLESS, VMess, Trojan, Shadowsocks, SOCKS5 or HTTP.
 * Parsed from a share link or built from the form. Pure Kotlin, so it can be unit tested without Android.
 * The engine that actually connects is not part of this file.
 */
data class V2RayLink(
    val protocol: Protocol,
    val secret: String,          // UUID (VLESS/VMess), password (Trojan, Shadowsocks, SOCKS, HTTP)
    val address: String,
    val port: Int,
    val security: String,        // "tls" or "none"
    val sni: String,
    val transport: String,       // "tcp" or "ws"
    val path: String,
    val hostHeader: String,
    val name: String,
    val alterId: Int = 0,        // VMess only
    val cipher: String = "auto", // VMess security; Shadowsocks method
    val user: String = "",       // SOCKS and HTTP username
    val allowInsecure: Boolean = false,
    val fragment: Boolean = false // split the TLS ClientHello to get past DPI; needs TLS
) {
    enum class Protocol(val label: String) {
        VLESS("VLESS"),
        VMESS("VMess"),
        TROJAN("Trojan"),
        SHADOWSOCKS("Shadowsocks"),
        SOCKS("SOCKS5"),
        HTTP("HTTP")
    }

    /** The share-link form of this outbound. [parse] reads it back. */
    fun toUri(): String {
        val hostPort = if (address.contains(':')) "[$address]:$port" else "$address:$port"
        val fragmentPart = if (name.isBlank()) "" else "#" + enc(name)
        return when (protocol) {
            Protocol.VMESS -> {
                val fragFlag = if (fragment && security == "tls") "1" else "0"
                val json = """{"v":"2","ps":${XrayConfig.str(name)},"add":${XrayConfig.str(address)},""" +
                    """"port":"$port","id":${XrayConfig.str(secret)},"aid":"$alterId",""" +
                    """"scy":${XrayConfig.str(cipher)},"net":${XrayConfig.str(transport)},"type":"none",""" +
                    """"host":${XrayConfig.str(hostHeader)},"path":${XrayConfig.str(path)},""" +
                    """"tls":"${if (security == "tls") "tls" else ""}","sni":${XrayConfig.str(sni)},"frag":"$fragFlag"}"""
                "vmess://" + Base64.getUrlEncoder().withoutPadding().encodeToString(json.toByteArray(Charsets.UTF_8))
            }
            Protocol.VLESS, Protocol.TROJAN -> {
                val scheme = if (protocol == Protocol.VLESS) "vless" else "trojan"
                "$scheme://${enc(secret)}@$hostPort?${query(security)}$fragmentPart"
            }
            Protocol.SHADOWSOCKS -> {
                val userInfo = Base64.getUrlEncoder().withoutPadding()
                    .encodeToString("$cipher:$secret".toByteArray(Charsets.UTF_8))
                "ss://$userInfo@$hostPort$fragmentPart"
            }
            Protocol.SOCKS -> "socks://${userInfo()}@$hostPort?${query("none")}$fragmentPart"
            Protocol.HTTP -> {
                val scheme = if (security == "tls") "https" else "http"
                "$scheme://${userInfo()}@$hostPort?${query(security)}$fragmentPart"
            }
        }
    }

    private fun userInfo(): String {
        return if (user.isBlank() && secret.isBlank()) "" else "${enc(user)}:${enc(secret)}"
    }

    private fun query(securityValue: String): String {
        val parts = mutableListOf("security=${enc(securityValue)}", "type=${enc(transport)}")
        if (sni.isNotBlank()) parts += "sni=${enc(sni)}"
        if (transport == "ws" && path.isNotBlank()) parts += "path=${enc(path)}"
        if (hostHeader.isNotBlank()) parts += "host=${enc(hostHeader)}"
        if (allowInsecure && securityValue == "tls") parts += "allowInsecure=1"
        if (fragment && securityValue == "tls") parts += "fragment=1"
        return parts.joinToString("&")
    }

    companion object {
        /** Returns the parsed link, or null with a reason in [errorOut] when it is not usable. */
        fun parse(raw: String, errorOut: MutableList<String>? = null): V2RayLink? {
            val text = raw.trim()
            return when (text.substringBefore("://", "").lowercase()) {
                "vmess" -> parseVmess(text, errorOut)
                "vless" -> parseStandard(text, Protocol.VLESS, errorOut)
                "trojan" -> parseStandard(text, Protocol.TROJAN, errorOut)
                "ss" -> parseShadowsocks(text, errorOut)
                "socks", "socks5" -> parseProxy(text, Protocol.SOCKS, errorOut)
                "http", "https" -> parseProxy(text, Protocol.HTTP, errorOut)
                else -> {
                    errorOut?.add("Link must start with vless://, trojan://, vmess://, ss://, socks:// or http://")
                    null
                }
            }
        }

        private fun parseStandard(text: String, protocol: Protocol, errorOut: MutableList<String>?): V2RayLink? {
            val withoutScheme = text.substringAfter("://")
            val name = decodeOrEmpty(withoutScheme.substringAfter('#', ""))
            val beforeName = withoutScheme.substringBefore('#')
            val query = beforeName.substringAfter('?', "")
            val authority = beforeName.substringBefore('?')

            val secret = authority.substringBefore('@', "")
            val hostPort = authority.substringAfter('@', "")
            if (secret.isBlank() || hostPort.isBlank()) {
                errorOut?.add("Link is missing its ID or password before the '@' sign.")
                return null
            }
            val (address, port) = splitHostPort(hostPort, errorOut) ?: return null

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
                name = name,
                allowInsecure = isTrue(params["allowInsecure"]),
                fragment = isTrue(params["fragment"]) && security == "tls"
            )
        }

        /**
         * Shadowsocks: ss://base64(method:password)@host:port#name (SIP002).
         * Also accepts ss://method:password@host:port and the older fully-encoded form.
         */
        private fun parseShadowsocks(text: String, errorOut: MutableList<String>?): V2RayLink? {
            val withoutScheme = text.substringAfter("://")
            val name = decodeOrEmpty(withoutScheme.substringAfter('#', ""))
            val beforeName = withoutScheme.substringBefore('#').substringBefore('?')

            val userPart: String
            val hostPort: String
            if (beforeName.contains('@')) {
                userPart = beforeName.substringBeforeLast('@')
                hostPort = beforeName.substringAfterLast('@')
            } else {
                val decoded = decodeBase64(beforeName)
                if (decoded == null || !decoded.contains('@')) {
                    errorOut?.add("Shadowsocks link is not valid.")
                    return null
                }
                userPart = decoded.substringBeforeLast('@')
                hostPort = decoded.substringAfterLast('@')
            }
            val userInfo = decodeBase64(userPart)?.takeIf { it.contains(':') }
                ?: URLDecoder.decode(userPart, "UTF-8")
            val method = userInfo.substringBefore(':', "")
            val password = userInfo.substringAfter(':', "")
            if (method.isBlank() || password.isBlank()) {
                errorOut?.add("Shadowsocks link needs the method and password.")
                return null
            }
            val (address, port) = splitHostPort(hostPort, errorOut) ?: return null

            return V2RayLink(
                protocol = Protocol.SHADOWSOCKS,
                secret = password,
                address = address,
                port = port,
                security = "none",
                sni = "",
                transport = "tcp",
                path = "",
                hostHeader = "",
                name = name,
                cipher = method
            )
        }

        /** socks://user:pass@host:port and http(s)://user:pass@host:port. Credentials are optional. */
        private fun parseProxy(text: String, protocol: Protocol, errorOut: MutableList<String>?): V2RayLink? {
            val scheme = text.substringBefore("://").lowercase()
            val withoutScheme = text.substringAfter("://")
            val name = decodeOrEmpty(withoutScheme.substringAfter('#', ""))
            val beforeName = withoutScheme.substringBefore('#')
            val query = beforeName.substringAfter('?', "")
            val authority = beforeName.substringBefore('?')

            val userPart = if (authority.contains('@')) authority.substringBeforeLast('@') else ""
            val hostPort = authority.substringAfterLast('@')
            val user = decodeOrEmpty(userPart.substringBefore(':'))
            val password = decodeOrEmpty(userPart.substringAfter(':', ""))
            val (address, port) = splitHostPort(hostPort, errorOut) ?: return null

            val params = parseQuery(query)
            val defaultSecurity = if (protocol == Protocol.HTTP && scheme == "https") "tls" else "none"
            val security = params["security"]?.lowercase() ?: defaultSecurity

            return V2RayLink(
                protocol = protocol,
                secret = password,
                address = address,
                port = port,
                security = security,
                sni = params["sni"] ?: "",
                transport = params["type"]?.lowercase() ?: "tcp",
                path = params["path"] ?: "",
                hostHeader = params["host"] ?: "",
                name = name,
                user = user,
                allowInsecure = isTrue(params["allowInsecure"]),
                fragment = isTrue(params["fragment"]) && security == "tls"
            )
        }

        /**
         * VMess share links are "vmess://" + base64(JSON). The JSON is flat, so fields are read
         * with a small reader instead of a JSON library (keeps unit tests free of Android stubs).
         */
        private fun parseVmess(text: String, errorOut: MutableList<String>?): V2RayLink? {
            val encoded = text.substringAfter("://").substringBefore('#').trim()
            val json = decodeBase64(encoded) ?: run {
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
                cipher = field("scy")?.takeIf { it.isNotBlank() } ?: "auto",
                fragment = field("frag") == "1" && security == "tls"
            )
        }

        /** Splits "host:port" or "[ipv6]:port". Reports a reason and returns null when unusable. */
        private fun splitHostPort(hostPort: String, errorOut: MutableList<String>?): Pair<String, Int>? {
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
            return address to port
        }

        private fun decodeBase64(value: String): String? {
            return try {
                val normalized = value.trim().replace('-', '+').replace('_', '/')
                val padded = normalized + "=".repeat((4 - normalized.length % 4) % 4)
                String(Base64.getDecoder().decode(padded), Charsets.UTF_8)
            } catch (e: IllegalArgumentException) {
                null
            }
        }

        private fun isTrue(value: String?): Boolean {
            return value == "1" || value.equals("true", ignoreCase = true)
        }

        private fun decodeOrEmpty(value: String): String {
            return try {
                URLDecoder.decode(value, "UTF-8")
            } catch (e: IllegalArgumentException) {
                value
            }
        }

        private fun enc(value: String): String =
            URLEncoder.encode(value, "UTF-8").replace("+", "%20")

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

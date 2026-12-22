package com.ciphertunnel.app.data

/**
 * Builds an Xray JSON config for one outbound from a parsed [V2RayLink].
 * Supports TCP and WebSocket transports, with TLS or no security.
 */
object XrayConfig {
    data class Result(val json: String?, val error: String?)

    /**
     * [checkSocksPort]: when set, adds a loopback SOCKS inbound that goes through the same proxy outbound.
     * The app uses it to test that the server really answers before it reports "Connected".
     */
    fun build(link: V2RayLink, checkSocksPort: Int? = null): Result {
        if (link.transport != "tcp" && link.transport != "ws") {
            return Result(null, "Transport '${link.transport}' is not supported yet. Use TCP or WebSocket.")
        }
        if (link.security != "tls" && link.security != "none") {
            return Result(null, "Security '${link.security}' is not supported yet. Use TLS or none.")
        }
        if (link.protocol == V2RayLink.Protocol.TROJAN && link.security != "tls") {
            return Result(null, "Trojan needs TLS.")
        }
        val secretOptional = link.protocol == V2RayLink.Protocol.SOCKS || link.protocol == V2RayLink.Protocol.HTTP
        if (!secretOptional && link.secret.isBlank()) {
            return Result(null, "Enter the UUID or password.")
        }

        val protocol: String
        val settings: String
        when (link.protocol) {
            V2RayLink.Protocol.VLESS -> {
                protocol = "vless"
                settings = """{"vnext":[{"address":${str(link.address)},"port":${link.port},""" +
                    """"users":[{"id":${str(link.secret)},"encryption":"none"}]}]}"""
            }
            V2RayLink.Protocol.VMESS -> {
                protocol = "vmess"
                settings = """{"vnext":[{"address":${str(link.address)},"port":${link.port},""" +
                    """"users":[{"id":${str(link.secret)},"alterId":${link.alterId},""" +
                    """"security":${str(link.cipher)}}]}]}"""
            }
            V2RayLink.Protocol.TROJAN -> {
                protocol = "trojan"
                settings = """{"servers":[{"address":${str(link.address)},"port":${link.port},""" +
                    """"password":${str(link.secret)}}]}"""
            }
            V2RayLink.Protocol.SHADOWSOCKS -> {
                protocol = "shadowsocks"
                val method = link.cipher.ifBlank { "aes-256-gcm" }
                settings = """{"servers":[{"address":${str(link.address)},"port":${link.port},""" +
                    """"method":${str(method)},"password":${str(link.secret)}}]}"""
            }
            V2RayLink.Protocol.SOCKS -> {
                protocol = "socks"
                settings = """{"servers":[{"address":${str(link.address)},"port":${link.port}${users(link)}}]}"""
            }
            V2RayLink.Protocol.HTTP -> {
                protocol = "http"
                settings = """{"servers":[{"address":${str(link.address)},"port":${link.port}${users(link)}}]}"""
            }
        }

        val serverName = link.sni.ifBlank { link.address }
        val tls = if (link.security == "tls") {
            val insecure = if (link.allowInsecure) ""","allowInsecure":true""" else ""
            ""","security":"tls","tlsSettings":{"serverName":${str(serverName)}$insecure}"""
        } else {
            ""
        }
        val ws = if (link.transport == "ws") {
            val path = link.path.ifBlank { "/" }
            val host = if (link.hostHeader.isNotBlank()) {
                ""","headers":{"Host":${str(link.hostHeader)}}"""
            } else {
                ""
            }
            ""","wsSettings":{"path":${str(path)}$host}"""
        } else {
            ""
        }

        // The TUN inbound receives the VPN interface fd (passed separately to the core).
        // All traffic is routed to the single proxy outbound.
        // Fragment: a freedom outbound splits the TLS ClientHello; the proxy dials through it.
        val useFragment = link.fragment && link.security == "tls"
        val sockopt = if (useFragment) ""","sockopt":{"dialerProxy":"fragment"}""" else ""
        val fragmentOutbound = if (useFragment) {
            """,{"tag":"fragment","protocol":"freedom","settings":{"fragment":{"packets":"tlshello","length":"100-200","interval":"10-20"}}}"""
        } else {
            ""
        }

        // MTU must match VpnService.Builder.setMtu(1400); a mismatch causes stalled large transfers.
        val checkInbound = if (checkSocksPort != null) {
            ""","{"tag":"check-in","listen":"127.0.0.1","port":$checkSocksPort,"protocol":"socks",""" +
                """"settings":{"auth":"noauth","udp":false}}"""
        } else {
            ""
        }
        val inboundTags = if (checkSocksPort != null) "\"tun-in\",\"check-in\"" else "\"tun-in\""

        val json = """{"log":{"loglevel":"warning"},""" +
            """"inbounds":[{"tag":"tun-in","protocol":"tun","settings":{"name":"xray0","MTU":1400}}$checkInbound],""" +
            """"outbounds":[{"tag":"proxy","protocol":"$protocol","settings":$settings,""" +
            """"streamSettings":{"network":"${link.transport}"$tls$ws$sockopt}}$fragmentOutbound],""" +
            """"routing":{"domainStrategy":"AsIs","rules":[{"type":"field","inboundTag":[$inboundTags],"outboundTag":"proxy"}]}}"""
        return Result(json, null)
    }

    private fun users(link: V2RayLink): String {
        if (link.user.isBlank() && link.secret.isBlank()) return ""
        return ""","users":[{"user":${str(link.user)},"pass":${str(link.secret)}}]"""
    }

    /** A JSON string literal with quotes, backslashes and control characters escaped. */
    fun str(value: String): String {
        val out = StringBuilder("\"")
        for (ch in value) {
            when {
                ch == '"' -> out.append("\\\"")
                ch == '\\' -> out.append("\\\\")
                ch == '\n' -> out.append("\\n")
                ch == '\r' -> out.append("\\r")
                ch == '\t' -> out.append("\\t")
                ch < ' ' -> out.append(String.format("\\u%04x", ch.code))
                else -> out.append(ch)
            }
        }
        return out.append('"').toString()
    }
}

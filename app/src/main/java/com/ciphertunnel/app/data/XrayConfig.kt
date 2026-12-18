package com.ciphertunnel.app.data

/**
 * Builds an Xray JSON config for one outbound from a parsed VLESS or Trojan link.
 * Only TCP and WebSocket transports, with TLS or no security, are supported here.
 */
object XrayConfig {
    data class Result(val json: String?, val error: String?)

    fun build(link: V2RayLink): Result {
        if (link.transport != "tcp" && link.transport != "ws") {
            return Result(null, "Transport '${link.transport}' is not supported yet. Use tcp or ws.")
        }
        if (link.security != "tls" && link.security != "none") {
            return Result(null, "Security '${link.security}' is not supported yet. Use tls.")
        }
        if (link.protocol == V2RayLink.Protocol.TROJAN && link.security != "tls") {
            return Result(null, "Trojan needs TLS.")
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
        }

        val serverName = link.sni.ifBlank { link.address }
        val tls = if (link.security == "tls") {
            ""","security":"tls","tlsSettings":{"serverName":${str(serverName)}}"""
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
        val json = """{"log":{"loglevel":"warning"},""" +
            """"inbounds":[{"tag":"tun-in","protocol":"tun","settings":{"name":"xray0","MTU":1500}}],""" +
            """"outbounds":[{"tag":"proxy","protocol":"$protocol","settings":$settings,""" +
            """"streamSettings":{"network":"${link.transport}"$tls$ws}}],""" +
            """"routing":{"domainStrategy":"AsIs","rules":[{"type":"field","inboundTag":["tun-in"],"outboundTag":"proxy"}]}}"""
        return Result(json, null)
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

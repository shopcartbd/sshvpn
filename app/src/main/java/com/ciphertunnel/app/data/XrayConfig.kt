package com.ciphertunnel.app.data

/**
 * Builds an Xray JSON config for one outbound from a parsed [V2RayLink].
 * Supports TCP and WebSocket transports, with TLS or no security.
 *
 * The config does not use Xray's own TUN inbound. The app owns the VPN interface and forwards
 * its TCP flows to the local SOCKS inbound below. That way the app can see the packets, count
 * traffic, and report a real failure instead of a silent "Connected".
 */
object XrayConfig {
    data class Result(val json: String?, val error: String?)

    /** Loopback SOCKS5 inbound that the app connects to. The username and password are random per connection. */
    data class LocalSocks(val port: Int, val username: String, val password: String)

    /**
     * [socks]: the local inbound the app uses. Null builds the outbound only, which is enough
     * for validating a link in the UI.
     */
    fun build(link: V2RayLink, socks: LocalSocks? = null): Result {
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
            // "allowInsecure" was removed from Xray and makes the config fail. Name verification replaces it.
            val verify = if (link.allowInsecure) ""","verifyPeerCertByName":${str(serverName)}""" else ""
            ""","security":"tls","tlsSettings":{"serverName":${str(serverName)}$verify}"""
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

        // Fragment: a freedom outbound splits the TLS ClientHello; the proxy dials through it.
        val useFragment = link.fragment && link.security == "tls"
        val sockopt = if (useFragment) ""","sockopt":{"dialerProxy":"fragment"}""" else ""
        val fragmentOutbound = if (useFragment) {
            """,{"tag":"fragment","protocol":"freedom","settings":{"fragment":{"packets":"tlshello","length":"100-200","interval":"10-20"}}}"""
        } else {
            ""
        }

        // Only the app's local SOCKS inbound is accepted, and only with its random credentials.
        // Without this, any app on the phone could use the loopback port.
        val inbounds = if (socks != null) {
            """[{"tag":"socks-in","listen":"127.0.0.1","port":${socks.port},"protocol":"socks",""" +
                """"settings":{"auth":"password","accounts":[{"user":${str(socks.username)},"pass":${str(socks.password)}}],"udp":false}}]"""
        } else {
            "[]"
        }
        val rules = if (socks != null) {
            """[{"type":"field","inboundTag":["socks-in"],"outboundTag":"proxy"}]"""
        } else {
            "[]"
        }

        val json = """{"log":{"loglevel":"warning"},""" +
            """"inbounds":$inbounds,""" +
            """"outbounds":[{"tag":"proxy","protocol":"$protocol","settings":$settings,""" +
            """"streamSettings":{"network":"${link.transport}"$tls$ws$sockopt}}$fragmentOutbound],""" +
            """"routing":{"domainStrategy":"AsIs","rules":$rules}}"""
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

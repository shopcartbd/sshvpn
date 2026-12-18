package com.ciphertunnel.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Every protocol: build a link, write it as a share URI, read it back, and expect the same Xray config. */
class V2RayRoundTripTest {

    private fun assertRoundTrip(link: V2RayLink) {
        val uri = link.toUri()
        val errors = mutableListOf<String>()
        val back = V2RayLink.parse(uri, errors)
        assertNotNull("parse failed for $uri: $errors", back)
        assertEquals(link.protocol, back!!.protocol)
        assertEquals(XrayConfig.build(link).json, XrayConfig.build(back).json)
    }

    @Test
    fun vlessWebSocketTls() {
        assertRoundTrip(
            V2RayLink(V2RayLink.Protocol.VLESS, "11111111-2222-3333-4444-555555555555", "example.com", 443,
                "tls", "cdn.example.com", "ws", "/ws", "cdn.example.com", "node")
        )
    }

    @Test
    fun vlessTlsWithFragment() {
        val link = V2RayLink(V2RayLink.Protocol.VLESS, "uuid-3", "example.com", 443, "tls", "example.com", "ws", "/",
            "", "", fragment = true)
        assertRoundTrip(link)
        assertTrue(XrayConfig.build(link).json!!.contains("\"dialerProxy\":\"fragment\""))
    }

    @Test
    fun vlessTcpNoTls() {
        assertRoundTrip(
            V2RayLink(V2RayLink.Protocol.VLESS, "uuid-1", "1.2.3.4", 80, "none", "", "tcp", "", "", "")
        )
    }

    @Test
    fun trojanTcpTlsInsecure() {
        assertRoundTrip(
            V2RayLink(V2RayLink.Protocol.TROJAN, "pass word", "example.com", 8443, "tls", "example.com", "tcp", "", "", "",
                allowInsecure = true)
        )
    }

    @Test
    fun vmessWebSocketTls() {
        assertRoundTrip(
            V2RayLink(V2RayLink.Protocol.VMESS, "uuid-2", "example.com", 443, "tls", "cdn.example.com", "ws", "/vm",
                "cdn.example.com", "vm-node")
        )
    }

    @Test
    fun shadowsocks() {
        assertRoundTrip(
            V2RayLink(V2RayLink.Protocol.SHADOWSOCKS, "secret-pass", "example.com", 8388, "none", "", "tcp", "", "", "",
                cipher = "aes-256-gcm")
        )
    }

    @Test
    fun socksWithLogin() {
        assertRoundTrip(
            V2RayLink(V2RayLink.Protocol.SOCKS, "pw", "10.0.0.5", 1080, "none", "", "tcp", "", "", "", user = "alice")
        )
    }

    @Test
    fun httpsProxyWebSocket() {
        assertRoundTrip(
            V2RayLink(V2RayLink.Protocol.HTTP, "pw", "proxy.example.com", 443, "tls", "proxy.example.com", "ws", "/p",
                "proxy.example.com", "", user = "bob")
        )
    }
}

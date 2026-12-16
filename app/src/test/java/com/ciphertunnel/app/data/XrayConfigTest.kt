package com.ciphertunnel.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class XrayConfigTest {
    private val uuid = "11111111-2222-3333-4444-555555555555"

    @Test
    fun buildsVlessWebSocketTlsConfig() {
        val link = V2RayLink.parse(
            "vless://$uuid@example.com:443?security=tls&sni=cdn.example.com&type=ws&path=%2Fws&host=cdn.example.com"
        )!!
        val result = XrayConfig.build(link)
        assertNull(result.error)
        val json = assertNotNull(result.json)
        assertTrue(json.contains("\"protocol\":\"vless\""))
        assertTrue(json.contains("\"address\":\"example.com\",\"port\":443"))
        assertTrue(json.contains("\"id\":\"$uuid\""))
        assertTrue(json.contains("\"security\":\"tls\",\"tlsSettings\":{\"serverName\":\"cdn.example.com\"}"))
        assertTrue(json.contains("\"wsSettings\":{\"path\":\"/ws\",\"headers\":{\"Host\":\"cdn.example.com\"}}"))
    }

    @Test
    fun buildsTrojanTcpTlsConfig() {
        val link = V2RayLink.parse("trojan://secret-pass@example.com:8443?security=tls")!!
        val json = assertNotNull(XrayConfig.build(link).json)
        assertTrue(json.contains("\"protocol\":\"trojan\""))
        assertTrue(json.contains("\"password\":\"secret-pass\""))
        assertTrue(json.contains("\"network\":\"tcp\""))
        assertTrue(!json.contains("wsSettings"))
    }

    @Test
    fun servesSniFallbackToAddress() {
        val link = V2RayLink.parse("trojan://pass@example.com:443?security=tls")!!
        val json = assertNotNull(XrayConfig.build(link).json)
        assertTrue(json.contains("\"serverName\":\"example.com\""))
    }

    @Test
    fun rejectsUnsupportedTransport() {
        val link = V2RayLink.parse("vless://$uuid@example.com:443?security=tls&type=grpc")!!
        val result = XrayConfig.build(link)
        assertNull(result.json)
        assertTrue(result.error!!.contains("grpc"))
    }

    @Test
    fun escapesQuotesInStrings() {
        assertEquals("\"a\\\"b\\\\c\"", XrayConfig.str("a\"b\\c"))
    }
}

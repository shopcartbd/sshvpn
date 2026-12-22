package com.ciphertunnel.app.data

import org.junit.Assert.assertEquals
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
        val json = result.json!!
        assertTrue(json.contains("\"protocol\":\"vless\""))
        assertTrue(json.contains("\"address\":\"example.com\",\"port\":443"))
        assertTrue(json.contains("\"id\":\"$uuid\""))
        assertTrue(json.contains("\"security\":\"tls\",\"tlsSettings\":{\"serverName\":\"cdn.example.com\"}"))
        assertTrue(json.contains("\"wsSettings\":{\"path\":\"/ws\",\"headers\":{\"Host\":\"cdn.example.com\"}}"))
    }

    @Test
    fun buildsTrojanTcpTlsConfig() {
        val link = V2RayLink.parse("trojan://secret-pass@example.com:8443?security=tls")!!
        val json = XrayConfig.build(link).json!!
        assertTrue(json.contains("\"protocol\":\"trojan\""))
        assertTrue(json.contains("\"password\":\"secret-pass\""))
        assertTrue(json.contains("\"network\":\"tcp\""))
        assertTrue(!json.contains("wsSettings"))
    }

    @Test
    fun servesSniFallbackToAddress() {
        val link = V2RayLink.parse("trojan://pass@example.com:443?security=tls")!!
        val json = XrayConfig.build(link).json!!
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

    @Test
    fun socksInboundConfigIsValidJson() {
        // Regression: a stray quote before the check inbound made Xray fail with
        // "invalid character 't' after array element" on every V2Ray connect.
        val links = listOf(
            "vless://$uuid@example.com:443?security=tls&type=ws&path=%2Fws&host=cdn.example.com&fragment=1",
            "trojan://pass@example.com:443?security=tls",
            "socks://example.com:1080",
            vmessLink(security = "tls"),
            vmessLink(security = "")
        )
        for (link in links) {
            val parsed = V2RayLink.parse(link)
            assertTrue("Link did not parse: $link", parsed != null)
            val json = XrayConfig.build(parsed!!, XrayConfig.LocalSocks(7100, "user-x", "pass-y")).json!!
            assertJsonShape(json)
            assertTrue(json.contains("\"tag\":\"socks-in\""))
            assertTrue(json.contains("\"auth\":\"password\""))
            assertTrue(json.contains("\"accounts\":[{\"user\":\"user-x\",\"pass\":\"pass-y\"}]"))
            assertTrue(json.contains("\"inboundTag\":[\"socks-in\"]"))
            assertTrue(!json.contains("\"tun\""))
        }
    }

    @Test
    fun outboundOnlyConfigIsValidJson() {
        val json = XrayConfig.build(V2RayLink.parse("vless://$uuid@example.com:443?security=none")!!).json!!
        assertJsonShape(json)
        assertTrue(json.contains("\"inbounds\":[]"))
        assertTrue(json.contains("\"rules\":[]"))
    }

    private fun vmessLink(security: String): String {
        val json = """{"add":"example.com","port":"443","id":"$uuid","aid":"0","scy":"auto","net":"tcp",""" +
            """"type":"none","host":"","path":"","tls":"$security","sni":"","v":"2","ps":"test"}"""
        return "vmess://" + java.util.Base64.getEncoder().encodeToString(json.toByteArray(Charsets.UTF_8))
    }

    /**
     * Checks the JSON structure without a JSON library: brackets must pair up, and a string
     * must be followed by ':' ',' '}' or ']'. This catches stray quotes like  ,"{"tag"  .
     */
    private fun assertJsonShape(json: String) {
        val stack = mutableListOf<Char>()
        var inString = false
        var escaped = false
        var afterString = false
        for ((index, c) in json.withIndex()) {
            if (inString) {
                when {
                    escaped -> escaped = false
                    c == '\\' -> escaped = true
                    c == '"' -> {
                        inString = false
                        afterString = true
                    }
                }
                continue
            }
            if (c.isWhitespace()) continue
            if (afterString) {
                assertTrue(
                    "Unexpected '$c' right after a string at index $index",
                    c == ':' || c == ',' || c == '}' || c == ']'
                )
                afterString = false
            }
            when (c) {
                '"' -> inString = true
                '{', '[' -> stack.add(c)
                '}' -> {
                    assertTrue("Unmatched '}' at index $index", stack.isNotEmpty() && stack.removeAt(stack.size - 1) == '{')
                }
                ']' -> {
                    assertTrue("Unmatched ']' at index $index", stack.isNotEmpty() && stack.removeAt(stack.size - 1) == '[')
                }
            }
        }
        assertTrue("Unclosed brackets in JSON", stack.isEmpty() && !inString)
    }
}

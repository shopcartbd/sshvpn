package com.ciphertunnel.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class V2RayLinkTest {
    private val uuid = "11111111-2222-3333-4444-555555555555"

    @Test
    fun parsesVlessWebSocketTlsLink() {
        val link = V2RayLink.parse(
            "vless://$uuid@example.com:443?encryption=none&security=tls&sni=cdn.example.com&type=ws&path=%2Fws&host=cdn.example.com#My%20node"
        )
        assertEquals(V2RayLink.Protocol.VLESS, link?.protocol)
        assertEquals(uuid, link?.secret)
        assertEquals("example.com", link?.address)
        assertEquals(443, link?.port)
        assertEquals("tls", link?.security)
        assertEquals("cdn.example.com", link?.sni)
        assertEquals("ws", link?.transport)
        assertEquals("/ws", link?.path)
        assertEquals("My node", link?.name)
    }

    @Test
    fun parsesTrojanTlsLink() {
        val link = V2RayLink.parse("trojan://secret-pass@example.com:8443?security=tls&sni=example.com")
        assertEquals(V2RayLink.Protocol.TROJAN, link?.protocol)
        assertEquals("secret-pass", link?.secret)
        assertEquals(8443, link?.port)
        assertEquals("tcp", link?.transport)
    }

    @Test
    fun parsesIpv6Address() {
        val link = V2RayLink.parse("vless://$uuid@[2001:db8::1]:443?security=tls")
        assertEquals("2001:db8::1", link?.address)
        assertEquals(443, link?.port)
    }

    @Test
    fun rejectsUnknownScheme() {
        val errors = mutableListOf<String>()
        assertNull(V2RayLink.parse("http://example.com", errors))
        assertTrue(errors.single().contains("vless://"))
    }

    @Test
    fun rejectsMissingSecret() {
        val errors = mutableListOf<String>()
        assertNull(V2RayLink.parse("vless://example.com:443?security=tls", errors))
        assertTrue(errors.single().contains("ID or password"))
    }

    @Test
    fun rejectsBadPort() {
        val errors = mutableListOf<String>()
        assertNull(V2RayLink.parse("vless://$uuid@example.com:99999?security=tls", errors))
        assertTrue(errors.single().contains("port"))
    }

    @Test
    fun rejectsTrojanWithoutTls() {
        val errors = mutableListOf<String>()
        assertNull(V2RayLink.parse("trojan://pass@example.com:443", errors))
        assertTrue(errors.single().contains("TLS"))
    }
}

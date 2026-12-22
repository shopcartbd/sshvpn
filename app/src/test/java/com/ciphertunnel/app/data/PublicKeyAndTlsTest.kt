package com.ciphertunnel.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PublicKeyAndTlsTest {
    @Test
    fun acceptsHexKey() {
        val hex = "AB".repeat(32)
        assertEquals("ab".repeat(32), ConnectionConfig.normalizePublicKey(hex))
    }

    @Test
    fun acceptsBase64KeyAndConvertsToHex() {
        val base64 = java.util.Base64.getEncoder().encodeToString(ByteArray(32) { 0x11 })
        assertEquals("11".repeat(32), ConnectionConfig.normalizePublicKey(base64))
    }

    @Test
    fun rejectsWrongLength() {
        assertNull(ConnectionConfig.normalizePublicKey("abcd"))
        assertNull(ConnectionConfig.normalizePublicKey(java.util.Base64.getEncoder().encodeToString(ByteArray(16))))
    }

    @Test
    fun allowInsecureNeverEmitsRemovedKey() {
        val link = V2RayLink.parse(
            "vless://11111111-2222-3333-4444-555555555555@example.com:443?security=tls&allowInsecure=1"
        )!!
        val json = XrayConfig.build(link).json!!
        assertFalse(json.contains("allowInsecure"))
        assertTrue(json.contains("\"verifyPeerCertByName\":\"example.com\""))
    }
}

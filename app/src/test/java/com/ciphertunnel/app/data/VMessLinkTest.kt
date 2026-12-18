package com.ciphertunnel.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class VMessLinkTest {

    private fun vmess(json: String): String =
        "vmess://" + java.util.Base64.getEncoder().encodeToString(json.toByteArray(Charsets.UTF_8))

    @Test
    fun parsesWsTlsVmess() {
        val link = V2RayLink.parse(
            vmess("""{"v":"2","ps":"node-1","add":"example.com","port":"443","id":"11111111-2222-3333-4444-555555555555","aid":"0","scy":"auto","net":"ws","type":"none","host":"cdn.example.com","path":"/ws","tls":"tls","sni":"example.com"}""")
        )!!
        assertEquals(V2RayLink.Protocol.VMESS, link.protocol)
        assertEquals("example.com", link.address)
        assertEquals(443, link.port)
        assertEquals("11111111-2222-3333-4444-555555555555", link.secret)
        assertEquals("tls", link.security)
        assertEquals("ws", link.transport)
        assertEquals("/ws", link.path)
        assertEquals("cdn.example.com", link.hostHeader)
        assertEquals("example.com", link.sni)
        assertEquals("node-1", link.name)
    }

    @Test
    fun parsesPlainTcpVmessWithNumericPort() {
        val link = V2RayLink.parse(
            vmess("""{"ps":"plain","add":"1.2.3.4","port":8080,"id":"abc","aid":2,"net":"tcp","tls":""}""")
        )!!
        assertEquals(8080, link.port)
        assertEquals(2, link.alterId)
        assertEquals("none", link.security)
        assertEquals("tcp", link.transport)
    }

    @Test
    fun rejectsVmessWithoutIdOrAddress() {
        val errors = mutableListOf<String>()
        assertNull(V2RayLink.parse(vmess("""{"add":"example.com","port":"443"}"""), errors))
        assertTrue(errors.isNotEmpty())
    }

    @Test
    fun vmessBuildsVnextOutboundWithUser() {
        val link = V2RayLink.parse(
            vmess("""{"add":"example.com","port":"443","id":"uuid-1","aid":"0","scy":"auto","net":"tcp","tls":"tls","sni":"example.com"}""")
        )!!
        val json = XrayConfig.build(link).json!!
        assertTrue(json.contains("\"protocol\":\"vmess\""))
        assertTrue(json.contains("\"vnext\""))
        assertTrue(json.contains("\"id\":\"uuid-1\""))
        assertTrue(json.contains("\"security\":\"auto\""))
    }
}

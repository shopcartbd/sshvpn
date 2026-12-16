package com.ciphertunnel.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class DnsListTest {
    @Test
    fun parsesSingleResolverWithPort() {
        val result = DnsList.parse("8.8.8.8:53")
        assertNull(result.error)
        assertEquals(listOf(DnsEndpoint("8.8.8.8", 53)), result.endpoints)
    }

    @Test
    fun addsDefaultPortWhenMissing() {
        val result = DnsList.parse("1.1.1.1")
        assertNull(result.error)
        assertEquals(listOf(DnsEndpoint("1.1.1.1", 53)), result.endpoints)
    }

    @Test
    fun parsesCommaSeparatedListAndRemovesDuplicates() {
        val result = DnsList.parse("58.145.191.174:53, 185.228.168.9 ,9.9.9.9:53,58.145.191.174:53")
        assertNull(result.error)
        assertEquals(
            listOf(
                DnsEndpoint("58.145.191.174", 53),
                DnsEndpoint("185.228.168.9", 53),
                DnsEndpoint("9.9.9.9", 53)
            ),
            result.endpoints
        )
    }

    @Test
    fun rejectsEmptyInput() {
        assertNotNull(DnsList.parse("   ").error)
    }

    @Test
    fun rejectsTooManyResolvers() {
        val many = (1..7).joinToString(",") { "10.0.0.$it" }
        assertNotNull(DnsList.parse(many).error)
    }

    @Test
    fun rejectsIpv6WithClearMessage() {
        val result = DnsList.parse("2404:1c40:1::6")
        assertNotNull(result.error)
        assertEquals(true, result.error!!.contains("IPv6"))
    }

    @Test
    fun rejectsInvalidIpv4Octet() {
        assertNotNull(DnsList.parse("999.1.1.1:53").error)
    }

    @Test
    fun rejectsInvalidPort() {
        assertNotNull(DnsList.parse("8.8.8.8:70000").error)
    }

    @Test
    fun normalizeKeepsValidListCanonical() {
        assertEquals("8.8.8.8:53,1.1.1.1:53", DnsList.normalize(" 8.8.8.8 , 1.1.1.1:53 "))
    }
}

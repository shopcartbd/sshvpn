package com.ciphertunnel.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DnsDiagnosticsTest {
    @Test
    fun buildsTxtQueryForZone() {
        val packet = DnsDiagnostics.buildQuery(0x1234, "a.t.example.com", 16)
        // Header: id, flags (recursion desired), one question.
        assertEquals(0x12, packet[0].toInt() and 0xFF)
        assertEquals(0x34, packet[1].toInt() and 0xFF)
        assertEquals(0x01, packet[2].toInt() and 0xFF)
        assertEquals(0x00, packet[3].toInt() and 0xFF)
        assertEquals(1, packet[5].toInt())
        // First label is "a" (length 1), then "t", "example", "com", then the root.
        assertEquals(1, packet[12].toInt())
        assertEquals('a'.code, packet[13].toInt())
        // Type TXT (16) and class IN (1) at the end.
        val end = packet.size
        assertEquals(16, packet[end - 3].toInt())
        assertEquals(1, packet[end - 1].toInt())
    }

    @Test
    fun rejectsEmptyLabel() {
        var failed = false
        try {
            DnsDiagnostics.buildQuery(1, "a..example.com", 16)
        } catch (e: IllegalArgumentException) {
            failed = true
        }
        assertTrue(failed)
    }

    @Test
    fun parsesMatchingResponse() {
        // id 0x1234, flags 0x8180 (response, recursion available, NOERROR), 1 answer.
        val packet = byteArrayOf(0x12, 0x34, 0x81.toByte(), 0x80.toByte(), 0, 1, 0, 1, 0, 0, 0, 0)
        val parsed = DnsDiagnostics.parseResponse(packet, packet.size, 0x1234)
        assertEquals(0 to 1, parsed)
    }

    @Test
    fun parsesServfailRcode() {
        val packet = byteArrayOf(0x12, 0x34, 0x81.toByte(), 0x82.toByte(), 0, 1, 0, 0, 0, 0, 0, 0)
        assertEquals(2, DnsDiagnostics.parseResponse(packet, packet.size, 0x1234)?.first)
    }

    @Test
    fun ignoresWrongIdAndQueries() {
        val wrongId = byteArrayOf(0x99.toByte(), 0x99.toByte(), 0x81.toByte(), 0x80.toByte(), 0, 1, 0, 1, 0, 0, 0, 0)
        assertNull(DnsDiagnostics.parseResponse(wrongId, wrongId.size, 0x1234))

        // A query (QR bit clear) with the right id is not a response.
        val query = byteArrayOf(0x12, 0x34, 0x01, 0x00, 0, 1, 0, 0, 0, 0, 0, 0)
        assertNull(DnsDiagnostics.parseResponse(query, query.size, 0x1234))
    }

    @Test
    fun probeNameIsUniqueUnderZone() {
        val first = DnsDiagnostics.probeName("t.example.com.")
        val second = DnsDiagnostics.probeName("t.example.com.")
        assertTrue(first.endsWith(".t.example.com"))
        assertTrue(first != second)
    }
}

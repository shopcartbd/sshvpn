package com.ciphertunnel.app.service

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ConnectionLogStoreTest {
    @Test
    fun keepsOnlyLatestBoundedEntriesAndCanClear() {
        ConnectionLogStore.clear()

        repeat(510) { index ->
            ConnectionLogStore.record(ConnectionLogLevel.INFO, "event-$index")
        }

        val entries = ConnectionLogStore.entries.value
        assertEquals(500, entries.size)
        assertEquals("event-10", entries.first().message)
        assertEquals("event-509", entries.last().message)

        ConnectionLogStore.clear()
        assertTrue(ConnectionLogStore.entries.value.isEmpty())
    }

    @Test
    fun redactsCredentialLikeValues() {
        ConnectionLogStore.clear()

        ConnectionLogStore.record(ConnectionLogLevel.INFO, "password=hunter2 token=abc123")

        val loggedMessage = ConnectionLogStore.entries.value.single().message
        assertTrue(loggedMessage.contains("password=<redacted>"))
        assertTrue(loggedMessage.contains("token=<redacted>"))
        assertTrue(!loggedMessage.contains("hunter2"))
        assertTrue(!loggedMessage.contains("abc123"))
    }
}

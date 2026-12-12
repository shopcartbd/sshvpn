package com.ciphertunnel.app.service

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.atomic.AtomicLong

enum class ConnectionLogLevel {
    INFO,
    SUCCESS,
    WARNING,
    ERROR
}

data class ConnectionLogEntry(
    val id: Long,
    val timestampMillis: Long,
    val level: ConnectionLogLevel,
    val message: String
)

/** Bounded, process-local diagnostics. Callers must never include credentials or payload data. */
object ConnectionLogStore {
    private const val MAX_ENTRIES = 500
    private val nextId = AtomicLong()
    private val lock = Any()
    private val mutableEntries = MutableStateFlow<List<ConnectionLogEntry>>(emptyList())
    val entries: StateFlow<List<ConnectionLogEntry>> = mutableEntries.asStateFlow()

    fun record(level: ConnectionLogLevel, message: String) {
        val safeMessage = Regex("(?i)(password|passwd|secret|token)=\\S+")
            .replace(message) { match -> "${match.groupValues[1]}=<redacted>" }
            .take(500)
        if (safeMessage.isBlank()) return

        synchronized(lock) {
            mutableEntries.value = (mutableEntries.value + ConnectionLogEntry(
                id = nextId.incrementAndGet(),
                timestampMillis = System.currentTimeMillis(),
                level = level,
                message = safeMessage
            )).takeLast(MAX_ENTRIES)
        }
    }

    fun clear() {
        synchronized(lock) {
            mutableEntries.value = emptyList()
        }
    }
}

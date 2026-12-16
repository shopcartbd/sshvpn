package com.ciphertunnel.app.service

import java.io.File
import java.net.InetSocketAddress
import java.net.Socket

/**
 * Runs the DNSTT client (dnstt-client, built as libdnstt.so) as a child process.
 * It listens on a local TCP port; the SSH client connects to that port.
 */
class DnsttProcess(private val binary: File, private val onLog: (String) -> Unit) {

    @Volatile private var process: Process? = null

    /** Starts the client and waits until its local port accepts connections. */
    fun start(resolver: String, domain: String, publicKey: String, localPort: Int): Boolean {
        stop()
        if (!binary.exists()) throw IllegalStateException("DNSTT binary is missing from this build.")
        val command = listOf(
            binary.absolutePath,
            "-udp", resolver,
            "-pubkey", publicKey,
            domain,
            "127.0.0.1:$localPort"
        )
        val started = ProcessBuilder(command).redirectErrorStream(true).start()
        process = started
        Thread({
            runCatching {
                started.inputStream.bufferedReader().useLines { lines ->
                    lines.forEach { onLog(it.take(200)) }
                }
            }
        }, "dnstt-output").apply { isDaemon = true; start() }

        val deadline = System.currentTimeMillis() + 15_000
        while (System.currentTimeMillis() < deadline) {
            if (!started.isAlive) return false
            if (portOpen(localPort)) return true
            Thread.sleep(250)
        }
        return false
    }

    fun isRunning(): Boolean = process?.isAlive == true

    fun stop() {
        process?.destroy()
        process = null
    }

    private fun portOpen(port: Int): Boolean = try {
        Socket().use { it.connect(InetSocketAddress("127.0.0.1", port), 300) }
        true
    } catch (_: Exception) {
        false
    }
}

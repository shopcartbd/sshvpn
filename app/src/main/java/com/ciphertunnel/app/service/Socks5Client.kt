package com.ciphertunnel.app.service

import android.util.Log
import java.io.IOException
import java.io.InputStream
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Socket
import java.util.concurrent.atomic.AtomicBoolean

/** One TCP stream carried through the loopback SOCKS5 listener created by the SSH session. */
internal class Socks5Client(
    private val proxyHost: String,
    private val proxyPort: Int,
    private val targetHost: String,
    private val targetPort: Int,
    private val proxyUsername: String,
    private val proxyPassword: String
) {
    companion object {
        private const val TAG = "CipherTunnelSocks"
        private const val CONNECT_TIMEOUT_MS = 30_000
        private const val HANDSHAKE_TIMEOUT_MS = 30_000
    }

    private val active = AtomicBoolean(false)
    private val writeLock = Any()
    @Volatile private var socket: Socket? = null
    @Volatile private var input: InputStream? = null
    @Volatile private var output: java.io.OutputStream? = null

    @Volatile var onDataReceived: ((ByteArray) -> Unit)? = null
    @Volatile var onClosed: (() -> Unit)? = null

    fun connect(): Boolean {
        return try {
            val candidate = Socket()
            socket = candidate
            candidate.tcpNoDelay = true
            candidate.connect(InetSocketAddress(proxyHost, proxyPort), CONNECT_TIMEOUT_MS)
            candidate.soTimeout = HANDSHAKE_TIMEOUT_MS
            val source = candidate.getInputStream()
            val sink = candidate.getOutputStream()
            input = source
            output = sink

            // The ephemeral credentials prevent other local apps from reusing this SOCKS listener.
            sink.write(byteArrayOf(5, 1, 2))
            sink.flush()
            val method = readExact(source, 2)
            if ((method[0].toInt() and 0xff) != 5 || (method[1].toInt() and 0xff) != 2) {
                throw IOException("SSH SOCKS5 authentication was not accepted")
            }
            val user = proxyUsername.toByteArray(Charsets.US_ASCII)
            val password = proxyPassword.toByteArray(Charsets.US_ASCII)
            sink.write(byteArrayOf(1, user.size.toByte()))
            sink.write(user)
            sink.write(password.size)
            sink.write(password)
            sink.flush()
            val authResult = readExact(source, 2)
            if ((authResult[0].toInt() and 0xff) != 1 || (authResult[1].toInt() and 0xff) != 0) {
                throw IOException("SSH SOCKS5 authentication failed")
            }

            val (addressType, addressBytes) = encodeTarget(targetHost)
            val request = ByteArray(4 + addressBytes.size + 2)
            request[0] = 5
            request[1] = 1 // CONNECT
            request[2] = 0
            request[3] = addressType.toByte()
            System.arraycopy(addressBytes, 0, request, 4, addressBytes.size)
            request[request.size - 2] = ((targetPort ushr 8) and 0xff).toByte()
            request[request.size - 1] = (targetPort and 0xff).toByte()
            sink.write(request)
            sink.flush()

            val reply = readExact(source, 4)
            if ((reply[0].toInt() and 0xff) != 5) throw IOException("Invalid SOCKS5 reply")
            val status = reply[1].toInt() and 0xff
            consumeBindAddress(source, reply[3].toInt() and 0xff)
            if (status != 0) throw IOException("SOCKS5 target connection failed (code $status)")

            candidate.soTimeout = 0
            active.set(true)
            Thread({ readLoop(candidate, source) }, "cipher-tcp-recv").apply {
                isDaemon = true
                start()
            }
            true
        } catch (e: Exception) {
            Log.w(TAG, "SOCKS stream setup failed: ${e.message}")
            closeSocket()
            false
        }
    }

    fun send(data: ByteArray) {
        if (!active.get() || data.isEmpty()) return
        try {
            synchronized(writeLock) {
                output?.write(data)
                output?.flush()
            }
        } catch (e: Exception) {
            Log.w(TAG, "SOCKS stream write failed: ${e.message}")
            finish(notify = true)
        }
    }

    /** Propagate a TCP half-close to the destination while keeping its reply path open. */
    fun shutdownOutput() {
        try { socket?.shutdownOutput() } catch (_: Exception) {}
    }

    private fun readLoop(activeSocket: Socket, source: InputStream) {
        val buffer = ByteArray(16 * 1024)
        try {
            while (active.get() && !activeSocket.isClosed) {
                val count = source.read(buffer)
                if (count < 0) break
                if (count == 0) continue
                onDataReceived?.invoke(buffer.copyOf(count))
            }
        } catch (e: Exception) {
            if (active.get() && !activeSocket.isClosed) Log.w(TAG, "SOCKS stream ended: ${e.message}")
        } finally {
            finish(notify = true)
        }
    }

    fun disconnect() = finish(notify = false)

    private fun finish(notify: Boolean) {
        val wasActive = active.getAndSet(false)
        closeSocket()
        if (notify && wasActive) onClosed?.invoke()
    }

    private fun closeSocket() {
        try { input?.close() } catch (_: Exception) {}
        try { output?.close() } catch (_: Exception) {}
        try { socket?.close() } catch (_: Exception) {}
        input = null
        output = null
        socket = null
    }

    private fun encodeTarget(host: String): Pair<Int, ByteArray> {
        val trimmed = host.trim().removeSurrounding("[", "]")
        val looksLikeIp = trimmed.contains(':') || trimmed.matches(Regex("^[0-9.]+$"))
        if (looksLikeIp) {
            val bytes = InetAddress.getByName(trimmed).address
            return when (bytes.size) {
                4 -> 1 to bytes
                16 -> 4 to bytes
                else -> throw IOException("Unsupported target address")
            }
        }
        val bytes = trimmed.toByteArray(Charsets.US_ASCII)
        if (bytes.isEmpty() || bytes.size > 255) throw IOException("Invalid target host")
        return 3 to (byteArrayOf(bytes.size.toByte()) + bytes)
    }

    private fun consumeBindAddress(source: InputStream, addressType: Int) {
        when (addressType) {
            1 -> readExact(source, 4 + 2)
            3 -> {
                val size = readExact(source, 1)[0].toInt() and 0xff
                readExact(source, size + 2)
            }
            4 -> readExact(source, 16 + 2)
            else -> throw IOException("Unsupported SOCKS5 reply address type")
        }
    }

    private fun readExact(source: InputStream, count: Int): ByteArray {
        val bytes = ByteArray(count)
        var offset = 0
        while (offset < count) {
            val read = source.read(bytes, offset, count - offset)
            if (read < 0) throw IOException("Unexpected end of SOCKS5 reply")
            offset += read
        }
        return bytes
    }
}

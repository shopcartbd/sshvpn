package com.ciphertunnel.app.service

import android.content.Context
import android.util.Log
import com.ciphertunnel.app.data.ConnectionConfig
import com.jcraft.jsch.ChannelDirectTCPIP
import com.jcraft.jsch.HostKey
import com.jcraft.jsch.HostKeyRepository
import com.jcraft.jsch.JSch
import com.jcraft.jsch.Session
import com.jcraft.jsch.SocketFactory
import com.jcraft.jsch.UserInfo
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.Socket
import java.security.MessageDigest
import java.util.Base64
import java.util.Properties
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

/**
 * SSH client carried over the raw TCP stream exposed by the local DNSTT client.
 * The SSH peer's host key is pinned before authentication; credentials are never logged.
 * A loopback-only SOCKS5 listener exposes SSH direct-tcpip channels to the VPN packet path.
 */
internal class SshTunnelClient(
    context: Context,
    private val localDnsttPort: Int = DNSTT_TCP_PORT,
    private val localSocksPort: Int = SSH_SOCKS_PORT,
    private val onLog: (ConnectionLogLevel, String) -> Unit = { _, _ -> }
) {
    companion object {
        private const val TAG = "CipherTunnelSsh"
        const val DNSTT_TCP_PORT = 7001
        const val SSH_SOCKS_PORT = 7000
        private const val CONNECT_TIMEOUT_MS = 30_000
        private const val SOCKS_HANDSHAKE_TIMEOUT_MS = 15_000
        private fun randomLocalSecret(): String = java.util.UUID.randomUUID().toString().replace("-", "")
    }

    val localProxyUsername: String = randomLocalSecret()
    val localProxyPassword: String = randomLocalSecret()

    private val running = AtomicBoolean(false)
    private val closed = AtomicBoolean(false)
    private val lifecycleLock = Any()
    private val ioPool = Executors.newCachedThreadPool { runnable ->
        Thread(runnable, "cipher-ssh-io").apply { isDaemon = true }
    }
    private val activeSockets = ConcurrentHashMap.newKeySet<Socket>()
    private val hostKeyPreferences = context.applicationContext.getSharedPreferences(
        "ssh_host_keys",
        Context.MODE_PRIVATE
    )
    @Volatile private var session: Session? = null
    @Volatile private var serverSocket: ServerSocket? = null
    @Volatile private var acceptThread: Thread? = null

    @Volatile
    var lastError: String? = null
        private set

    fun connect(config: ConnectionConfig): Boolean {
        if (running.get()) return isConnected()
        if (closed.get()) {
            lastError = "SSH client was already stopped."
            return false
        }
        lastError = null

        // Guard against an unset or invalid port (for example -1) before JSch sees it.
        if (config.sshPort !in 1..65535) {
            lastError = "SSH port is not set. Enter a port from 1 to 65535 in the SlowDNS settings."
            onLog(ConnectionLogLevel.ERROR, lastError ?: "SSH port is invalid.")
            return false
        }

        try {
            val jsch = JSch()
            jsch.hostKeyRepository = if (config.sshHostKeyFingerprint.isBlank()) {
                TrustOnFirstUseRepository(
                    hostKeyPreferences,
                    "${config.sshHost.lowercase()}:${config.sshPort}"
                )
            } else {
                Sha256PinRepository(config.sshHostKeyFingerprint)
            }

            val sshSession = jsch.getSession(config.username, config.sshHost, config.sshPort).apply {
                setSocketFactory(LoopbackTunnelSocketFactory(localDnsttPort))
                setPassword(config.password)
                setConfig(Properties().apply {
                    put("StrictHostKeyChecking", "yes")
                    put("PreferredAuthentications", "password,keyboard-interactive")
                    put("compression.s2c", "none")
                    put("compression.c2s", "none")
                })
                setTimeout(CONNECT_TIMEOUT_MS)
                setServerAliveInterval(15_000)
                setServerAliveCountMax(3)
            }

            session = sshSession
            onLog(ConnectionLogLevel.INFO, "SSH target port from profile=${config.sshPort}, JSch session port=${sshSession.port}.")
            Log.i(TAG, "Starting pinned SSH handshake through the local DNSTT stream")
            onLog(ConnectionLogLevel.INFO, "SSH transport connected to configured endpoint. Starting key exchange and host-key verification.")
            sshSession.connect(CONNECT_TIMEOUT_MS)
            if (!sshSession.isConnected || closed.get()) {
                throw IOException("SSH session did not become connected")
            }

            val listener = ServerSocket()
            try {
                listener.reuseAddress = true
                listener.bind(InetSocketAddress(InetAddress.getByName("127.0.0.1"), localSocksPort), 64)
                synchronized(lifecycleLock) {
                    if (closed.get()) throw IOException("SSH setup was cancelled")
                    serverSocket = listener
                    running.set(true)
                    acceptThread = Thread({ acceptLoop(listener) }, "cipher-ssh-socks-accept").apply {
                        isDaemon = true
                        start()
                    }
                }
            } catch (e: Exception) {
                try { listener.close() } catch (_: Exception) {}
                throw e
            }

            Log.i(TAG, "SSH session established; loopback SOCKS5 is listening")
            onLog(ConnectionLogLevel.SUCCESS, "SSH key exchange, host-key verification, and authentication succeeded.")
            return true
        } catch (e: Exception) {
            // Diagnostic: show the first frames so the exact origin of the failure is visible in Logs.
            e.stackTrace.take(6).forEach { frame ->
                onLog(ConnectionLogLevel.WARNING, "trace: ${frame.className}.${frame.methodName}:${frame.lineNumber}")
            }
            lastError = when {
                e.message?.contains("reject HostKey", ignoreCase = true) == true ->
                    "SSH host key does not match the saved SHA256 fingerprint."
                e.message?.contains("Auth fail", ignoreCase = true) == true ->
                    "SSH authentication failed. Check the username and password."
                e is java.net.SocketTimeoutException || e.message?.contains("timeout", ignoreCase = true) == true ->
                    "SSH connection timed out. Check DNSTT reachability, SSH host, and port."
                else -> e.message?.take(220) ?: "SSH connection failed."
            }
            Log.e(TAG, "SSH tunnel setup failed: $lastError")
            onLog(ConnectionLogLevel.ERROR, lastError ?: "SSH connection failed.")
            disconnect()
            return false
        }
    }

    fun isConnected(): Boolean =
        running.get() && session?.isConnected == true && serverSocket?.isClosed == false

    private fun acceptLoop(listener: ServerSocket) {
        while (running.get()) {
            try {
                val client = listener.accept()
                client.tcpNoDelay = true
                activeSockets.add(client)
                ioPool.execute { handleSocksClient(client) }
            } catch (e: IOException) {
                if (running.get()) Log.w(TAG, "SOCKS accept loop stopped: ${e.message}")
                break
            }
        }
    }

    private fun handleSocksClient(client: Socket) {
        var channel: ChannelDirectTCPIP? = null
        try {
            client.soTimeout = SOCKS_HANDSHAKE_TIMEOUT_MS
            val input = client.getInputStream()
            val output = client.getOutputStream()

            val greetingHeader = readExact(input, 2)
            if ((greetingHeader[0].toInt() and 0xff) != 5) return
            val methodCount = greetingHeader[1].toInt() and 0xff
            if (methodCount == 0) {
                output.write(byteArrayOf(5, 0xff.toByte()))
                output.flush()
                return
            }
            val methods = readExact(input, methodCount)
            if (methods.none { (it.toInt() and 0xff) == 2 }) {
                output.write(byteArrayOf(5, 0xff.toByte()))
                output.flush()
                return
            }
            output.write(byteArrayOf(5, 2))
            output.flush()

            val authHeader = readExact(input, 2)
            val authVersion = authHeader[0].toInt() and 0xff
            val userLength = authHeader[1].toInt() and 0xff
            val suppliedUser = readExact(input, userLength)
            val passwordLength = readExact(input, 1)[0].toInt() and 0xff
            val suppliedPassword = readExact(input, passwordLength)
            val authenticated = authVersion == 1 &&
                MessageDigest.isEqual(suppliedUser, localProxyUsername.toByteArray(Charsets.US_ASCII)) &&
                MessageDigest.isEqual(suppliedPassword, localProxyPassword.toByteArray(Charsets.US_ASCII))
            output.write(byteArrayOf(1, (if (authenticated) 0 else 1).toByte()))
            output.flush()
            if (!authenticated) return

            val request = readExact(input, 4)
            val version = request[0].toInt() and 0xff
            val command = request[1].toInt() and 0xff
            val addressType = request[3].toInt() and 0xff
            if (version != 5) return
            if (command != 1) {
                writeReply(output, 7)
                return
            }

            val targetHost = when (addressType) {
                1 -> InetAddress.getByAddress(readExact(input, 4)).hostAddress
                3 -> {
                    val size = readExact(input, 1)[0].toInt() and 0xff
                    if (size == 0) throw IOException("Empty SOCKS domain")
                    readExact(input, size).toString(Charsets.US_ASCII)
                }
                4 -> InetAddress.getByAddress(readExact(input, 16)).hostAddress
                else -> {
                    writeReply(output, 8)
                    return
                }
            }
            val portBytes = readExact(input, 2)
            val targetPort = ((portBytes[0].toInt() and 0xff) shl 8) or
                (portBytes[1].toInt() and 0xff)
            if (targetPort == 0) {
                writeReply(output, 1)
                return
            }

            val activeSession = session
            if (activeSession == null || !activeSession.isConnected) {
                writeReply(output, 1)
                return
            }

            channel = activeSession.openChannel("direct-tcpip") as? ChannelDirectTCPIP
                ?: throw IOException("Could not open SSH forwarding channel")
            channel.setHost(targetHost)
            channel.setPort(targetPort)
            channel.setOrgIPAddress(client.inetAddress.hostAddress ?: "127.0.0.1")
            channel.setOrgPort(client.port)
            channel.connect(15_000)

            // SOCKS5 success, with an unspecified IPv4 bind address.
            output.write(byteArrayOf(5, 0, 0, 1, 0, 0, 0, 0, 0, 0))
            output.flush()
            client.soTimeout = 0

            val sshInput = channel.inputStream
            val sshOutput = channel.outputStream
            val upstreamDone = java.util.concurrent.CountDownLatch(1)
            val downstreamDone = java.util.concurrent.CountDownLatch(1)

            val upstream = ioPool.submit {
                try {
                    copyStream(input, sshOutput)
                } catch (_: Exception) {
                } finally {
                    try { sshOutput.close() } catch (_: Exception) {}
                    upstreamDone.countDown()
                }
            }
            val downstream = ioPool.submit {
                try {
                    copyStream(sshInput, output)
                } catch (_: Exception) {
                } finally {
                    try { client.shutdownOutput() } catch (_: Exception) {}
                    downstreamDone.countDown()
                }
            }

            // Preserve TCP half-close semantics: allow the reply stream to drain after request EOF.
            upstreamDone.await()
            downstreamDone.await()
            upstream.cancel(true)
            downstream.cancel(true)
        } catch (e: Exception) {
            if (!client.isClosed) {
                try { writeReply(client.getOutputStream(), 1) } catch (_: Exception) {}
            }
            if (running.get()) Log.w(TAG, "SOCKS request failed: ${e.message}")
        } finally {
            try { channel?.disconnect() } catch (_: Exception) {}
            activeSockets.remove(client)
            try { client.close() } catch (_: Exception) {}
        }
    }

    private fun readExact(input: InputStream, size: Int): ByteArray {
        if (size < 0 || size > 512) throw IOException("Invalid SOCKS field length")
        val buffer = ByteArray(size)
        var offset = 0
        while (offset < size) {
            val count = input.read(buffer, offset, size - offset)
            if (count < 0) throw IOException("Unexpected end of SOCKS request")
            offset += count
        }
        return buffer
    }

    private fun writeReply(output: OutputStream, status: Int) {
        output.write(byteArrayOf(5, status.toByte(), 0, 1, 0, 0, 0, 0, 0, 0))
        output.flush()
    }

    private fun copyStream(input: InputStream, output: OutputStream) {
        val buffer = ByteArray(16 * 1024)
        while (running.get()) {
            val count = input.read(buffer)
            if (count < 0) break
            if (count == 0) continue
            output.write(buffer, 0, count)
            output.flush()
        }
    }

    fun disconnect() {
        closed.set(true)
        synchronized(lifecycleLock) {
            running.set(false)
            try { serverSocket?.close() } catch (_: Exception) {}
            serverSocket = null
            acceptThread?.interrupt()
            acceptThread = null
        }
        activeSockets.forEach { socket -> try { socket.close() } catch (_: Exception) {} }
        activeSockets.clear()
        try { session?.disconnect() } catch (_: Exception) {}
        session = null
        ioPool.shutdownNow()
    }

    private class LoopbackTunnelSocketFactory(private val localPort: Int) : SocketFactory {
        override fun createSocket(host: String, port: Int): Socket = Socket().apply {
            tcpNoDelay = true
            connect(InetSocketAddress("127.0.0.1", localPort), CONNECT_TIMEOUT_MS)
            soTimeout = CONNECT_TIMEOUT_MS
        }

        override fun getInputStream(socket: Socket): InputStream = socket.getInputStream()
        override fun getOutputStream(socket: Socket): OutputStream = socket.getOutputStream()
    }

    /** Pins the first observed host key locally and rejects changes on later connections. */
    private class TrustOnFirstUseRepository(
        private val preferences: android.content.SharedPreferences,
        private val pinId: String
    ) : HostKeyRepository {
        override fun check(host: String, key: ByteArray): Int {
            val actual = fingerprint(key) ?: return HostKeyRepository.NOT_INCLUDED
            val saved = preferences.getString(pinId, null)
            if (saved == null) {
                return if (preferences.edit().putString(pinId, actual).commit()) {
                    HostKeyRepository.OK
                } else {
                    HostKeyRepository.NOT_INCLUDED
                }
            }
            return if (MessageDigest.isEqual(
                    saved.toByteArray(Charsets.US_ASCII),
                    actual.toByteArray(Charsets.US_ASCII)
                )
            ) HostKeyRepository.OK else HostKeyRepository.NOT_INCLUDED
        }

        override fun add(hostkey: HostKey?, ui: UserInfo?) = Unit
        override fun getKnownHostsRepositoryID(): String = "Cipher Tunnel automatic host-key pin"
        override fun getHostKey(): Array<HostKey> = emptyArray()
        override fun getHostKey(host: String?, type: String?): Array<HostKey> = emptyArray()
        override fun remove(host: String?, type: String?) = Unit
        override fun remove(host: String?, type: String?, key: ByteArray?) = Unit

        private fun fingerprint(key: ByteArray): String? = try {
            "SHA256:" + Base64.getEncoder().withoutPadding()
                .encodeToString(MessageDigest.getInstance("SHA-256").digest(key))
        } catch (_: Exception) {
            null
        }
    }

    /** Accepts only a pre-supplied OpenSSH-style SHA256 fingerprint. */
    private class Sha256PinRepository(private val expected: String) : HostKeyRepository {
        private val normalized = expected.trim().removeSuffix("=")

        override fun check(host: String, key: ByteArray): Int {
            val actual = try {
                "SHA256:" + Base64.getEncoder().withoutPadding()
                    .encodeToString(MessageDigest.getInstance("SHA-256").digest(key))
            } catch (_: Exception) {
                return HostKeyRepository.NOT_INCLUDED
            }
            return if (MessageDigest.isEqual(
                    actual.toByteArray(Charsets.US_ASCII),
                    normalized.toByteArray(Charsets.US_ASCII)
                )) HostKeyRepository.OK else HostKeyRepository.NOT_INCLUDED
        }

        override fun add(hostkey: HostKey?, ui: UserInfo?) = Unit
        override fun getKnownHostsRepositoryID(): String = "Cipher Tunnel SHA256 pin"
        override fun getHostKey(): Array<HostKey> = emptyArray()
        override fun getHostKey(host: String?, type: String?): Array<HostKey> = emptyArray()
        override fun remove(host: String?, type: String?) = Unit
        override fun remove(host: String?, type: String?, key: ByteArray?) = Unit
    }
}

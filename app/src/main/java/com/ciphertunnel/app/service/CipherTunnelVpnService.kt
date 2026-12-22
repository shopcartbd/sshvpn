package com.ciphertunnel.app.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.net.VpnService
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.ParcelFileDescriptor
import android.os.PowerManager
import android.util.Log
import androidx.core.app.NotificationCompat
import com.ciphertunnel.app.MainActivity
import com.ciphertunnel.app.R
import com.ciphertunnel.app.data.ConnectionConfig
import com.ciphertunnel.app.data.DnsEndpoint
import com.ciphertunnel.app.data.DnsList
import com.ciphertunnel.app.data.V2RayLink
import com.ciphertunnel.app.data.XrayConfig
import java.io.DataInputStream
import java.io.File
import java.io.DataOutputStream
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.IOException
import java.net.ServerSocket
import java.io.InputStream
import java.io.EOFException
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Socket
import java.nio.ByteBuffer
import java.util.Collections
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors
import java.util.concurrent.Semaphore
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong

/** Android VpnService for a DNSTT TCP stream, pinned SSH session, and IPv4 TCP forwarding. */
class CipherTunnelVpnService : VpnService() {
    companion object {
        private const val TAG = "CipherTunnelVpn"
        private const val CHANNEL_ID = "cipher_tunnel_vpn_v1"
        private const val NOTIFICATION_ID = 4201
        private val ACCENT_COLOR: Int = 0xFF00E5F5.toInt()
        const val ACTION_START = "com.ciphertunnel.app.action.START"
        const val ACTION_STOP = "com.ciphertunnel.app.action.STOP"

        private const val VPN_CLIENT_IPV4 = "10.0.0.2"
        private const val VPN_DNS_IPV4 = "10.0.0.1"
        private const val VPN_CLIENT_IPV6 = "fd00:4354:554e::2"
        private const val TUNNEL_MTU = 1400
        private const val MAX_RECONNECT_ATTEMPTS = 5
        // Public DNS for the V2Ray path: queries travel through the proxy like any other UDP.
        private const val PUBLIC_DNS_IPV4 = "1.1.1.1"
        // Route checks: a plain HTTP request that returns 204 when the internet is reachable.
        private const val ROUTE_CHECK_HOST = "connectivitycheck.gstatic.com"
        private const val ROUTE_CHECK_PATH = "/generate_204"
        private const val V2RAY_FIRST_CHECK_MS = 30_000L
        private const val V2RAY_CHECK_INTERVAL_MS = 15_000L
        private const val V2RAY_PROBE_TIMEOUT_MS = 10_000
        private const val DNSTT_FIRST_CHECK_MS = 90_000L
        private const val DNSTT_PROBE_TIMEOUT_MS = 25_000
        val isRunning = AtomicBoolean(false)
    }

    private val shouldRun = AtomicBoolean(false)
    private val cleanupStarted = AtomicBoolean(false)
    private val reconnectScheduled = AtomicBoolean(false)
    private val handlingFailure = AtomicBoolean(false)
    private val reconnectAttempts = AtomicInteger()
    private val mainHandler = Handler(Looper.getMainLooper())
    @Volatile private var reconnectTask: Runnable? = null
    private val pendingConnections = Collections.synchronizedSet(mutableSetOf<String>())
    private val tcpConnections = ConcurrentHashMap<String, TcpConnection>()
    @Volatile private var handshakeSemaphore = Semaphore(4)
    @Volatile private var synExecutor = newSynExecutor()
    @Volatile private var dnsExecutor = newDnsExecutor()
    private val packetWriteLock = Any()
    private val txBytes = AtomicLong()
    private val rxBytes = AtomicLong()
    @Volatile private var connectedAtMillis: Long = 0

    @Volatile private var vpnInterface: ParcelFileDescriptor? = null
    @Volatile private var vpnOutput: FileOutputStream? = null
    @Volatile private var dnsttClient: DnsttProcess? = null
    @Volatile private var sshTunnelClient: SshTunnelClient? = null
    @Volatile private var wakeLock: PowerManager.WakeLock? = null
    @Volatile private var activeConfig: ConnectionConfig? = null
    @Volatile private var resolver: DnsEndpoint? = null
    /** Where the packet loop forwards TCP and DNS: SSH's SOCKS port (SlowDNS) or Xray's SOCKS inbound (V2Ray). */
    @Volatile private var socksEndpoint: SocksEndpoint? = null
    private data class SocksEndpoint(val port: Int, val username: String, val password: String)
    @Volatile private var vpnLoopThread: Thread? = null
    @Volatile private var healthThread: Thread? = null
    @Volatile private var connectThread: Thread? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        return when (intent?.action) {
            ACTION_START -> {
                val config = ConnectionConfig.from(intent)
                if (config == null) {
                    log(ConnectionLogLevel.ERROR, "Connection request did not contain a complete profile.")
                    publish(TunnelPhase.ERROR, "Connection settings were incomplete. Please review them and retry.")
                    stopSelf(startId)
                    START_NOT_STICKY
                } else if (shouldRun.compareAndSet(false, true)) {
                    activeConfig = config
                    log(ConnectionLogLevel.INFO, "Connection requested. Validating profile and preparing VPN.")
                    reconnectAttempts.set(0)
                    reconnectScheduled.set(false)
                    handlingFailure.set(false)
                    handshakeSemaphore = Semaphore(
                        when (config.speedMode) {
                            0 -> 1
                            2 -> 8
                            else -> 4
                        }
                    )
                    createNotificationChannel()
                    enterForeground("Preparing secure tunnel…")
                    publish(TunnelPhase.CONNECTING, "Preparing the Android VPN route…")
                    connectThread = Thread({ connect(config) }, "cipher-tunnel-connect").apply {
                        isDaemon = true
                        start()
                    }
                    START_NOT_STICKY
                } else {
                    Log.i(TAG, "A tunnel start is already in progress")
                    log(ConnectionLogLevel.WARNING, "Ignored duplicate Connect request; tunnel setup is already running.")
                    START_NOT_STICKY
                }
            }
            ACTION_STOP -> {
                disconnectByUser()
                START_NOT_STICKY
            }
            else -> START_NOT_STICKY
        }
    }

    // Notification state. Written by publish(), read when the notification is built.
    @Volatile private var lastPhase: TunnelPhase = TunnelPhase.CONNECTING
    @Volatile private var connectedSinceMs: Long = 0L
    @Volatile private var engineLabel: String = ""

    private fun connect(config: ConnectionConfig) {
        engineLabel = if (config.engine == ConnectionConfig.ENGINE_V2RAY) "V2Ray" else "SlowDNS"
        try {
            config.validationError()?.let {
                log(ConnectionLogLevel.ERROR, "Profile validation failed: $it")
                throw IllegalArgumentException(it)
            }
            if (config.engine == ConnectionConfig.ENGINE_V2RAY) {
                // Catch Throwable: a missing native symbol surfaces as UnsatisfiedLinkError (an Error),
                // which would otherwise kill the whole app. Report it in Logs instead.
                try {
                    connectXray(config)
                } catch (t: Throwable) {
                    val message = "V2Ray engine failed to start: ${t.javaClass.simpleName}: ${t.message ?: "no details"}"
                    Log.e(TAG, message, t)
                    log(ConnectionLogLevel.ERROR, message)
                    runCatching { xrayEngine?.stop() }
                    // Network problems can clear up (Wi-Fi or mobile data returns), so retry them.
                    // Configuration problems will not fix themselves, so stop with the message.
                    if (t is IOException) scheduleReconnect(message.take(240))
                    else stopWithError(message.take(240))
                }
                return
            }
            // Each resolver in the list is tried in order until one completes the DNSTT start.
            val endpoints = DnsList.parse(config.dnsAddress).endpoints
            if (endpoints.isEmpty()) throw IllegalArgumentException("DNS resolver address is invalid.")
            resolver = endpoints.first()
            log(
                ConnectionLogLevel.INFO,
                "DNS resolvers to try, in order: ${endpoints.joinToString(", ") { it.toString() }}"
            )

            log(ConnectionLogLevel.INFO, "Requesting Android VPN interface and protected IPv4/IPv6 routes.")
            establishVpnInterface()
            if (!shouldRun.get()) return
            log(ConnectionLogLevel.SUCCESS, "Android VPN interface established.")

            publish(TunnelPhase.CONNECTING, "Starting the encrypted DNSTT transport…")
            log(ConnectionLogLevel.INFO, "Starting DNSTT for the configured delegated domain; the public key is not logged.")
            var dnstt: DnsttProcess? = null
            for (endpoint in endpoints) {
                if (!shouldRun.get()) return
                log(ConnectionLogLevel.INFO, "Trying DNSTT through resolver ${endpoint}.")
                val candidate = DnsttProcess(dnsttBinary()) { line -> log(ConnectionLogLevel.INFO, "dnstt: $line") }
                dnsttClient = candidate
                try {
                    val started = candidate.start(
                        resolver = endpoint.toString(),
                        domain = config.tunnelDomain.trim().trimEnd('.'),
                        publicKey = ConnectionConfig.normalizePublicKey(config.publicKey) ?: config.publicKey.trim(),
                        localPort = SshTunnelClient.DNSTT_TCP_PORT
                    )
                    if (started) {
                        dnstt = candidate
                        resolver = endpoint
                        log(ConnectionLogLevel.SUCCESS, "DNSTT started through resolver $endpoint.")
                        break
                    }
                    log(ConnectionLogLevel.WARNING, "Resolver $endpoint did not start the tunnel.")
                } catch (e: Exception) {
                    log(ConnectionLogLevel.WARNING, "Resolver $endpoint failed: ${e.message ?: "unknown error"}")
                }
                runCatching { candidate.stop() }
            }
            val started = dnstt
                ?: throw IOException("No DNS resolver started the DNSTT tunnel. Run the connection check to see which resolvers answer.")
            dnsttClient = started
            log(
                ConnectionLogLevel.INFO,
                "DNSTT client is running. Waiting for its remote stream; per-query DNS replies and RCODE are not exposed by this client library."
            )
            if (!shouldRun.get()) return

            publish(TunnelPhase.CONNECTING, "Checking the SSH host-key pin and signing in…")
            log(ConnectionLogLevel.INFO, "Opening SSH over the DNSTT stream; checking key exchange, host key, and authentication.")
            val ssh = SshTunnelClient(this) { level, message -> log(level, message) }
            sshTunnelClient = ssh
            if (!ssh.connect(config)) {
                val sshError = ssh.lastError ?: "SSH connection failed."
                if (
                    sshError.contains("authentication failed", ignoreCase = true) ||
                    sshError.contains("host key does not match", ignoreCase = true)
                ) {
                    stopWithError(sshError)
                    return
                }
                throw IOException(sshError)
            }
            if (!ssh.isConnected()) throw IOException("The SSH forwarding session is not active.")
            socksEndpoint = SocksEndpoint(SshTunnelClient.SSH_SOCKS_PORT, ssh.localProxyUsername, ssh.localProxyPassword)
            if (!shouldRun.get()) return
            publish(TunnelPhase.CONNECTING, "Checking that data passes through the tunnel…")
            val routeError = waitForRoute(DNSTT_FIRST_CHECK_MS) {
                probeThroughSocks(
                    SshTunnelClient.SSH_SOCKS_PORT,
                    ssh.localProxyUsername,
                    ssh.localProxyPassword,
                    DNSTT_PROBE_TIMEOUT_MS
                )
            }
            if (!shouldRun.get()) return
            if (routeError != null) {
                throw IOException("SSH signed in, but no data came back through the tunnel ($routeError).")
            }
            log(ConnectionLogLevel.SUCCESS, "SSH session authenticated and host key verified.")

            isRunning.set(true)
            connectedAtMillis = System.currentTimeMillis()
            txBytes.set(0)
            rxBytes.set(0)
            updateNotification("Secure route active")
            publish(
                TunnelPhase.CONNECTED,
                "Connected · SSH host key verified. IPv4 TCP and DNS are routed; other UDP/QUIC and IPv6 are blocked."
            )
            log(ConnectionLogLevel.SUCCESS, "VPN connected. IPv4 TCP and DNS forwarding are active.")
            vpnLoopThread = Thread({ runVpnLoop() }, "cipher-vpn-packet-loop").apply {
                isDaemon = true
                start()
            }
            healthThread = Thread({ monitorConnection() }, "cipher-vpn-health").apply {
                isDaemon = true
                start()
            }
        } catch (e: Exception) {
            if (shouldRun.get()) {
                val message = e.message?.take(240)?.ifBlank { null } ?: "Could not start the tunnel."
                Log.e(TAG, "Connection setup failed: $message")
                val origin = e.stackTrace.firstOrNull { it.className.startsWith("com.ciphertunnel") }
                    ?.let { " (at ${it.className.substringAfterLast('.')}.${it.methodName}:${it.lineNumber})" } ?: ""
                log(ConnectionLogLevel.ERROR, describeFailure("Connection setup failed", e, message) + origin)
                if (e is IllegalArgumentException) stopWithError(message) else scheduleReconnect(message)
            }
        }
    }

    /** V2Ray path: the Xray core owns the TUN fd. "Connected" is shown only after a real request succeeds. */
    private fun connectXray(config: ConnectionConfig) {
        val link = V2RayLink.parse(config.v2rayLink)
            ?: throw IllegalArgumentException("The V2Ray link could not be read.")
        val port = freeLoopbackPort()
        val endpoint = SocksEndpoint(port, randomToken(), randomToken())
        val built = XrayConfig.build(link, XrayConfig.LocalSocks(port, endpoint.username, endpoint.password))
        val json = built.json ?: throw IllegalArgumentException(built.error ?: "Unsupported V2Ray link.")
        log(ConnectionLogLevel.INFO, "Starting the Xray (V2Ray) engine. The link secret is not logged.")

        publish(TunnelPhase.CONNECTING, "Starting the Xray core…")
        val engine = XrayEngine { message -> log(ConnectionLogLevel.INFO, "Xray: $message") }
        xrayEngine = engine
        // The app keeps the VPN fd and forwards its TCP flows and DNS into the Xray SOCKS inbound.
        engine.start(json)
        socksEndpoint = endpoint
        resolver = DnsEndpoint(PUBLIC_DNS_IPV4, 53)
        if (!shouldRun.get()) return

        publish(TunnelPhase.CONNECTING, "Checking that the server answers…")
        val routeError = waitForRoute(V2RAY_FIRST_CHECK_MS) {
            probeThroughSocks(endpoint.port, endpoint.username, endpoint.password, V2RAY_PROBE_TIMEOUT_MS)
        }
        if (!shouldRun.get()) return
        if (routeError != null) {
            throw IOException(
                "The server did not answer ($routeError). Check the network, server address, port and UUID or password."
            )
        }

        // Only now create the VPN interface: the core already answers locally, so traffic has somewhere to go.
        publish(TunnelPhase.CONNECTING, "Opening the Android VPN interface…")
        establishVpnInterface(PUBLIC_DNS_IPV4)
        if (!shouldRun.get()) return

        isRunning.set(true)
        connectedAtMillis = System.currentTimeMillis()
        txBytes.set(0)
        rxBytes.set(0)
        updateNotification("Secure route active")
        publish(TunnelPhase.CONNECTED, "Connected · the server answered through V2Ray.")
        log(ConnectionLogLevel.SUCCESS, "V2Ray connected through ${link.protocol.name.lowercase()}; test request succeeded.")
        vpnLoopThread = Thread({ runVpnLoop() }, "cipher-vpn-packet-loop").apply {
            isDaemon = true
            start()
        }
        healthThread = Thread({ monitorXrayRoute() }, "cipher-vpn-health").apply {
            isDaemon = true
            start()
        }
    }

    /**
     * Checks the V2Ray route every 15 seconds and updates the traffic counters every second.
     * Two failed checks in a row trigger a reconnect (for example after Wi-Fi drops).
     * If no app traffic has crossed the VPN after 30 seconds, the log says so.
     */
    private fun monitorXrayRoute() {
        var failures = 0
        var tick = 0L
        var previousTx = txBytes.get()
        var previousRx = rxBytes.get()
        var trafficWarned = false
        while (shouldRun.get()) {
            try { Thread.sleep(1_000) } catch (_: InterruptedException) { return }
            if (!shouldRun.get()) return
            tick++
            val elapsed = if (connectedAtMillis > 0) {
                (System.currentTimeMillis() - connectedAtMillis) / 1000
            } else 0
            val currentTx = txBytes.get()
            val currentRx = rxBytes.get()
            if (!trafficWarned && elapsed >= 30 && currentTx == 0L && currentRx == 0L) {
                trafficWarned = true
                log(
                    ConnectionLogLevel.WARNING,
                    "No app traffic has crossed the VPN after 30 seconds. Open a website in a browser to test."
                )
            }
            TunnelStatusStore.update(
                TunnelUiState(
                    TunnelPhase.CONNECTED,
                    "Connected · V2Ray route verified.",
                    currentTx,
                    currentRx,
                    elapsed,
                    (currentTx - previousTx).coerceAtLeast(0),
                    (currentRx - previousRx).coerceAtLeast(0)
                )
            )
            previousTx = currentTx
            previousRx = currentRx

            if (tick % (V2RAY_CHECK_INTERVAL_MS / 1000) != 0L) continue
            val endpoint = socksEndpoint ?: return
            val error = probeThroughSocks(endpoint.port, endpoint.username, endpoint.password, V2RAY_PROBE_TIMEOUT_MS)
            if (!shouldRun.get()) return
            if (error == null) {
                failures = 0
                if (elapsed >= 120) reconnectAttempts.set(0)
            } else {
                failures++
                log(ConnectionLogLevel.WARNING, "Route check failed ($failures of 2): $error")
                if (failures >= 2) {
                    scheduleReconnect("The V2Ray route stopped answering ($error).")
                    return
                }
            }
        }
    }

    /** Retries [probe] until it succeeds (returns null) or [timeoutMs] passes. Returns null or the last error. */
    private fun waitForRoute(timeoutMs: Long, probe: () -> String?): String? {
        val deadline = System.currentTimeMillis() + timeoutMs
        var lastError: String? = "no answer"
        while (shouldRun.get()) {
            lastError = probe()
            if (lastError == null) return null
            if (System.currentTimeMillis() >= deadline) break
            try { Thread.sleep(1_500) } catch (_: InterruptedException) { break }
        }
        return lastError
    }

    /** Random credentials for the local SOCKS inbound, so other apps on the phone cannot use it. */
    private fun randomToken(): String {
        val bytes = ByteArray(16)
        java.security.SecureRandom().nextBytes(bytes)
        return bytes.joinToString("") { "%02x".format(it) }
    }

    private fun freeLoopbackPort(): Int =
        ServerSocket(0, 1, InetAddress.getByName("127.0.0.1")).use { it.localPort }

    /**
     * Opens a SOCKS5 connection through the local port, requests a plain HTTP page that answers 204,
     * and checks the reply. Returns null on success, or a short reason on failure.
     */
    private fun probeThroughSocks(port: Int, username: String?, password: String?, timeoutMs: Int): String? {
        return try {
            Socket().use { socket ->
                socket.connect(InetSocketAddress("127.0.0.1", port), 3_000)
                socket.soTimeout = timeoutMs
                val input = socket.getInputStream()
                val output = socket.getOutputStream()

                if (username != null && password != null) {
                    output.write(byteArrayOf(5, 1, 2))
                    output.flush()
                    if (readExactBytes(input, 2)[1].toInt() != 2) return "the local proxy did not accept its login"
                    val user = username.toByteArray(Charsets.US_ASCII)
                    val pass = password.toByteArray(Charsets.US_ASCII)
                    output.write(byteArrayOf(1, user.size.toByte()) + user + byteArrayOf(pass.size.toByte()) + pass)
                    output.flush()
                    if (readExactBytes(input, 2)[1].toInt() != 0) return "the local proxy rejected its login"
                } else {
                    output.write(byteArrayOf(5, 1, 0))
                    output.flush()
                    if (readExactBytes(input, 2)[1].toInt() != 0) return "the local proxy needs a login"
                }

                val host = ROUTE_CHECK_HOST.toByteArray(Charsets.US_ASCII)
                output.write(byteArrayOf(5, 1, 0, 3, host.size.toByte()) + host + byteArrayOf(0, 80.toByte()))
                output.flush()
                val header = readExactBytes(input, 4)
                if (header[1].toInt() != 0) return "the route refused the request (code ${header[1].toInt()})"
                val addressLength = when (header[3].toInt()) {
                    1 -> 4
                    4 -> 16
                    3 -> readExactBytes(input, 1)[0].toInt() and 0xff
                    else -> return "unexpected reply from the local proxy"
                }
                readExactBytes(input, addressLength + 2)

                val request = "GET $ROUTE_CHECK_PATH HTTP/1.1\r\nHost: $ROUTE_CHECK_HOST\r\n" +
                    "Connection: close\r\nUser-Agent: CipherVPN\r\n\r\n"
                output.write(request.toByteArray(Charsets.US_ASCII))
                output.flush()
                val statusLine = readAsciiLine(input)
                val code = statusLine.split(' ').getOrNull(1)
                if (code == "204" || code == "200") null
                else "no valid HTTP answer (${statusLine.take(40).ifBlank { "empty reply" }})"
            }
        } catch (e: Exception) {
            e.message?.take(120)?.ifBlank { null } ?: e.javaClass.simpleName
        }
    }

    private fun readExactBytes(input: InputStream, count: Int): ByteArray {
        val buffer = ByteArray(count)
        var read = 0
        while (read < count) {
            val n = input.read(buffer, read, count - read)
            if (n < 0) throw EOFException("the connection closed early")
            read += n
        }
        return buffer
    }

    private fun readAsciiLine(input: InputStream): String {
        val line = StringBuilder()
        while (line.length < 512) {
            val b = input.read()
            if (b < 0 || b == '\n'.code) break
            if (b != '\r'.code) line.append(b.toChar())
        }
        return line.toString()
    }

    private fun dnsttBinary(): File = File(applicationInfo.nativeLibraryDir, "libdnstt.so")

    private fun establishVpnInterface(dnsServer: String = VPN_DNS_IPV4) {
        acquireWakeLock()
        val builder = Builder()
            .setSession("Cipher VPN")
            .setMtu(TUNNEL_MTU)
            .addAddress(VPN_CLIENT_IPV4, 32)
            .addAddress(VPN_CLIENT_IPV6, 128)
            .addDnsServer(dnsServer)
            .addRoute("0.0.0.0", 0)
            // Capture IPv6 too, but intentionally drop it in this TCP-only backend to prevent leaks.
            .addRoute("::", 0)
            .setBlocking(true)

        try {
            // Exclude this app so DNSTT's resolver socket and local SSH/SOCKS sockets do not loop.
            builder.addDisallowedApplication(packageName)
        } catch (e: Exception) {
            throw IllegalStateException("Could not exclude the tunnel transport from its own VPN.", e)
        }

        vpnInterface = builder.establish()
            ?: throw IOException("Android did not create the VPN interface. Check VPN permission.")
        Thread.sleep(250)
    }

    private fun runVpnLoop() {
        val descriptor = vpnInterface?.fileDescriptor ?: return
        val input = FileInputStream(descriptor)
        val output = FileOutputStream(descriptor)
        vpnOutput = output
        val packet = ByteBuffer.allocate(32 * 1024)
        var lastCleanupAt = System.currentTimeMillis()

        try {
            while (shouldRun.get()) {
                packet.clear()
                val length = input.channel.read(packet)
                if (length <= 0) continue
                packet.flip()
                val raw = ByteArray(length)
                packet.get(raw)

                // IPv6 is routed into the TUN so it cannot leak; this backend intentionally drops it.
                if (raw.isEmpty() || ((raw[0].toInt() ushr 4) and 0x0f) != 4) continue
                val ip = IPv4Header.parse(raw) ?: continue
                // Fragment reassembly is not implemented; drop fragments instead of misrouting them.
                if (ip.fragmentOffset != 0 || (ip.flags and 0x01) != 0) continue

                when (ip.protocol) {
                    6.toByte() -> processTcpPacket(ip, output)
                    17.toByte() -> processUdpPacket(ip, output)
                    else -> Unit // ICMP and unsupported protocols are not forwarded.
                }

                val now = System.currentTimeMillis()
                if (now - lastCleanupAt >= 10_000) {
                    lastCleanupAt = now
                    cleanupClosedConnections()
                }
            }
        } catch (e: Exception) {
            if (shouldRun.get()) {
                Log.e(TAG, "VPN packet loop stopped: ${e.message}")
                log(ConnectionLogLevel.ERROR, "VPN packet route failed: ${e.message ?: e.javaClass.simpleName}")
                scheduleReconnect("The VPN packet route stopped unexpectedly.")
            }
        } finally {
            vpnOutput = null
            try { input.close() } catch (_: Exception) {}
            try { output.close() } catch (_: Exception) {}
        }
    }

    private fun processTcpPacket(ip: IPv4Header, output: FileOutputStream) {
        val tcp = TCPHeader.parse(ip.payload) ?: return
        val key = "${ip.sourceIp.hostAddress}:${tcp.sourcePort}-${ip.destinationIp.hostAddress}:${tcp.destinationPort}"

        if (tcp.isSYN && !tcp.isACK) {
            val existing = tcpConnections[key]
            if (existing != null) {
                existing.handleDuplicateSyn(tcp.sequenceNumber)
                return
            }
            if (!pendingConnections.add(key)) return

            val targetHost = ip.destinationIp.hostAddress ?: run {
                pendingConnections.remove(key)
                return
            }
            synExecutor.execute {
                var acquired = false
                try {
                    acquired = handshakeSemaphore.tryAcquire(30, TimeUnit.SECONDS)
                    if (!acquired || !shouldRun.get()) return@execute
                    val proxy = socksEndpoint ?: return@execute
                    val proxyStream = Socks5Client(
                        proxyHost = "127.0.0.1",
                        proxyPort = proxy.port,
                        targetHost = targetHost,
                        targetPort = tcp.destinationPort,
                        proxyUsername = proxy.username,
                        proxyPassword = proxy.password
                    )
                    val connection = TcpConnection(
                        sourceIp = ip.sourceIp,
                        sourcePort = tcp.sourcePort,
                        destIp = ip.destinationIp,
                        destPort = tcp.destinationPort,
                        vpnOutput = output,
                        socks5Client = proxyStream,
                        packetWriteLock = packetWriteLock,
                        onDownloadBytes = { bytes -> rxBytes.addAndGet(bytes) }
                    )
                    tcpConnections[key] = connection
                    if (!connection.handleSyn(tcp.sequenceNumber) || !shouldRun.get()) {
                        tcpConnections.remove(key, connection)
                        connection.close()
                    }
                } catch (e: Exception) {
                    Log.w(TAG, "TCP setup failed for ${tcp.destinationPort}: ${e.message}")
                } finally {
                    if (acquired) handshakeSemaphore.release()
                    pendingConnections.remove(key)
                }
            }
            return
        }

        val connection = tcpConnections[key] ?: return
        if (tcp.payload.isNotEmpty()) txBytes.addAndGet(tcp.payload.size.toLong())
        when {
            tcp.isRST -> {
                connection.handleReset()
                tcpConnections.remove(key, connection)
            }
            tcp.isFIN -> {
                if (tcp.payload.isNotEmpty()) {
                    connection.handleAck(tcp.sequenceNumber, tcp.acknowledgmentNumber, tcp.payload)
                }
                connection.handleFin((tcp.sequenceNumber + tcp.payload.size) and 0xffff_ffffL)
            }
            tcp.isACK -> {
                connection.handleAck(tcp.sequenceNumber, tcp.acknowledgmentNumber, tcp.payload)
                if (connection.state == TcpConnection.State.CLOSED) tcpConnections.remove(key, connection)
            }
        }
    }

    /** UDP DNS is converted to DNS-over-TCP through SSH. Other UDP (including QUIC) is dropped. */
    private fun processUdpPacket(ip: IPv4Header, output: FileOutputStream) {
        val udp = UDPHeader.parse(ip.payload) ?: return
        if (udp.destinationPort != 53 || udp.payload.size !in 12..4096) return

        val configuredResolver = resolver ?: return
        val target = if (ip.destinationIp.hostAddress == VPN_DNS_IPV4) {
            configuredResolver
        } else {
            DnsEndpoint(ip.destinationIp.hostAddress ?: return, 53)
        }
        val sourceIp = ip.sourceIp
        val destinationIp = ip.destinationIp
        val sourcePort = udp.sourcePort
        val destinationPort = udp.destinationPort
        val query = udp.payload.copyOf()

        dnsExecutor.execute {
            try {
                if (!shouldRun.get()) return@execute
                val response = queryDnsOverSsh(target, query)
                txBytes.addAndGet(query.size.toLong())
                rxBytes.addAndGet(response.size.toLong())
                val responseUdp = UDPHeader(
                    sourcePort = destinationPort,
                    destinationPort = sourcePort,
                    length = 8 + response.size,
                    checksum = 0,
                    payload = response
                )
                val responseIp = IPv4Header(
                    version = 4,
                    ihl = 5,
                    totalLength = 20 + 8 + response.size,
                    identification = (System.nanoTime() and 0xffff).toInt(),
                    flags = 0,
                    fragmentOffset = 0,
                    ttl = 64,
                    protocol = 17,
                    headerChecksum = 0,
                    sourceIp = destinationIp,
                    destinationIp = sourceIp,
                    payload = responseUdp.toByteArray(destinationIp, sourceIp)
                )
                synchronized(packetWriteLock) {
                    if (shouldRun.get()) {
                        val responsePacket = responseIp.toByteArrayForUdp()
                        output.write(responsePacket)
                        output.flush()
                    }
                }
            } catch (e: Exception) {
                Log.w(TAG, "DNS-over-SSH request failed: ${e.message}")
                log(ConnectionLogLevel.ERROR, describeFailure("DNS-over-SSH request failed", e, e.message ?: "Unknown error"))
            }
        }
    }

    private fun queryDnsOverSsh(target: DnsEndpoint, query: ByteArray): ByteArray {
        val socket = Socket()
        socket.tcpNoDelay = true
        socket.soTimeout = 30_000
        val proxy = socksEndpoint ?: throw IOException("Local proxy is not active")
        socket.connect(InetSocketAddress("127.0.0.1", proxy.port), 10_000)
        socket.use { local ->
            val input = DataInputStream(local.getInputStream())
            val output = DataOutputStream(local.getOutputStream())
            output.write(byteArrayOf(5, 1, 2))
            output.flush()
            val method = ByteArray(2)
            input.readFully(method)
            if ((method[0].toInt() and 0xff) != 5 || (method[1].toInt() and 0xff) != 2) {
                throw IOException("Local SSH proxy rejected DNS authentication")
            }
            val username = proxy.username.toByteArray(Charsets.US_ASCII)
            val password = proxy.password.toByteArray(Charsets.US_ASCII)
            output.writeByte(1)
            output.writeByte(username.size)
            output.write(username)
            output.writeByte(password.size)
            output.write(password)
            output.flush()
            val authReply = ByteArray(2)
            input.readFully(authReply)
            if ((authReply[0].toInt() and 0xff) != 1 || (authReply[1].toInt() and 0xff) != 0) {
                throw IOException("Local SSH proxy authentication failed")
            }

            val (type, address) = socksAddress(target.host)
            output.writeByte(5)
            output.writeByte(1)
            output.writeByte(0)
            output.writeByte(type)
            output.write(address)
            output.writeShort(target.port)
            output.flush()

            val reply = ByteArray(4)
            input.readFully(reply)
            if ((reply[0].toInt() and 0xff) != 5) throw IOException("Invalid SSH proxy reply")
            val status = reply[1].toInt() and 0xff
            consumeSocksAddress(input, reply[3].toInt() and 0xff)
            if (status != 0) throw IOException("SSH proxy could not reach the DNS resolver (code $status)")

            output.writeShort(query.size)
            output.write(query)
            output.flush()
            val responseSize = input.readUnsignedShort()
            if (responseSize !in 12..4096) throw IOException("Invalid DNS-over-TCP response length")
            val response = ByteArray(responseSize)
            input.readFully(response)
            return response
        }
    }

    private fun socksAddress(host: String): Pair<Int, ByteArray> {
        val trimmed = host.trim().removeSurrounding("[", "]")
        return if (trimmed.contains(':')) {
            4 to InetAddress.getByName(trimmed).address
        } else if (trimmed.matches(Regex("^\\d{1,3}(?:\\.\\d{1,3}){3}$"))) {
            1 to InetAddress.getByName(trimmed).address
        } else {
            val bytes = trimmed.toByteArray(Charsets.US_ASCII)
            if (bytes.isEmpty() || bytes.size > 255) throw IOException("Invalid DNS resolver host")
            3 to (byteArrayOf(bytes.size.toByte()) + bytes)
        }
    }

    private fun consumeSocksAddress(input: DataInputStream, type: Int) {
        when (type) {
            1 -> input.skipFully(4 + 2)
            3 -> input.skipFully((input.readUnsignedByte() + 2).toLong())
            4 -> input.skipFully(16 + 2)
            else -> throw IOException("Invalid SSH proxy address type")
        }
    }

    private fun DataInputStream.skipFully(byteCount: Int) = skipFully(byteCount.toLong())

    private fun DataInputStream.skipFully(byteCount: Long) {
        var remaining = byteCount
        while (remaining > 0) {
            val skipped = skipBytes(remaining.coerceAtMost(Int.MAX_VALUE.toLong()).toInt())
            if (skipped <= 0) {
                if (read() < 0) throw IOException("Unexpected end of SSH proxy response")
                remaining--
            } else {
                remaining -= skipped.toLong()
            }
        }
    }

    private fun cleanupClosedConnections() {
        val now = System.currentTimeMillis()
        tcpConnections.entries.removeIf { entry ->
            val connection = entry.value
            val expired = connection.state == TcpConnection.State.CLOSED ||
                now - connection.lastActivityMillis > TimeUnit.MINUTES.toMillis(15)
            if (expired) connection.close()
            expired
        }
    }

    private fun monitorConnection() {
        var previousTx = txBytes.get()
        var previousRx = rxBytes.get()
        var routeFailures = 0
        var tick = 0L
        while (shouldRun.get()) {
            try { Thread.sleep(1_000) } catch (_: InterruptedException) { return }
            if (shouldRun.get() && sshTunnelClient?.isConnected() != true) {
                scheduleReconnect("The SSH tunnel was interrupted.")
                return
            }
            if (shouldRun.get() && dnsttClient?.isRunning() != true) {
                scheduleReconnect("The DNSTT transport stopped.")
                return
            }
            // Every 20 seconds, confirm that data still passes. Two misses in a row trigger a reconnect.
            tick++
            if (shouldRun.get() && tick % 20L == 0L) {
                val ssh = sshTunnelClient
                if (ssh != null) {
                    val error = probeThroughSocks(
                        SshTunnelClient.SSH_SOCKS_PORT,
                        ssh.localProxyUsername,
                        ssh.localProxyPassword,
                        DNSTT_PROBE_TIMEOUT_MS
                    )
                    if (error == null) {
                        routeFailures = 0
                    } else {
                        routeFailures++
                        log(ConnectionLogLevel.WARNING, "Route check failed ($routeFailures of 2): $error")
                        if (routeFailures >= 2) {
                            scheduleReconnect("The SSH tunnel stopped passing data ($error).")
                            return
                        }
                    }
                }
            }
            if (shouldRun.get()) {
                val elapsed = if (connectedAtMillis > 0) {
                    (System.currentTimeMillis() - connectedAtMillis) / 1000
                } else 0
                if (elapsed >= 120) reconnectAttempts.set(0)
                val currentTx = txBytes.get()
                val currentRx = rxBytes.get()
                TunnelStatusStore.update(
                    TunnelUiState(
                        TunnelPhase.CONNECTED,
                        "Connected · SSH host key verified.",
                        currentTx,
                        currentRx,
                        elapsed,
                        (currentTx - previousTx).coerceAtLeast(0),
                        (currentRx - previousRx).coerceAtLeast(0)
                    )
                )
                previousTx = currentTx
                previousRx = currentRx
            }
        }
    }

    private fun acquireWakeLock() {
        val manager = getSystemService(Context.POWER_SERVICE) as PowerManager
        wakeLock = manager.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "CipherTunnel::VpnRoute").apply {
            setReferenceCounted(false)
            acquire()
        }
    }

    private fun releaseWakeLock() {
        try {
            wakeLock?.let { if (it.isHeld) it.release() }
        } catch (_: Exception) {
        } finally {
            wakeLock = null
        }
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val channel = NotificationChannel(
            CHANNEL_ID,
            "VPN status",
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "Connection state, time connected, and a Disconnect button"
            setShowBadge(false)
            enableVibration(false)
            setSound(null, null)
            lockscreenVisibility = Notification.VISIBILITY_PRIVATE
        }
        getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }

    private fun enterForeground(message: String) {
        val notification = createNotification(message)
        connectedSinceMs = 0L
        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun updateNotification(message: String) {
        getSystemService(NotificationManager::class.java).notify(NOTIFICATION_ID, createNotification(message))
    }

    private fun createNotification(message: String): Notification {
        val openIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val stopIntent = PendingIntent.getService(
            this,
            1,
            Intent(this, CipherTunnelVpnService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val title = when (lastPhase) {
            TunnelPhase.CONNECTED -> "Connected"
            TunnelPhase.CONNECTING -> "Connecting…"
            TunnelPhase.ERROR -> "Connection failed"
            TunnelPhase.DISCONNECTED -> "Disconnected"
        }
        val builder = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setColor(ACCENT_COLOR)
            .setContentTitle("Cipher VPN · $title")
            .setContentText(message)
            .setSubText(engineLabel.ifBlank { null })
            .setContentIntent(openIntent)
            .setOngoing(lastPhase == TunnelPhase.CONNECTED || lastPhase == TunnelPhase.CONNECTING)
            .setOnlyAlertOnce(true)
            .setShowWhen(connectedSinceMs > 0L)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .addAction(0, "Disconnect", stopIntent)
        if (connectedSinceMs > 0L) {
            // Android shows a live "connected for" timer without the service re-posting every second.
            builder.setWhen(connectedSinceMs).setUsesChronometer(true)
        }
        return builder.build()
    }

    private fun publish(phase: TunnelPhase, message: String) {
        lastPhase = phase
        if (phase == TunnelPhase.CONNECTED && connectedSinceMs == 0L) {
            connectedSinceMs = System.currentTimeMillis()
        } else if (phase == TunnelPhase.DISCONNECTED || phase == TunnelPhase.ERROR) {
            connectedSinceMs = 0L
        }
        TunnelStatusStore.update(TunnelUiState(phase, message))
        updateNotification(message)
    }

    private fun log(level: ConnectionLogLevel, message: String) {
        ConnectionLogStore.record(level, message)
    }

    private fun describeFailure(context: String, error: Exception, message: String): String {
        val details = message.take(240)
        return when {
            details.contains("RCODE=2", ignoreCase = true) ->
                "$context: DNS server returned RCODE=2 (SERVFAIL). Check the resolver, delegated domain, and server."
            error is java.net.SocketTimeoutException || details.contains("timeout", ignoreCase = true) ->
                "$context: Timeout. $details"
            details.contains("auth", ignoreCase = true) ->
                "$context: Authentication failed. $details"
            else -> "$context: $details"
        }
    }

    private fun scheduleReconnect(reason: String) {
        if (!shouldRun.get() || !handlingFailure.compareAndSet(false, true)) return

        val attempt = reconnectAttempts.incrementAndGet()
        if (attempt > MAX_RECONNECT_ATTEMPTS) {
            handlingFailure.set(false)
            log(ConnectionLogLevel.ERROR, "Automatic reconnect limit reached after $MAX_RECONNECT_ATTEMPTS attempts.")
            stopWithError("$reason Automatic retry limit reached. Check the network and server, then retry.")
            return
        }

        shouldRun.set(false)
        cleanupResources()
        isRunning.set(false)
        val delaySeconds = (2 shl (attempt - 1)).coerceAtMost(30)
        val status = "Tunnel interrupted. Retrying in ${delaySeconds}s ($attempt/$MAX_RECONNECT_ATTEMPTS)."
        log(ConnectionLogLevel.WARNING, "$reason Retrying in ${delaySeconds}s (attempt $attempt of $MAX_RECONNECT_ATTEMPTS).")
        updateNotification(status)
        publish(TunnelPhase.CONNECTING, status)
        reconnectScheduled.set(true)
        val task = Runnable {
            reconnectTask = null
            if (!reconnectScheduled.compareAndSet(true, false)) return@Runnable
            val config = activeConfig
            if (config == null) {
                handlingFailure.set(false)
                stopWithError("Saved connection settings are unavailable. Tap Start to reconnect.")
                return@Runnable
            }

            cleanupStarted.set(false)
            synExecutor = newSynExecutor()
            dnsExecutor = newDnsExecutor()
            handshakeSemaphore = Semaphore(
                when (config.speedMode) {
                    0 -> 1
                    2 -> 8
                    else -> 4
                }
            )
            shouldRun.set(true)
            handlingFailure.set(false)
            connectThread = Thread({ connect(config) }, "cipher-tunnel-reconnect").apply {
                isDaemon = true
                start()
            }
        }
        reconnectTask = task
        mainHandler.postDelayed(task, TimeUnit.SECONDS.toMillis(delaySeconds.toLong()))
    }

    private fun cancelReconnect() {
        reconnectScheduled.set(false)
        reconnectTask?.let(mainHandler::removeCallbacks)
        reconnectTask = null
    }

    private fun disconnectByUser() {
        log(ConnectionLogLevel.WARNING, "Disconnect requested. Cancelling connection/retry and stopping VPN.")
        cancelReconnect()
        shouldRun.set(false)
        cleanupResources()
        isRunning.set(false)
        activeConfig = null
        reconnectAttempts.set(0)
        handlingFailure.set(false)
        publish(TunnelPhase.DISCONNECTED, "Disconnected. Your device's normal network route is restored.")
        log(ConnectionLogLevel.SUCCESS, "VPN stopped. Device network route restored.")
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun stopWithError(message: String) {
        cancelReconnect()
        shouldRun.set(false)
        Log.e(TAG, message)
        log(ConnectionLogLevel.ERROR, "Tunnel stopped: $message")
        cleanupResources()
        isRunning.set(false)
        publish(TunnelPhase.ERROR, message)
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    @Volatile
    private var xrayEngine: XrayEngine? = null

    private fun cleanupResources() {
        if (!cleanupStarted.compareAndSet(false, true)) return
        shouldRun.set(false)
        isRunning.set(false)
        try { dnsttClient?.stop() } catch (e: Exception) { Log.w(TAG, "DNSTT stop: ${e.message}") }
        dnsttClient = null
        try { xrayEngine?.stop() } catch (e: Exception) { Log.w(TAG, "Xray stop: ${e.message}") }
        xrayEngine = null
        socksEndpoint = null
        try { vpnInterface?.close() } catch (_: Exception) {}
        vpnInterface = null
        tcpConnections.values.forEach { it.close() }
        tcpConnections.clear()
        pendingConnections.clear()
        try { sshTunnelClient?.disconnect() } catch (e: Exception) { Log.w(TAG, "SSH stop: ${e.message}") }
        sshTunnelClient = null
        try { synExecutor.shutdownNow() } catch (_: Exception) {}
        try { dnsExecutor.shutdownNow() } catch (_: Exception) {}
        releaseWakeLock()
    }

    private fun newSynExecutor() = Executors.newFixedThreadPool(12) { runnable ->
        Thread(runnable, "cipher-vpn-syn").apply { isDaemon = true }
    }

    private fun newDnsExecutor() = Executors.newFixedThreadPool(4) { runnable ->
        Thread(runnable, "cipher-vpn-dns").apply { isDaemon = true }
    }

    override fun onRevoke() {
        stopWithError("Android revoked the VPN permission. Tap Start to reconnect.")
        super.onRevoke()
    }

    override fun onDestroy() {
        cancelReconnect()
        if (shouldRun.get()) {
            shouldRun.set(false)
            cleanupResources()
            if (TunnelStatusStore.state.value.phase != TunnelPhase.ERROR) {
                publish(TunnelPhase.DISCONNECTED, "VPN service stopped.")
            }
        } else {
            cleanupResources()
        }
        super.onDestroy()
    }

}

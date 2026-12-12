package com.ciphertunnel.app.service

import android.util.Log
import java.io.FileOutputStream
import java.net.InetAddress
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.ThreadLocalRandom
import java.util.concurrent.atomic.AtomicLong

/** Minimal TCP flow state for one IPv4 flow carried through a local SSH SOCKS5 connection. */
internal class TcpConnection(
    val sourceIp: InetAddress,
    val sourcePort: Int,
    val destIp: InetAddress,
    val destPort: Int,
    private val vpnOutput: FileOutputStream,
    private val socks5Client: Socks5Client,
    private val packetWriteLock: Any,
    private val onDownloadBytes: (Long) -> Unit = {}
) {
    companion object {
        private const val TAG = "CipherTunnelTcp"
        private const val TCP_PAYLOAD_LIMIT = 1200
        private const val MAX_PENDING_REMOTE_BYTES = 128L * 1024L
        private const val MASK32 = 0xffff_ffffL
    }

    enum class State { SYN_RECEIVED, ESTABLISHED, FIN_WAIT, CLOSED }

    @Volatile var state: State = State.SYN_RECEIVED
        private set

    private val ourSeq = AtomicLong(ThreadLocalRandom.current().nextLong(1, MASK32))
    private val clientSeq = AtomicLong(0)
    private val stateLock = Any()
    private val pendingRemote = ConcurrentLinkedQueue<ByteArray>()
    private val pendingRemoteBytes = AtomicLong(0)
    @Volatile private var pendingRemoteFin = false
    @Volatile private var synAckSent = false
    @Volatile var lastActivityMillis: Long = System.currentTimeMillis()
        private set

    fun handleSyn(clientSeqNum: Long): Boolean {
        clientSeq.set(addSeq(clientSeqNum, 1))
        socks5Client.onDataReceived = ::sendDataToClient
        socks5Client.onClosed = ::handleRemoteFin
        if (!socks5Client.connect()) {
            sendReset()
            state = State.CLOSED
            return false
        }
        synAckSent = true
        sendSynAck()
        return true
    }

    fun handleDuplicateSyn(clientSeqNum: Long) {
        if (synAckSent && state == State.SYN_RECEIVED && clientSeq.get() == addSeq(clientSeqNum, 1)) {
            sendSynAck()
        }
    }

    fun handleAck(seqNum: Long, ackNum: Long, payload: ByteArray) {
        var becameEstablished = false
        synchronized(stateLock) {
            lastActivityMillis = System.currentTimeMillis()
            when (state) {
                State.SYN_RECEIVED -> {
                    if (ackNum == addSeq(ourSeq.get(), 1)) {
                        ourSeq.set(addSeq(ourSeq.get(), 1))
                        state = State.ESTABLISHED
                        becameEstablished = true
                    }
                }
                State.ESTABLISHED, State.FIN_WAIT -> Unit
                State.CLOSED -> return
            }
        }

        if (becameEstablished) {
            drainPendingRemote()
            if (pendingRemoteFin) handleRemoteFin()
        }

        if (payload.isNotEmpty() && (state == State.ESTABLISHED || state == State.FIN_WAIT)) {
            val expected = clientSeq.get()
            if (seqNum == expected) {
                clientSeq.set(addSeq(expected, payload.size))
                socks5Client.send(payload)
            }
            // ACK duplicates and out-of-order data so the device can retransmit the missing segment.
            sendAck()
        }
    }

    fun handleFin(seqNum: Long) {
        synchronized(stateLock) {
            if (state == State.CLOSED) return
            lastActivityMillis = System.currentTimeMillis()
            if (seqNum != clientSeq.get()) {
                sendAck()
                return
            }
            clientSeq.set(addSeq(seqNum, 1))
            if (state == State.SYN_RECEIVED) {
                pendingRemoteFin = true
                return
            }
            state = State.FIN_WAIT
        }
        sendAck()
        socks5Client.shutdownOutput()
    }

    fun handleReset() {
        close()
    }

    private fun sendDataToClient(data: ByteArray) {
        onDownloadBytes(data.size.toLong())
        if (state == State.SYN_RECEIVED) {
            val nowQueued = pendingRemoteBytes.addAndGet(data.size.toLong())
            if (nowQueued <= MAX_PENDING_REMOTE_BYTES) {
                pendingRemote.add(data.copyOf())
            } else {
                Log.w(TAG, "Dropping excessive pre-handshake data for $sourcePort->$destPort")
                pendingRemoteBytes.set(MAX_PENDING_REMOTE_BYTES)
            }
            return
        }
        if (state != State.ESTABLISHED && state != State.FIN_WAIT) return
        lastActivityMillis = System.currentTimeMillis()
        var offset = 0
        while (offset < data.size && state != State.CLOSED) {
            val count = minOf(TCP_PAYLOAD_LIMIT, data.size - offset)
            val chunk = data.copyOfRange(offset, offset + count)
            val header = TCPHeader(
                sourcePort = destPort,
                destinationPort = sourcePort,
                sequenceNumber = ourSeq.get(),
                acknowledgmentNumber = clientSeq.get(),
                dataOffset = 5,
                flags = TCPHeader.FLAG_ACK or TCPHeader.FLAG_PSH,
                windowSize = 65535,
                checksum = 0,
                urgentPointer = 0,
                payload = chunk
            )
            writeTcpPacket(header)
            ourSeq.set(addSeq(ourSeq.get(), chunk.size))
            offset += count
        }
    }

    private fun drainPendingRemote() {
        while (true) {
            val next = pendingRemote.poll() ?: break
            pendingRemoteBytes.addAndGet(-next.size.toLong())
            sendDataToClient(next)
        }
    }

    private fun handleRemoteFin() {
        synchronized(stateLock) {
            if (state == State.CLOSED) return
            if (state == State.SYN_RECEIVED) {
                pendingRemoteFin = true
                return
            }
            state = State.FIN_WAIT
            lastActivityMillis = System.currentTimeMillis()
        }
        val header = TCPHeader(
            sourcePort = destPort,
            destinationPort = sourcePort,
            sequenceNumber = ourSeq.get(),
            acknowledgmentNumber = clientSeq.get(),
            dataOffset = 5,
            flags = TCPHeader.FLAG_FIN or TCPHeader.FLAG_ACK,
            windowSize = 65535,
            checksum = 0,
            urgentPointer = 0,
            payload = ByteArray(0)
        )
        writeTcpPacket(header)
        ourSeq.set(addSeq(ourSeq.get(), 1))
        state = State.CLOSED
        socks5Client.disconnect()
    }

    private fun sendSynAck() {
        val header = TCPHeader(
            sourcePort = destPort,
            destinationPort = sourcePort,
            sequenceNumber = ourSeq.get(),
            acknowledgmentNumber = clientSeq.get(),
            dataOffset = 5,
            flags = TCPHeader.FLAG_SYN or TCPHeader.FLAG_ACK,
            windowSize = 65535,
            checksum = 0,
            urgentPointer = 0,
            payload = ByteArray(0)
        )
        writeTcpPacket(header)
    }

    private fun sendAck() {
        val header = TCPHeader(
            sourcePort = destPort,
            destinationPort = sourcePort,
            sequenceNumber = ourSeq.get(),
            acknowledgmentNumber = clientSeq.get(),
            dataOffset = 5,
            flags = TCPHeader.FLAG_ACK,
            windowSize = 65535,
            checksum = 0,
            urgentPointer = 0,
            payload = ByteArray(0)
        )
        writeTcpPacket(header)
    }

    private fun sendReset() {
        val header = TCPHeader(
            sourcePort = destPort,
            destinationPort = sourcePort,
            sequenceNumber = ourSeq.get(),
            acknowledgmentNumber = clientSeq.get(),
            dataOffset = 5,
            flags = TCPHeader.FLAG_RST or TCPHeader.FLAG_ACK,
            windowSize = 0,
            checksum = 0,
            urgentPointer = 0,
            payload = ByteArray(0)
        )
        writeTcpPacket(header)
    }

    private fun writeTcpPacket(tcpHeader: TCPHeader) {
        val ipHeader = IPv4Header(
            version = 4,
            ihl = 5,
            totalLength = 40 + tcpHeader.payload.size,
            identification = (System.nanoTime() and 0xffff).toInt(),
            flags = 0,
            fragmentOffset = 0,
            ttl = 64,
            protocol = 6,
            headerChecksum = 0,
            sourceIp = destIp,
            destinationIp = sourceIp,
            payload = ByteArray(0)
        )
        val packet = ipHeader.buildPacket(tcpHeader)
        synchronized(packetWriteLock) {
            try {
                vpnOutput.write(packet)
                vpnOutput.flush()
            } catch (e: Exception) {
                Log.w(TAG, "VPN packet write failed: ${e.message}")
            }
        }
    }

    private fun addSeq(value: Long, delta: Int): Long = (value + delta.toLong()) and MASK32
    private fun addSeq(value: Long, delta: Long): Long = (value + delta) and MASK32

    fun close() {
        state = State.CLOSED
        pendingRemote.clear()
        pendingRemoteBytes.set(0)
        socks5Client.disconnect()
    }
}

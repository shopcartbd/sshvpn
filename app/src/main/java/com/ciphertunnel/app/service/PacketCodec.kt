package com.ciphertunnel.app.service

import java.net.InetAddress
import java.nio.ByteBuffer
import java.nio.ByteOrder

/** Small IPv4/TCP/UDP codec used by the VPN packet forwarder. */
data class IPv4Header(
    val version: Int,
    val ihl: Int,
    val totalLength: Int,
    val identification: Int,
    val flags: Int,
    val fragmentOffset: Int,
    val ttl: Int,
    val protocol: Byte,
    var headerChecksum: Int,
    val sourceIp: InetAddress,
    val destinationIp: InetAddress,
    val payload: ByteArray
) {
    companion object {
        fun parse(data: ByteArray): IPv4Header? {
            if (data.size < 20) return null
            return try {
                val buffer = ByteBuffer.wrap(data).order(ByteOrder.BIG_ENDIAN)
                val versionAndIhl = buffer.get().toInt() and 0xff
                val version = versionAndIhl ushr 4
                val ihl = versionAndIhl and 0x0f
                if (version != 4 || ihl < 5) return null
                val headerSize = ihl * 4
                if (headerSize > data.size) return null
                buffer.get() // DSCP/ECN
                val totalLength = buffer.short.toInt() and 0xffff
                if (totalLength < headerSize || totalLength > data.size) return null
                val identification = buffer.short.toInt() and 0xffff
                val fragment = buffer.short.toInt() and 0xffff
                val ttl = buffer.get().toInt() and 0xff
                val protocol = buffer.get()
                val checksum = buffer.short.toInt() and 0xffff
                val source = ByteArray(4)
                buffer.get(source)
                val destination = ByteArray(4)
                buffer.get(destination)
                IPv4Header(
                    version = version,
                    ihl = ihl,
                    totalLength = totalLength,
                    identification = identification,
                    flags = fragment ushr 13,
                    fragmentOffset = fragment and 0x1fff,
                    ttl = ttl,
                    protocol = protocol,
                    headerChecksum = checksum,
                    sourceIp = InetAddress.getByAddress(source),
                    destinationIp = InetAddress.getByAddress(destination),
                    payload = data.copyOfRange(headerSize, totalLength)
                )
            } catch (_: Exception) {
                null
            }
        }
    }

    fun buildPacket(tcpHeader: TCPHeader): ByteArray {
        val transport = tcpHeader.toByteArray(sourceIp, destinationIp)
        val header = buildIpv4Header(transport.size)
        return header + transport
    }

    fun toByteArrayForUdp(): ByteArray {
        val ipHeader = buildIpv4Header(payload.size)
        return ipHeader + payload
    }

    private fun buildIpv4Header(payloadSize: Int): ByteArray {
        val actualLength = 20 + payloadSize
        val buffer = ByteBuffer.allocate(20).order(ByteOrder.BIG_ENDIAN)
        buffer.put(0x45.toByte()) // IPv4, 20-byte header
        buffer.put(0) // DSCP/ECN
        buffer.putShort(actualLength.toShort())
        buffer.putShort(identification.toShort())
        buffer.putShort(((flags shl 13) or fragmentOffset).toShort())
        buffer.put(ttl.toByte())
        buffer.put(protocol)
        buffer.putShort(0)
        buffer.put(sourceIp.address)
        buffer.put(destinationIp.address)
        val bytes = buffer.array()
        val checksum = calculateChecksum(bytes, 0, bytes.size)
        ByteBuffer.wrap(bytes).order(ByteOrder.BIG_ENDIAN).putShort(10, checksum.toShort())
        return bytes
    }
}

data class TCPHeader(
    val sourcePort: Int,
    val destinationPort: Int,
    val sequenceNumber: Long,
    val acknowledgmentNumber: Long,
    val dataOffset: Int,
    val flags: Int,
    val windowSize: Int,
    var checksum: Int,
    val urgentPointer: Int,
    val payload: ByteArray
) {
    companion object {
        const val FLAG_FIN = 0x01
        const val FLAG_SYN = 0x02
        const val FLAG_RST = 0x04
        const val FLAG_PSH = 0x08
        const val FLAG_ACK = 0x10
        const val FLAG_URG = 0x20

        fun parse(data: ByteArray): TCPHeader? {
            if (data.size < 20) return null
            return try {
                val buffer = ByteBuffer.wrap(data).order(ByteOrder.BIG_ENDIAN)
                val sourcePort = buffer.short.toInt() and 0xffff
                val destinationPort = buffer.short.toInt() and 0xffff
                val sequenceNumber = buffer.int.toLong() and 0xffffffffL
                val acknowledgmentNumber = buffer.int.toLong() and 0xffffffffL
                val dataOffsetAndFlags = buffer.short.toInt() and 0xffff
                val dataOffset = (dataOffsetAndFlags ushr 12) and 0x0f
                if (dataOffset < 5 || dataOffset * 4 > data.size) return null
                val flags = dataOffsetAndFlags and 0x01ff
                val windowSize = buffer.short.toInt() and 0xffff
                val checksum = buffer.short.toInt() and 0xffff
                val urgentPointer = buffer.short.toInt() and 0xffff
                TCPHeader(
                    sourcePort, destinationPort, sequenceNumber, acknowledgmentNumber,
                    dataOffset, flags, windowSize, checksum, urgentPointer,
                    data.copyOfRange(dataOffset * 4, data.size)
                )
            } catch (_: Exception) {
                null
            }
        }
    }

    val isFIN: Boolean get() = (flags and FLAG_FIN) != 0
    val isSYN: Boolean get() = (flags and FLAG_SYN) != 0
    val isRST: Boolean get() = (flags and FLAG_RST) != 0
    val isACK: Boolean get() = (flags and FLAG_ACK) != 0

    fun toByteArray(sourceIp: InetAddress, destIp: InetAddress): ByteArray {
        val headerSize = dataOffset.coerceAtLeast(5) * 4
        val tcpLength = headerSize + payload.size
        val buffer = ByteBuffer.allocate(tcpLength).order(ByteOrder.BIG_ENDIAN)
        buffer.putShort(sourcePort.toShort())
        buffer.putShort(destinationPort.toShort())
        buffer.putInt(sequenceNumber.toInt())
        buffer.putInt(acknowledgmentNumber.toInt())
        buffer.putShort(((dataOffset.coerceAtLeast(5) shl 12) or flags).toShort())
        buffer.putShort(windowSize.toShort())
        buffer.putShort(0)
        buffer.putShort(urgentPointer.toShort())
        if (headerSize > 20) buffer.put(ByteArray(headerSize - 20))
        buffer.put(payload)
        val bytes = buffer.array()
        val pseudo = ByteBuffer.allocate(12).order(ByteOrder.BIG_ENDIAN).apply {
            put(sourceIp.address)
            put(destIp.address)
            put(0)
            put(6)
            putShort(tcpLength.toShort())
        }.array()
        val checksumValue = calculateChecksum(pseudo + bytes, 0, pseudo.size + bytes.size)
        ByteBuffer.wrap(bytes).order(ByteOrder.BIG_ENDIAN).putShort(16, checksumValue.toShort())
        return bytes
    }
}

data class UDPHeader(
    val sourcePort: Int,
    val destinationPort: Int,
    val length: Int,
    var checksum: Int,
    val payload: ByteArray
) {
    companion object {
        fun parse(data: ByteArray): UDPHeader? {
            if (data.size < 8) return null
            return try {
                val buffer = ByteBuffer.wrap(data).order(ByteOrder.BIG_ENDIAN)
                val sourcePort = buffer.short.toInt() and 0xffff
                val destinationPort = buffer.short.toInt() and 0xffff
                val length = buffer.short.toInt() and 0xffff
                val checksum = buffer.short.toInt() and 0xffff
                if (length < 8 || length > data.size) return null
                UDPHeader(
                    sourcePort, destinationPort, length, checksum,
                    data.copyOfRange(8, length)
                )
            } catch (_: Exception) {
                null
            }
        }
    }

    fun toByteArray(sourceIp: InetAddress, destIp: InetAddress): ByteArray {
        val udpLength = 8 + payload.size
        val buffer = ByteBuffer.allocate(udpLength).order(ByteOrder.BIG_ENDIAN)
        buffer.putShort(sourcePort.toShort())
        buffer.putShort(destinationPort.toShort())
        buffer.putShort(udpLength.toShort())
        buffer.putShort(0)
        buffer.put(payload)
        val bytes = buffer.array()
        val pseudo = ByteBuffer.allocate(12).order(ByteOrder.BIG_ENDIAN).apply {
            put(sourceIp.address)
            put(destIp.address)
            put(0)
            put(17)
            putShort(udpLength.toShort())
        }.array()
        var checksumValue = calculateChecksum(pseudo + bytes, 0, pseudo.size + bytes.size)
        if (checksumValue == 0) checksumValue = 0xffff
        ByteBuffer.wrap(bytes).order(ByteOrder.BIG_ENDIAN).putShort(6, checksumValue.toShort())
        return bytes
    }
}

internal fun calculateChecksum(data: ByteArray, offset: Int, length: Int): Int {
    if (offset < 0 || length < 0 || offset + length > data.size) return 0xffff
    var sum = 0L
    val end = offset + length
    var index = offset
    while (index + 1 < end) {
        sum += ((data[index].toInt() and 0xff) shl 8) or (data[index + 1].toInt() and 0xff)
        index += 2
    }
    if (index < end) sum += (data[index].toInt() and 0xff) shl 8
    while ((sum ushr 16) != 0L) sum = (sum and 0xffffL) + (sum ushr 16)
    return sum.inv().toInt() and 0xffff
}

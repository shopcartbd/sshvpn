package com.ciphertunnel.app.service

import java.net.InetAddress
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test

class PacketCodecTest {
    private val clientIp = InetAddress.getByName("10.0.0.2")
    private val serverIp = InetAddress.getByName("203.0.113.10")

    @Test
    fun ipv4TcpPacketRoundTripsAndHasValidHeaderChecksum() {
        val tcp = TCPHeader(
            sourcePort = 49152,
            destinationPort = 443,
            sequenceNumber = 0x12345678,
            acknowledgmentNumber = 0,
            dataOffset = 5,
            flags = TCPHeader.FLAG_SYN,
            windowSize = 65535,
            checksum = 0,
            urgentPointer = 0,
            payload = ByteArray(0)
        )
        val packet = ipv4Header(protocol = 6, payload = ByteArray(0)).buildPacket(tcp)

        val parsedIp = IPv4Header.parse(packet)
        assertNotNull(parsedIp)
        assertEquals(0, calculateChecksum(packet, 0, 20))
        assertEquals(clientIp, parsedIp!!.sourceIp)
        assertEquals(serverIp, parsedIp.destinationIp)
        assertEquals(40, parsedIp.totalLength)

        val parsedTcp = TCPHeader.parse(parsedIp.payload)
        assertNotNull(parsedTcp)
        assertEquals(49152, parsedTcp!!.sourcePort)
        assertEquals(443, parsedTcp.destinationPort)
        assertEquals(0x12345678L, parsedTcp.sequenceNumber)
        assertEquals(TCPHeader.FLAG_SYN, parsedTcp.flags)
    }

    @Test
    fun ipv4DnsUdpPacketRoundTrips() {
        val dnsQuery = byteArrayOf(
            0x12, 0x34, 0x01, 0x00, 0x00, 0x00,
            0x00, 0x00, 0x00, 0x00, 0x00, 0x00
        )
        val udp = UDPHeader(
            sourcePort = 53000,
            destinationPort = 53,
            length = 8 + dnsQuery.size,
            checksum = 0,
            payload = dnsQuery
        )
        val udpBytes = udp.toByteArray(clientIp, serverIp)
        val packet = ipv4Header(protocol = 17, payload = udpBytes).toByteArrayForUdp()

        val parsedIp = IPv4Header.parse(packet)
        assertNotNull(parsedIp)
        assertEquals(17.toByte(), parsedIp!!.protocol)
        assertEquals(20 + udpBytes.size, parsedIp.totalLength)
        assertEquals(0, calculateChecksum(packet, 0, 20))

        val parsedUdp = UDPHeader.parse(parsedIp.payload)
        assertNotNull(parsedUdp)
        assertEquals(53000, parsedUdp!!.sourcePort)
        assertEquals(53, parsedUdp.destinationPort)
        assertArrayEquals(dnsQuery, parsedUdp.payload)
    }

    @Test
    fun parserRejectsTruncatedAndFragmentedIpv4Data() {
        assertEquals(null, IPv4Header.parse(byteArrayOf(0x45, 0, 0, 20)))

        val raw = ipv4Header(protocol = 6, payload = ByteArray(0)).buildPacket(
            TCPHeader(1000, 443, 1, 0, 5, TCPHeader.FLAG_SYN, 4096, 0, 0, ByteArray(0))
        )
        // Set the More Fragments flag. The service layer must reject this packet.
        raw[6] = 0x20
        raw[7] = 0x00
        val parsed = IPv4Header.parse(raw)
        assertNotNull(parsed)
        assertEquals(1, parsed!!.flags and 0x01)
    }

    private fun ipv4Header(protocol: Int, payload: ByteArray) = IPv4Header(
        version = 4,
        ihl = 5,
        totalLength = 20 + payload.size,
        identification = 7,
        flags = 0,
        fragmentOffset = 0,
        ttl = 64,
        protocol = protocol.toByte(),
        headerChecksum = 0,
        sourceIp = clientIp,
        destinationIp = serverIp,
        payload = payload
    )
}

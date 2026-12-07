package com.example.blocker

import java.net.InetAddress
import java.nio.ByteBuffer

data class ParsedUdpDnsPacket(
    val version: Int,
    val headerLengthBytes: Int,
    val srcIp: ByteArray,
    val dstIp: ByteArray,
    val srcPort: Int,
    val dstPort: Int,
    val dnsPayload: ByteArray
)

data class ParsedDnsQuestion(
    val transactionId: Int,
    val flags: Int,
    val qName: String,
    val qType: Int,
    val qClass: Int,
    val questionEndOffset: Int
)

/**
 * Real RFC 1035 DNS wire-format parser/responder + IPv4/UDP packet codec.
 *
 * Used by [BankingDnsVpnService] so ONLY UDP/53 DNS packets traverse the VPN TUN
 * while blocked banking domains resolve locally in microseconds to 127.0.0.1 (A) / ::1 (AAAA).
 */
object DnsPacketCodec {

    const val QTYPE_A = 1
    const val QTYPE_AAAA = 28
    const val QTYPE_SVCB = 64
    const val QTYPE_HTTPS = 65
    const val QCLASS_IN = 1
    private const val IPV4_PROTO_UDP = 17
    private const val IPV6_HEADER_LEN = 40
    private const val IPV6_NEXT_HEADER_UDP = 17
    private const val DNS_PORT = 53
    private const val DEFAULT_BLOCKED_TTL_SECONDS = 60

    val rcsAndTelephonySafeDomains: Set<String> = setOf(
        "telephony.goog",
        "rcs.telephony.goog",
        "rcs.google.com",
        "jibe.google.com",
        "jibecloud.com",
        "jibe.mobi",
        "messages.google.com",
        "3gppnetwork.org",
        "pub.3gppnetwork.org",
        "epc.3gppnetwork.org",
        "msg.t-mobile.com",
        "mms.t-mobile.com",
        "rcs.t-mobile.com",
        "rcs.vzw.com",
        "mms.vzw.com",
        "rcs.att.net",
        "mms.att.net",
        "whatsapp.com",
        "whatsapp.net",
        "signal.org",
        "telegram.org"
    )

    fun isRcsOrCarrierMessagingDomain(domain: String): Boolean {
        val clean = domain.trim().lowercase().trimEnd('.')
        if (clean.isBlank()) return false
        return rcsAndTelephonySafeDomains.any { safe ->
            clean == safe || clean.endsWith(".$safe")
        }
    }

    fun parseUdpDnsPacket(rawPacket: ByteArray, length: Int): ParsedUdpDnsPacket? {
        if (length < 28 || length > rawPacket.size) return null
        return when ((rawPacket[0].toInt() ushr 4) and 0x0F) {
            6 -> parseIpv6UdpDnsPacket(rawPacket, length)
            4 -> parseIpv4UdpDnsPacket(rawPacket, length)
            else -> null
        }
    }

    fun parseIpv6UdpDnsPacket(rawPacket: ByteArray, length: Int): ParsedUdpDnsPacket? {
        if (length < IPV6_HEADER_LEN + 8 || length > rawPacket.size) return null
        val version = (rawPacket[0].toInt() ushr 4) and 0x0F
        if (version != 6) return null

        val payloadLenField = ((rawPacket[4].toInt() and 0xFF) shl 8) or (rawPacket[5].toInt() and 0xFF)
        val effectiveLen = minOf(length, IPV6_HEADER_LEN + payloadLenField)
        if (effectiveLen < IPV6_HEADER_LEN + 8) return null

        var nextHeader = rawPacket[6].toInt() and 0xFF
        var headerOffset = IPV6_HEADER_LEN
        var extHops = 0
        while (nextHeader != IPV6_NEXT_HEADER_UDP && extHops < 6) {
            extHops++
            val isExtHeader = nextHeader == 0 || nextHeader == 43 || nextHeader == 60
            if (!isExtHeader || headerOffset + 2 > effectiveLen) return null
            val extLen = ((rawPacket[headerOffset + 1].toInt() and 0xFF) + 1) * 8
            if (extLen <= 0 || headerOffset + extLen + 8 > effectiveLen) return null
            nextHeader = rawPacket[headerOffset].toInt() and 0xFF
            headerOffset += extLen
        }
        if (nextHeader != IPV6_NEXT_HEADER_UDP || effectiveLen < headerOffset + 8) return null

        val srcIp = rawPacket.copyOfRange(8, 24)
        val dstIp = rawPacket.copyOfRange(24, 40)

        val srcPort = ((rawPacket[headerOffset].toInt() and 0xFF) shl 8) or (rawPacket[headerOffset + 1].toInt() and 0xFF)
        val dstPort = ((rawPacket[headerOffset + 2].toInt() and 0xFF) shl 8) or (rawPacket[headerOffset + 3].toInt() and 0xFF)
        if (dstPort != DNS_PORT) return null

        val udpLength = ((rawPacket[headerOffset + 4].toInt() and 0xFF) shl 8) or (rawPacket[headerOffset + 5].toInt() and 0xFF)
        val udpPayloadOffset = headerOffset + 8
        val availableUdpPayload = effectiveLen - udpPayloadOffset
        val payloadLen = if (udpLength >= 8) minOf(udpLength - 8, availableUdpPayload) else availableUdpPayload
        if (payloadLen < 12) return null

        val dnsPayload = rawPacket.copyOfRange(udpPayloadOffset, udpPayloadOffset + payloadLen)
        return ParsedUdpDnsPacket(
            version = 6,
            headerLengthBytes = headerOffset,
            srcIp = srcIp,
            dstIp = dstIp,
            srcPort = srcPort,
            dstPort = dstPort,
            dnsPayload = dnsPayload
        )
    }

    fun parseIpv4UdpDnsPacket(rawPacket: ByteArray, length: Int): ParsedUdpDnsPacket? {
        if (length < 28 || length > rawPacket.size) return null
        val version = (rawPacket[0].toInt() ushr 4) and 0x0F
        if (version != 4) return null

        val ihlBytes = (rawPacket[0].toInt() and 0x0F) * 4
        if (ihlBytes < 20 || length < ihlBytes + 8) return null

        val totalIpLen = ((rawPacket[2].toInt() and 0xFF) shl 8) or (rawPacket[3].toInt() and 0xFF)
        val effectiveLen = minOf(length, totalIpLen)
        if (effectiveLen < ihlBytes + 8) return null

        val protocol = rawPacket[9].toInt() and 0xFF
        if (protocol != IPV4_PROTO_UDP) return null

        val srcIp = rawPacket.copyOfRange(12, 16)
        val dstIp = rawPacket.copyOfRange(16, 20)

        val srcPort = ((rawPacket[ihlBytes].toInt() and 0xFF) shl 8) or (rawPacket[ihlBytes + 1].toInt() and 0xFF)
        val dstPort = ((rawPacket[ihlBytes + 2].toInt() and 0xFF) shl 8) or (rawPacket[ihlBytes + 3].toInt() and 0xFF)
        if (dstPort != DNS_PORT) return null

        val udpLength = ((rawPacket[ihlBytes + 4].toInt() and 0xFF) shl 8) or (rawPacket[ihlBytes + 5].toInt() and 0xFF)
        val udpPayloadOffset = ihlBytes + 8
        val availableUdpPayload = effectiveLen - udpPayloadOffset
        val payloadLen = if (udpLength >= 8) minOf(udpLength - 8, availableUdpPayload) else availableUdpPayload
        if (payloadLen < 12) return null

        val dnsPayload = rawPacket.copyOfRange(udpPayloadOffset, udpPayloadOffset + payloadLen)
        return ParsedUdpDnsPacket(
            version = version,
            headerLengthBytes = ihlBytes,
            srcIp = srcIp,
            dstIp = dstIp,
            srcPort = srcPort,
            dstPort = dstPort,
            dnsPayload = dnsPayload
        )
    }

    fun parseDnsQuery(dnsPayload: ByteArray, length: Int = dnsPayload.size): ParsedDnsQuestion? {
        if (length < 12 || length > dnsPayload.size) return null
        val txId = ((dnsPayload[0].toInt() and 0xFF) shl 8) or (dnsPayload[1].toInt() and 0xFF)
        val flags = ((dnsPayload[2].toInt() and 0xFF) shl 8) or (dnsPayload[3].toInt() and 0xFF)
        val isResponse = (flags and 0x8000) != 0
        if (isResponse) return null

        val qdCount = ((dnsPayload[4].toInt() and 0xFF) shl 8) or (dnsPayload[5].toInt() and 0xFF)
        if (qdCount < 1) return null

        val labels = ArrayList<String>(6)
        var offset = 12
        var jumped = false
        var questionNameEndOffset = -1
        var steps = 0

        while (offset < length && steps < 128) {
            steps++
            val len = dnsPayload[offset].toInt() and 0xFF
            if (len == 0) {
                if (!jumped) {
                    questionNameEndOffset = offset + 1
                }
                break
            }
            if ((len and 0xC0) == 0xC0) {
                if (offset + 1 >= length) return null
                if (!jumped) {
                    questionNameEndOffset = offset + 2
                }
                val pointer = ((len and 0x3F) shl 8) or (dnsPayload[offset + 1].toInt() and 0xFF)
                if (pointer >= length || pointer < 12) return null
                offset = pointer
                jumped = true
                continue
            }
            if (len > 63 || offset + 1 + len > length) return null
            val label = String(dnsPayload, offset + 1, len, Charsets.US_ASCII)
            labels.add(label)
            offset += 1 + len
        }

        if (questionNameEndOffset < 0 || questionNameEndOffset + 4 > length) return null
        val qType = ((dnsPayload[questionNameEndOffset].toInt() and 0xFF) shl 8) or
            (dnsPayload[questionNameEndOffset + 1].toInt() and 0xFF)
        val qClass = ((dnsPayload[questionNameEndOffset + 2].toInt() and 0xFF) shl 8) or
            (dnsPayload[questionNameEndOffset + 3].toInt() and 0xFF)

        val qName = labels.joinToString(".").trim().lowercase()
        if (qName.isBlank()) return null

        return ParsedDnsQuestion(
            transactionId = txId,
            flags = flags,
            qName = qName,
            qType = qType,
            qClass = qClass,
            questionEndOffset = questionNameEndOffset + 4
        )
    }

    /**
     * Builds a real RFC 1035 DNS answer:
     * - A (1) -> 127.0.0.1 (matches VaultLock's 24/7 hosts file)
     * - AAAA (28) -> ::1 (prevents IPv6 bypass of 127.0.0.1)
     * - HTTPS/SVCB (65/64) or other types -> NOERROR with 0 answers (NODATA, prevents SVCB/ECH IP hints)
     */
    fun buildBlockedDnsResponse(dnsPayload: ByteArray, question: ParsedDnsQuestion): ByteArray {
        val questionSectionLen = question.questionEndOffset - 12
        val answerLen = when (question.qType) {
            QTYPE_A -> 16
            QTYPE_AAAA -> 28
            else -> 0
        }
        val anCount = if (answerLen > 0) 1 else 0
        val out = ByteBuffer.allocate(12 + questionSectionLen + answerLen)

        // Header
        out.putShort(question.transactionId.toShort())
        val rdBit = question.flags and 0x0100
        val respFlags = 0x8080 or rdBit // QR=1, RA=1, RCODE=0 (NOERROR)
        out.putShort(respFlags.toShort())
        out.putShort(1.toShort()) // QDCOUNT = 1
        out.putShort(anCount.toShort()) // ANCOUNT
        out.putShort(0.toShort()) // NSCOUNT
        out.putShort(0.toShort()) // ARCOUNT

        // Original Question section
        out.put(dnsPayload, 12, questionSectionLen)

        if (question.qType == QTYPE_A) {
            out.putShort(0xC00C.toShort()) // Pointer to QNAME at offset 12
            out.putShort(QTYPE_A.toShort())
            out.putShort(QCLASS_IN.toShort())
            out.putInt(DEFAULT_BLOCKED_TTL_SECONDS)
            out.putShort(4.toShort())
            out.put(byteArrayOf(127, 0, 0, 1))
        } else if (question.qType == QTYPE_AAAA) {
            out.putShort(0xC00C.toShort()) // Pointer to QNAME at offset 12
            out.putShort(QTYPE_AAAA.toShort())
            out.putShort(QCLASS_IN.toShort())
            out.putInt(DEFAULT_BLOCKED_TTL_SECONDS)
            out.putShort(16.toShort())
            val loopbackV6 = ByteArray(16)
            loopbackV6[15] = 1 // ::1
            out.put(loopbackV6)
        }

        return out.array()
    }

    fun wrapUdpResponse(
        version: Int,
        srcIp: ByteArray,
        dstIp: ByteArray,
        srcPort: Int,
        dstPort: Int,
        udpPayload: ByteArray
    ): ByteArray {
        return if (version == 6 || (srcIp.size == 16 && dstIp.size == 16)) {
            wrapUdpIpv6Response(
                srcIp = srcIp,
                dstIp = dstIp,
                srcPort = srcPort,
                dstPort = dstPort,
                udpPayload = udpPayload
            )
        } else {
            wrapUdpIpv4Response(
                srcIp = srcIp,
                dstIp = dstIp,
                srcPort = srcPort,
                dstPort = dstPort,
                udpPayload = udpPayload
            )
        }
    }

    /**
     * Wraps a DNS payload inside a valid checksummed IPv6 + UDP packet ready to write into TUN.
     */
    fun wrapUdpIpv6Response(
        srcIp: ByteArray,
        dstIp: ByteArray,
        srcPort: Int,
        dstPort: Int,
        udpPayload: ByteArray
    ): ByteArray {
        require(srcIp.size == 16 && dstIp.size == 16) { "IPv6 addresses must be 16 bytes" }
        val udpLength = 8 + udpPayload.size
        val totalLength = IPV6_HEADER_LEN + udpLength
        val packet = ByteArray(totalLength)

        // IPv6 Header (40 bytes)
        packet[0] = 0x60.toByte() // Version 6, Traffic Class 0
        packet[1] = 0x00.toByte()
        packet[2] = 0x00.toByte()
        packet[3] = 0x00.toByte()
        packet[4] = ((udpLength ushr 8) and 0xFF).toByte()
        packet[5] = (udpLength and 0xFF).toByte()
        packet[6] = IPV6_NEXT_HEADER_UDP.toByte()
        packet[7] = 64.toByte() // Hop Limit
        System.arraycopy(srcIp, 0, packet, 8, 16)
        System.arraycopy(dstIp, 0, packet, 24, 16)

        // UDP Header (8 bytes)
        packet[40] = ((srcPort ushr 8) and 0xFF).toByte()
        packet[41] = (srcPort and 0xFF).toByte()
        packet[42] = ((dstPort ushr 8) and 0xFF).toByte()
        packet[43] = (dstPort and 0xFF).toByte()
        packet[44] = ((udpLength ushr 8) and 0xFF).toByte()
        packet[45] = (udpLength and 0xFF).toByte()
        packet[46] = 0x00.toByte()
        packet[47] = 0x00.toByte()

        System.arraycopy(udpPayload, 0, packet, 48, udpPayload.size)

        val udpChecksum = computeIpv6UdpChecksum(
            srcIp = srcIp,
            dstIp = dstIp,
            udpSegment = packet,
            udpOffset = IPV6_HEADER_LEN,
            udpLength = udpLength
        )
        packet[46] = ((udpChecksum ushr 8) and 0xFF).toByte()
        packet[47] = (udpChecksum and 0xFF).toByte()

        return packet
    }

    /**
     * Wraps a DNS payload inside a valid checksummed IPv4 + UDP packet ready to write into TUN.
     */
    fun wrapUdpIpv4Response(
        srcIp: ByteArray,
        dstIp: ByteArray,
        srcPort: Int,
        dstPort: Int,
        udpPayload: ByteArray
    ): ByteArray {
        val udpLength = 8 + udpPayload.size
        val totalLength = 20 + udpLength
        val packet = ByteArray(totalLength)

        // IPv4 Header (20 bytes)
        packet[0] = 0x45.toByte()
        packet[1] = 0x00.toByte()
        packet[2] = ((totalLength ushr 8) and 0xFF).toByte()
        packet[3] = (totalLength and 0xFF).toByte()
        packet[4] = 0x00.toByte()
        packet[5] = 0x00.toByte()
        packet[6] = 0x40.toByte() // Don't Fragment
        packet[7] = 0x00.toByte()
        packet[8] = 64.toByte()   // TTL
        packet[9] = IPV4_PROTO_UDP.toByte()
        packet[10] = 0x00.toByte()
        packet[11] = 0x00.toByte()
        System.arraycopy(srcIp, 0, packet, 12, 4)
        System.arraycopy(dstIp, 0, packet, 16, 4)

        val ipChecksum = computeIpv4Checksum(packet, 0, 20)
        packet[10] = ((ipChecksum ushr 8) and 0xFF).toByte()
        packet[11] = (ipChecksum and 0xFF).toByte()

        // UDP Header (8 bytes)
        packet[20] = ((srcPort ushr 8) and 0xFF).toByte()
        packet[21] = (srcPort and 0xFF).toByte()
        packet[22] = ((dstPort ushr 8) and 0xFF).toByte()
        packet[23] = (dstPort and 0xFF).toByte()
        packet[24] = ((udpLength ushr 8) and 0xFF).toByte()
        packet[25] = (udpLength and 0xFF).toByte()
        packet[26] = 0x00.toByte()
        packet[27] = 0x00.toByte()

        // DNS payload
        System.arraycopy(udpPayload, 0, packet, 28, udpPayload.size)

        val udpChecksum = computeUdpChecksum(
            srcIp = srcIp,
            dstIp = dstIp,
            udpSegment = packet,
            udpOffset = 20,
            udpLength = udpLength
        )
        packet[26] = ((udpChecksum ushr 8) and 0xFF).toByte()
        packet[27] = (udpChecksum and 0xFF).toByte()

        return packet
    }

    fun computeIpv4Checksum(buffer: ByteArray, offset: Int, length: Int): Int {
        var sum = 0L
        var i = offset
        val end = offset + length
        while (i + 1 < end) {
            val word = ((buffer[i].toInt() and 0xFF) shl 8) or (buffer[i + 1].toInt() and 0xFF)
            sum += word
            i += 2
        }
        if (i < end) {
            sum += ((buffer[i].toInt() and 0xFF) shl 8)
        }
        while ((sum ushr 16) != 0L) {
            sum = (sum and 0xFFFFL) + (sum ushr 16)
        }
        return (sum.inv() and 0xFFFFL).toInt()
    }

    fun computeUdpChecksum(
        srcIp: ByteArray,
        dstIp: ByteArray,
        udpSegment: ByteArray,
        udpOffset: Int,
        udpLength: Int
    ): Int {
        var sum = 0L
        // IPv4 pseudo-header
        for (i in 0 until 4 step 2) {
            sum += ((srcIp[i].toInt() and 0xFF) shl 8) or (srcIp[i + 1].toInt() and 0xFF)
            sum += ((dstIp[i].toInt() and 0xFF) shl 8) or (dstIp[i + 1].toInt() and 0xFF)
        }
        sum += IPV4_PROTO_UDP.toLong()
        sum += udpLength.toLong()

        var i = udpOffset
        val end = udpOffset + udpLength
        while (i + 1 < end) {
            if (i != udpOffset + 6) { // Skip checksum field itself
                val word = ((udpSegment[i].toInt() and 0xFF) shl 8) or (udpSegment[i + 1].toInt() and 0xFF)
                sum += word
            }
            i += 2
        }
        if (i < end) {
            sum += ((udpSegment[i].toInt() and 0xFF) shl 8)
        }

        while ((sum ushr 16) != 0L) {
            sum = (sum and 0xFFFFL) + (sum ushr 16)
        }
        val result = (sum.inv() and 0xFFFFL).toInt()
        return if (result == 0) 0xFFFF else result
    }

    fun computeIpv6UdpChecksum(
        srcIp: ByteArray,
        dstIp: ByteArray,
        udpSegment: ByteArray,
        udpOffset: Int,
        udpLength: Int
    ): Int {
        var sum = 0L
        // IPv6 pseudo-header (RFC 8200 Section 8.1)
        for (i in 0 until 16 step 2) {
            sum += ((srcIp[i].toInt() and 0xFF) shl 8) or (srcIp[i + 1].toInt() and 0xFF)
            sum += ((dstIp[i].toInt() and 0xFF) shl 8) or (dstIp[i + 1].toInt() and 0xFF)
        }
        sum += ((udpLength ushr 16) and 0xFFFF).toLong()
        sum += (udpLength and 0xFFFF).toLong()
        sum += IPV6_NEXT_HEADER_UDP.toLong()

        var i = udpOffset
        val end = udpOffset + udpLength
        while (i + 1 < end) {
            if (i != udpOffset + 6) {
                val word = ((udpSegment[i].toInt() and 0xFF) shl 8) or (udpSegment[i + 1].toInt() and 0xFF)
                sum += word
            }
            i += 2
        }
        if (i < end) {
            sum += ((udpSegment[i].toInt() and 0xFF) shl 8)
        }

        while ((sum ushr 16) != 0L) {
            sum = (sum and 0xFFFFL) + (sum ushr 16)
        }
        val result = (sum.inv() and 0xFFFFL).toInt()
        return if (result == 0) 0xFFFF else result
    }

    /**
     * Evaluates whether a raw queried DNS hostname must be blocked 24/7 by VaultLock's
     * all-banking hosts blocker & domain filters while leaving general internet, streaming,
     * and research domains untouched at full speed.
     */
    fun shouldBlockDnsDomain(
        domain: String,
        blockAiStudio: Boolean,
        blockOnlineAndPrepaidBanks: Boolean,
        customAndForbiddenRules: Set<String> = emptySet(),
        hostsEntries: Set<String> = emptySet(),
        learnedHabitTerms: Set<String> = emptySet(),
        blockCalAbleGovSavings: Boolean = true
    ): Boolean {
        if (!BankingHostsBlockerEngine.is24x7BlockingActiveForHour()) return false
        val cleanDomain = domain.trim().lowercase().trimEnd('.')
        if (cleanDomain.isBlank() || !cleanDomain.contains('.')) return false
        if (isRcsOrCarrierMessagingDomain(cleanDomain)) return false

        val isCalAbleGovDomain = WebBlockFilter.isCalAbleOrGovSavingsHost(cleanDomain)
        if (isCalAbleGovDomain) {
            return blockCalAbleGovSavings
        }

        if (cleanDomain.endsWith(".edu") || cleanDomain.endsWith(".gov") || cleanDomain.endsWith(".ac.uk")) {
            return false
        }

        if (blockAiStudio && WebBlockFilter.isBlockedHost(
                host = cleanDomain,
                blockAiStudio = true,
                blockOnlineAndPrepaidBanks = false,
                blockCalAbleGovSavings = false
            )
        ) {
            return true
        }

        if (!blockAiStudio && WebBlockFilter.isAiStudioOrGoogleResearchHost(cleanDomain)) {
            return false
        }

        if (WebBlockFilter.isSafeCommonHost(cleanDomain)) return false

        if (!blockOnlineAndPrepaidBanks) return false

        if (hostsEntries.isNotEmpty() && BankingHostsBlockerEngine.matchesHostsEntries(cleanDomain, hostsEntries)) {
            return true
        }

        if (WebBlockFilter.isBlockedUrl(
                url = "https://$cleanDomain/",
                blockAiStudio = blockAiStudio,
                blockOnlineAndPrepaidBanks = true,
                customBlockedUrls = customAndForbiddenRules,
                learnedHabitTerms = learnedHabitTerms,
                blockCalAbleGovSavings = blockCalAbleGovSavings
            )
        ) {
            return true
        }

        return false
    }

    /**
     * Utility for unit tests and diagnostics to construct a raw RFC 1035 DNS query payload.
     */
    fun buildRawDnsQueryPayload(
        domain: String,
        transactionId: Int = 0x1234,
        qType: Int = QTYPE_A
    ): ByteArray {
        val labels = domain.trim().trimEnd('.').split('.').filter { it.isNotBlank() }
        val qNameLen = labels.sumOf { 1 + it.length } + 1
        val buffer = ByteBuffer.allocate(12 + qNameLen + 4)
        buffer.putShort(transactionId.toShort())
        buffer.putShort(0x0100.toShort()) // Standard query with RD=1
        buffer.putShort(1.toShort()) // QDCOUNT=1
        buffer.putShort(0.toShort())
        buffer.putShort(0.toShort())
        buffer.putShort(0.toShort())
        for (label in labels) {
            val bytes = label.toByteArray(Charsets.US_ASCII)
            buffer.put(bytes.size.toByte())
            buffer.put(bytes)
        }
        buffer.put(0.toByte())
        buffer.putShort(qType.toShort())
        buffer.putShort(QCLASS_IN.toShort())
        return buffer.array()
    }

    fun formatIpv4Address(bytes: ByteArray): String {
        return try {
            InetAddress.getByAddress(bytes).hostAddress.orEmpty()
        } catch (_: Exception) {
            ""
        }
    }
}

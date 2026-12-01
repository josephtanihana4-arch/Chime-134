package com.example.blocker

import com.example.data.catalog.DomainListRegistry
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
        return WebBlockFilter.matchesDomainInSet(clean, rcsAndTelephonySafeDomains)
    }

    private const val IPV4_PROTO_TCP = 6

    /**
     * Builds an immediate RFC 793 TCP RST (or RST+ACK for SYN) when a client attempts TCP
     * connections (e.g., DNS-over-TCP fallback on port 53) to the local DNS TUN endpoint
     * so sockets fail cleanly in <1 ms instead of stalling for Linux TCP SYN retransmission timeouts.
     */
    fun buildTcpIpv4RstIfApplicable(rawPacket: ByteArray, length: Int): ByteArray? {
        if (length < 40 || length > rawPacket.size) return null
        val version = (rawPacket[0].toInt() ushr 4) and 0x0F
        if (version != 4) return null

        val ihlBytes = (rawPacket[0].toInt() and 0x0F) * 4
        if (ihlBytes < 20 || length < ihlBytes + 20) return null

        val totalIpLen = ((rawPacket[2].toInt() and 0xFF) shl 8) or (rawPacket[3].toInt() and 0xFF)
        val effectiveLen = minOf(length, totalIpLen)
        if (effectiveLen < ihlBytes + 20) return null

        val protocol = rawPacket[9].toInt() and 0xFF
        if (protocol != IPV4_PROTO_TCP) return null

        val tcpFlags = rawPacket[ihlBytes + 13].toInt() and 0xFF
        // Never reply to an incoming RST to avoid loops
        if ((tcpFlags and 0x04) != 0) return null

        val srcIp = rawPacket.copyOfRange(12, 16)
        val dstIp = rawPacket.copyOfRange(16, 20)
        val srcPort = ((rawPacket[ihlBytes].toInt() and 0xFF) shl 8) or (rawPacket[ihlBytes + 1].toInt() and 0xFF)
        val dstPort = ((rawPacket[ihlBytes + 2].toInt() and 0xFF) shl 8) or (rawPacket[ihlBytes + 3].toInt() and 0xFF)

        val incomingSeq = ((rawPacket[ihlBytes + 4].toLong() and 0xFFL) shl 24) or
            ((rawPacket[ihlBytes + 5].toLong() and 0xFFL) shl 16) or
            ((rawPacket[ihlBytes + 6].toLong() and 0xFFL) shl 8) or
            (rawPacket[ihlBytes + 7].toLong() and 0xFFL)
        val incomingAck = ((rawPacket[ihlBytes + 8].toLong() and 0xFFL) shl 24) or
            ((rawPacket[ihlBytes + 9].toLong() and 0xFFL) shl 16) or
            ((rawPacket[ihlBytes + 10].toLong() and 0xFFL) shl 8) or
            (rawPacket[ihlBytes + 11].toLong() and 0xFFL)

        val hasAck = (tcpFlags and 0x10) != 0
        val hasSyn = (tcpFlags and 0x02) != 0
        val outSeq = if (hasAck) incomingAck else 0L
        val outAck = if (hasAck) 0L else ((incomingSeq + if (hasSyn) 1L else 0L) and 0xFFFFFFFFL)
        val outFlags = if (hasAck) 0x04 else 0x14 // RST or RST+ACK

        val packet = ByteArray(40)
        // IPv4 header
        packet[0] = 0x45.toByte()
        packet[2] = 0x00.toByte()
        packet[3] = 40.toByte()
        packet[6] = 0x40.toByte()
        packet[8] = 64.toByte()
        packet[9] = IPV4_PROTO_TCP.toByte()
        System.arraycopy(dstIp, 0, packet, 12, 4)
        System.arraycopy(srcIp, 0, packet, 16, 4)
        val ipChecksum = computeIpv4Checksum(packet, 0, 20)
        packet[10] = ((ipChecksum ushr 8) and 0xFF).toByte()
        packet[11] = (ipChecksum and 0xFF).toByte()

        // TCP header (20 bytes at offset 20)
        packet[20] = ((dstPort ushr 8) and 0xFF).toByte()
        packet[21] = (dstPort and 0xFF).toByte()
        packet[22] = ((srcPort ushr 8) and 0xFF).toByte()
        packet[23] = (srcPort and 0xFF).toByte()

        packet[24] = ((outSeq ushr 24) and 0xFF).toByte()
        packet[25] = ((outSeq ushr 16) and 0xFF).toByte()
        packet[26] = ((outSeq ushr 8) and 0xFF).toByte()
        packet[27] = (outSeq and 0xFF).toByte()

        packet[28] = ((outAck ushr 24) and 0xFF).toByte()
        packet[29] = ((outAck ushr 16) and 0xFF).toByte()
        packet[30] = ((outAck ushr 8) and 0xFF).toByte()
        packet[31] = (outAck and 0xFF).toByte()

        packet[32] = 0x50.toByte() // Data offset = 5 (20 bytes)
        packet[33] = outFlags.toByte()

        // Compute TCP checksum (pseudo-header + 20 bytes TCP)
        var sum = 0L
        for (i in 0 until 4 step 2) {
            sum += ((dstIp[i].toInt() and 0xFF) shl 8) or (dstIp[i + 1].toInt() and 0xFF)
            sum += ((srcIp[i].toInt() and 0xFF) shl 8) or (srcIp[i + 1].toInt() and 0xFF)
        }
        sum += IPV4_PROTO_TCP.toLong()
        sum += 20L
        var idx = 20
        while (idx < 40) {
            if (idx != 36) {
                sum += ((packet[idx].toInt() and 0xFF) shl 8) or (packet[idx + 1].toInt() and 0xFF)
            }
            idx += 2
        }
        while ((sum ushr 16) != 0L) {
            sum = (sum and 0xFFFFL) + (sum ushr 16)
        }
        val tcpChecksum = (sum.inv() and 0xFFFFL).toInt()
        packet[36] = ((tcpChecksum ushr 8) and 0xFF).toByte()
        packet[37] = (tcpChecksum and 0xFF).toByte()
        return packet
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

        if (blockOnlineAndPrepaidBanks && DomainListRegistry.isBlockedBank20kHost(cleanDomain)) {
            return true
        }

        if (WebBlockFilter.isAllowlistedAiResumeHost(cleanDomain)) {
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

    /**
     * Parses a real upstream RFC 1035 DNS response wire packet and returns the minimum TTL
     * across answer resource records, clamped to [15, 300] seconds (0 if not cacheable).
     */
    fun extractMinDnsTtlSeconds(dnsResponse: ByteArray): Int {
        if (dnsResponse.size < 12) return 0
        val flags = ((dnsResponse[2].toInt() and 0xFF) shl 8) or (dnsResponse[3].toInt() and 0xFF)
        val isResponse = (flags and 0x8000) != 0
        val rcode = flags and 0x000F
        if (!isResponse || rcode != 0) return 0

        val qdCount = ((dnsResponse[4].toInt() and 0xFF) shl 8) or (dnsResponse[5].toInt() and 0xFF)
        val anCount = ((dnsResponse[6].toInt() and 0xFF) shl 8) or (dnsResponse[7].toInt() and 0xFF)
        if (anCount <= 0) return 0

        var offset = 12
        repeat(qdCount) {
            offset = skipDnsName(dnsResponse, offset) ?: return 0
            if (offset + 4 > dnsResponse.size) return 0
            offset += 4
        }

        var minTtl = Int.MAX_VALUE
        repeat(anCount) {
            offset = skipDnsName(dnsResponse, offset) ?: return 0
            if (offset + 10 > dnsResponse.size) return 0
            val ttl = ((dnsResponse[offset + 4].toInt() and 0xFF) shl 24) or
                ((dnsResponse[offset + 5].toInt() and 0xFF) shl 16) or
                ((dnsResponse[offset + 6].toInt() and 0xFF) shl 8) or
                (dnsResponse[offset + 7].toInt() and 0xFF)
            val rdLength = ((dnsResponse[offset + 8].toInt() and 0xFF) shl 8) or
                (dnsResponse[offset + 9].toInt() and 0xFF)
            offset += 10 + rdLength
            if (offset > dnsResponse.size) return 0
            if (ttl > 0 && ttl < minTtl) {
                minTtl = ttl
            }
        }

        return if (minTtl == Int.MAX_VALUE || minTtl <= 0) 0 else minTtl.coerceIn(15, 300)
    }

    /**
     * Clones a cached real DNS wire response and updates only its 2-byte Transaction ID
     * to match the new incoming client query.
     */
    fun rewriteDnsTransactionId(cachedResponse: ByteArray, transactionId: Int): ByteArray {
        val copy = cachedResponse.copyOf()
        if (copy.size >= 2) {
            copy[0] = ((transactionId ushr 8) and 0xFF).toByte()
            copy[1] = (transactionId and 0xFF).toByte()
        }
        return copy
    }

    private fun skipDnsName(packet: ByteArray, startOffset: Int): Int? {
        var offset = startOffset
        var steps = 0
        while (offset < packet.size && steps < 128) {
            steps++
            val len = packet[offset].toInt() and 0xFF
            if (len == 0) return offset + 1
            if ((len and 0xC0) == 0xC0) {
                return if (offset + 2 <= packet.size) offset + 2 else null
            }
            if (len > 63 || offset + 1 + len > packet.size) return null
            offset += 1 + len
        }
        return null
    }
}

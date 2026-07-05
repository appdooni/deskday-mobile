package com.appdoon.deskday.core

object NetworkParsing {

    /** Lowercases and zero-pads a MAC address: "A:B:1C:D:5E:F" → "0a:0b:1c:0d:5e:0f". */
    fun normalizeMAC(mac: String): String =
        mac.trim().lowercase().split(":", "-").joinToString(":") { part ->
            part.padStart(2, '0')
        }

    /**
     * Derives the CIDR network from a local IPv4 address and prefix length,
     * e.g. ("192.168.1.57", 24) → "192.168.1.0/24". Returns null for
     * malformed input.
     */
    fun subnetCIDR(localIP: String, prefixLength: Int): String? {
        if (prefixLength < 0 || prefixLength > 32) return null
        val parts = localIP.split(".")
        if (parts.size != 4) return null
        val octets = parts.map { it.toIntOrNull() ?: return null }
        if (octets.any { it < 0 || it > 255 }) return null
        val address = octets.fold(0L) { acc, o -> (acc shl 8) or o.toLong() }
        val mask = if (prefixLength == 0) 0L else (0xFFFFFFFFL shl (32 - prefixLength)) and 0xFFFFFFFFL
        val network = address and mask
        val netOctets = (3 downTo 0).map { shift -> (network shr (shift * 8)) and 0xFF }
        return netOctets.joinToString(".") + "/$prefixLength"
    }
}

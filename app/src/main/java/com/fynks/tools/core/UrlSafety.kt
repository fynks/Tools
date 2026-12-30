package com.fynks.tools.core

import java.net.Inet4Address
import java.net.Inet6Address
import java.net.InetAddress
import java.net.URI
import java.util.Collections
import java.util.concurrent.ConcurrentHashMap

/**
 * Guards automatic fetches against private-network targets.
 *
 * Links and Markdown URLs are user-chosen, but a saved/shared URL can point
 * at (or redirect to) a loopback, LAN or link-local address, a router
 * admin page, a home server, cloud metadata. Fetches the app starts on its
 * own (page metadata, shared-link Markdown) check every hop with this
 * object and refuse non-public addresses. Browsing is unaffected: tapping a
 * link still opens the browser.
 */
object UrlSafety {

    /**
     * Hosts already resolved to public addresses this session. The check
     * runs a DNS lookup, and callers hit it per fetch and per document
     * image — often for the same host many times over. Only public
     * verdicts are cached: a private or unresolvable verdict is always
     * re-checked, so a transient failure or a host that later becomes
     * public is never stuck. App-started fetches still get the
     * authoritative per-connect verdict from SafeDns; this cache only
     * spares repeat lookups (and is the image gate's repeat-hit path).
     */
    private val publicHosts: MutableSet<String> =
        Collections.newSetFromMap(ConcurrentHashMap<String, Boolean>())

    /** True when [rawUrl] is http/https and its host is a public address. */
    fun isSafeHttpUrl(rawUrl: String): Boolean {
        val uri = try {
            URI(rawUrl.trim())
        } catch (_: Exception) {
            return false
        }
        val scheme = uri.scheme?.lowercase()
        if (scheme != "http" && scheme != "https") return false
        val host = uri.host ?: return false
        return !isPrivateHost(host)
    }

    /** True for localhost, *.local, and hosts resolving to non-public addresses. */
    fun isPrivateHost(host: String): Boolean {
        val normalized = host.trim().trim('[', ']').lowercase()
        if (normalized == "localhost" || normalized.endsWith(".local")) return true
        if (normalized in publicHosts) return false
        val addresses = try {
            InetAddress.getAllByName(normalized)
        } catch (_: Exception) {
            // Unresolvable here means the fetch cannot proceed anyway;
            // fail closed rather than handing it to the HTTP stack.
            return true
        }
        val unknown = addresses.any { !isPublicAddress(it) }
        if (!unknown && addresses.isNotEmpty()) publicHosts.add(normalized)
        return unknown
    }

    /** True when [address] is a globally routable unicast address. */
    fun isPublicAddress(address: InetAddress): Boolean {
        if (address.isLoopbackAddress || address.isAnyLocalAddress ||
            address.isLinkLocalAddress || address.isMulticastAddress ||
            address.isSiteLocalAddress
        ) {
            return false
        }
        if (address is Inet4Address) {
            val bytes = address.address
            val first = bytes[0].toInt() and 0xFF
            val second = bytes[1].toInt() and 0xFF
            // 0.0.0.0/8 ("this network") and 100.64.0.0/10 (CGNAT/shared space).
            if (first == 0) return false
            if (first == 100 && second in 64..127) return false
            return true
        }
        if (address is Inet6Address) {
            val bytes = address.address
            // IPv4-mapped form (::ffff:a.b.c.d): judge the embedded IPv4.
            val mapped = bytes[10] == 0xFF.toByte() && bytes[11] == 0xFF.toByte() &&
                bytes.sliceArray(0..9).all { it == 0.toByte() }
            if (mapped) return isPublicAddress(InetAddress.getByAddress(bytes.sliceArray(12..15)))
            // Unique-local (fc00::/7) is site-local in intent even on JVMs
            // whose isSiteLocalAddress only covers the deprecated fec0::/10.
            if (bytes[0].toInt() and 0xFE == 0xFC) return false
            // Documentation range 2001:db8::/32 is not a public destination.
            if (bytes[0].toInt() == 0x20 && bytes[1].toInt() == 0x01 &&
                bytes[2].toInt() == 0x0D && bytes[3].toInt() == 0xB8
            ) {
                return false
            }
        }
        return true
    }
}

package io.github.wilsonnet.droidsentenceminer.remote

import java.net.Inet4Address
import java.net.NetworkInterface

/** This device's address on the local network, for the computer to connect to. */
object RemoteAddress {
    private val PREFERRED = listOf("wlan", "eth", "ap", "swlan")

    /** The Wi-Fi (or wired) IPv4 address, null when offline. */
    fun local(): String? {
        val interfaces = runCatching { NetworkInterface.getNetworkInterfaces().toList() }.getOrDefault(emptyList())
        val candidates =
            interfaces
                .filter { runCatching { it.isUp && !it.isLoopback }.getOrDefault(false) }
                .flatMap { nic ->
                    nic.inetAddresses
                        .asSequence()
                        .filterIsInstance<Inet4Address>()
                        .filter { it.isSiteLocalAddress }
                        .map { nic.name to it }
                }
        val best = candidates.minByOrNull { (name, _) -> rank(name) }
        return best?.run { second.hostAddress }
    }

    // Wi-Fi and Ethernet first: a phone's mobile data also has a private address, useless here.
    internal fun rank(name: String): Int {
        val index = PREFERRED.indexOfFirst { name.startsWith(it) }
        return if (index < 0) PREFERRED.size else index
    }
}

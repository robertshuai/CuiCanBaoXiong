package io.github.robertshuai.gemguild

import java.net.Inet4Address
import java.net.NetworkInterface

data class IpCandidate(
    val address: String,
    val interfaceName: String
)

object NetworkInterfacesHelper {
    fun listLocalIpv4Candidates(): List<IpCandidate> {
        val result = mutableListOf<IpCandidate>()
        val interfaces = runCatching { NetworkInterface.getNetworkInterfaces() }.getOrNull()
            ?: return emptyList()
        while (interfaces.hasMoreElements()) {
            val iface = interfaces.nextElement()
            if (!iface.isUp || iface.isLoopback) continue
            val addrs = iface.inetAddresses
            while (addrs.hasMoreElements()) {
                val addr = addrs.nextElement()
                if (addr is Inet4Address && !addr.isLoopbackAddress) {
                    val hostAddr = addr.hostAddress ?: continue
                    result.add(IpCandidate(address = hostAddr, interfaceName = iface.name))
                }
            }
        }
        return result.sortedWith(
            compareByDescending<IpCandidate> {
                it.interfaceName.startsWith("wlan") || it.interfaceName.startsWith("ap")
            }.thenBy { it.interfaceName }
        )
    }
}

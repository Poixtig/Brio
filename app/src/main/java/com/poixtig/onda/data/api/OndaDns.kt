package com.poixtig.onda.data.api

import com.poixtig.onda.data.prefs.DnsMode
import okhttp3.Dns
import java.net.Inet4Address
import java.net.Inet6Address
import java.net.InetAddress

class OndaDns(private val modeProvider: () -> DnsMode) : Dns {
    override fun lookup(hostname: String): List<InetAddress> {
        val all = Dns.SYSTEM.lookup(hostname)
        val v4 = all.filterIsInstance<Inet4Address>()
        val v6 = all.filterIsInstance<Inet6Address>()
        return when (modeProvider()) {
            DnsMode.IPV4_FIRST -> (v4 + v6).ifEmpty { all }
            DnsMode.IPV4_ONLY -> v4.ifEmpty { all }
            DnsMode.IPV6_FIRST -> (v6 + v4).ifEmpty { all }
            DnsMode.SYSTEM -> all
        }
    }
}

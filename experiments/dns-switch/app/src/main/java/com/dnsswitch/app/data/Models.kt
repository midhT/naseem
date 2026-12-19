package com.dnsswitch.app.data

import org.json.JSONArray
import org.json.JSONObject

enum class DnsProtocol { UDP, TCP, DOH, DOT }

data class DnsServer(
    val name: String,
    val protocol: DnsProtocol,
    val address: String,
    val port: Int,
    val bootstrapIp: String = ""
)

data class DnsProfile(
    val id: String,
    val name: String,
    val servers: List<DnsServer>
) {
    fun encode(): JSONObject = JSONObject().put("id", id).put("name", name).put("servers",
        JSONArray().also { a -> servers.forEach { s ->
            a.put(JSONObject().put("name",s.name).put("protocol",s.protocol.name)
                .put("address",s.address).put("port",s.port).put("bootstrapIp",s.bootstrapIp))
        }})
    companion object {
        fun decode(o: JSONObject): DnsProfile {
            val a=o.getJSONArray("servers")
            val servers=(0 until a.length()).map { i ->
                val s=a.getJSONObject(i)
                DnsServer(s.getString("name"),DnsProtocol.valueOf(s.getString("protocol")),
                    s.getString("address"),s.getInt("port"),s.optString("bootstrapIp"))
            }
            return DnsProfile(o.getString("id"),o.getString("name"),servers)
        }
        val defaults = listOf(
            DnsProfile("cloudflare","Cloudflare",listOf(
                DnsServer("Cloudflare DoH",DnsProtocol.DOH,"https://cloudflare-dns.com/dns-query",443,"1.1.1.1"),
                DnsServer("Cloudflare DoT",DnsProtocol.DOT,"1dot1dot1dot1.cloudflare-dns.com",853,"1.1.1.1"))),
            DnsProfile("google","Google",listOf(
                DnsServer("Google DoH",DnsProtocol.DOH,"https://dns.google/dns-query",443,"8.8.8.8"),
                DnsServer("Google UDP",DnsProtocol.UDP,"8.8.8.8",53))),
            DnsProfile("quad9","Quad9",listOf(
                DnsServer("Quad9 DoH",DnsProtocol.DOH,"https://dns.quad9.net/dns-query",443,"9.9.9.9"),
                DnsServer("Quad9 UDP",DnsProtocol.UDP,"9.9.9.9",53)))
        )
    }
}

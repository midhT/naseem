package com.dnsswitch.app.data

import android.content.Context
import org.json.JSONArray
import java.util.UUID

class ProfileStore(context: Context) {
    private val prefs=context.getSharedPreferences("dns_profiles",Context.MODE_PRIVATE)
    fun all(): List<DnsProfile> {
        val raw=prefs.getString("profiles",null) ?: return DnsProfile.defaults
        return runCatching {
            val a=JSONArray(raw); (0 until a.length()).map { DnsProfile.decode(a.getJSONObject(it)) }
        }.getOrDefault(DnsProfile.defaults)
    }
    fun selected(): String = prefs.getString("selected","cloudflare") ?: "cloudflare"
    fun save(profiles: List<DnsProfile>, selected: String) {
        prefs.edit().putString("profiles",JSONArray().also { a -> profiles.forEach { a.put(it.encode()) } }.toString())
            .putString("selected",selected).apply()
    }
    fun add(name:String, protocol:DnsProtocol, endpoint:String, port:Int, bootstrap:String): List<DnsProfile> {
        val next=all()+DnsProfile(UUID.randomUUID().toString(),name,
            listOf(DnsServer(name,protocol,endpoint,port,bootstrap)))
        save(next,selected()); return next
    }
}

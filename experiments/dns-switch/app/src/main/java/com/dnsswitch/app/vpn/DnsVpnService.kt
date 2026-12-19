package com.dnsswitch.app.vpn

import android.app.*
import android.content.Intent
import android.net.VpnService
import android.os.Build
import android.os.ParcelFileDescriptor
import com.dnsswitch.app.data.ProfileStore
import com.dnsswitch.app.dns.DnsUpstream
import com.dnsswitch.app.dns.UdpPacket
import kotlinx.coroutines.*
import java.io.FileInputStream
import java.io.FileOutputStream
import java.util.concurrent.atomic.AtomicBoolean

class DnsVpnService:VpnService() {
    private val scope=CoroutineScope(SupervisorJob()+Dispatchers.IO)
    private val active=AtomicBoolean(false)
    private var tun:ParcelFileDescriptor?=null
    private var job:Job?=null
    @Volatile private var profileId="cloudflare"
    override fun onStartCommand(intent:Intent?,flags:Int,startId:Int):Int {
        if(intent?.action==STOP) { stopTunnel();stopSelf();return START_NOT_STICKY }
        profileId=intent?.getStringExtra(PROFILE) ?: ProfileStore(this).selected()
        channel()
        startForeground(72,Notification.Builder(this,CHANNEL).setSmallIcon(android.R.drawable.stat_sys_warning)
            .setContentTitle("DNS Switch").setContentText("DNS-only connection active").setOngoing(true).build())
        if(!active.get()) startTunnel()
        return START_STICKY
    }
    private fun startTunnel() {
        val fd=Builder().setSession("DNS Switch").setMtu(1500)
            .addAddress("10.77.0.2",32).addDnsServer("10.77.0.1").addRoute("10.77.0.1",32)
            .addAddress("fd77:77::2",128).addDnsServer("fd77:77::1").addRoute("fd77:77::1",128)
            .establish() ?: run { stopSelf();return }
        tun=fd;active.set(true)
        job=scope.launch {
            val input=FileInputStream(fd.fileDescriptor);val output=FileOutputStream(fd.fileDescriptor)
            val store=ProfileStore(this@DnsVpnService)
            val upstream=DnsUpstream { socket -> protect(socket) }
            val buffer=ByteArray(32767)
            try {
                while(isActive && active.get()) {
                    val count=input.read(buffer);if(count<=0) continue
                    val req=UdpPacket.parse(buffer.copyOf(count)) ?: continue
                    if(req.dns.size<12) continue
                    val profile=store.all().firstOrNull { it.id==profileId } ?: store.all().first()
                    val answer=runCatching { upstream.resolve(req.dns,profile.servers) }.getOrNull() ?: continue
                    output.write(UdpPacket.response(req,answer))
                }
            } catch (_:Exception) { }
            finally { active.set(false) }
        }
    }
    private fun stopTunnel() { active.set(false);job?.cancel();job=null;tun?.close();tun=null;stopForeground(STOP_FOREGROUND_REMOVE) }
    private fun channel() {
        if(Build.VERSION.SDK_INT>=26) getSystemService(NotificationManager::class.java)
            .createNotificationChannel(NotificationChannel(CHANNEL,"DNS Switch",NotificationManager.IMPORTANCE_LOW))
    }
    override fun onDestroy(){stopTunnel();scope.cancel();super.onDestroy()}
    companion object {
        const val START="com.dnsswitch.app.START";const val STOP="com.dnsswitch.app.STOP";const val PROFILE="profile_id"
        private const val CHANNEL="dns_switch"
    }
}

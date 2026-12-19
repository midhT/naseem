package com.dnsswitch.app.dns

import com.dnsswitch.app.data.DnsServer
import com.dnsswitch.app.data.DnsProtocol
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.DataInputStream
import java.io.DataOutputStream
import java.net.*
import java.util.concurrent.TimeUnit
import javax.net.ssl.SSLSocketFactory

class DnsUpstream(private val protect: (Socket)->Boolean) {
    fun resolve(query:ByteArray, servers:List<DnsServer>):ByteArray {
        var last:Exception?=null
        for (server in servers) {
            try {
                val response=when(server.protocol) {
                    DnsProtocol.UDP -> udp(query,server)
                    DnsProtocol.TCP -> tcp(query,server)
                    DnsProtocol.DOT -> dot(query,server)
                    DnsProtocol.DOH -> doh(query,server)
                }
                if(response.size>=12) return response
            } catch(e:Exception) { last=e }
        }
        throw last ?: IllegalStateException("No DNS upstream configured")
    }
    private fun udp(data:ByteArray,s:DnsServer):ByteArray {
        DatagramSocket().use { socket ->
            socket.soTimeout=7000
            val target=InetAddress.getByName(s.address)
            socket.send(DatagramPacket(data,data.size,target,s.port))
            val buf=ByteArray(65535); val packet=DatagramPacket(buf,buf.size)
            socket.receive(packet)
            return packet.data.copyOf(packet.length)
        }
    }
    private fun tcp(data:ByteArray,s:DnsServer):ByteArray = Socket().use { socket ->
        check(protect(socket)); socket.connect(InetSocketAddress(s.address,s.port),7000); socket.soTimeout=9000
        val out=DataOutputStream(socket.getOutputStream()); out.writeShort(data.size);out.write(data);out.flush()
        val input=DataInputStream(socket.getInputStream()); val n=input.readUnsignedShort()
        require(n>=12); ByteArray(n).also { input.readFully(it) }
    }
    private fun dot(data:ByteArray,s:DnsServer):ByteArray {
        val raw=SSLSocketFactory.getDefault().createSocket()
        check(protect(raw))
        return raw.use { socket ->
            socket.connect(InetSocketAddress(s.bootstrapIp.ifBlank { s.address },s.port),7000)
            socket.soTimeout=9000
            val ssl=socket as javax.net.ssl.SSLSocket
            ssl.sslParameters=ssl.sslParameters.apply {
                serverNames=listOf(javax.net.ssl.SNIHostName(s.address))
            }
            ssl.startHandshake()
            val out=DataOutputStream(ssl.getOutputStream());out.writeShort(data.size);out.write(data);out.flush()
            val input=DataInputStream(ssl.getInputStream());val n=input.readUnsignedShort()
            require(n>=12);ByteArray(n).also { input.readFully(it) }
        }
    }
    private fun doh(data:ByteArray,s:DnsServer):ByteArray {
        val url=URL(s.address)
        val bootstrap=s.bootstrapIp
        val client=OkHttpClient.Builder()
            .dns(object : okhttp3.Dns {
                override fun lookup(hostname: String): List<InetAddress> {
                    if (hostname.equals(url.host, ignoreCase = true) && bootstrap.isNotBlank()) {
                        return listOf(InetAddress.getByName(bootstrap))
                    }
                    throw UnknownHostException("No bootstrap configured for $hostname")
                }
            })
            .connectTimeout(7,TimeUnit.SECONDS).readTimeout(9,TimeUnit.SECONDS).build()
        val req=Request.Builder().url(s.address).header("Accept","application/dns-message")
            .post(data.toRequestBody("application/dns-message".toMediaType())).build()
        client.newCall(req).execute().use { response ->
            check(response.isSuccessful) { "DoH HTTP ${response.code}" }
            return response.body?.bytes() ?: error("Empty DoH response")
        }
    }
}

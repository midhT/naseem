package com.dnsswitch.app.dns

data class DnsUdpRequest(
    val ipv6:Boolean,val src:ByteArray,val dst:ByteArray,val srcPort:Int,
    val dstPort:Int,val dns:ByteArray,val ipId:Int,val ttl:Int
)
object UdpPacket {
    private fun u(b:ByteArray,i:Int)=b[i].toInt() and 255
    private fun n(b:ByteArray,i:Int)=(u(b,i) shl 8) or u(b,i+1)
    fun parse(b:ByteArray):DnsUdpRequest? {
        if(b.isEmpty()) return null
        return when(u(b,0) ushr 4) {
            4 -> {
                if(b.size<28 || u(b,9)!=17) return null
                val h=(u(b,0) and 15)*4
                if(h<20 || b.size<h+8 || n(b,h+2)!=53) return null
                val frag=n(b,6); if((frag and 0x3fff)!=0) return null
                val len=n(b,h+4); if(len<8 || b.size<h+len) return null
                DnsUdpRequest(false,b.copyOfRange(12,16),b.copyOfRange(16,20),n(b,h),53,b.copyOfRange(h+8,h+len),n(b,4),u(b,8))
            }
            6 -> {
                if(b.size<48 || u(b,6)!=17 || n(b,42)!=53) return null
                val len=n(b,44);if(len<8 || b.size<40+len) return null
                DnsUdpRequest(true,b.copyOfRange(8,24),b.copyOfRange(24,40),n(b,40),53,b.copyOfRange(48,40+len),0,u(b,7))
            }
            else -> null
        }
    }
    fun response(q:DnsUdpRequest,dns:ByteArray):ByteArray {
        val ul=8+dns.size; val v6=q.ipv6; val total=(if(v6)40 else 20)+ul
        val b=ByteArray(total)
        fun put(i:Int,v:Int){b[i]=(v ushr 8).toByte();b[i+1]=v.toByte()}
        if(!v6) {
            b[0]=0x45;put(2,total);put(4,q.ipId);b[8]=(q.ttl-1).coerceAtLeast(1).toByte();b[9]=17
            q.dst.copyInto(b,12);q.src.copyInto(b,16);put(10,checksum(b,0,20))
            put(20,53);put(22,q.srcPort);put(24,ul);dns.copyInto(b,28)
            put(26,checksumPseudo4(b,20,ul))
        } else {
            b[0]=0x60;put(4,ul);b[6]=17;b[7]=(q.ttl-1).coerceAtLeast(1).toByte()
            q.dst.copyInto(b,8);q.src.copyInto(b,24);put(40,53);put(42,q.srcPort);put(44,ul);dns.copyInto(b,48)
            put(46,checksumPseudo6(b,40,ul))
        }
        return b
    }
    private fun sum(b:ByteArray,start:Int,len:Int):Long {
        var s=0L;var i=start
        while(i+1<start+len){s+=n(b,i);i+=2}
        if(i<start+len)s+=u(b,i) shl 8
        return s
    }
    private fun fold(v:Long):Int { var s=v;while(s ushr 16!=0L)s=(s and 65535)+(s ushr 16);return s.inv().toInt() and 65535 }
    private fun checksum(b:ByteArray,o:Int,l:Int)=fold(sum(b,o,l))
    private fun checksumPseudo4(b:ByteArray,o:Int,l:Int):Int=fold(sum(b,12,8)+17+l+sum(b,o,l))
    private fun checksumPseudo6(b:ByteArray,o:Int,l:Int):Int=fold(sum(b,8,32)+l+17+sum(b,o,l))
}

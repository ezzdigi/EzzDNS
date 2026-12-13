package com.dnschecker

import android.content.Intent
import android.net.VpnService
import android.os.ParcelFileDescriptor
import java.io.FileInputStream
import java.io.FileOutputStream
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.util.concurrent.Executors

// VPN محلی که فقط ترافیک DNS را می‌گیرد و به DNS انتخابی می‌فرستد؛ بقیه‌ی اینترنت عادی می‌ماند
class DnsVpnService : VpnService() {
    private var tun: ParcelFileDescriptor? = null
    @Volatile private var run = false
    private val pool = Executors.newCachedThreadPool()

    override fun onStartCommand(i: Intent?, f: Int, id: Int): Int {
        if (i?.action == "stop") { halt(); stopSelf(); return START_NOT_STICKY }
        val dns = i?.getStringExtra("dns") ?: return START_NOT_STICKY
        halt()
        val t = Builder().setSession("EzzDNS").addAddress("10.0.0.2", 24)
            .addDnsServer("10.0.0.1").addRoute("10.0.0.1", 32).establish() ?: return START_NOT_STICKY
        tun = t; run = true
        Thread { loop(t, dns) }.start()
        return START_NOT_STICKY
    }

    private fun halt() { run = false; try { tun?.close() } catch (e: Exception) {}; tun = null }
    override fun onDestroy() { halt(); super.onDestroy() }
    override fun onRevoke() { halt(); super.onRevoke() }

    private fun loop(t: ParcelFileDescriptor, dns: String) {
        val inp = FileInputStream(t.fileDescriptor)
        val outp = FileOutputStream(t.fileDescriptor)
        val buf = ByteArray(32767)
        try {
            while (run) {
                val n = inp.read(buf)
                if (n < 28 || (buf[0].toInt() shr 4) != 4 || buf[9].toInt() != 17) continue
                val ihl = (buf[0].toInt() and 15) * 4
                val dport = ((buf[ihl + 2].toInt() and 255) shl 8) or (buf[ihl + 3].toInt() and 255)
                if (dport != 53) continue
                val pkt = buf.copyOf(n)
                pool.execute { forward(pkt, ihl, dns, outp) }
            }
        } catch (e: Exception) {}
    }

    private fun forward(p: ByteArray, ihl: Int, dns: String, o: FileOutputStream) {
        try {
            val len = ((p[2].toInt() and 255) shl 8) or (p[3].toInt() and 255)
            val q = p.copyOfRange(ihl + 8, minOf(len, p.size))
            DatagramSocket().use { s ->
                protect(s); s.soTimeout = 4000
                s.send(DatagramPacket(q, q.size, InetAddress.getByName(dns), 53))
                val rb = ByteArray(4096); val r = DatagramPacket(rb, rb.size); s.receive(r)
                val total = 28 + r.length
                val h = ByteArray(total)
                h[0] = 0x45; h[2] = (total shr 8).toByte(); h[3] = total.toByte(); h[6] = 0x40; h[8] = 64; h[9] = 17
                h[12] = 10; h[15] = 1
                System.arraycopy(p, 12, h, 16, 4)
                h[21] = 53; h[22] = p[ihl]; h[23] = p[ihl + 1]
                val ul = 8 + r.length; h[24] = (ul shr 8).toByte(); h[25] = ul.toByte()
                System.arraycopy(rb, 0, h, 28, r.length)
                var sum = 0
                for (k in 0 until 20 step 2) sum += ((h[k].toInt() and 255) shl 8) or (h[k + 1].toInt() and 255)
                while ((sum shr 16) != 0) sum = (sum and 0xFFFF) + (sum shr 16)
                val c = sum.inv() and 0xFFFF; h[10] = (c shr 8).toByte(); h[11] = c.toByte()
                synchronized(o) { o.write(h) }
            }
        } catch (e: Exception) {}
    }
}

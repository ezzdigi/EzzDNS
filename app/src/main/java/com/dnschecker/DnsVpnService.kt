package com.dnschecker

import android.content.Intent
import android.net.VpnService
import android.os.ParcelFileDescriptor
import android.system.ErrnoException
import android.system.Os
import android.system.OsConstants
import android.system.StructPollfd
import java.io.FileDescriptor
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
    private var wakeW: FileDescriptor? = null   // سر نوشتن لوله‌ی بیدارباش (برای قطع اتصال)
    private val pool = Executors.newCachedThreadPool()

    override fun onStartCommand(i: Intent?, f: Int, id: Int): Int {
        if (i?.action == "stop") { halt(); stopSelf(); return START_NOT_STICKY }
        val dns = i?.getStringExtra("dns") ?: return START_NOT_STICKY
        halt()
        val t = Builder().setSession("EzzDNS").addAddress("10.0.0.2", 24)
            .addDnsServer("10.0.0.1").addRoute("10.0.0.1", 32).establish() ?: return START_NOT_STICKY
        val pipe = Os.pipe()   // [0] = خواندن، [1] = نوشتن
        tun = t; run = true; wakeW = pipe[1]
        Thread { loop(t, dns, pipe[0]) }.start()
        return START_NOT_STICKY
    }

    private fun halt() {
        run = false
        // حلقه تا قطع اتصال کاملاً خواب است؛ با یک بایت در لوله بیدارش می‌کنیم تا همان لحظه تمام شود
        val w = wakeW; wakeW = null
        if (w != null) {
            try { Os.write(w, ByteArray(1), 0, 1) } catch (e: Exception) {}
            try { Os.close(w) } catch (e: Exception) {}
        }
        try { tun?.close() } catch (e: Exception) {}
        tun = null
    }
    override fun onDestroy() { halt(); super.onDestroy() }
    override fun onRevoke() { halt(); super.onRevoke() }

    private fun loop(t: ParcelFileDescriptor, dns: String, wakeR: FileDescriptor) {
        val inp = FileInputStream(t.fileDescriptor)
        val outp = FileOutputStream(t.fileDescriptor)
        val buf = ByteArray(32767)
        // قبلاً حلقه بدون هیچ انتظاری مدام read می‌زد (مصرف ۱۰۰٪ یک هسته‌ی CPU = داغ شدن گوشی).
        // حالا با poll و بدون مهلت می‌خوابد: فقط وقتی بیدار می‌شود که یا بسته‌ی DNS برسد یا قطع اتصال را بزنی.
        val pfd = StructPollfd()
        pfd.fd = t.fileDescriptor
        pfd.events = OsConstants.POLLIN.toShort()
        val wfd = StructPollfd()
        wfd.fd = wakeR
        wfd.events = OsConstants.POLLIN.toShort()
        val fds = arrayOf(pfd, wfd)
        val bad = OsConstants.POLLERR or OsConstants.POLLHUP or OsConstants.POLLNVAL
        try {
            while (run) {
                pfd.revents = 0
                wfd.revents = 0
                val ready = try { Os.poll(fds, -1) } catch (e: ErrnoException) { if (e.errno == OsConstants.EINTR) 0 else throw e }
                if (ready <= 0) continue
                if (wfd.revents.toInt() != 0) break
                if ((pfd.revents.toInt() and bad) != 0) break
                val n = inp.read(buf)
                if (n < 0) break
                if (n == 0) { try { Thread.sleep(5) } catch (e: Exception) {}; continue }
                if (n < 28 || (buf[0].toInt() shr 4) != 4 || buf[9].toInt() != 17) continue
                val ihl = (buf[0].toInt() and 15) * 4
                val dport = ((buf[ihl + 2].toInt() and 255) shl 8) or (buf[ihl + 3].toInt() and 255)
                if (dport != 53) continue
                val pkt = buf.copyOf(n)
                pool.execute { forward(pkt, ihl, dns, outp) }
            }
        } catch (e: Exception) {
        } finally {
            try { Os.close(wakeR) } catch (e: Exception) {}
        }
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

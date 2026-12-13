package com.dnschecker

import android.app.Activity
import android.content.*
import android.net.Uri
import android.net.VpnService
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.*
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.text.InputType
import java.io.ByteArrayOutputStream
import java.net.*
import java.util.concurrent.*
import java.util.concurrent.atomic.AtomicInteger
import kotlin.random.Random

class MainActivity : Activity() {
    private lateinit var box: EditText
    private lateinit var status: TextView
    private lateinit var out: LinearLayout
    private lateinit var conn: EditText
    private var pending = ""
    private lateinit var bar: ProgressBar
    private lateinit var v4: CheckBox
    private lateinit var v6: CheckBox
    private lateinit var dom: EditText
    private lateinit var speedStatus: TextView
    private lateinit var speedButton: Button
    private lateinit var homePanel: LinearLayout
    private lateinit var listPanel: LinearLayout
    private lateinit var domainInput: EditText
    private lateinit var tmo: Spinner
    private lateinit var thr: Spinner
    private lateinit var cty: Spinner
    private val countries = linkedMapOf(
        "ایران" to "ir", "ترکیه" to "tr", "آلمان" to "de", "هلند" to "nl", "آمریکا" to "us",
        "انگلستان" to "gb", "فرانسه" to "fr", "لهستان" to "pl", "بلغارستان" to "bg", "رومانی" to "ro",
        "سوئد" to "se", "فنلاند" to "fi", "اسپانیا" to "es", "ایتالیا" to "it", "کانادا" to "ca",
        "ژاپن" to "jp", "سنگاپور" to "sg", "هند" to "in", "استرالیا" to "au", "سوئیس" to "ch",
        "بلژیک" to "be", "اتریش" to "at", "جمهوری چک" to "cz", "اوکراین" to "ua", "قزاقستان" to "kz",
        "عربستان" to "sa", "امارات" to "ae", "قطر" to "qa", "ارمنستان" to "am", "گرجستان" to "ge", "برزیل" to "br"
    )
    private val good = CopyOnWriteArrayList<Pair<String, Int>>()
    @Volatile private var busy = false

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        window.statusBarColor = Color.rgb(9, 13, 24)
        window.navigationBarColor = Color.rgb(9, 13, 24)
        window.decorView.layoutDirection = View.LAYOUT_DIRECTION_RTL
        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(18, 18, 18, 22); setBackgroundColor(0xFF090D18.toInt()) }
        setContentView(ScrollView(this).apply { isFillViewport = true; addView(root) })
        fun params() = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = 12 }
        fun card(parent: LinearLayout): LinearLayout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; setPadding(16, 14, 16, 16)
            background = GradientDrawable().apply { setColor(0xFF151F32.toInt()); cornerRadius = 22f; setStroke(1, 0xFF34435C.toInt()) }
            elevation = 4f; parent.addView(this, params())
        }
        fun label(parent: LinearLayout, text: String, size: Float = 14f, color: Int = Color.WHITE): TextView = TextView(this).apply {
            this.text = text; textSize = size; setTextColor(color); setPadding(0, 4, 0, 10); parent.addView(this, LinearLayout.LayoutParams(-1, -2))
        }
        fun button(parent: LinearLayout, text: String, primary: Boolean = false, click: () -> Unit): Button = Button(this).apply {
            this.text = text; isAllCaps = false; textSize = 14f; setTextColor(if (primary) 0xFF101010.toInt() else Color.WHITE)
            background = GradientDrawable().apply { cornerRadius = 15f; setColor(if (primary) 0xFFFF922E.toInt() else 0xFF263650.toInt()); if (!primary) setStroke(1, 0xFF526783.toInt()) }
            setOnClickListener { click() }; parent.addView(this, params())
        }
        fun edit(hintText: String, lines: Int = 1): EditText = EditText(this).apply {
            hint = hintText; setTextColor(Color.WHITE); setHintTextColor(0xFF9BAAC0.toInt()); textSize = 14f
            minLines = lines; gravity = Gravity.TOP or Gravity.START; setPadding(13, 12, 13, 12)
            background = GradientDrawable().apply { setColor(0xFF0C1423.toInt()); cornerRadius = 13f; setStroke(1, 0xFF43536B.toInt()) }
            layoutDirection = View.LAYOUT_DIRECTION_LTR; textDirection = View.TEXT_DIRECTION_LTR
        }
        val header = card(root)
        label(header, "EzzDNS", 27f, 0xFFFF922E.toInt()).typeface = Typeface.DEFAULT_BOLD
        label(header, "GAMING DNS TOOL", 10f, 0xFFB7C4D8.toInt())
        val links = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER }
        fun link(text: String, url: String) { val t = TextView(this).apply { this.text = text; textSize = 14f; typeface = Typeface.DEFAULT_BOLD; setTextColor(Color.WHITE); setPadding(12, 10, 12, 10); setOnClickListener { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) } }; links.addView(t, LinearLayout.LayoutParams(0, -2, 1f)) }
        link("وب‌سایت  ezzdigi.com", "https://ezzdigi.com"); link("کانال تلگرام  @ezzdigii", "https://t.me/ezzdigii")
        header.addView(links)
        val tabs = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        root.addView(tabs, params())
        homePanel = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        listPanel = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; visibility = View.GONE }
        root.addView(homePanel); root.addView(listPanel)
        fun tab(text: String, target: LinearLayout) { val b = Button(this).apply { this.text = text; isAllCaps = false; setTextColor(Color.WHITE); background = GradientDrawable().apply { setColor(0xFF263650.toInt()); cornerRadius = 14f }; setOnClickListener { homePanel.visibility = if (target === homePanel) View.VISIBLE else View.GONE; listPanel.visibility = if (target === listPanel) View.VISIBLE else View.GONE } }; tabs.addView(b, LinearLayout.LayoutParams(0, -2, 1f).apply { marginEnd = 6 }) }
        tab("خانه و اتصال", homePanel); tab("لیست DNS", listPanel)

        val connCard = card(homePanel); label(connCard, "اتصال DNS", 18f)
        conn = edit("آی‌پی DNS را وارد کن")
        connCard.addView(conn, params())
        button(connCard, "اتصال به DNS انتخاب‌شده", true) { connect() }
        button(connCard, "قطع اتصال") { startService(Intent(this, DnsVpnService::class.java).setAction("stop")); status.text = "اتصال قطع شد" }
        status = label(connCard, "وضعیت: آماده", 13f, 0xFFFFB36D.toInt())

        val speedCard = card(homePanel); label(speedCard, "تست سرعت اینترنت", 18f)
        label(speedCard, "پس از اتصال اجرا کن؛ نتیجه شامل پینگ، دانلود و آپلود است.", 12f, 0xFFCFD7E4.toInt())
        speedStatus = label(speedCard, "هنوز تستی انجام نشده", 14f, Color.WHITE)
        speedButton = button(speedCard, "شروع تست سرعت", true) { runSpeedTest() }

        val listCard = card(listPanel); label(listCard, "لیست DNS دستی", 18f)
        box = edit("هر خط یک DNS (IPv4 یا IPv6)", 6); listCard.addView(box, params())
        button(listCard, "وارد کردن فایل TXT") { startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT).setType("text/*").addCategory(Intent.CATEGORY_OPENABLE), 2) }
        val checks = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        v4 = CheckBox(this).apply { text = "IPv4"; setTextColor(Color.WHITE); isChecked = true }
        v6 = CheckBox(this).apply { text = "IPv6"; setTextColor(Color.WHITE); isChecked = true }
        checks.addView(v4); checks.addView(v6); listCard.addView(checks)
        label(listCard, "دامنه تست (قابل ورود دستی)", 13f)
        dom = edit("مثلاً example.com")
        listCard.addView(dom, params())
        label(listCard, "مهلت پاسخ (ثانیه)")
        tmo = Spinner(this).apply { adapter = ArrayAdapter(this@MainActivity, android.R.layout.simple_spinner_dropdown_item, listOf("1", "2", "3", "5")); setSelection(1) }; listCard.addView(tmo, params())
        label(listCard, "تعداد تست هم‌زمان")
        thr = Spinner(this).apply { adapter = ArrayAdapter(this@MainActivity, android.R.layout.simple_spinner_dropdown_item, listOf("10", "20", "50")); setSelection(1) }; listCard.addView(thr, params())
        button(listCard, "شروع تست لیست DNS", true) { if (!busy) start(parse(box.text.toString())) }
        label(listCard, "استخراج DNS از public-dns.info", 17f)
        label(listCard, "کشور را انتخاب کن؛ فقط مواردی که تست واقعی را پاس کنند نمایش داده می‌شوند.", 12f, 0xFFCFD7E4.toInt())
        cty = Spinner(this).apply { adapter = ArrayAdapter(this@MainActivity, android.R.layout.simple_spinner_dropdown_item, countries.keys.toList()) }; listCard.addView(cty, params())
        button(listCard, "استخراج و بررسی DNSهای کشور", true) { byCountry() }
        bar = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply { progressTintList = android.content.res.ColorStateList.valueOf(0xFFFF922E.toInt()) }; listCard.addView(bar, params())
        label(listCard, "DNSهای سالم (برای انتخاب لمس کن)", 14f)
        out = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }; listCard.addView(out)
        button(listCard, "کپی DNSهای سالم") { (getSystemService(CLIPBOARD_SERVICE) as ClipboardManager).setPrimaryClip(ClipData.newPlainText("dns", ips())); Toast.makeText(this, "کپی شد", Toast.LENGTH_SHORT).show() }
        button(listCard, "ذخیره نتایج TXT") { startActivityForResult(Intent(Intent.ACTION_CREATE_DOCUMENT).setType("text/plain").addCategory(Intent.CATEGORY_OPENABLE).putExtra(Intent.EXTRA_TITLE, "healthy-dns.txt"), 1) }
    }

    override fun onActivityResult(req: Int, res: Int, data: Intent?) {
        if (req == 3) { if (res == RESULT_OK) go(pending); return }
        val u: Uri = data?.data ?: return
        if (res != RESULT_OK) return
        if (req == 1) contentResolver.openOutputStream(u)?.use { it.write(ips().toByteArray()) }
        if (req == 2) box.setText(contentResolver.openInputStream(u)?.bufferedReader()?.readText() ?: "")
    }

    private fun connect() {
        val ip = conn.text.toString().trim()
        if (!Regex("[0-9a-fA-F:.]+").matches(ip) || ip.none { it == '.' || it == ':' }) {
            Toast.makeText(this, "آی‌پی DNS معتبر وارد کن", Toast.LENGTH_SHORT).show(); return
        }
        pending = ip
        val i = VpnService.prepare(this)
        if (i != null) startActivityForResult(i, 3) else go(ip)
    }

    private fun go(ip: String) {
        startService(Intent(this, DnsVpnService::class.java).putExtra("dns", ip))
        status.text = "متصل شد ✅ DNS فعال: $ip"
    }

    private fun ips() = good.sortedBy { it.second }.joinToString("\n") { it.first }

    private fun parse(text: String): List<String> {
        val r = Regex("""\b\d{1,3}(?:\.\d{1,3}){3}\b|[0-9a-fA-F]{0,4}(?::[0-9a-fA-F]{0,4}){2,7}""")
        return r.findAll(text).map { it.value }.distinct()
            .filter { if (it.contains(':')) v6.isChecked && it.any { c -> c != ':' } else v4.isChecked }.toList()
    }

    private fun byCountry() {
        if (busy) return
        val cc = countries[cty.selectedItem as String]!!
        status.text = "در حال دریافت لیست..."
        Thread {
            try {
                val lines = URL("https://public-dns.info/nameserver.csv").openConnection().run { connectTimeout = 15000; readTimeout = 20000; getInputStream().bufferedReader().readLines() }.filter { it.isNotBlank() }
                val headers = csvLine(lines.first()).map { it.trim().lowercase() }
                val ipCol = headers.indexOfFirst { it in listOf("ip_address", "ip", "address") }.let { if (it < 0) 0 else it }
                val ccCol = headers.indexOfFirst { it in listOf("country_code", "country") }
                val relCol = headers.indexOf("reliability")
                val errCol = headers.indexOf("error")
                val rows = lines.drop(1).map { csvLine(it) }.filter { row ->
                    (ccCol < 0 || row.getOrNull(ccCol)?.equals(cc, true) == true) &&
                    (errCol < 0 || row.getOrNull(errCol).isNullOrBlank()) &&
                    (relCol < 0 || (row.getOrNull(relCol)?.toDoubleOrNull() ?: 0.0) >= 0.80)
                }.sortedByDescending { it.getOrNull(relCol)?.toDoubleOrNull() ?: 0.0 }
                val rowsIps = rows.mapNotNull { it.getOrNull(ipCol)?.trim()?.takeIf { ip -> ip.isNotBlank() } }.distinct().take(250)
                runOnUiThread { if (rowsIps.isEmpty()) status.text = "برای این کشور DNS فهرست‌شده‌ای پیدا نشد" else { box.setText(rowsIps.joinToString("\n")); start(rowsIps) } }
            } catch (e: Exception) {
                runOnUiThread { status.text = "دریافت لیست ناموفق بود (اینترنت را چک کن)" }
            }
        }.start()
    }

    private fun csvLine(line: String): List<String> {
        val result = mutableListOf<String>(); val field = StringBuilder(); var quoted = false; var i = 0
        while (i < line.length) { val ch = line[i]; if (ch == '"') { if (quoted && i + 1 < line.length && line[i + 1] == '"') { field.append('"'); i++ } else quoted = !quoted } else if (ch == ',' && !quoted) { result.add(field.toString()); field.setLength(0) } else field.append(ch); i++ }
        result.add(field.toString()); return result
    }

    private fun runSpeedTest() {
        speedButton.isEnabled = false; speedStatus.text = "در حال اندازه‌گیری سرعت واقعی اتصال..."
        Thread {
            var ping = -1L; var down = -1.0; var up = -1.0; var err = ""
            try {
                val p0 = System.nanoTime(); URL("https://speed.cloudflare.com/__down?bytes=1000").openStream().use { it.readBytes() }; ping = (System.nanoTime() - p0) / 1_000_000
                val bytes = 8_000_000
                val d0 = System.nanoTime(); var total = 0L
                URL("https://speed.cloudflare.com/__down?bytes=$bytes").openStream().use { input -> val buf = ByteArray(65536); while (true) { val n = input.read(buf); if (n < 0) break; total += n } }
                val ds = (System.nanoTime() - d0) / 1_000_000_000.0; if (ds > 0) down = total * 8.0 / ds / 1_000_000.0
                val payload = ByteArray(2_000_000) { (it * 31).toByte() }
                val u = URL("https://speed.cloudflare.com/__up"); val c = (u.openConnection() as HttpURLConnection).apply { requestMethod = "POST"; doOutput = true; connectTimeout = 20000; readTimeout = 30000; setRequestProperty("Content-Type", "application/octet-stream"); setFixedLengthStreamingMode(payload.size) }
                val u0 = System.nanoTime(); c.outputStream.use { it.write(payload) }; c.inputStream.use { it.readBytes() }; val us = (System.nanoTime() - u0) / 1_000_000_000.0; if (us > 0) up = payload.size * 8.0 / us / 1_000_000.0; c.disconnect()
            } catch (e: Exception) { err = e.message ?: "خطا در تست سرعت" }
            runOnUiThread { speedButton.isEnabled = true; speedStatus.text = if (down >= 0 && up >= 0) "پینگ اولیه: ${ping} ms   |   دانلود: ${"%.1f".format(down)} Mbps   |   آپلود: ${"%.1f".format(up)} Mbps" else "تست کامل نشد: $err" }
        }.start()
    }

    private fun start(list: List<String>) {
        if (list.isEmpty()) { status.text = "DNS مناسبی پیدا نشد"; return }
        busy = true; good.clear(); out.removeAllViews(); bar.max = list.size; bar.progress = 0
        val d = dom.text.toString().trim().ifBlank { "google.com" }
        val t = (tmo.selectedItem as String).toInt() * 1000
        val w6 = v6.isChecked
        val pool = Executors.newFixedThreadPool((thr.selectedItem as String).toInt())
        val done = AtomicInteger()
        if (w6) pool.execute { if (!hasV6()) runOnUiThread { Toast.makeText(this, "اینترنت شما IPv6 ندارد؛ نتیجه‌ی IPv6 قابل‌اعتماد نیست", Toast.LENGTH_LONG).show() } }
        list.forEach { ip ->
            pool.execute {
                val ms = try { query(ip, d, t) } catch (e: Exception) { -1 }
                if (ms >= 0) good.add(ip to ms)
                val n = done.incrementAndGet()
                runOnUiThread {
                    bar.progress = n; status.text = "$n / ${list.size} · سالم: ${good.size}"
                    if (n == list.size) { busy = false; status.text = "تمام شد · ${good.size} DNS سالم"; show() }
                }
            }
        }
        pool.shutdown()
    }

    private fun show() {
        out.removeAllViews()
        good.sortedBy { it.second }.forEach { (ip, ms) ->
            out.addView(TextView(this).apply {
                text = "$ip   $ms ms"; textSize = 15f; setPadding(0, 18, 0, 18)
                layoutDirection = View.LAYOUT_DIRECTION_LTR; textDirection = View.TEXT_DIRECTION_LTR
                setOnClickListener { conn.setText(ip); Toast.makeText(this@MainActivity, "برای اتصال انتخاب شد", Toast.LENGTH_SHORT).show() }
            })
        }
    }

    private fun hasV6() = try { DatagramSocket().use { it.connect(InetAddress.getByName("2001:4860:4860::8888"), 53) }; true } catch (e: Exception) { false }

    private fun query(ip: String, domain: String, to: Int): Int {
        val id = Random.nextInt(65536)
        val o = ByteArrayOutputStream()
        o.write(byteArrayOf((id shr 8).toByte(), id.toByte(), 1, 0, 0, 1, 0, 0, 0, 0, 0, 0))
        domain.split(".").forEach { o.write(it.length); o.write(it.toByteArray()) }
        o.write(byteArrayOf(0, 0, 1, 0, 1))
        val q = o.toByteArray()
        DatagramSocket().use { s ->
            s.soTimeout = to
            val t = System.nanoTime()
            s.send(DatagramPacket(q, q.size, InetAddress.getByName(ip), 53))
            val buf = ByteArray(512); val r = DatagramPacket(buf, buf.size); s.receive(r)
            val ms = ((System.nanoTime() - t) / 1_000_000).toInt()
            return if (valid(buf, r.length, id)) ms else -1
        }
    }

    // جواب باید: همان id، رسپانس، بدون خطا و حداقل یک A رکورد عمومی (نه 10.x / 127.x و ...) داشته باشد
    private fun valid(b: ByteArray, n: Int, id: Int): Boolean {
        fun u(i: Int) = (b[i].toInt() and 255 shl 8) or (b[i + 1].toInt() and 255)
        if (n < 12 || u(0) != id || (b[2].toInt() and 0x80) == 0 || (b[3].toInt() and 15) != 0) return false
        var p = 12
        fun skip() { while (p < n) { val l = b[p].toInt() and 255; if (l == 0) { p++; return }; if (l and 0xC0 == 0xC0) { p += 2; return }; p += l + 1 } }
        skip(); p += 4
        repeat(u(6)) {
            skip(); if (p + 10 > n) return false
            val ty = u(p); val rl = u(p + 8); p += 10
            if (ty == 1 && rl == 4 && p + 4 <= n) {
                val a = b[p].toInt() and 255; val c = b[p + 1].toInt() and 255
                if (!(a == 0 || a == 10 || a == 127 || (a == 192 && c == 168) || (a == 172 && c in 16..31) || (a == 169 && c == 254))) return true
            }
            p += rl
        }
        return false
    }
}

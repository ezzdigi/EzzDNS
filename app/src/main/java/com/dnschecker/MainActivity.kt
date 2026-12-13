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
    private lateinit var dom: Spinner
    private lateinit var tmo: Spinner
    private lateinit var thr: Spinner
    private lateinit var cty: Spinner
    private val countries = linkedMapOf(
        "ایران" to "ir", "ترکیه" to "tr", "آلمان" to "de", "هلند" to "nl",
        "آمریکا" to "us", "انگلستان" to "gb", "فرانسه" to "fr", "لهستان" to "pl",
        "بلغارستان" to "bg", "رومانی" to "ro", "سوئد" to "se", "فنلاند" to "fi",
        "اسپانیا" to "es", "ایتالیا" to "it", "کانادا" to "ca", "ژاپن" to "jp",
        "سنگاپور" to "sg", "هند" to "in", "استرالیا" to "au", "سوئیس" to "ch",
        "بلژیک" to "be", "اتریش" to "at", "جمهوری چک" to "cz", "اوکراین" to "ua",
        "قزاقستان" to "kz", "عربستان" to "sa", "امارات" to "ae", "قطر" to "qa",
        "ارمنستان" to "am", "گرجستان" to "ge", "برزیل" to "br"
    )
    private val good = CopyOnWriteArrayList<Pair<String, Int>>()
    @Volatile private var busy = false

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        window.statusBarColor = Color.rgb(7, 12, 27)
        window.navigationBarColor = Color.rgb(7, 12, 27)
        window.decorView.layoutDirection = View.LAYOUT_DIRECTION_RTL
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; setPadding(20, 24, 20, 28)
            setBackgroundColor(0xFF070C1B.toInt())
        }
        setContentView(ScrollView(this).apply { isFillViewport = true; addView(root) })
        fun lp() = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = 14 }
        fun label(t: String, size: Float = 13f, color: Int = 0xFF9BAAC5.toInt()) =
            TextView(this).apply { text=t; textSize=size; setTextColor(color); setPadding(0,5,0,9) }
        fun card() = LinearLayout(this).apply {
            orientation=LinearLayout.VERTICAL; setPadding(18,16,18,18); elevation=5f
            background=GradientDrawable().apply { setColor(0xFF111C34.toInt()); cornerRadius=22f; setStroke(1,0xFF263B5D.toInt()) }
        }
        fun addCard(c: LinearLayout) { root.addView(c, lp()) }
        fun addIn(c: LinearLayout, v: View) { c.addView(v, LinearLayout.LayoutParams(-1,-2).apply { bottomMargin=9 }) }
        fun action(t: String, primary: Boolean=false, f: () -> Unit) = Button(this).apply {
            text=t; isAllCaps=false; textSize=14f
            setTextColor(if(primary) Color.BLACK else 0xFFEAF2FF.toInt())
            background=GradientDrawable().apply { cornerRadius=16f; setColor(if(primary) 0xFFFF8A24.toInt() else 0xFF20314F.toInt()) }
            setOnClickListener { f() }
        }
        fun edit(h: String, lines: Int=1) = EditText(this).apply {
            hint=h; setTextColor(Color.WHITE); setHintTextColor(0xFF7183A3.toInt()); textSize=14f
            setPadding(14,12,14,12); minLines=lines
            background=GradientDrawable().apply { setColor(0xFF0A1429.toInt()); cornerRadius=14f; setStroke(1,0xFF314767.toInt()) }
            layoutDirection=View.LAYOUT_DIRECTION_LTR; textDirection=View.TEXT_DIRECTION_LTR
        }
        fun spin(items: List<String>, def: Int=0) = Spinner(this).apply {
            adapter=ArrayAdapter(this@MainActivity, android.R.layout.simple_spinner_dropdown_item, items); setSelection(def)
        }

        val hero=card().apply { background=GradientDrawable(GradientDrawable.Orientation.TL_BR,
            intArrayOf(0xFF1B345C.toInt(),0xFF101A31.toInt())).apply { cornerRadius=26f; setStroke(1,0xFFFF8A24.toInt()) } }
        addIn(hero,TextView(this).apply { text="EzzDNS"; textSize=29f; typeface=Typeface.DEFAULT_BOLD; setTextColor(0xFFFF922E.toInt()) })
        addIn(hero,label("GAMING DNS TOOL  •  استخراج و بررسی DNS",11f,0xFFB7C7E2.toInt()))
        addCard(hero)

        val input=card()
        addIn(input,label("01  /  لیست DNS",17f,Color.WHITE))
        box=edit("هر خط یک DNS (IPv4 یا IPv6)",5).apply { gravity=Gravity.TOP or Gravity.START }; addIn(input,box)
        addIn(input,action("وارد کردن فایل TXT") {
            startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT).setType("text/*").addCategory(Intent.CATEGORY_OPENABLE),2)
        })
        v4=CheckBox(this).apply { text="IPv4"; setTextColor(Color.WHITE); isChecked=true }
        v6=CheckBox(this).apply { text="IPv6"; setTextColor(Color.WHITE); isChecked=true }
        addIn(input,LinearLayout(this).apply { addView(v4); addView(v6) }); addCard(input)

        val test=card()
        addIn(test,label("02  /  تنظیمات تست",17f,Color.WHITE))
        addIn(test,label("دامنه‌ی تست")); dom=spin(listOf("google.com","youtube.com","instagram.com")); addIn(test,dom)
        addIn(test,label("مهلت پاسخ (ثانیه)")); tmo=spin(listOf("1","2","3","5"),1); addIn(test,tmo)
        addIn(test,label("تعداد تست هم‌زمان")); thr=spin(listOf("20","50","100"),1); addIn(test,thr)
        addIn(test,action("شروع تست DNS",true) { if(!busy) start(parse(box.text.toString())) }); addCard(test)

        val country=card()
        addIn(country,label("03  /  استخراج بر اساس لوکیشن",17f,Color.WHITE))
        addIn(country,label("کشور را انتخاب کن تا DNSهای عمومی دریافت و بررسی شوند."))
        cty=spin(countries.keys.toList()); addIn(country,cty)
        addIn(country,action("دریافت DNS و شروع تست",true) { byCountry() }); addCard(country)

        val results=card()
        addIn(results,label("04  /  وضعیت و نتایج",17f,Color.WHITE))
        bar=ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal).apply {
            progressTintList=android.content.res.ColorStateList.valueOf(0xFFFF922E.toInt())
        }; addIn(results,bar)
        status=label("آماده برای شروع",13f,0xFFFFB36D.toInt()); addIn(results,status)
        addIn(results,label("DNSهای سالم — برای انتخاب، روی نتیجه بزن",12f))
        out=LinearLayout(this).apply { orientation=LinearLayout.VERTICAL }; addIn(results,out)
        addIn(results,action("کپی همه DNSهای سالم") {
            (getSystemService(CLIPBOARD_SERVICE) as ClipboardManager).setPrimaryClip(ClipData.newPlainText("dns",ips()))
            Toast.makeText(this,"کپی شد",Toast.LENGTH_SHORT).show()
        })
        addIn(results,action("ذخیره نتایج به‌صورت TXT") {
            startActivityForResult(Intent(Intent.ACTION_CREATE_DOCUMENT).setType("text/plain").addCategory(Intent.CATEGORY_OPENABLE)
                .putExtra(Intent.EXTRA_TITLE,"healthy-dns.txt"),1)
        }); addCard(results)

        val connect=card()
        addIn(connect,label("05  /  اتصال DNS",17f,Color.WHITE))
        conn=edit("آی‌پی DNS یا انتخاب از نتایج"); addIn(connect,conn)
        addIn(connect,action("اتصال",true) { connect() })
        addIn(connect,action("قطع اتصال") {
            startService(Intent(this,DnsVpnService::class.java).setAction("stop")); status.text="اتصال قطع شد"
        }); addCard(connect)
        root.addView(label("EzzDNS  •  SMART DNS DISCOVERY",10f,0xFF647694.toInt()).apply { gravity=Gravity.CENTER },lp())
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
                val lines = URL("https://public-dns.info/nameserver/$cc.csv").readText().lines().filter { it.isNotBlank() }
                val ri = lines.first().split(",").indexOf("reliability")
                val rows = lines.drop(1).map { it.split(",") }
                    .sortedByDescending { it.getOrNull(ri)?.toDoubleOrNull() ?: 0.0 }.map { it[0].trim() }
                runOnUiThread {
                    val list = parse(rows.joinToString("\n")).take(150)
                    box.setText(list.joinToString("\n")); start(list)
                }
            } catch (e: Exception) {
                runOnUiThread { status.text = "دریافت لیست ناموفق بود (اینترنت را چک کن)" }
            }
        }.start()
    }

    private fun start(list: List<String>) {
        if (list.isEmpty()) { status.text = "DNS مناسبی پیدا نشد"; return }
        busy = true; good.clear(); out.removeAllViews(); bar.max = list.size; bar.progress = 0
        val d = dom.selectedItem as String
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
                text = "$ip       $ms ms"; textSize = 14f; setTextColor(0xFFBDEBD0.toInt())
                setPadding(14, 15, 14, 15); gravity = Gravity.CENTER_VERTICAL
                layoutDirection = View.LAYOUT_DIRECTION_LTR; textDirection = View.TEXT_DIRECTION_LTR
                background = GradientDrawable().apply { setColor(0xFF0B2430.toInt()); cornerRadius = 13f; setStroke(1,0xFF267B68.toInt()) }
                setOnClickListener { conn.setText(ip); Toast.makeText(this@MainActivity, "برای اتصال انتخاب شد", Toast.LENGTH_SHORT).show() }
            }, LinearLayout.LayoutParams(-1,-2).apply { bottomMargin=7 })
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

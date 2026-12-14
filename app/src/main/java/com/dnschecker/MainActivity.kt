package com.dnschecker

import android.app.Activity
import android.content.*
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.net.Uri
import android.net.VpnService
import android.os.Bundle
import android.provider.Settings
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.*
import java.io.ByteArrayOutputStream
import java.net.*
import java.util.Locale
import java.util.concurrent.*
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong
import kotlin.random.Random
import org.json.JSONObject
import java.security.MessageDigest

// ---- تنظیمات سرور اشتراک «DNS ویژه»: بعد از نصب سرور، آدرس‌ها را همین‌جا درست کن ----
private const val VIP_API = "https://ezzgame.ir/vip/api.php"
private const val VIP_ADMIN = "https://ezzgame.ir/vip/admin.html"
private const val VIP_BUY = "https://ezzdigi.com"

class MainActivity : Activity() {
    // ---------- رنگ‌ها (تم تیره، نوشته‌ها سفید) ----------
    private val BG = Color.parseColor("#070B18")
    private val CARD = Color.parseColor("#10182B")
    private val CARD2 = Color.parseColor("#1A2944")
    private val ACC = Color.parseColor("#35E0FF")
    private val ACC2 = Color.parseColor("#1768E8")
    private val GREEN = Color.parseColor("#34D399")
    private val AMBER = Color.parseColor("#FBBF24")
    private val PURPLE = Color.parseColor("#A66BFF")
    private val RED = Color.parseColor("#F87171")
    private val MUT = Color.parseColor("#91A4C7")
    private val WHITE = Color.WHITE
    private val MATCH = ViewGroup.LayoutParams.MATCH_PARENT
    private val WRAP = ViewGroup.LayoutParams.WRAP_CONTENT

    // ---------- ویوها ----------
    private lateinit var box: EditText
    private lateinit var domEt: EditText
    private lateinit var status: TextView
    private lateinit var out: LinearLayout
    private lateinit var listInfo: TextView
    private lateinit var conn: EditText
    private lateinit var connStatus: TextView
    private lateinit var bar: ProgressBar
    private lateinit var v4: CheckBox
    private lateinit var v6: CheckBox
    private lateinit var tmo: Spinner
    private lateinit var thr: Spinner
    private lateinit var cty: Spinner
    private lateinit var src: Spinner
    private lateinit var gauge: SpeedGauge
    private lateinit var phaseTv: TextView
    private lateinit var pingTv: TextView
    private lateinit var jitTv: TextView
    private lateinit var dnsTv: TextView
    private lateinit var dlTv: TextView
    private lateinit var ulTv: TextView
    private lateinit var srvTv: TextView
    private lateinit var speedBtn: Button
    private lateinit var tabBtns: List<Button>
    private lateinit var pages: List<View>

    // ---------- وضعیت ----------
    private var pending = ""
    private var pendingName = ""
    private var selectedIp: String? = null
    private var selectedName = ""
    private lateinit var connSel: TextView
    private val mainBase = ConcurrentHashMap<String, String>()   // آی‌پی ← نام سرویس‌دهنده (برای نمایش اسم به جای کد)
    private val vipBase = ConcurrentHashMap<String, String>()    // آی‌پی ← نام منطقه
    private var activeDns: String? = null
    private val good = CopyOnWriteArrayList<Pair<String, Int>>()
    private val meta = ConcurrentHashMap<String, String>()
    @Volatile private var busy = false
    private val speedBusy = AtomicBoolean(false)
    private val fetching = AtomicBoolean(false)
    @Volatile private var speedCancel = false
    private val countries = linkedMapOf(
        "ترکیه" to "tr", "ایران" to "ir", "آلمان" to "de", "هلند" to "nl", "ارمنستان" to "am",
        "گرجستان" to "ge", "امارات" to "ae", "عراق" to "iq", "آمریکا" to "us", "انگلیس" to "gb",
        "فرانسه" to "fr", "روسیه" to "ru"
    )

    // ---------- ابزارهای ساخت UI ----------
    private fun dp(x: Int) = (x * resources.displayMetrics.density).toInt()
    private fun lp(w: Int = MATCH, h: Int = WRAP, top: Int = 0) =
        LinearLayout.LayoutParams(w, h).apply { topMargin = dp(top) }

    private fun bg(color: Int, r: Int = 16, stroke: Int = 0) = GradientDrawable().apply {
        setColor(color); cornerRadius = dp(r).toFloat(); if (stroke != 0) setStroke(dp(1), stroke)
    }

    private fun neonGradient(radius: Int = 16): Drawable = GradientDrawable(
        GradientDrawable.Orientation.LEFT_RIGHT, intArrayOf(Color.parseColor("#1768E8"), Color.parseColor("#6844D8"))
    ).apply { cornerRadius = dp(radius).toFloat() }

    private fun rip(color: Int, r: Int = 12): Drawable =
        RippleDrawable(ColorStateList.valueOf(0x33FFFFFF), bg(color, r), null)

    private fun lab(t: String, top: Int = 14) = TextView(this).apply {
        text = t; textSize = 13f; setTextColor(MUT); layoutParams = lp(top = top)
    }

    private fun btn(t: String, color: Int = CARD2, top: Int = 10, f: () -> Unit) = Button(this).apply {
        text = t; setTextColor(WHITE); isAllCaps = false; textSize = 14f
        background = if (color == ACC2) neonGradient(16) else rip(color, 16)
        elevation = dp(if (color == ACC2) 5 else 1).toFloat()
        minHeight = 0; minimumHeight = dp(44); minWidth = 0; minimumWidth = 0
        setPadding(dp(12), dp(8), dp(12), dp(8))
        layoutParams = lp(top = top)
        setOnClickListener { f() }
    }

    private fun chip(t: String, f: () -> Unit) = Button(this).apply {
        text = t; setTextColor(WHITE); isAllCaps = false; textSize = 11f
        background = rip(CARD2, 10)
        minHeight = 0; minimumHeight = dp(34); minWidth = 0; minimumWidth = 0
        setPadding(dp(12), dp(4), dp(12), dp(4))
        setOnClickListener { f() }
    }

    private fun et(h: String) = EditText(this).apply {
        hint = h; setHintTextColor(MUT); setTextColor(WHITE); textSize = 14f
        background = bg(CARD, 16, CARD2); setPadding(dp(12), dp(10), dp(12), dp(10))
        layoutDirection = View.LAYOUT_DIRECTION_LTR; textDirection = View.TEXT_DIRECTION_LTR
        layoutParams = lp(top = 8)
    }

    private fun styled(items: List<String>): ArrayAdapter<String> =
        object : ArrayAdapter<String>(this@MainActivity, android.R.layout.simple_spinner_dropdown_item, items) {
            override fun getView(position: Int, convertView: View?, parent: ViewGroup): View =
                (super.getView(position, convertView, parent) as TextView).apply { setTextColor(WHITE) }

            override fun getDropDownView(position: Int, convertView: View?, parent: ViewGroup): View =
                (super.getDropDownView(position, convertView, parent) as TextView).apply {
                    setTextColor(WHITE); setBackgroundColor(CARD)
                }
        }

    private fun spin(items: List<String>, def: Int = 0) = Spinner(this).apply {
        adapter = styled(items)
        setSelection(def)
        background = bg(CARD, 12, CARD2)
        layoutParams = lp(top = 6)
    }

    private fun txt(t: String, size: Float = 14f, color: Int = WHITE) = TextView(this).apply {
        text = t; textSize = size; setTextColor(color)
    }

    private fun newPage(): Pair<ScrollView, LinearLayout> {
        val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(0, dp(2), 0, dp(28)) }
        val sv = ScrollView(this).apply { addView(col); overScrollMode = View.OVER_SCROLL_NEVER }
        return sv to col
    }

    private fun stat(title: String): Pair<LinearLayout, TextView> {
        val v = TextView(this).apply {
            text = "—"; textSize = 16f; setTextColor(WHITE); typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER; setPadding(0, dp(4), 0, 0)
        }
        val cell = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; background = bg(CARD, 18, CARD2)
            setPadding(dp(6), dp(10), dp(6), dp(10)); gravity = Gravity.CENTER_HORIZONTAL
        }
        cell.addView(TextView(this).apply { text = title; textSize = 12f; setTextColor(MUT); gravity = Gravity.CENTER })
        cell.addView(v)
        return cell to v
    }

    private fun statRow(a: View, b: View, c: View): LinearLayout = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL; layoutParams = lp(top = 8)
        listOf(a, b, c).forEachIndexed { i, v ->
            addView(v, LinearLayout.LayoutParams(0, WRAP, 1f).apply { if (i > 0) marginStart = dp(6) })
        }
    }

    private fun openLink(url: String) {
        try { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
        catch (e: Exception) { Toast.makeText(this, "لینک باز نشد", Toast.LENGTH_SHORT).show() }
    }

    private fun linkBtn(t: String, url: String) = Button(this).apply {
        text = t; setTextColor(WHITE); isAllCaps = false; textSize = 10f; setSingleLine()
        background = rip(ACC2, 12)
        minHeight = 0; minimumHeight = dp(38); minWidth = 0; minimumWidth = 0
        setPadding(dp(5), dp(6), dp(5), dp(6))
        setOnClickListener { openLink(url) }
    }

    private fun select(i: Int) {
        pages.forEachIndexed { k, p -> p.visibility = if (k == i) View.VISIBLE else View.GONE }
        tabBtns.forEachIndexed { k, b ->
            b.background = if (k == i) neonGradient(14) else rip(CARD, 14)
            b.setTextColor(WHITE)
        }
        if (i == 2) vipOnOpen()
    }

    // ---------- ساخت صفحه ----------
    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        window.decorView.layoutDirection = View.LAYOUT_DIRECTION_RTL
        window.statusBarColor = BG
        window.navigationBarColor = BG
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; setBackgroundColor(BG); setPadding(dp(12), dp(10), dp(12), 0)
        }
        setContentView(root)

        // کادر بالا: نام برنامه + دکمه‌ی «سایت» و «تلگرام» (فقط اسم، بدون آدرس)
        val head = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            background = bg(CARD, 20, Color.parseColor("#263B61")); setPadding(dp(14), dp(10), dp(10), dp(10)); elevation = dp(3).toFloat()
        }
        head.addView(TextView(this).apply {
            text = "EZZDNS-GAMING"; textSize = 17f; setSingleLine(); setTextColor(ACC); typeface = Typeface.create("sans-serif-black", Typeface.BOLD)
        }, LinearLayout.LayoutParams(0, WRAP, 1f))
        head.addView(TextView(this).apply {
            text = "DNS LAB"; textSize = 8f; setTextColor(MUT); typeface = Typeface.DEFAULT_BOLD
        }, LinearLayout.LayoutParams(WRAP, WRAP).apply { marginStart = dp(8) })
        head.addView(linkBtn(" سایت", "https://ezzdigi.com"),
            LinearLayout.LayoutParams(WRAP, WRAP).apply { marginStart = dp(6) })
        head.addView(linkBtn(" کانال تلگرام", "https://t.me/ezzdigii"),
            LinearLayout.LayoutParams(WRAP, WRAP).apply { marginStart = dp(4) })
        head.addView(linkBtn(" اینستاگرام", "https://instagram.com/ezzdigi"),
            LinearLayout.LayoutParams(WRAP, WRAP).apply { marginStart = dp(4) })
        head.addView(linkBtn(" پشتیبانی تلگرام", "https://t.me/ezzgametm"),
            LinearLayout.LayoutParams(WRAP, WRAP).apply { marginStart = dp(4) })
        root.addView(head, lp())

        // نوار تب‌ها
        val tabRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; setPadding(0, dp(12), 0, dp(10)) }
        val titles = listOf(" تست", " ورودی", " DNS VIP", " اتصال/سرعت")
        tabBtns = titles.mapIndexed { i, t ->
            Button(this).apply {
                text = t; isAllCaps = false; textSize = 11f; setSingleLine(); typeface = Typeface.DEFAULT_BOLD
                minHeight = 0; minimumHeight = dp(46); minWidth = 0; minimumWidth = 0
                setPadding(dp(4), dp(4), dp(4), dp(4))
                setOnClickListener { select(i) }
            }
        }
        val tabW = floatArrayOf(0.85f, 0.85f, 1.2f, 1.2f)
        tabBtns.forEachIndexed { i, bt ->
            tabRow.addView(bt, LinearLayout.LayoutParams(0, WRAP, tabW[i]).apply { if (i > 0) marginStart = dp(4) })
        }
        root.addView(tabRow, lp())

        val frame = FrameLayout(this)
        root.addView(frame, LinearLayout.LayoutParams(MATCH, 0, 1f))
        // صفحه‌ی اول ثابت است (ScrollView ندارد)؛ فقط خودِ لیست نتایج داخل کادر خودش اسکرول می‌شود
        val main = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(0, dp(2), 0, dp(8)) }
        val (sv2, p2) = newPage()
        val vipPage = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(0, dp(2), 0, dp(8)) }
        val (sv3, p3) = newPage()
        pages = listOf(main, sv2, vipPage, sv3)
        pages.forEach { frame.addView(it, FrameLayout.LayoutParams(MATCH, MATCH)) }

        buildMainPage(main)
        buildInputPage(p2)
        buildVipPage(vipPage)
        buildConnectPage(p3)
        mainT = TestTarget(good, out, bar, status, listInfo, meta, mainBase)
        vipT = TestTarget(vipGood, vOut, vBar, vStatus, vInfo, vipMeta, vipBase)
        vipToken = vipPrefs.getString("token", null)
        vipRender()
        select(0)
        if (vipToken != null) vipFetch()
    }

    // ---------- تب ۱: تست + نتایج (ثابت) ----------
    private fun buildMainPage(p: LinearLayout) {
        val hero = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = GradientDrawable(GradientDrawable.Orientation.TL_BR,
                intArrayOf(Color.parseColor("#172B54"), Color.parseColor("#171B3A"), Color.parseColor("#102B3B")))
                .apply { cornerRadius = dp(22).toFloat(); setStroke(dp(1), Color.parseColor("#34547C")) }
            setPadding(dp(18), dp(16), dp(18), dp(16)); elevation = dp(4).toFloat()
            layoutParams = lp(top = 2)
        }
        hero.addView(TextView(this).apply {
            text = "  PERFORMANCE CENTER"; textSize = 10f; setTextColor(ACC); typeface = Typeface.DEFAULT_BOLD
        })
        hero.addView(TextView(this).apply {
            text = "DNS GAMING"; textSize = 25f; setTextColor(WHITE); typeface = Typeface.create("sans-serif-black", Typeface.BOLD)
            layoutParams = lp(top = 5)
        })
        hero.addView(TextView(this).apply {
            text = "پیدا کردن DNS سریع‌تر؛ پینگ کمتر، اتصال پایدارتر"; textSize = 12f; setTextColor(Color.parseColor("#C0D2F2"))
            layoutParams = lp(top = 3)
        })
        p.addView(hero)
        p.addView(TextView(this).apply {
            text = "تنظیمات تست و انتخاب سرور"; textSize = 13f; setTextColor(ACC); typeface = Typeface.DEFAULT_BOLD
            layoutParams = lp(top = 14)
        })
        // دامنه‌ی تست (دستی) + پیشنهادها
        val dRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; layoutParams = lp(top = 2) }
        domEt = et("دامنه‌ی تست؛ مثلاً example.com").apply { setSingleLine(); setText("google.com") }
        dRow.addView(domEt, LinearLayout.LayoutParams(0, WRAP, 2f).apply { topMargin = dp(8) })
        val presets = listOf("پیشنهاد", "google.com", "youtube.com", "instagram.com", "github.com")
        val ps = spin(presets)
        ps.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(a: AdapterView<*>?, v: View?, pos: Int, id: Long) {
                if (pos > 0) { domEt.setText(presets[pos]); ps.setSelection(0) }
            }
            override fun onNothingSelected(a: AdapterView<*>?) {}
        }
        dRow.addView(ps, LinearLayout.LayoutParams(0, WRAP, 1f).apply { marginStart = dp(6); topMargin = dp(8) })
        p.addView(dRow)

        v4 = CheckBox(this).apply { text = "IPv4"; isChecked = true; setTextColor(WHITE) }
        v6 = CheckBox(this).apply { text = "IPv6"; isChecked = true; setTextColor(WHITE) }
        p.addView(LinearLayout(this).apply { layoutParams = lp(top = 2); addView(v4); addView(v6) })

        // منبع + کشور
        src = spin(listOf(" همه‌ی منابع", "public-dns (کشور)", "لیست‌های جهانی", "DNS معروف"))
        cty = spin(countries.keys.toList())
        val sRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; layoutParams = lp(top = 0) }
        sRow.addView(src, LinearLayout.LayoutParams(0, WRAP, 1f).apply { marginEnd = dp(6); topMargin = dp(6) })
        sRow.addView(cty, LinearLayout.LayoutParams(0, WRAP, 1f).apply { marginStart = dp(6); topMargin = dp(6) })
        p.addView(sRow)
        p.addView(btn(" دریافت DNS سالم و تست", ACC2, 8) { fetchDns() })

        bar = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply {
            progressTintList = ColorStateList.valueOf(ACC); layoutParams = lp(top = 8)
        }
        p.addView(bar)
        status = txt("آماده", 13f); status.layoutParams = lp(top = 2)
        p.addView(status)

        // سرتیتر نتایج
        listInfo = txt("DNSهای سالم با ms اینجا نشان داده می‌شوند", 12f, MUT)
        listInfo.layoutParams = lp(top = 8)
        p.addView(listInfo)

        // لیست نتایج: بقیه‌ی صفحه را پر می‌کند
        out = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val sv = ScrollView(this).apply { addView(out); overScrollMode = View.OVER_SCROLL_NEVER }
        p.addView(sv, LinearLayout.LayoutParams(MATCH, 0, 1f).apply { topMargin = dp(4) })
    }

    // ---------- تب ۲: لیست ورودی (متن / فایل txt) ----------
    private fun buildInputPage(p: LinearLayout) {
        p.addView(TextView(this).apply { text = "CUSTOM DNS INPUT"; textSize = 10f; setTextColor(ACC); typeface = Typeface.DEFAULT_BOLD; layoutParams = lp(top = 8) })
        p.addView(lab("لیست DNS (هر خط یک آی‌پی؛ IPv4 یا IPv6)", 6))
        box = et("8.8.8.8\n1.1.1.1\n...").apply { minLines = 8; gravity = Gravity.TOP or Gravity.START }
        p.addView(box)
        p.addView(btn(" وارد کردن فایل txt") {
            startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT).setType("text/*").addCategory(Intent.CATEGORY_OPENABLE), 2)
        })
        p.addView(lab("مهلت (ثانیه)")); tmo = spin(listOf("1", "2", "3", "5"), 1); p.addView(tmo)
        p.addView(lab("تعداد تست هم‌زمان")); thr = spin(listOf("20", "50", "100"), 1); p.addView(thr)
        p.addView(btn("شروع تست لیست", ACC2, 14) {
            if (!busy) {
                val d = domainOrToast()
                if (d != null) { select(0); start(parse(box.text.toString()), d) }
            }
        })
        p.addView(txt("دامنه‌ی تست و انتخاب IPv4/IPv6 از تب «تست» خوانده می‌شود و نتیجه‌ها همان‌جا (با ms) نمایش داده می‌شوند.", 12f, MUT)
            .apply { layoutParams = lp(top = 8) })
    }

    // ---------- تب ۳: اتصال و سرعت ----------
    private fun buildConnectPage(p: LinearLayout) {
        p.addView(TextView(this).apply { text = "LIVE CONNECTION"; textSize = 10f; setTextColor(ACC); typeface = Typeface.DEFAULT_BOLD; layoutParams = lp(top = 8) })
        p.addView(lab("اتصال واقعی به DNS", 6))
        connSel = txt("هنوز DNSای انتخاب نشده؛ در تب تست یا DNS ویژه روی یکی بزن", 13f, MUT)
        connSel.layoutParams = lp(top = 6)
        p.addView(connSel)
        conn = et("یا آی‌پی DNS دلخواه خودت را بنویس").apply { setSingleLine() }
        p.addView(conn)
        val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; layoutParams = lp(top = 0) }
        row.addView(btn(" اتصال", ACC2) { connect() }, LinearLayout.LayoutParams(0, WRAP, 1f).apply { marginEnd = dp(6) })
        row.addView(btn("قطع اتصال") { disconnect() }, LinearLayout.LayoutParams(0, WRAP, 1f).apply { marginStart = dp(6) })
        p.addView(row)
        connStatus = txt("متصل نیستی (DNS پیش‌فرض گوشی)", 13f, MUT)
        connStatus.layoutParams = lp(top = 8)
        p.addView(connStatus)

        p.addView(TextView(this).apply { text = "NETWORK PERFORMANCE"; textSize = 10f; setTextColor(PURPLE); typeface = Typeface.DEFAULT_BOLD; layoutParams = lp(top = 18) })
        p.addView(lab("تست سرعت", 5))
        gauge = SpeedGauge(this).also { it.layoutParams = lp(h = dp(250), top = 6) }
        p.addView(gauge)
        phaseTv = txt("آماده", 13f, MUT).apply { gravity = Gravity.CENTER; layoutParams = lp(top = 0) }
        p.addView(phaseTv)

        val (c1, t1) = stat("پینگ"); pingTv = t1
        val (c2, t2) = stat("جیتر"); jitTv = t2
        val (c3, t3) = stat("پاسخ DNS"); dnsTv = t3
        val (c4, t4) = stat("دانلود"); dlTv = t4
        val (c5, t5) = stat("آپلود"); ulTv = t5
        val (c6, t6) = stat("سرور تست"); srvTv = t6
        p.addView(statRow(c1, c2, c3))
        p.addView(statRow(c4, c5, c6))

        speedBtn = btn("شروع تست سرعت", ACC2, 14) { speedTest() }
        p.addView(speedBtn)
        p.addView(txt("تست با سرور Cloudflare انجام می‌شود. بعد از اتصال به یک DNS، تست را بگیر تا سرعت با همان DNS سنجیده شود.", 12f, MUT)
            .apply { layoutParams = lp(top = 8) })
    }

    // ---------- نتیجه‌ی انتخاب فایل ----------
    override fun onActivityResult(req: Int, res: Int, data: Intent?) {
        if (req == 3) { if (res == RESULT_OK) go(pending, pendingName); return }
        val u: Uri = data?.data ?: return
        if (res != RESULT_OK) return
        if (req == 2) box.setText(contentResolver.openInputStream(u)?.bufferedReader()?.readText() ?: "")
    }

    // ---------- اتصال ----------
    private fun connect() {
        val typed = conn.text.toString().trim()
        val ip = if (typed.isNotEmpty()) typed else (selectedIp ?: "")
        val label = if (typed.isNotEmpty()) typed else selectedName
        if (!Regex("[0-9a-fA-F:.]+").matches(ip) || ip.none { it == '.' || it == ':' }) {
            Toast.makeText(this, "یک DNS از لیست انتخاب کن یا آی‌پی معتبر بنویس", Toast.LENGTH_SHORT).show(); return
        }
        pending = ip; pendingName = label
        val i = VpnService.prepare(this)
        if (i != null) startActivityForResult(i, 3) else go(ip, label)
    }

    private fun go(ip: String, label: String) {
        startService(Intent(this, DnsVpnService::class.java).putExtra("dns", ip))
        activeDns = ip
        connStatus.text = "متصل شد  DNS فعال: $label"
        connStatus.setTextColor(GREEN)
    }

    private fun disconnect() {
        startService(Intent(this, DnsVpnService::class.java).setAction("stop"))
        activeDns = null
        connStatus.text = "اتصال قطع شد (DNS پیش‌فرض گوشی)"
        connStatus.setTextColor(MUT)
    }

    // ---------- دامنه‌ی دستی ----------
    private fun cleanDomain(s: String): String? {
        val d = s.trim().lowercase().removePrefix("https://").removePrefix("http://")
            .substringBefore("/").substringBefore("?").trimEnd('.')
        val ok = Regex("""^(?=.{1,253}$)([a-z0-9]([a-z0-9-]{0,61}[a-z0-9])?\.)+[a-z0-9-]{2,63}$""").matches(d)
        return if (ok) d else null
    }

    private fun domainOrToast(): String? {
        val d = cleanDomain(domEt.text.toString())
        if (d == null) Toast.makeText(this, "دامنه‌ی تست معتبر نیست (مثلاً google.com)", Toast.LENGTH_SHORT).show()
        return d
    }

    private val ipRegex = Regex("""\b\d{1,3}(?:\.\d{1,3}){3}\b|[0-9a-fA-F]{0,4}(?::[0-9a-fA-F]{0,4}){2,7}""")

    private fun extractIps(text: String): List<String> =
        ipRegex.findAll(text).map { it.value }.filter { !it.contains(':') || it.any { c -> c != ':' } }.distinct().toList()

    // فیلتر IPv4/IPv6 طبق چک‌باکس‌ها (فقط از ترد UI صدا زده شود)
    private fun parse(text: String): List<String> =
        extractIps(text).filter { if (it.contains(':')) v6.isChecked else v4.isChecked }

    // ---------- منابع DNS ----------
    private fun httpText(u: String): String {
        val c = URL(u).openConnection() as HttpURLConnection
        c.connectTimeout = 10000; c.readTimeout = 25000
        return c.inputStream.bufferedReader().use { it.readText() }
    }

    private fun csv(line: String): List<String> {
        val r = ArrayList<String>(); val sb = StringBuilder(); var q = false
        for (ch in line) {
            when {
                ch == '"' -> q = !q
                ch == ',' && !q -> { r.add(sb.toString()); sb.setLength(0) }
                else -> sb.append(ch)
            }
        }
        r.add(sb.toString())
        return r
    }

    // منبع ۱: public-dns.info بر اساس کشور؛ فقط بدون خطا و پایداری ۹۰٪+، مرتب از پایدارترین
    private fun fromPublicDns(cc: String, limit: Int): List<String> {
        val lines = httpText("https://public-dns.info/nameserver/$cc.csv").lines().filter { it.isNotBlank() }
        val head = csv(lines.first())
        val ii = head.indexOf("ip_address").let { if (it < 0) 0 else it }
        val ri = head.indexOf("reliability")
        val ei = head.indexOf("error")
        val ci = head.indexOf("city")
        val oi = head.indexOf("as_org")
        val rows = lines.drop(1).map { csv(it) }.filter { r ->
            r.size > ii && (ei < 0 || r.getOrNull(ei).isNullOrBlank()) &&
                (ri < 0 || (r.getOrNull(ri)?.toDoubleOrNull() ?: 0.0) >= 0.9)
        }.sortedByDescending { r -> if (ri >= 0) (r.getOrNull(ri)?.toDoubleOrNull() ?: 0.0) else 0.0 }
        rows.forEach { r ->
            val info = listOf(ci, oi).mapNotNull { k -> r.getOrNull(k)?.trim() }
                .filter { it.isNotEmpty() }.joinToString(" · ")
            if (info.isNotEmpty()) meta[r[ii].trim()] = info
        }
        return rows.map { it[ii].trim() }.take(limit)
    }

    // منبع ۲: لیست‌های جهانی (بدون در نظر گرفتن کشور)؛ از هر لیست یک نمونه‌ی تصادفی
    private val globalLists = listOf(
        Triple("https://raw.githubusercontent.com/trickest/resolvers/main/resolvers-trusted.txt", 40, "Trickest (معتبر)"),
        Triple("https://raw.githubusercontent.com/trickest/resolvers/main/resolvers.txt", 60, "Trickest"),
        Triple("https://raw.githubusercontent.com/blacklanternsecurity/public-dns-servers/master/nameservers.txt", 60, "BlackLantern"),
        Triple("https://raw.githubusercontent.com/blechschmidt/massdns/master/lists/resolvers.txt", 40, "MassDNS"),
        Triple("https://public-dns.info/nameservers.txt", 60, "public-dns")
    )

    // خروجی: لیست آی‌پی‌ها و تعداد منابعی که جواب دادند
    private fun fromGlobal(scale: Double): Pair<List<String>, Int> {
        val all = ArrayList<String>(); var ok = 0
        for ((u, n, name) in globalLists) {
            try {
                val ips = extractIps(httpText(u)).shuffled().take((n * scale).toInt().coerceAtLeast(10))
                ips.forEach { if (!meta.containsKey(it)) meta[it] = name }
                all.addAll(ips); ok++
            } catch (e: Exception) { }
        }
        return all to ok
    }

    // منبع ۳: DNSهای معروف و آماده (همیشه در دسترس، بدون اینترنت برای دریافت)
    private fun builtin(cc: String): List<Pair<String, String>> {
        val g = listOf(
            "8.8.8.8" to "Google", "8.8.4.4" to "Google", "1.1.1.1" to "Cloudflare", "1.0.0.1" to "Cloudflare",
            "9.9.9.9" to "Quad9", "149.112.112.112" to "Quad9", "208.67.222.222" to "OpenDNS", "208.67.220.220" to "OpenDNS",
            "94.140.14.14" to "AdGuard", "94.140.15.15" to "AdGuard", "185.228.168.9" to "CleanBrowsing", "185.228.169.9" to "CleanBrowsing",
            "76.76.2.0" to "Control D", "76.76.10.0" to "Control D", "64.6.64.6" to "Verisign", "64.6.65.6" to "Verisign",
            "4.2.2.1" to "Level3", "4.2.2.2" to "Level3", "156.154.70.1" to "Neustar", "156.154.71.1" to "Neustar",
            "91.239.100.100" to "UncensoredDNS", "89.233.43.71" to "UncensoredDNS", "84.200.69.80" to "DNS.Watch", "84.200.70.40" to "DNS.Watch",
            "2001:4860:4860::8888" to "Google", "2001:4860:4860::8844" to "Google", "2606:4700:4700::1111" to "Cloudflare",
            "2606:4700:4700::1001" to "Cloudflare", "2620:fe::fe" to "Quad9", "2620:fe::9" to "Quad9",
            "2620:119:35::35" to "OpenDNS", "2a10:50c0::ad1:ff" to "AdGuard", "2a10:50c0::ad2:ff" to "AdGuard"
        )
        val local = when (cc) {
            "ir" -> listOf("178.22.122.100" to "Shecan", "185.51.200.2" to "Shecan", "78.157.42.100" to "Electro", "78.157.42.101" to "Electro",
                "185.55.226.26" to "Begzar", "185.55.225.25" to "Begzar", "5.202.100.100" to "Pishgaman", "5.202.100.101" to "Pishgaman")
            "tr" -> listOf("195.175.39.39" to "Türk Telekom", "195.175.39.40" to "Türk Telekom")
            "ru" -> listOf("77.88.8.8" to "Yandex", "77.88.8.1" to "Yandex", "77.88.8.88" to "Yandex")
            else -> emptyList()
        }
        return local + g
    }

    private fun fetchDns() {
        if (busy) return
        val d = domainOrToast() ?: return
        if (!fetching.compareAndSet(false, true)) return
        val s = src.selectedItemPosition
        val cc = countries[cty.selectedItem as String]!!
        status.text = "در حال دریافت DNS..."
        Thread {
            val cand = LinkedHashSet<String>()
            var okCount = 0
            try {
                if (s == 0 || s == 3) {
                    builtin(cc).forEach { (ip, nm) -> cand.add(ip); mainBase[ip] = nm }
                    okCount++
                }
                if (s == 0 || s == 1) {
                    runOnUiThread { status.text = "دریافت از public-dns.info (کشور)..." }
                    try { cand.addAll(fromPublicDns(cc, if (s == 0) 150 else 300)); okCount++ } catch (e: Exception) { }
                }
                if (s == 0 || s == 2) {
                    runOnUiThread { status.text = "دریافت از لیست‌های جهانی..." }
                    val (l, n) = fromGlobal(if (s == 0) 0.6 else 1.5)
                    cand.addAll(l); okCount += n
                }
                val all = cand.toList()
                runOnUiThread {
                    val list = parse(all.joinToString("\n")).take(450)
                    if (list.isEmpty()) {
                        status.text = if (okCount == 0) "دریافت لیست ناموفق بود (اینترنت را چک کن)" else "DNS مناسبی پیدا نشد"
                    } else {
                        start(list, d)
                    }
                }
            } catch (e: Exception) {
                runOnUiThread { status.text = "دریافت لیست ناموفق بود (اینترنت را چک کن)" }
            } finally {
                fetching.set(false)
            }
        }.start()
    }

    // ---------- تست لیست (برای صفحه‌ی اول و تب DNS ویژه) ----------
    private fun start(list: List<String>, d: String, t: TestTarget = mainT) {
        if (list.isEmpty()) { t.status.text = "DNS مناسبی پیدا نشد"; return }
        busy = true; t.good.clear(); t.out.removeAllViews(); t.bar.max = list.size; t.bar.progress = 0
        t.info.text = "در حال تست..."
        val to = (tmo.selectedItem as String).toInt() * 1000
        val w6 = v6.isChecked
        val pool = Executors.newFixedThreadPool((thr.selectedItem as String).toInt())
        val done = AtomicInteger()
        if (w6) pool.execute { if (!hasV6()) runOnUiThread { Toast.makeText(this, "اینترنت شما IPv6 ندارد؛ نتیجه‌ی IPv6 قابل‌اعتماد نیست", Toast.LENGTH_LONG).show() } }
        list.forEach { ip ->
            pool.execute {
                val ms = try { query(ip, d, to) } catch (e: Exception) { -1 }
                if (ms >= 0) t.good.add(ip to ms)
                val n = done.incrementAndGet()
                runOnUiThread {
                    t.bar.progress = n; t.status.text = "در حال تست..."
                    if (n == list.size) { busy = false; t.status.text = "تمام شد "; show(t) }
                }
            }
        }
        pool.shutdown()
    }

    // اشتراک فعال؟ (وارد شده و منقضی نشده)
    private fun vipActive() = vipToken != null && !vipExpired

    private fun refreshMain() {
        if (::mainT.isInitialized && !busy && mainT.good.isNotEmpty()) show(mainT)
    }

    // نتایج با «اسم» نمایش داده می‌شوند، نه آی‌پی؛ صفحه‌ی اول فقط ۲ مورد و DNS VIP حداکثر ۱۵ مورد
    private fun show(t: TestTarget = mainT) {
        t.out.removeAllViews()
        val sorted = t.good.sortedBy { it.second }
        val limited = t === mainT && !vipActive()
        val shown = if (t === mainT) sorted.take(2) else sorted.take(15)
        t.info.text = if (sorted.isEmpty()) "DNS سالمی پیدا نشد." else "سریع‌ترین‌ها اول · روی هرکدام بزنی برای اتصال انتخاب می‌شود"
        val counters = HashMap<String, Int>()
        shown.forEach { (ip, ms) ->
            val base = t.base[ip] ?: (if (t === vipT) "ویژه" else "سرور")
            val n = (counters[base] ?: 0) + 1
            counters[base] = n
            val name = "$base $n"
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                background = rip(CARD); setPadding(dp(14), dp(10), dp(14), dp(10)); layoutParams = lp(top = 8)
                isClickable = true
                setOnClickListener {
                    selectedIp = ip; selectedName = name
                    conn.setText("")
                    connSel.text = " انتخاب‌شده: $name"; connSel.setTextColor(GREEN)
                    select(3)
                    Toast.makeText(this@MainActivity, "برای اتصال انتخاب شد", Toast.LENGTH_SHORT).show()
                }
            }
            val top = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
            top.addView(TextView(this).apply {
                text = name; textSize = 15f; setTextColor(WHITE); typeface = Typeface.DEFAULT_BOLD
            }, LinearLayout.LayoutParams(0, WRAP, 1f))
            top.addView(TextView(this).apply {
                text = "$ms ms"; textSize = 14f; setTextColor(if (ms < 80) GREEN else if (ms < 200) AMBER else RED)
                layoutDirection = View.LAYOUT_DIRECTION_LTR
            })
            row.addView(top)
            val m = if (t === mainT) t.meta[ip] else null
            if (!m.isNullOrBlank() && m != base) row.addView(txt(m, 12f, MUT))
            t.out.addView(row)
        }
        if (limited && sorted.size > shown.size) {
            val c = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL; background = bg(CARD, 12, ACC2)
                setPadding(dp(14), dp(12), dp(14), dp(12)); layoutParams = lp(top = 10)
            }
            c.addView(txt(" DNSهای بیشتری پیدا شد. برای دیدن همه‌ی آن‌ها وارد اکانت شو.", 13f))
            c.addView(btn(" ورود به اکانت", ACC2, 10) { select(2) })
            t.out.addView(c)
        }
    }

    // ======================= تب «DNS ویژه» (اشتراکی) =======================
    private inner class TestTarget(
        val good: CopyOnWriteArrayList<Pair<String, Int>>, val out: LinearLayout, val bar: ProgressBar,
        val status: TextView, val info: TextView, val meta: ConcurrentHashMap<String, String>,
        val base: ConcurrentHashMap<String, String>
    )

    private lateinit var mainT: TestTarget
    private lateinit var vipT: TestTarget
    private val vipGood = CopyOnWriteArrayList<Pair<String, Int>>()
    private val vipMeta = ConcurrentHashMap<String, String>()

    private lateinit var vLogin: LinearLayout
    private lateinit var vAcc: LinearLayout
    private lateinit var vUser: EditText
    private lateinit var vPass: EditText
    private lateinit var vMsg: TextView
    private lateinit var vStat: TextView
    private lateinit var vRegion: Spinner
    private lateinit var vAdminBtn: Button
    private lateinit var vBar: ProgressBar
    private lateinit var vStatus: TextView
    private lateinit var vInfo: TextView
    private lateinit var vOut: LinearLayout

    private val vipPrefs by lazy { getSharedPreferences("vip", MODE_PRIVATE) }
    private var vipToken: String? = null
    private var vipUser = ""
    private var vipRole = ""
    private var vipPlan = ""
    private var vipExp = 0L            // پایان اشتراک (ثانیه، ساعت سرور)
    private var vipSkew = 0L           // ساعت سرور منهای ساعت گوشی (ثانیه)
    private var vipExpired = false
    private var vipLastSync = 0L
    private var vipRegions: Map<String, List<String>> = emptyMap()
    private var vipKeys: List<String> = emptyList()
    private val vipRegionNames = mapOf(
        "IR" to "ایران", "Global" to "جهانی", "Regional" to "منطقه‌ای", "CA" to "کانادا", "CN" to "چین",
        "EU" to "اروپا", "HK" to "هنگ‌کنگ", "ID" to "اندونزی", "JP" to "ژاپن", "KR" to "کره", "MO" to "ماکائو",
        "MY" to "مالزی", "RU" to "روسیه", "SG" to "سنگاپور", "TH" to "تایلند", "TW" to "تایوان", "US" to "آمریکا"
    )

    private fun buildVipPage(p: LinearLayout) {
        // --- فرم ورود ---
        vLogin = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        vLogin.addView(lab(" ورود به DNS VIP (اشتراکی)", 6))
        vUser = et("نام کاربری").apply { setSingleLine(); inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS }
        vPass = et("رمز عبور").apply { setSingleLine(); inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD }
        vLogin.addView(vUser)
        val passRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        passRow.addView(vPass, LinearLayout.LayoutParams(0, WRAP, 1f))
        lateinit var passToggle: Button
        passToggle = btn(" نمایش", CARD2, 8) {
            val showing = (vPass.inputType and InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD) == InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD
            val cursor = vPass.selectionStart.coerceAtLeast(0)
            vPass.inputType = if (showing)
                InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
            else
                InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD
            vPass.setSelection(cursor.coerceAtMost(vPass.text.length))
            passToggle.text = if (showing) " نمایش" else " مخفی"
        }
        passRow.addView(passToggle, LinearLayout.LayoutParams(WRAP, WRAP).apply { marginStart = dp(6) })
        vLogin.addView(passRow)
        val r1 = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        r1.addView(btn(" ورود", ACC2) { vipLogin() }, LinearLayout.LayoutParams(0, WRAP, 1f).apply { marginEnd = dp(6) })
        r1.addView(btn(" خرید اشتراک") { openLink(VIP_BUY) }, LinearLayout.LayoutParams(0, WRAP, 1f).apply { marginStart = dp(6) })
        vLogin.addView(r1)
        vMsg = txt("", 13f, MUT); vMsg.layoutParams = lp(top = 8)
        vLogin.addView(vMsg)
        vLogin.addView(txt("با اولین ورود، مدت اشتراک (روزانه یا ماهانه) شروع می‌شود.", 12f, MUT).apply { layoutParams = lp(top = 6) })
        p.addView(vLogin)

        // --- بعد از ورود ---
        vAcc = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; visibility = View.GONE }
        vStat = txt("", 13f).apply {
            background = bg(CARD, 16, CARD2); setPadding(dp(12), dp(10), dp(12), dp(10)); layoutParams = lp(top = 2)
        }
        vAcc.addView(vStat)
        val r2 = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; layoutParams = lp(top = 0) }
        r2.addView(btn(" بروزرسانی", CARD2, 8) { vipFetch() }, LinearLayout.LayoutParams(0, WRAP, 1f).apply { marginEnd = dp(4) })
        r2.addView(btn(" تمدید", CARD2, 8) { openLink(VIP_BUY) }, LinearLayout.LayoutParams(0, WRAP, 1f).apply { marginStart = dp(4); marginEnd = dp(4) })
        r2.addView(btn(" خروج", CARD2, 8) { vipLogout() }, LinearLayout.LayoutParams(0, WRAP, 1f).apply { marginStart = dp(4) })
        vAcc.addView(r2)
        vAdminBtn = btn(" پنل مدیریت اشتراک‌ها", ACC2, 8) { openLink(VIP_ADMIN) }
        vAdminBtn.visibility = View.GONE
        vAcc.addView(vAdminBtn)
        vRegion = spin(listOf("—"))
        vAcc.addView(vRegion)
        vAcc.addView(btn(" تست و نمایش DNSهای سالم", ACC2, 8) { vipTest() })
        vBar = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply {
            progressTintList = ColorStateList.valueOf(ACC); layoutParams = lp(top = 8)
        }
        vAcc.addView(vBar)
        vStatus = txt("آماده", 13f); vStatus.layoutParams = lp(top = 2)
        vAcc.addView(vStatus)
        vInfo = txt("بعد از تست، DNSهای سالم با ms اینجا نشان داده می‌شوند", 12f, MUT)
        vInfo.layoutParams = lp(top = 6)
        vAcc.addView(vInfo)
        vOut = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val sv = ScrollView(this).apply { addView(vOut); overScrollMode = View.OVER_SCROLL_NEVER }
        vAcc.addView(sv, LinearLayout.LayoutParams(MATCH, 0, 1f).apply { topMargin = dp(4) })
        p.addView(vAcc, LinearLayout.LayoutParams(MATCH, 0, 1f))
    }

    private fun vipMsg(t: String, color: Int = MUT) { vMsg.text = t; vMsg.setTextColor(color) }

    private fun vipErr(e: String): String = when (e) {
        "bad_credentials" -> "نام کاربری یا رمز اشتباه است"
        "expired" -> "اشتراک تمام شده؛ برای تمدید اقدام کن"
        "disabled" -> "این حساب غیرفعال شده است"
        "rate_limited" -> "تلاش ناموفق زیاد بود؛ چند دقیقه بعد دوباره امتحان کن"
        "auth" -> "نشست تمام شده؛ دوباره وارد شو"
        "device_limit" -> "ظرفیت دستگاه‌های این اشتراک تکمیل شده است"
        "device_not_allowed" -> "این دستگاه برای این اشتراک مجاز نیست"
        else -> "خطای سرور اشتراک"
    }

    private fun vipCall(action: String, vararg kv: Pair<String, Any>): JSONObject {
        val body = JSONObject()
        kv.forEach { body.put(it.first, it.second) }
        val c = URL("$VIP_API?a=$action").openConnection() as HttpURLConnection
        c.requestMethod = "POST"; c.doOutput = true; c.connectTimeout = 10000; c.readTimeout = 15000
        c.setRequestProperty("Content-Type", "application/json; charset=utf-8")
        c.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
        val code = c.responseCode
        val stream = if (code in 200..299) c.inputStream else c.errorStream
        val text = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() } ?: ""
        return JSONObject(text)
    }

    // شناسه پایدار دستگاه برای محدودیت تعداد دستگاه در سمت سرور
    private fun vipDeviceId(): String {
        val androidId = Settings.Secure.getString(contentResolver, Settings.Secure.ANDROID_ID) ?: "unknown"
        val digest = MessageDigest.getInstance("SHA-256").digest(androidId.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }

    private fun vipLogin() {
        val u = vUser.text.toString().trim()
        val pw = vPass.text.toString()
        if (u.isEmpty() || pw.isEmpty()) { vipMsg("نام کاربری و رمز را وارد کن", RED); return }
        vipMsg("در حال ورود...")
        Thread {
            try {
                val r = vipCall("login", "username" to u, "password" to pw, "device_id" to vipDeviceId())
                runOnUiThread {
                    if (r.optBoolean("ok")) {
                        vipToken = r.getString("token")
                        vipPrefs.edit().putString("token", vipToken).apply()
                        vPass.setText("")
                        vipMsg("")
                        vipSync(r)
                        vipRender()
                        vipFetch()
                    } else {
                        vipMsg(vipErr(r.optString("err")), RED)
                    }
                }
            } catch (e: Exception) {
                runOnUiThread { vipMsg("سرور اشتراک در دسترس نیست (اینترنت یا آدرس سرور را چک کن)", RED) }
            }
        }.start()
    }

    private fun vipSync(r: JSONObject) {
        vipUser = r.optString("user", vipUser)
        vipRole = r.optString("role", vipRole)
        vipPlan = r.optString("plan", vipPlan)
        vipExp = r.optLong("expires_at", 0L)
        val now = r.optLong("now", 0L)
        if (now > 0) vipSkew = now - System.currentTimeMillis() / 1000
    }

    // لیست DNS را هر بار تازه از سرور می‌گیرد؛ پس اعتبار اشتراک همان لحظه چک می‌شود
    private fun vipFetch(after: (() -> Unit)? = null) {
        val tk = vipToken ?: return
        Thread {
            try {
                val r = vipCall("dns", "token" to tk)
                runOnUiThread {
                    val err = r.optString("err")
                    if (r.optBoolean("ok")) {
                        vipSync(r); vipExpired = false
                        vipSetRegions(r.optJSONObject("regions"))
                        vipLastSync = System.currentTimeMillis()
                        vipRender()
                        after?.invoke()
                    } else if (err == "expired") {
                        vipSync(r); vipExpired = true; vipRegions = emptyMap(); vipKeys = emptyList()
                        vipRender()
                        Toast.makeText(this, vipErr(err), Toast.LENGTH_LONG).show()
                    } else if (err == "auth" || err == "disabled") {
                        vipLogout(false, vipErr(err))
                    } else {
                        Toast.makeText(this, vipErr(err), Toast.LENGTH_SHORT).show()
                    }
                }
            } catch (e: Exception) {
                runOnUiThread { Toast.makeText(this, "سرور اشتراک در دسترس نیست", Toast.LENGTH_SHORT).show() }
            }
        }.start()
    }

    private fun vipSetRegions(obj: JSONObject?) {
        val m = LinkedHashMap<String, List<String>>()
        if (obj != null) {
            obj.keys().forEach { k ->
                val a = obj.optJSONArray(k) ?: return@forEach
                val l = ArrayList<String>()
                for (i in 0 until a.length()) l.add(a.getString(i))
                m[k] = l
            }
        }
        vipRegions = m
        vipKeys = m.keys.toList()
        vipBase.clear()
        m.forEach { (k, l) -> val nm = vipRegionNames[k] ?: k; l.forEach { ip -> vipBase[ip] = nm } }
        val items = listOf("همه") + vipKeys.map { vipRegionNames[it] ?: it }
        val keep = vRegion.selectedItemPosition
        vRegion.adapter = styled(items)
        vRegion.setSelection(if (keep in items.indices) keep else 0)
    }

    private fun fmtRemain(sec: Long): String {
        if (sec <= 0) return "کمتر از یک دقیقه"
        val d = sec / 86400; val h = sec % 86400 / 3600; val m = sec % 3600 / 60
        return if (d > 0) "$d روز و $h ساعت" else if (h > 0) "$h ساعت و $m دقیقه" else "$m دقیقه"
    }

    private fun vipRender() {
        val logged = vipToken != null
        vLogin.visibility = if (logged) View.GONE else View.VISIBLE
        vAcc.visibility = if (logged) View.VISIBLE else View.GONE
        refreshMain()
        if (!logged) return
        vAdminBtn.visibility = if (vipRole == "admin") View.VISIBLE else View.GONE
        val plan = when (vipPlan) { "daily" -> "روزانه"; "monthly" -> "ماهانه"; "custom" -> "دلخواه"; "admin" -> "مدیر"; else -> vipPlan }
        vStat.text = when {
            vipExpired -> " $vipUser\n اشتراک $plan تمام شده؛ برای تمدید روی «تمدید» بزن"
            vipRole == "admin" -> " $vipUser · مدیر (بدون محدودیت زمانی)"
            else -> " $vipUser · اشتراک $plan\n⏳ باقی‌مانده: " + fmtRemain(vipExp - (System.currentTimeMillis() / 1000 + vipSkew))
        }
        vStat.setTextColor(if (vipExpired) RED else WHITE)
    }

    private fun vipOnOpen() {
        if (vipToken != null && System.currentTimeMillis() - vipLastSync > 60_000) vipFetch() else vipRender()
    }

    private fun vipTest() {
        if (busy) return
        if (vipExpired) { Toast.makeText(this, vipErr("expired"), Toast.LENGTH_SHORT).show(); return }
        val d = domainOrToast() ?: return
        vStatus.text = "در حال بررسی اشتراک..."
        vipFetch {
            val key = vipKeys.getOrNull(vRegion.selectedItemPosition - 1)
            val all = if (key == null) vipRegions.values.flatten() else vipRegions[key].orEmpty()
            val list = all.filter { if (it.contains(':')) v6.isChecked else v4.isChecked }.distinct()
            start(list, d, vipT)
        }
    }

    private fun vipLogout(server: Boolean = true, msg: String? = null) {
        val tk = vipToken
        if (server && tk != null) Thread { try { vipCall("logout", "token" to tk) } catch (e: Exception) { } }.start()
        vipToken = null; vipExpired = false; vipRole = ""; vipRegions = emptyMap(); vipKeys = emptyList()
        vipPrefs.edit().remove("token").apply()
        vipGood.clear(); vipMeta.clear(); vipBase.clear(); vOut.removeAllViews()
        vInfo.text = "بعد از تست، DNSهای سالم با ms اینجا نشان داده می‌شوند"
        vStatus.text = "آماده"
        vipRender()
        if (msg != null) vipMsg(msg, RED)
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

    // ---------- تست سرعت (مثل Speedtest: پینگ، دانلود، آپلود) ----------
    private fun speedTest() {
        if (speedBusy.get()) { speedCancel = true; phaseTv.text = "در حال توقف..."; return }
        speedBusy.set(true); speedCancel = false
        speedBtn.text = "توقف تست"
        listOf(pingTv, jitTv, dnsTv, dlTv, ulTv, srvTv).forEach { it.text = "—" }
        gauge.reset("ms", AMBER)
        val dnsIp = activeDns
        Thread {
            var err: String? = null
            try {
                // سرعت پاسخ DNS انتخاب‌شده
                if (dnsIp != null) {
                    val ms = try { query(dnsIp, "speed.cloudflare.com", 3000) } catch (e: Exception) { -1 }
                    runOnUiThread { dnsTv.text = if (ms >= 0) "$ms ms" else "ناموفق" }
                } else {
                    runOnUiThread { dnsTv.text = "پیش‌فرض" }
                }

                // پینگ و جیتر (درخواست اول برای گرم‌شدن اتصال حساب نمی‌شود)
                runOnUiThread { phaseTv.text = "سنجش پینگ..." }
                val pings = ArrayList<Int>()
                var colo = ""
                for (i in 0 until 9) {
                    if (speedCancel) break
                    val c = URL("https://speed.cloudflare.com/__down?bytes=0").openConnection() as HttpURLConnection
                    c.connectTimeout = 6000; c.readTimeout = 6000; c.useCaches = false
                    val t0 = System.nanoTime()
                    c.inputStream.use { s -> val bb = ByteArray(512); while (s.read(bb) >= 0) { } }
                    val ms = ((System.nanoTime() - t0) / 1_000_000).toInt()
                    if (i == 0) {
                        colo = c.getHeaderField("cf-meta-colo") ?: ""
                    } else {
                        pings.add(ms)
                        runOnUiThread { gauge.update(ms.toFloat(), "ms", AMBER) }
                    }
                }
                if (speedCancel) return@Thread
                if (pings.isEmpty()) throw Exception("no ping")
                val best = pings.minOrNull() ?: 0
                var jit = 0.0
                for (k in 1 until pings.size) jit += Math.abs(pings[k] - pings[k - 1]).toDouble()
                jit = if (pings.size > 1) jit / (pings.size - 1) else 0.0
                val srv = if (colo.isNotEmpty()) "Cloudflare $colo" else "Cloudflare"
                runOnUiThread {
                    pingTv.text = "$best ms"
                    jitTv.text = String.format(Locale.US, "%.0f ms", jit)
                    srvTv.text = srv
                }

                // دانلود
                runOnUiThread { phaseTv.text = "تست دانلود..."; gauge.reset("Mbps", ACC) }
                val dl = measure(false, 8, ACC)
                if (speedCancel) return@Thread
                if (dl <= 0.0) throw Exception("no download")
                runOnUiThread { dlTv.text = String.format(Locale.US, "%.1f Mbps", dl); gauge.update(dl.toFloat(), "Mbps", ACC) }

                // آپلود
                runOnUiThread { phaseTv.text = "تست آپلود..."; gauge.reset("Mbps", PURPLE) }
                val ul = measure(true, 8, PURPLE)
                if (speedCancel) return@Thread
                if (ul <= 0.0) throw Exception("no upload")
                runOnUiThread { ulTv.text = String.format(Locale.US, "%.1f Mbps", ul); gauge.update(ul.toFloat(), "Mbps", PURPLE) }
            } catch (e: Exception) {
                if (!speedCancel) err = "تست ناموفق بود (اینترنت را چک کن)"
            } finally {
                speedBusy.set(false)
                val er = err
                val cancelled = speedCancel
                runOnUiThread {
                    speedBtn.text = "شروع تست سرعت"
                    phaseTv.text = er ?: if (cancelled) "متوقف شد" else "تمام شد "
                }
            }
        }.start()
    }

    // چند اتصال هم‌زمان؛ ۱.۵ ثانیه‌ی اول (گرم‌شدن) از میانگین نهایی کم می‌شود
    private fun measure(up: Boolean, secs: Int, color: Int): Double {
        val total = AtomicLong()
        val stop = AtomicBoolean(false)
        val conns = CopyOnWriteArrayList<HttpURLConnection>()
        val chunk = ByteArray(65536).also { Random.nextBytes(it) }
        val workers = (0 until 4).map {
            Thread {
                val buf = ByteArray(65536)
                while (!stop.get()) {
                    var cur: HttpURLConnection? = null
                    try {
                        if (up) {
                            val size = 12_000_000
                            val c = URL("https://speed.cloudflare.com/__up").openConnection() as HttpURLConnection
                            cur = c
                            c.requestMethod = "POST"; c.doOutput = true; c.useCaches = false
                            c.connectTimeout = 6000; c.readTimeout = 10000
                            c.setFixedLengthStreamingMode(size)
                            c.setRequestProperty("Content-Type", "application/octet-stream")
                            conns.add(c)
                            c.outputStream.use { o ->
                                var sent = 0
                                while (sent < size && !stop.get()) {
                                    val n = minOf(chunk.size, size - sent)
                                    o.write(chunk, 0, n); sent += n; total.addAndGet(n.toLong())
                                }
                            }
                            if (!stop.get()) c.inputStream.use { s -> while (s.read(buf) >= 0) { } }
                        } else {
                            val c = URL("https://speed.cloudflare.com/__down?bytes=25000000").openConnection() as HttpURLConnection
                            cur = c
                            c.connectTimeout = 6000; c.readTimeout = 6000; c.useCaches = false
                            conns.add(c)
                            c.inputStream.use { s ->
                                while (!stop.get()) {
                                    val n = s.read(buf)
                                    if (n < 0) break
                                    total.addAndGet(n.toLong())
                                }
                            }
                        }
                    } catch (e: Exception) {
                        if (!stop.get()) { try { Thread.sleep(300) } catch (x: Exception) { } }
                    } finally {
                        try { cur?.disconnect() } catch (x: Exception) { }
                    }
                }
            }.also { t -> t.isDaemon = true; t.start() }
        }

        val start = System.nanoTime()
        val end = start + secs * 1_000_000_000L
        var lastT = start; var lastB = 0L
        var warmB = -1L; var warmT = 0L
        var live = 0.0
        var endT = start; var endB = 0L
        while (true) {
            try { Thread.sleep(150) } catch (e: InterruptedException) { break }
            val now = System.nanoTime(); val b = total.get()
            endT = now; endB = b
            if (speedCancel || now >= end) break
            val dt = (now - lastT) / 1e9
            val inst = (b - lastB) * 8.0 / dt / 1e6
            live = if (live == 0.0) inst else live * 0.6 + inst * 0.4
            lastT = now; lastB = b
            if (warmB < 0 && now - start >= 1_500_000_000L) { warmB = b; warmT = now }
            val lv = live.toFloat()
            runOnUiThread { gauge.update(lv, "Mbps", color) }
        }
        stop.set(true)
        for (c in conns) { try { c.disconnect() } catch (e: Exception) { } }
        workers.forEach { try { it.join(500) } catch (e: Exception) { } }
        if (speedCancel) return 0.0
        return if (warmB >= 0 && endT > warmT) (endB - warmB) * 8.0 / ((endT - warmT) / 1e9) / 1e6
        else endB * 8.0 / ((endT - start) / 1e9) / 1e6
    }
}

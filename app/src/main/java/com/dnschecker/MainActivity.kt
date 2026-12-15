package com.dnschecker

import android.app.Activity
import android.content.*
import android.content.res.ColorStateList
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.net.Uri
import android.net.VpnService
import android.os.Build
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
    // ---------- زبان و تم: هر دو خودکار از روی تنظیمات گوشی (دکمه‌ی انتخاب ندارد) ----------
    private var isFa: Boolean = true
    private fun L(fa: String, en: String) = if (isFa) fa else en
    private var isDark = true

    private var BG = 0
    private var CARD = 0
    private var CARD2 = 0
    private var ACC = 0
    private var ACC2 = 0
    private var GREEN = 0
    private var AMBER = 0
    private var PURPLE = 0
    private var RED = 0
    private var MUT = 0
    private var TXT = 0          // رنگ نوشته‌ی روی پس‌زمینه و کارت‌ها
    private var STROKE = 0
    private var RIPPLE = 0
    private val WHITE = Color.WHITE   // فقط برای نوشته‌ی روی دکمه‌های رنگی/گرادیانی و کارت اصلی

    private fun initTheme() {
        isDark = (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) != Configuration.UI_MODE_NIGHT_NO
        if (isDark) {
            BG = Color.parseColor("#070B18"); CARD = Color.parseColor("#10182B"); CARD2 = Color.parseColor("#1A2944")
            ACC = Color.parseColor("#35E0FF"); ACC2 = Color.parseColor("#1768E8"); GREEN = Color.parseColor("#34D399")
            AMBER = Color.parseColor("#FBBF24"); PURPLE = Color.parseColor("#A66BFF"); RED = Color.parseColor("#F87171")
            MUT = Color.parseColor("#91A4C7"); TXT = Color.WHITE; STROKE = Color.parseColor("#263B61"); RIPPLE = 0x33FFFFFF
        } else {
            BG = Color.parseColor("#EEF3FA"); CARD = Color.parseColor("#FFFFFF"); CARD2 = Color.parseColor("#E4EBF7")
            ACC = Color.parseColor("#0B7FA3"); ACC2 = Color.parseColor("#1768E8"); GREEN = Color.parseColor("#0E9F6E")
            AMBER = Color.parseColor("#D97706"); PURPLE = Color.parseColor("#7C3AED"); RED = Color.parseColor("#DC2626")
            MUT = Color.parseColor("#5B6B8C"); TXT = Color.parseColor("#0F172A"); STROKE = Color.parseColor("#D3DCEC"); RIPPLE = 0x22000000
        }
    }
    private val MATCH = ViewGroup.LayoutParams.MATCH_PARENT
    private val WRAP = ViewGroup.LayoutParams.WRAP_CONTENT

    // ---------- ویوها ----------
    private lateinit var box: EditText
    private lateinit var ispTv: TextView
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
    private val countryList = listOf(
        Triple("ترکیه", "Turkey", "tr"), Triple("ایران", "Iran", "ir"), Triple("آلمان", "Germany", "de"),
        Triple("هلند", "Netherlands", "nl"), Triple("ارمنستان", "Armenia", "am"), Triple("گرجستان", "Georgia", "ge"),
        Triple("امارات", "UAE", "ae"), Triple("عراق", "Iraq", "iq"), Triple("آمریکا", "USA", "us"),
        Triple("انگلیس", "UK", "gb"), Triple("فرانسه", "France", "fr"), Triple("روسیه", "Russia", "ru")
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
        RippleDrawable(ColorStateList.valueOf(RIPPLE), bg(color, r), null)

    private fun lab(t: String, top: Int = 14) = TextView(this).apply {
        text = t; textSize = 13f; setTextColor(MUT); layoutParams = lp(top = top)
    }

    private fun btn(t: String, color: Int = CARD2, top: Int = 10, f: () -> Unit) = Button(this).apply {
        text = t; setTextColor(if (color == ACC2) WHITE else TXT); isAllCaps = false; textSize = 14f
        background = if (color == ACC2) neonGradient(16) else rip(color, 16)
        elevation = dp(if (color == ACC2) 5 else 1).toFloat()
        minHeight = 0; minimumHeight = dp(44); minWidth = 0; minimumWidth = 0
        setPadding(dp(12), dp(8), dp(12), dp(8))
        layoutParams = lp(top = top)
        setOnClickListener { f() }
    }

    private fun chip(t: String, f: () -> Unit) = Button(this).apply {
        text = t; setTextColor(TXT); isAllCaps = false; textSize = 11f
        background = rip(CARD2, 10)
        minHeight = 0; minimumHeight = dp(34); minWidth = 0; minimumWidth = 0
        setPadding(dp(12), dp(4), dp(12), dp(4))
        setOnClickListener { f() }
    }

    private fun et(h: String) = EditText(this).apply {
        hint = h; setHintTextColor(MUT); setTextColor(TXT); textSize = 14f
        background = bg(CARD, 16, CARD2); setPadding(dp(12), dp(10), dp(12), dp(10))
        layoutDirection = View.LAYOUT_DIRECTION_LTR; textDirection = View.TEXT_DIRECTION_LTR
        layoutParams = lp(top = 8)
    }

    private fun styled(items: List<String>): ArrayAdapter<String> =
        object : ArrayAdapter<String>(this@MainActivity, android.R.layout.simple_spinner_dropdown_item, items) {
            override fun getView(position: Int, convertView: View?, parent: ViewGroup): View =
                (super.getView(position, convertView, parent) as TextView).apply { setTextColor(TXT) }

            override fun getDropDownView(position: Int, convertView: View?, parent: ViewGroup): View =
                (super.getDropDownView(position, convertView, parent) as TextView).apply {
                    setTextColor(TXT); setBackgroundColor(CARD)
                }
        }

    private fun spin(items: List<String>, def: Int = 0) = Spinner(this).apply {
        adapter = styled(items)
        setSelection(def)
        background = bg(CARD, 12, CARD2)
        layoutParams = lp(top = 6)
    }

    private fun txt(t: String, size: Float = 14f, color: Int = TXT) = TextView(this).apply {
        text = t; textSize = size; setTextColor(color)
    }

    private fun newPage(): Pair<ScrollView, LinearLayout> {
        val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(0, dp(2), 0, dp(28)) }
        val sv = ScrollView(this).apply { addView(col); overScrollMode = View.OVER_SCROLL_NEVER }
        return sv to col
    }

    private fun stat(title: String): Pair<LinearLayout, TextView> {
        val v = TextView(this).apply {
            text = "—"; textSize = 16f; setTextColor(TXT); typeface = Typeface.DEFAULT_BOLD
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
        catch (e: Exception) { Toast.makeText(this, L("لینک باز نشد", "Couldn't open the link"), Toast.LENGTH_SHORT).show() }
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
            b.setTextColor(if (k == i) WHITE else TXT)
        }
        if (i == 2) vipOnOpen()
    }

    // ---------- ساخت صفحه ----------
    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        isFa = Lang.isFa(this)
        initTheme()
        window.decorView.layoutDirection = if (isFa) View.LAYOUT_DIRECTION_RTL else View.LAYOUT_DIRECTION_LTR
        window.statusBarColor = BG
        window.navigationBarColor = BG
        if (!isDark) {
            var fl = window.decorView.systemUiVisibility or View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR
            if (Build.VERSION.SDK_INT >= 26) fl = fl or View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR
            window.decorView.systemUiVisibility = fl
        }
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; setBackgroundColor(BG); setPadding(dp(12), dp(10), dp(12), 0)
        }
        setContentView(root)

        // کادر بالا: نام برنامه + دکمه‌ی «سایت» و «تلگرام» (فقط اسم، بدون آدرس)
        val head = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            background = bg(CARD, 20, STROKE); setPadding(dp(14), dp(10), dp(10), dp(10)); elevation = dp(3).toFloat()
        }
        head.addView(TextView(this).apply {
            text = "EZZDNS-GAMING"; textSize = 17f; setSingleLine(); setTextColor(ACC); typeface = Typeface.create("sans-serif-black", Typeface.BOLD)
        }, LinearLayout.LayoutParams(0, WRAP, 1f))
        head.addView(Button(this).apply {
            text = if (isFa) "EN" else "فارسی"; setTextColor(TXT); isAllCaps = false; textSize = 10f; setSingleLine()
            typeface = Typeface.DEFAULT_BOLD
            background = rip(CARD2, 12)
            minHeight = 0; minimumHeight = dp(38); minWidth = 0; minimumWidth = dp(40)
            setPadding(dp(8), dp(6), dp(8), dp(6))
            setOnClickListener { Lang.set(this@MainActivity, !isFa); this@MainActivity.recreate() }
        }, LinearLayout.LayoutParams(WRAP, WRAP).apply { marginStart = dp(8) })
        head.addView(linkBtn(L(" سایت", "Website"), "https://ezzdigi.com"),
            LinearLayout.LayoutParams(WRAP, WRAP).apply { marginStart = dp(6) })
        head.addView(linkBtn(L(" کانال تلگرام", "TG Channel"), "https://t.me/ezzdigii"),
            LinearLayout.LayoutParams(WRAP, WRAP).apply { marginStart = dp(4) })
        head.addView(linkBtn(L(" اینستاگرام", "Instagram"), "https://instagram.com/ezzdigi"),
            LinearLayout.LayoutParams(WRAP, WRAP).apply { marginStart = dp(4) })
        head.addView(linkBtn(L(" پشتیبانی تلگرام", "TG Support"), "https://t.me/ezzgametm"),
            LinearLayout.LayoutParams(WRAP, WRAP).apply { marginStart = dp(4) })
        root.addView(head, lp())

        // نوار تب‌ها
        val tabRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; setPadding(0, dp(12), 0, dp(10)) }
        val titles = listOf(L("تست", "Test"), L("ورودی", "Input"), "DNS VIP", L("اتصال/سرعت", "Connect"), L("آموزش", "Guide"))
        tabBtns = titles.mapIndexed { i, t ->
            Button(this).apply {
                text = t; isAllCaps = false; textSize = 10f; setSingleLine(); typeface = Typeface.DEFAULT_BOLD
                if (Build.VERSION.SDK_INT >= 26) setAutoSizeTextTypeUniformWithConfiguration(8, 11, 1, android.util.TypedValue.COMPLEX_UNIT_SP)
                minHeight = 0; minimumHeight = dp(46); minWidth = 0; minimumWidth = 0
                setPadding(dp(4), dp(4), dp(4), dp(4))
                setOnClickListener { select(i) }
            }
        }
        val tabW = floatArrayOf(0.8f, 0.85f, 1.1f, 1.2f, 0.9f)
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
        val (sv5, p5) = newPage()
        pages = listOf(main, sv2, vipPage, sv3, sv5)
        pages.forEach { frame.addView(it, FrameLayout.LayoutParams(MATCH, MATCH)) }

        buildMainPage(main)
        buildInputPage(p2)
        buildVipPage(vipPage)
        buildConnectPage(p3)
        buildGuidePage(p5)
        mainT = TestTarget(good, out, bar, status, listInfo, meta, mainBase)
        vipT = TestTarget(vipGood, vOut, vBar, vStatus, vInfo, vipMeta, vipBase)
        vipToken = vipPrefs.getString("token", null)
        vipRender()
        select(0)
        if (vipToken != null) vipFetch()
        detectIsp()
        if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED)
            requestPermissions(arrayOf(android.Manifest.permission.POST_NOTIFICATIONS), 10)
        UpdateCheck.schedule(this)
        checkUpdate()
    }

    override fun onRequestPermissionsResult(req: Int, perms: Array<out String>, res: IntArray) {
        super.onRequestPermissionsResult(req, perms, res)
        if (req == 10) checkUpdate()
    }

    // ---------- اعلان و پیام نسخه‌ی جدید ----------
    private fun checkUpdate() {
        Thread {
            val u = UpdateCheck.fetch(this) ?: return@Thread
            UpdateCheck.notifyIfNew(this, u)
            if (UpdateCheck.shouldPrompt(this, u)) runOnUiThread {
                if (isFinishing) return@runOnUiThread
                UpdateCheck.markPrompted(this, u)
                val msg = L("نسخه‌ی ${u.name} آماده‌ی دانلود است.", "Version ${u.name} is ready to download.") +
                    (if (u.notes.isNotEmpty()) "\n\n" + u.notes else "")
                android.app.AlertDialog.Builder(this)
                    .setTitle(L("به‌روزرسانی جدید", "New update"))
                    .setMessage(msg)
                    .setPositiveButton(L("دانلود", "Download")) { _, _ -> openLink(u.url) }
                    .setNegativeButton(L("بعداً", "Later"), null)
                    .show()
            }
        }.start()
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
            text = "  PERFORMANCE CENTER"; textSize = 10f; setTextColor(Color.parseColor("#35E0FF")); typeface = Typeface.DEFAULT_BOLD
        })
        hero.addView(TextView(this).apply {
            text = "DNS GAMING"; textSize = 25f; setTextColor(WHITE); typeface = Typeface.create("sans-serif-black", Typeface.BOLD)
            layoutParams = lp(top = 5)
        })
        hero.addView(TextView(this).apply {
            text = L("پیدا کردن DNS سریع‌تر؛ پینگ کمتر، اتصال پایدارتر", "Find a faster DNS: lower ping, more stable connection"); textSize = 12f; setTextColor(Color.parseColor("#C0D2F2"))
            layoutParams = lp(top = 3)
        })
        ispTv = TextView(this).apply {
            textSize = 12f; setTextColor(Color.parseColor("#9FE8FF")); typeface = Typeface.DEFAULT_BOLD
            layoutParams = lp(top = 8); setOnClickListener { detectIsp() }
        }
        hero.addView(ispTv)
        p.addView(hero)
        p.addView(TextView(this).apply {
            text = L("تنظیمات تست و انتخاب سرور", "Test settings & server selection"); textSize = 13f; setTextColor(ACC); typeface = Typeface.DEFAULT_BOLD
            layoutParams = lp(top = 14)
        })
        v4 = CheckBox(this).apply { text = "IPv4"; isChecked = true; setTextColor(TXT) }
        v6 = CheckBox(this).apply { text = "IPv6"; isChecked = true; setTextColor(TXT) }
        p.addView(LinearLayout(this).apply { layoutParams = lp(top = 2); addView(v4); addView(v6) })

        // منبع + کشور
        src = spin(listOf(L(" همه‌ی منابع", "All sources"), L("public-dns (کشور)", "public-dns (country)"), L("لیست‌های جهانی", "Global lists"), L("DNS معروف", "Popular DNS")))
        cty = spin(countryList.map { L(it.first, it.second) })
        val sRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; layoutParams = lp(top = 0) }
        sRow.addView(src, LinearLayout.LayoutParams(0, WRAP, 1f).apply { marginEnd = dp(6); topMargin = dp(6) })
        sRow.addView(cty, LinearLayout.LayoutParams(0, WRAP, 1f).apply { marginStart = dp(6); topMargin = dp(6) })
        p.addView(sRow)
        p.addView(btn(L(" دریافت DNS سالم و تست", "Fetch healthy DNS & test"), ACC2, 8) { fetchDns() })

        bar = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply {
            progressTintList = ColorStateList.valueOf(ACC); layoutParams = lp(top = 8)
        }
        p.addView(bar)
        status = txt(L("آماده", "Ready"), 13f); status.layoutParams = lp(top = 2)
        p.addView(status)

        // سرتیتر نتایج
        listInfo = txt(L("DNSهای سالم با رنگ کیفیت اینجا نشان داده می‌شوند", "Healthy DNS with a quality color will appear here"), 12f, MUT)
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
        p.addView(lab(L("لیست DNS (هر خط یک آی‌پی؛ IPv4 یا IPv6)", "DNS list (one IP per line; IPv4 or IPv6)"), 6))
        box = et("8.8.8.8\n1.1.1.1\n...").apply { minLines = 8; gravity = Gravity.TOP or Gravity.START }
        p.addView(box)
        p.addView(btn(L(" وارد کردن فایل txt", "Import txt file")) {
            startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT).setType("text/*").addCategory(Intent.CATEGORY_OPENABLE), 2)
        })
        p.addView(lab(L("مهلت (ثانیه)", "Timeout (seconds)"))); tmo = spin(listOf("1", "2", "3", "5"), 1); p.addView(tmo)
        p.addView(lab(L("تعداد تست هم‌زمان", "Concurrent tests"))); thr = spin(listOf("20", "50", "100"), 1); p.addView(thr)
        p.addView(btn(L("شروع تست لیست", "Start list test"), ACC2, 14) {
            if (!busy) { select(0); start(parse(box.text.toString())) }
        })
        p.addView(txt(L("انتخاب IPv4/IPv6 از تب «تست» خوانده می‌شود و نتیجه‌ها همان‌جا نمایش داده می‌شوند.", "The IPv4/IPv6 choice is read from the “Test” tab, and results are shown there."), 12f, MUT)
            .apply { layoutParams = lp(top = 8) })
    }

    // ---------- تب ۳: اتصال و سرعت ----------
    private fun buildConnectPage(p: LinearLayout) {
        p.addView(TextView(this).apply { text = "LIVE CONNECTION"; textSize = 10f; setTextColor(ACC); typeface = Typeface.DEFAULT_BOLD; layoutParams = lp(top = 8) })
        p.addView(lab(L("اتصال واقعی به DNS", "Live DNS connection"), 6))
        connSel = txt(L("هنوز DNSای انتخاب نشده؛ در تب تست یا DNS ویژه روی یکی بزن", "No DNS selected yet; tap one in the Test or DNS VIP tab"), 13f, MUT)
        connSel.layoutParams = lp(top = 6)
        p.addView(connSel)
        conn = et(L("یا آی‌پی DNS دلخواه خودت را بنویس", "Or type your own DNS IP")).apply { setSingleLine() }
        p.addView(conn)
        val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; layoutParams = lp(top = 0) }
        row.addView(btn(L(" اتصال", "Connect"), ACC2) { connect() }, LinearLayout.LayoutParams(0, WRAP, 1f).apply { marginEnd = dp(6) })
        row.addView(btn(L("قطع اتصال", "Disconnect")) { disconnect() }, LinearLayout.LayoutParams(0, WRAP, 1f).apply { marginStart = dp(6) })
        p.addView(row)
        connStatus = txt(L("متصل نیستی (DNS پیش‌فرض گوشی)", "Not connected (phone's default DNS)"), 13f, MUT)
        connStatus.layoutParams = lp(top = 8)
        p.addView(connStatus)

        p.addView(TextView(this).apply { text = "NETWORK PERFORMANCE"; textSize = 10f; setTextColor(PURPLE); typeface = Typeface.DEFAULT_BOLD; layoutParams = lp(top = 18) })
        p.addView(lab(L("تست سرعت", "Speed test"), 5))
        gauge = SpeedGauge(this).also { it.layoutParams = lp(h = dp(250), top = 6) }
        p.addView(gauge)
        phaseTv = txt(L("آماده", "Ready"), 13f, MUT).apply { gravity = Gravity.CENTER; layoutParams = lp(top = 0) }
        p.addView(phaseTv)

        val (c1, t1) = stat(L("پینگ", "Ping")); pingTv = t1
        val (c2, t2) = stat(L("جیتر", "Jitter")); jitTv = t2
        val (c3, t3) = stat(L("پاسخ DNS", "DNS reply")); dnsTv = t3
        val (c4, t4) = stat(L("دانلود", "Download")); dlTv = t4
        val (c5, t5) = stat(L("آپلود", "Upload")); ulTv = t5
        val (c6, t6) = stat(L("پکت لاس", "Packet loss")); srvTv = t6
        p.addView(statRow(c1, c2, c3))
        p.addView(statRow(c4, c5, c6))

        speedBtn = btn(L("شروع تست سرعت", "Start speed test"), ACC2, 14) { speedTest() }
        p.addView(speedBtn)
        p.addView(txt(L("پینگ، دانلود و آپلود با سرور Cloudflare سنجیده می‌شود. پکت لاس با ۲۰ بسته‌ی UDP به DNS انتخابی (یا 1.1.1.1 اگر وصل نیستی) محاسبه می‌شود. بعد از اتصال به یک DNS، تست را بگیر تا نتیجه با همان DNS باشد.", "Ping, download and upload are measured against a Cloudflare server. Packet loss is calculated from 20 UDP probes sent to the selected DNS (or 1.1.1.1 if not connected). Connect to a DNS first so the result reflects it."), 12f, MUT)
            .apply { layoutParams = lp(top = 8) })
    }

    // ---------- تشخیص اپراتور اینترنت کاربر ----------
    private val ispNames = mapOf(
        197207L to Pair("همراه اول", "Hamrah-e Aval (MCI)"), 44244L to Pair("ایرانسل", "Irancell"),
        57218L to Pair("رایتل", "RighTel"), 58224L to Pair("مخابرات ایران", "TCI"),
        31549L to Pair("شاتل", "Shatel"), 16322L to Pair("پارس آنلاین", "Pars Online"),
        43754L to Pair("آسیاتک", "Asiatech"), 9121L to Pair("ترک تلکام", "Türk Telekom"),
        34984L to Pair("سوپرآنلاین", "Superonline"), 16135L to Pair("ترکسل", "Turkcell")
    )

    private fun getJson(u: String): JSONObject {
        val c = URL(u).openConnection() as HttpURLConnection
        c.connectTimeout = 6000; c.readTimeout = 8000; c.setRequestProperty("Accept", "application/json")
        return JSONObject(c.inputStream.bufferedReader().use { it.readText() })
    }

    // از چند سرویس عمومی به‌ترتیب می‌پرسد؛ آی‌پی کاربر نه نمایش داده می‌شود نه ذخیره
    private fun detectIsp() {
        ispTv.text = L("در حال تشخیص اپراتور...", "Detecting your operator...")
        Thread {
            var asn = 0L; var org = ""; var cc = ""
            try {
                val j = getJson("https://speed.cloudflare.com/meta")
                asn = j.optLong("asn", 0L); org = j.optString("asOrganization"); cc = j.optString("country")
            } catch (e: Exception) { }
            if (org.isEmpty()) try {
                val j = getJson("https://ipwho.is/")
                val c = j.optJSONObject("connection")
                asn = c?.optLong("asn", 0L) ?: 0L
                org = c?.optString("isp").orEmpty().ifEmpty { c?.optString("org").orEmpty() }
                cc = j.optString("country_code")
            } catch (e: Exception) { }
            if (org.isEmpty()) try {
                val j = getJson("https://ipapi.co/json/")
                asn = j.optString("asn").removePrefix("AS").toLongOrNull() ?: 0L
                org = j.optString("org"); cc = j.optString("country_code")
            } catch (e: Exception) { }
            val name = ispNames[asn]?.let { L(it.first, it.second) } ?: org.replace(Regex("^AS\\d+\\s+"), "").trim()
            val country = if (cc.length == 2) Locale("", cc).getDisplayCountry(if (isFa) Locale("fa") else Locale.ENGLISH) else ""
            runOnUiThread {
                ispTv.text = if (name.isEmpty()) L("اپراتور تشخیص داده نشد (برای تلاش دوباره بزن)", "Couldn't detect operator (tap to retry)")
                else L("اپراتور شما: ", "Your operator: ") + name + (if (country.isNotEmpty()) " · $country" else "")
            }
        }.start()
    }

    // ---------- تب ۵: آموزش ----------
    private fun guideCard(title: String, body: String): LinearLayout {
        val card = LinearLayout(this)
        card.orientation = LinearLayout.VERTICAL; card.background = bg(CARD, 16, CARD2)
        card.setPadding(dp(14), dp(12), dp(14), dp(12)); card.layoutParams = lp(top = 10)
        card.addView(TextView(this).apply { text = title; textSize = 14f; setTextColor(ACC); typeface = Typeface.DEFAULT_BOLD })
        card.addView(TextView(this).apply { text = body; textSize = 13f; setTextColor(TXT); setLineSpacing(0f, 1.25f); layoutParams = lp(top = 6) })
        return card
    }

    private fun buildGuidePage(p: LinearLayout) {
        p.addView(TextView(this).apply { text = "USER GUIDE"; textSize = 10f; setTextColor(ACC); typeface = Typeface.DEFAULT_BOLD; layoutParams = lp(top = 8) })
        p.addView(lab(L("آموزش کار با برنامه", "How to use the app"), 6))
        p.addView(guideCard(L("شروع سریع", "Quick start"), L(
            "۱) در تب «تست» منبع و کشور را انتخاب کن؛ برای شروع «همه‌ی منابع» و «ترکیه» مناسب است.\n" +
            "۲) روی «دریافت DNS سالم و تست» بزن و صبر کن نوار پیشرفت تمام شود.\n" +
            "۳) در نتایج، سریع‌ترین‌ها بالا هستند؛ کنار هرکدام یک نقطه‌ی رنگی می‌بینی: سبز یعنی عالی، زرد یعنی خوب، قرمز یعنی نامناسب. روی یکی بزن تا انتخاب شود.\n" +
            "۴) در تب «اتصال/سرعت» روی «اتصال» بزن. بار اول اندروید اجازه‌ی VPN می‌خواهد؛ تأیید کن.",
            "1) In the “Test” tab pick a source and country; “All sources” and “Turkey” are a good start.\n" +
            "2) Tap “Fetch healthy DNS & test” and wait for the progress bar to finish.\n" +
            "3) Fastest results are on top; each has a colored dot: green is excellent, yellow is good, red is not suitable. Tap one to select it.\n" +
            "4) In the “Connect” tab tap “Connect”. The first time, Android asks for VPN permission; accept it.")))
        p.addView(guideCard(L("چرا اجازه‌ی VPN؟", "Why the VPN permission?"), L(
            "اتصال با یک VPN محلی روی خود گوشی کار می‌کند و فقط درخواست‌های DNS را به DNS انتخابی می‌فرستد. بقیه‌ی اینترنت مثل قبل و مستقیم کار می‌کند و از هیچ سروری رد نمی‌شود.",
            "The connection uses a local on-device VPN that only sends DNS queries to the DNS you chose. All other internet traffic works as usual, directly, and doesn’t go through any server.")))
        p.addView(guideCard(L("تشخیص اپراتور", "Operator detection"), L(
            "بالای تب «تست» اپراتور اینترنت فعلی‌ات (مثلاً ایرانسل یا همراه اول) نشان داده می‌شود؛ برای تشخیص دوباره روی آن بزن. نتیجه‌ی DNS در هر اپراتور و روی وای‌فای یا سیم‌کارت فرق دارد؛ پس روی هر شبکه جدا تست کن.",
            "At the top of the “Test” tab you’ll see your current internet operator; tap it to detect again. DNS results differ between operators and between Wi-Fi and mobile data, so test on each network separately.")))
        p.addView(guideCard(L("تب «ورودی»", "The “Input” tab"), L(
            "لیست DNS خودت را (هر خط یک آی‌پی) بنویس یا فایل txt وارد کن، مهلت و تعداد تست هم‌زمان را تنظیم کن و «شروع تست لیست» را بزن. نتایج در تب «تست» نمایش داده می‌شوند.",
            "Type your own DNS list (one IP per line) or import a txt file, set the timeout and concurrent tests, then tap “Start list test”. Results appear in the “Test” tab.")))
        p.addView(guideCard("DNS VIP", L(
            "با نام کاربری و رمز اشتراکت وارد شو، منطقه را انتخاب کن و «تست بهترین DNS شخصی» را بزن. اشتراک با اولین ورود شروع می‌شود. برای خرید یا تمدید از دکمه‌های همان تب استفاده کن.",
            "Log in with your subscription username and password, pick a region and tap “Test best personal DNS”. Your subscription starts at first login. Use the buttons in that tab to buy or renew.")))
        p.addView(guideCard(L("تست سرعت", "Speed test"), L(
            "بعد از اتصال به یک DNS، در تب «اتصال/سرعت» تست سرعت را بزن تا پینگ، جیتر، پاسخ DNS، دانلود و آپلود با همان DNS سنجیده شود. با دکمه‌ی «توقف تست» می‌توانی وسط کار متوقفش کنی.",
            "After connecting to a DNS, run the speed test in the “Connect” tab to measure ping, jitter, DNS reply, download and upload with that DNS. Use “Stop test” to cancel midway.")))
        p.addView(guideCard(L("زبان، تم و به‌روزرسانی", "Language, theme & updates"), L(
            "• با دکمه‌ی «EN / فارسی» بالای صفحه زبان را عوض کن؛ نام مکان‌ها هم با زبان عوض می‌شود.\n" +
            "• تم تیره یا روشن خودکار از تنظیمات گوشی گرفته می‌شود.\n" +
            "• وقتی نسخه‌ی جدید منتشر شود، یک اعلان نشان داده می‌شود؛ اگر اعلان‌ها را اجازه نداده باشی، هنگام باز کردن برنامه پیام می‌بینی.",
            "• Use the “EN / فارسی” button at the top to switch language; place names follow the language.\n" +
            "• Dark or light theme follows your phone’s setting automatically.\n" +
            "• When a new version is released you’ll get a notification; if notifications are off, you’ll see a message when opening the app.")))
        p.addView(guideCard(L("نکته‌ها و عیب‌یابی", "Tips & troubleshooting"), L(
            "• اگر بعد از اتصال اینترنت قطع شد، «قطع اتصال» را بزن و DNS دیگری انتخاب کن.\n" +
            "• اگر نتیجه‌ای پیدا نشد، منبع یا کشور را عوض کن یا در تب «ورودی» مهلت را بیشتر کن.\n" +
            "• اگر اینترنتت IPv6 ندارد، تیک IPv6 را بردار.\n" +
            "• برای بازی، DNS سبز را انتخاب کن و در ساعت‌های مختلف دوباره تست کن.\n" +
            "• برای کمک، از دکمه‌های پشتیبانی بالای صفحه استفاده کن.",
            "• If the internet stops after connecting, tap “Disconnect” and pick another DNS.\n" +
            "• If nothing is found, change the source or country, or raise the timeout in the “Input” tab.\n" +
            "• If your internet has no IPv6, uncheck IPv6.\n" +
            "• For gaming, pick a green DNS and test again at different times.\n" +
            "• For help, use the support buttons at the top of the screen.")))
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
            Toast.makeText(this, L("یک DNS از لیست انتخاب کن یا آی‌پی معتبر بنویس", "Pick a DNS from the list or type a valid IP"), Toast.LENGTH_SHORT).show(); return
        }
        pending = ip; pendingName = label
        // قبل از اتصال چک می‌کنیم DNS جواب بدهد؛ وصل شدن به DNS مرده کل اینترنت را از کار می‌اندازد
        connStatus.text = L("در حال بررسی DNS...", "Checking DNS...")
        connStatus.setTextColor(MUT)
        val dom = "google.com"
        Thread {
            val ok = ask(ip, dom, 3000) != null
            runOnUiThread {
                if (!ok) {
                    connStatus.text = L("این DNS الان جواب نمی‌دهد؛ یکی دیگر را انتخاب کن", "This DNS isn't responding right now; pick another one")
                    connStatus.setTextColor(RED)
                } else {
                    val i = VpnService.prepare(this)
                    if (i != null) startActivityForResult(i, 3) else go(ip, label)
                }
            }
        }.start()
    }

    private fun go(ip: String, label: String) {
        startService(Intent(this, DnsVpnService::class.java).putExtra("dns", ip))
        activeDns = ip
        connStatus.text = L("متصل شد  DNS فعال: $label", "Connected · Active DNS: $label")
        connStatus.setTextColor(GREEN)
    }

    private fun disconnect() {
        startService(Intent(this, DnsVpnService::class.java).setAction("stop"))
        activeDns = null
        connStatus.text = L("اتصال قطع شد (DNS پیش‌فرض گوشی)", "Disconnected (phone's default DNS)")
        connStatus.setTextColor(MUT)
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
    private fun fromPublicDns(cc: String, cname: String, limit: Int): List<String> {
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
        val ips = rows.map { it[ii].trim() }.take(limit)
        ips.forEach { mainBase.putIfAbsent(it, cname) }
        return ips
    }

    // منبع ۲: لیست‌های جهانی (بدون در نظر گرفتن کشور)؛ از هر لیست یک نمونه‌ی تصادفی
    private val globalLists by lazy { listOf(
        Triple("https://raw.githubusercontent.com/trickest/resolvers/main/resolvers-trusted.txt", 40, L("Trickest (معتبر)", "Trickest (trusted)")),
        Triple("https://raw.githubusercontent.com/trickest/resolvers/main/resolvers.txt", 60, "Trickest"),
        Triple("https://raw.githubusercontent.com/blacklanternsecurity/public-dns-servers/master/nameservers.txt", 60, "BlackLantern"),
        Triple("https://raw.githubusercontent.com/blechschmidt/massdns/master/lists/resolvers.txt", 40, "MassDNS"),
        Triple("https://public-dns.info/nameservers.txt", 60, "public-dns")
    ) }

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
        if (!fetching.compareAndSet(false, true)) return
        val s = src.selectedItemPosition
        val cEnt = countryList[cty.selectedItemPosition.coerceIn(0, countryList.lastIndex)]
        val cc = cEnt.third
        val cname = L(cEnt.first, cEnt.second)
        status.text = L("در حال دریافت DNS...", "Fetching DNS...")
        Thread {
            val cand = LinkedHashSet<String>()
            var okCount = 0
            try {
                if (s == 0 || s == 3) {
                    builtin(cc).forEach { (ip, nm) -> cand.add(ip); mainBase[ip] = nm }
                    okCount++
                }
                if (s == 0 || s == 1) {
                    runOnUiThread { status.text = L("دریافت از public-dns.info (کشور)...", "Fetching from public-dns.info (country)...") }
                    try { cand.addAll(fromPublicDns(cc, cname, if (s == 0) 150 else 300)); okCount++ } catch (e: Exception) { }
                }
                if (s == 0 || s == 2) {
                    runOnUiThread { status.text = L("دریافت از لیست‌های جهانی...", "Fetching from global lists...") }
                    val (l, n) = fromGlobal(if (s == 0) 0.6 else 1.5)
                    cand.addAll(l); okCount += n
                }
                val all = cand.toList()
                runOnUiThread {
                    val list = parse(all.joinToString("\n")).take(450)
                    if (list.isEmpty()) {
                        status.text = if (okCount == 0) L("دریافت لیست ناموفق بود (اینترنت را چک کن)", "Couldn't fetch the list (check your internet)") else L("DNS مناسبی پیدا نشد", "No suitable DNS found")
                    } else {
                        start(list)
                    }
                }
            } catch (e: Exception) {
                runOnUiThread { status.text = L("دریافت لیست ناموفق بود (اینترنت را چک کن)", "Couldn't fetch the list (check your internet)") }
            } finally {
                fetching.set(false)
            }
        }.start()
    }

    // ---------- تست لیست (برای صفحه‌ی اول و تب DNS ویژه) ----------
    private fun start(list: List<String>, t: TestTarget = mainT) {
        if (list.isEmpty()) { t.status.text = L("DNS مناسبی پیدا نشد", "No suitable DNS found"); return }
        busy = true; t.good.clear(); t.out.removeAllViews(); t.bar.max = list.size; t.bar.progress = 0
        t.info.text = L("در حال تست...", "Testing...")
        val to = (tmo.selectedItem as String).toInt() * 1000
        val w6 = v6.isChecked
        val pool = Executors.newFixedThreadPool((thr.selectedItem as String).toInt())
        val done = AtomicInteger()
        // اگر خود شبکه به Cloudflare دسترسی ندارد، شرط اتصال TCP را برنمی‌داریم تا همه‌ی DNSها حذف نشوند
        val cfReach by lazy(LazyThreadSafetyMode.SYNCHRONIZED) { tcpOk("1.1.1.1", 443, 2500) }
        if (w6) pool.execute { if (!hasV6()) runOnUiThread { Toast.makeText(this, L("اینترنت شما IPv6 ندارد؛ نتیجه‌ی IPv6 قابل‌اعتماد نیست", "Your internet has no IPv6; IPv6 results aren't reliable"), Toast.LENGTH_LONG).show() } }
        list.forEach { ip ->
            pool.execute {
                val ms = try { verify(ip, to, cfReach) } catch (e: Exception) { -1 }
                if (ms >= 0) t.good.add(ip to ms)
                val n = done.incrementAndGet()
                runOnUiThread {
                    t.bar.progress = n; t.status.text = L("در حال تست...", "Testing...")
                    if (n == list.size) { busy = false; t.status.text = L("تمام شد ", "Done"); show(t) }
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

    // تبدیل ms به امتیاز ۱ تا ۱۰۰ (۸۰ms ≈ ۷۰، ۲۰۰ms ≈ ۴۰، ۵۰۰ms ≈ ۱)؛ مرتب‌سازی همچنان با ms است
    private fun scoreOf(ms: Int): Int {
        val v = when {
            ms <= 80 -> 100.0 - ms * 30.0 / 80.0
            ms <= 200 -> 70.0 - (ms - 80) * 30.0 / 120.0
            else -> 40.0 - (ms - 200) * 40.0 / 300.0
        }
        return Math.round(v).toInt().coerceIn(1, 100)
    }

    // نتایج با «اسم» نمایش داده می‌شوند، نه آی‌پی؛ صفحه‌ی اول فقط ۲ مورد و DNS VIP حداکثر ۱۵ مورد
    private fun show(t: TestTarget = mainT) {
        t.out.removeAllViews()
        val sorted = t.good.sortedBy { it.second }
        val limited = t === mainT && !vipActive()
        val shown = if (t === mainT) sorted.take(2) else sorted.take(15)
        t.info.text = if (sorted.isEmpty()) L("DNS سالمی پیدا نشد.", "No healthy DNS found.") else L("سریع‌ترین‌ها اول · روی هرکدام بزنی برای اتصال انتخاب می‌شود", "Fastest first · tap one to select it for connecting")
        val counters = HashMap<String, Int>()
        shown.forEach { (ip, ms) ->
            val base = t.base[ip] ?: (if (t === vipT) L("ویژه", "VIP") else L("سرور", "Server"))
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
                    connSel.text = L(" انتخاب‌شده: $name", "Selected: $name"); connSel.setTextColor(GREEN)
                    select(3)
                    Toast.makeText(this@MainActivity, L("برای اتصال انتخاب شد", "Selected for connecting"), Toast.LENGTH_SHORT).show()
                }
            }
            val top = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
            top.addView(TextView(this).apply {
                text = name; textSize = 15f; setTextColor(TXT); typeface = Typeface.DEFAULT_BOLD
            }, LinearLayout.LayoutParams(0, WRAP, 1f))
            // به جای ms: فقط نقطه‌ی رنگی و برچسب (بدون هیچ عددی)؛ سبز = عالی، زرد = خوب، قرمز = نامناسب
            val sc = scoreOf(ms)
            val scColor = if (sc >= 70) GREEN else if (sc >= 40) AMBER else RED
            val scLabel = if (sc >= 70) L("عالی", "Excellent") else if (sc >= 40) L("خوب", "Good") else L("نامناسب", "Not suitable")
            val right = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_HORIZONTAL }
            right.addView(TextView(this).apply {
                text = "●"; textSize = 20f; setTextColor(scColor); typeface = Typeface.DEFAULT_BOLD
                layoutDirection = View.LAYOUT_DIRECTION_LTR; gravity = Gravity.CENTER
            })
            right.addView(TextView(this).apply { text = scLabel; textSize = 11f; setTextColor(scColor); gravity = Gravity.CENTER })
            top.addView(right)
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
            c.addView(txt(L(" DNSهای بیشتری پیدا شد. برای دیدن همه‌ی آن‌ها وارد اکانت شو.", "More DNS found. Log in to your account to see them all."), 13f))
            c.addView(btn(L(" ورود به اکانت", "Log in"), ACC2, 10) { select(2) })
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
    // نام نمایشی منطقه‌ها؛ «Regional» حالا «ترکیه» است
    private val vipRegionNamesFa = mapOf(
        "IR" to "ایران", "Global" to "جهانی", "Regional" to "ترکیه", "CA" to "کانادا", "CN" to "چین",
        "EU" to "اروپا", "HK" to "هنگ‌کنگ", "ID" to "اندونزی", "JP" to "ژاپن", "KR" to "کره", "MO" to "ماکائو",
        "MY" to "مالزی", "RU" to "روسیه", "SG" to "سنگاپور", "TH" to "تایلند", "TW" to "تایوان", "US" to "آمریکا"
    )
    private val vipRegionNamesEn = mapOf(
        "IR" to "Iran", "Global" to "Global", "Regional" to "Turkey", "CA" to "Canada", "CN" to "China",
        "EU" to "Europe", "HK" to "Hong Kong", "ID" to "Indonesia", "JP" to "Japan", "KR" to "Korea", "MO" to "Macau",
        "MY" to "Malaysia", "RU" to "Russia", "SG" to "Singapore", "TH" to "Thailand", "TW" to "Taiwan", "US" to "USA"
    )
    private fun regionName(k: String): String = (if (isFa) vipRegionNamesFa else vipRegionNamesEn)[k] ?: k

    private fun buildVipPage(p: LinearLayout) {
        // --- فرم ورود ---
        vLogin = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        vLogin.addView(lab(L(" ورود به DNS VIP (اشتراکی)", "Log in to DNS VIP (subscription)"), 6))
        vUser = et(L("نام کاربری", "Username")).apply { setSingleLine(); inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS }
        vPass = et(L("رمز عبور", "Password")).apply { setSingleLine(); inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD }
        vLogin.addView(vUser)
        val passRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        passRow.addView(vPass, LinearLayout.LayoutParams(0, WRAP, 1f))
        lateinit var passToggle: Button
        passToggle = btn(L(" نمایش", "Show"), CARD2, 8) {
            val showing = (vPass.inputType and InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD) == InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD
            val cursor = vPass.selectionStart.coerceAtLeast(0)
            vPass.inputType = if (showing)
                InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
            else
                InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD
            vPass.setSelection(cursor.coerceAtMost(vPass.text.length))
            passToggle.text = if (showing) L(" نمایش", "Show") else L(" مخفی", "Hide")
        }
        passRow.addView(passToggle, LinearLayout.LayoutParams(WRAP, WRAP).apply { marginStart = dp(6) })
        vLogin.addView(passRow)
        val r1 = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        r1.addView(btn(L(" ورود", "Log in"), ACC2) { vipLogin() }, LinearLayout.LayoutParams(0, WRAP, 1f).apply { marginEnd = dp(6) })
        r1.addView(btn(L(" خرید اشتراک", "Buy subscription")) { openLink(VIP_BUY) }, LinearLayout.LayoutParams(0, WRAP, 1f).apply { marginStart = dp(6) })
        vLogin.addView(r1)
        vMsg = txt("", 13f, MUT); vMsg.layoutParams = lp(top = 8)
        vLogin.addView(vMsg)
        vLogin.addView(txt(L("با اولین ورود، مدت اشتراک (روزانه یا ماهانه) شروع می‌شود.", "Your subscription (daily or monthly) starts at your first login."), 12f, MUT).apply { layoutParams = lp(top = 6) })
        p.addView(vLogin)

        // --- بعد از ورود ---
        vAcc = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; visibility = View.GONE }
        vStat = txt("", 13f).apply {
            background = bg(CARD, 16, CARD2); setPadding(dp(12), dp(10), dp(12), dp(10)); layoutParams = lp(top = 2)
        }
        vAcc.addView(vStat)
        val r2 = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; layoutParams = lp(top = 0) }
        r2.addView(btn(L(" بروزرسانی", "Refresh"), CARD2, 8) { vipFetch() }, LinearLayout.LayoutParams(0, WRAP, 1f).apply { marginEnd = dp(4) })
        r2.addView(btn(L(" تمدید", "Renew"), CARD2, 8) { openLink(VIP_BUY) }, LinearLayout.LayoutParams(0, WRAP, 1f).apply { marginStart = dp(4); marginEnd = dp(4) })
        r2.addView(btn(L(" خروج", "Log out"), CARD2, 8) { vipLogout() }, LinearLayout.LayoutParams(0, WRAP, 1f).apply { marginStart = dp(4) })
        vAcc.addView(r2)
        vAdminBtn = btn(L(" پنل مدیریت اشتراک‌ها", "Subscription admin panel"), ACC2, 8) { openLink(VIP_ADMIN) }
        vAdminBtn.visibility = View.GONE
        vAcc.addView(vAdminBtn)
        vRegion = spin(listOf("—"))
        vAcc.addView(vRegion)
        vAcc.addView(btn(L("تست بهترین DNS شخصی", "Test best personal DNS"), ACC2, 8) { vipTest() })
        vBar = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply {
            progressTintList = ColorStateList.valueOf(ACC); layoutParams = lp(top = 8)
        }
        vAcc.addView(vBar)
        vStatus = txt(L("آماده", "Ready"), 13f); vStatus.layoutParams = lp(top = 2)
        vAcc.addView(vStatus)
        vInfo = txt(L("بعد از تست، DNSهای سالم با رنگ کیفیت اینجا نشان داده می‌شوند", "After the test, healthy DNS with a quality color appear here"), 12f, MUT)
        vInfo.layoutParams = lp(top = 6)
        vAcc.addView(vInfo)
        vOut = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val sv = ScrollView(this).apply { addView(vOut); overScrollMode = View.OVER_SCROLL_NEVER }
        vAcc.addView(sv, LinearLayout.LayoutParams(MATCH, 0, 1f).apply { topMargin = dp(4) })
        p.addView(vAcc, LinearLayout.LayoutParams(MATCH, 0, 1f))
    }

    private fun vipMsg(t: String, color: Int = MUT) { vMsg.text = t; vMsg.setTextColor(color) }

    private fun vipErr(e: String): String = when (e) {
        "bad_credentials" -> L("نام کاربری یا رمز اشتباه است", "Wrong username or password")
        "expired" -> L("اشتراک تمام شده؛ برای تمدید اقدام کن", "Subscription ended; please renew")
        "disabled" -> L("این حساب غیرفعال شده است", "This account is disabled")
        "rate_limited" -> L("تلاش ناموفق زیاد بود؛ چند دقیقه بعد دوباره امتحان کن", "Too many failed attempts; try again in a few minutes")
        "auth" -> L("نشست تمام شده؛ دوباره وارد شو", "Session expired; please log in again")
        "device_limit" -> L("ظرفیت دستگاه‌های این اشتراک تکمیل شده است", "This subscription's device limit is reached")
        "device_not_allowed" -> L("این دستگاه برای این اشتراک مجاز نیست", "This device isn't allowed for this subscription")
        else -> L("خطای سرور اشتراک", "Subscription server error")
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
        if (u.isEmpty() || pw.isEmpty()) { vipMsg(L("نام کاربری و رمز را وارد کن", "Enter username and password"), RED); return }
        vipMsg(L("در حال ورود...", "Logging in..."))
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
                runOnUiThread { vipMsg(L("سرور اشتراک در دسترس نیست (اینترنت یا آدرس سرور را چک کن)", "Subscription server unreachable (check your internet or server address)"), RED) }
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
                runOnUiThread { Toast.makeText(this, L("سرور اشتراک در دسترس نیست", "Subscription server unreachable"), Toast.LENGTH_SHORT).show() }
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
        m.forEach { (k, l) -> val nm = regionName(k); l.forEach { ip -> vipBase[ip] = nm } }
        val items = listOf(L("همه", "All")) + vipKeys.map { regionName(it) }
        val keep = vRegion.selectedItemPosition
        vRegion.adapter = styled(items)
        vRegion.setSelection(if (keep in items.indices) keep else 0)
    }

    private fun fmtRemain(sec: Long): String {
        if (sec <= 0) return L("کمتر از یک دقیقه", "Less than a minute")
        val d = sec / 86400; val h = sec % 86400 / 3600; val m = sec % 3600 / 60
        return if (d > 0) L("$d روز و $h ساعت", "${d}d ${h}h") else if (h > 0) L("$h ساعت و $m دقیقه", "${h}h ${m}m") else L("$m دقیقه", "${m}m")
    }

    private fun vipRender() {
        val logged = vipToken != null
        vLogin.visibility = if (logged) View.GONE else View.VISIBLE
        vAcc.visibility = if (logged) View.VISIBLE else View.GONE
        refreshMain()
        if (!logged) return
        vAdminBtn.visibility = if (vipRole == "admin") View.VISIBLE else View.GONE
        val plan = when (vipPlan) { "daily" -> L("روزانه", "Daily"); "monthly" -> L("ماهانه", "Monthly"); "custom" -> L("دلخواه", "Custom"); "admin" -> L("مدیر", "Admin"); else -> vipPlan }
        vStat.text = when {
            vipExpired -> L(" $vipUser\n اشتراک $plan تمام شده؛ برای تمدید روی «تمدید» بزن", "$vipUser\n$plan subscription ended; tap “Renew” to renew")
            vipRole == "admin" -> L(" $vipUser · مدیر (بدون محدودیت زمانی)", "$vipUser · Admin (no time limit)")
            else -> L(" $vipUser · اشتراک $plan\n⏳ باقی‌مانده: ", "$vipUser · $plan subscription\n⏳ Remaining: ") + fmtRemain(vipExp - (System.currentTimeMillis() / 1000 + vipSkew))
        }
        vStat.setTextColor(if (vipExpired) RED else TXT)
    }

    private fun vipOnOpen() {
        if (vipToken != null && System.currentTimeMillis() - vipLastSync > 60_000) vipFetch() else vipRender()
    }

    private fun vipTest() {
        if (busy) return
        if (vipExpired) { Toast.makeText(this, vipErr("expired"), Toast.LENGTH_SHORT).show(); return }
        vStatus.text = L("در حال بررسی اشتراک...", "Checking subscription...")
        vipFetch {
            val key = vipKeys.getOrNull(vRegion.selectedItemPosition - 1)
            val all = if (key == null) vipRegions.values.flatten() else vipRegions[key].orEmpty()
            val list = all.filter { if (it.contains(':')) v6.isChecked else v4.isChecked }.distinct()
            start(list, vipT)
        }
    }

    private fun vipLogout(server: Boolean = true, msg: String? = null) {
        val tk = vipToken
        if (server && tk != null) Thread { try { vipCall("logout", "token" to tk) } catch (e: Exception) { } }.start()
        vipToken = null; vipExpired = false; vipRole = ""; vipRegions = emptyMap(); vipKeys = emptyList()
        vipPrefs.edit().remove("token").apply()
        vipGood.clear(); vipMeta.clear(); vipBase.clear(); vOut.removeAllViews()
        vInfo.text = L("بعد از تست، DNSهای سالم با رنگ کیفیت اینجا نشان داده می‌شوند", "After the test, healthy DNS with a quality color appear here")
        vStatus.text = L("آماده", "Ready")
        vipRender()
        if (msg != null) vipMsg(msg, RED)
    }

    private fun hasV6() = try { DatagramSocket().use { it.connect(InetAddress.getByName("2001:4860:4860::8888"), 53) }; true } catch (e: Exception) { false }

    private class Ans(val ms: Int, val ip: String)

    private fun askRaw(ip: String, domain: String, to: Int): Ans? {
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
            val a = answerIp(buf, r.length, id) ?: return null
            return Ans(ms, a)
        }
    }

    // هر خطا (مهلت، شبکه، ...) یعنی جواب نداد
    private fun ask(ip: String, domain: String, to: Int): Ans? = try { askRaw(ip, domain, to) } catch (e: Exception) { null }

    private fun query(ip: String, domain: String, to: Int): Int = ask(ip, domain, to)?.ms ?: -1

    // جواب باید: همان id، رسپانس، بدون خطا و حداقل یک A رکورد عمومی (نه 10.x / 127.x و ...) داشته باشد؛ آی‌پی را برمی‌گرداند
    private fun answerIp(b: ByteArray, n: Int, id: Int): String? {
        fun u(i: Int) = (b[i].toInt() and 255 shl 8) or (b[i + 1].toInt() and 255)
        if (n < 12 || u(0) != id || (b[2].toInt() and 0x80) == 0 || (b[3].toInt() and 15) != 0) return null
        var p = 12
        fun skip() { while (p < n) { val l = b[p].toInt() and 255; if (l == 0) { p++; return }; if (l and 0xC0 == 0xC0) { p += 2; return }; p += l + 1 } }
        skip(); p += 4
        repeat(u(6)) {
            skip(); if (p + 10 > n) return null
            val ty = u(p); val rl = u(p + 8); p += 10
            if (ty == 1 && rl == 4 && p + 4 <= n) {
                val a = b[p].toInt() and 255; val c = b[p + 1].toInt() and 255
                val e = b[p + 2].toInt() and 255; val g = b[p + 3].toInt() and 255
                if (!(a == 0 || a == 10 || a == 127 || (a == 192 && c == 168) || (a == 172 && c in 16..31) || (a == 169 && c == 254))) return "$a.$c.$e.$g"
            }
            p += rl
        }
        return null
    }

    private fun tcpOk(host: String, port: Int, to: Int): Boolean = try {
        Socket().use { it.connect(InetSocketAddress(host, port), to) }; true
    } catch (e: Exception) { false }

    // دامنه‌ها فقط داخل برنامه‌اند و هیچ‌جا به کاربر نشان داده نمی‌شوند
    private val coreDomain = "google.com"
    private val extraDomains = listOf("youtube.com", "instagram.com")      // سرویس‌ها: حداقل یکی جواب بدهد
    private val gameDomains = listOf(                                        // بازی‌ها: همه باید جواب بدهند
        "callofduty.com", "www.callofduty.com", "pubgmobile.com",
        "freefiremobile.com", "epicgames.com", "playvalorant.com"
    )

    // بررسی کامل قبل از نمایش: (۱) دامنه‌ی اصلی و speed.cloudflare.com جواب درست بدهند، (۲) به آی‌پیِ جوابِ Cloudflare واقعاً
    // بشود وصل شد (TCP 443)، (۳) همه‌ی دامنه‌های بازی جواب بدهند و حداقل یکی از سرویس‌های دیگر.
    // خروجی: فقط ms دامنه‌ی اصلی؛ بقیه فقط برای فیلتر سالم/ناسالم‌اند و در ms حساب نمی‌شوند
    private fun verify(ip: String, to: Int, tcpCheck: Boolean): Int {
        val a = ask(ip, coreDomain, to) ?: return -1
        val b = ask(ip, "speed.cloudflare.com", to) ?: return -1
        if (tcpCheck && !tcpOk(b.ip, 443, 2500)) return -1
        for (d in gameDomains) if (ask(ip, d, to) == null) return -1
        if (extraDomains.none { ask(ip, it, to) != null }) return -1
        return a.ms
    }

    // ---------- تست سرعت (مثل Speedtest: پینگ، دانلود، آپلود) ----------
    private fun speedTest() {
        if (speedBusy.get()) { speedCancel = true; phaseTv.text = L("در حال توقف...", "Stopping..."); return }
        speedBusy.set(true); speedCancel = false
        speedBtn.text = L("توقف تست", "Stop test")
        listOf(pingTv, jitTv, dnsTv, dlTv, ulTv, srvTv).forEach { it.text = "—"; it.setTextColor(TXT) }
        gauge.reset("ms", AMBER)
        val dnsIp = activeDns
        Thread {
            var err: String? = null
            try {
                // سرعت پاسخ DNS انتخاب‌شده
                if (dnsIp != null) {
                    val ms = try { query(dnsIp, "speed.cloudflare.com", 3000) } catch (e: Exception) { -1 }
                    runOnUiThread { dnsTv.text = if (ms >= 0) "$ms ms" else L("ناموفق", "Failed") }
                } else {
                    runOnUiThread { dnsTv.text = L("پیش‌فرض", "Default") }
                }

                // پینگ و جیتر (درخواست اول برای گرم‌شدن اتصال حساب نمی‌شود)
                runOnUiThread { phaseTv.text = L("سنجش پینگ...", "Measuring ping...") }
                val pings = ArrayList<Int>()
                for (i in 0 until 9) {
                    if (speedCancel) break
                    val c = URL("https://speed.cloudflare.com/__down?bytes=0").openConnection() as HttpURLConnection
                    c.connectTimeout = 6000; c.readTimeout = 6000; c.useCaches = false
                    val t0 = System.nanoTime()
                    c.inputStream.use { s -> val bb = ByteArray(512); while (s.read(bb) >= 0) { } }
                    val ms = ((System.nanoTime() - t0) / 1_000_000).toInt()
                    if (i > 0) {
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
                runOnUiThread {
                    pingTv.text = "$best ms"
                    jitTv.text = String.format(Locale.US, "%.0f ms", jit)
                }

                // پکت لاس: ۲۰ بسته‌ی UDP (کوئری DNS) به DNS فعال (یا 1.1.1.1 اگر وصل نیستی)؛ بی‌جوابی یعنی گم‌شدن بسته
                runOnUiThread { phaseTv.text = L("سنجش پکت لاس...", "Measuring packet loss...") }
                val lossTarget = dnsIp ?: "1.1.1.1"
                val probes = 20
                var lost = 0
                for (i in 0 until probes) {
                    if (speedCancel) break
                    if (ask(lossTarget, coreDomain, 1000) == null) lost++
                    try { Thread.sleep(100) } catch (e: Exception) { }
                }
                if (speedCancel) return@Thread
                val loss = lost * 100.0 / probes
                val lossColor = if (lost == 0) GREEN else if (loss < 5.0) AMBER else RED
                runOnUiThread {
                    srvTv.text = String.format(Locale.US, "%.0f%%", loss)
                    srvTv.setTextColor(lossColor)
                }

                // دانلود
                runOnUiThread { phaseTv.text = L("تست دانلود...", "Testing download..."); gauge.reset("Mbps", ACC) }
                val dl = measure(false, 8, ACC)
                if (speedCancel) return@Thread
                if (dl <= 0.0) throw Exception("no download")
                runOnUiThread { dlTv.text = String.format(Locale.US, "%.1f Mbps", dl); gauge.update(dl.toFloat(), "Mbps", ACC) }

                // آپلود
                runOnUiThread { phaseTv.text = L("تست آپلود...", "Testing upload..."); gauge.reset("Mbps", PURPLE) }
                val ul = measure(true, 8, PURPLE)
                if (speedCancel) return@Thread
                if (ul <= 0.0) throw Exception("no upload")
                runOnUiThread { ulTv.text = String.format(Locale.US, "%.1f Mbps", ul); gauge.update(ul.toFloat(), "Mbps", PURPLE) }
            } catch (e: Exception) {
                if (!speedCancel) err = L("تست ناموفق بود (اینترنت را چک کن)", "Test failed (check your internet)")
            } finally {
                speedBusy.set(false)
                val er = err
                val cancelled = speedCancel
                runOnUiThread {
                    speedBtn.text = L("شروع تست سرعت", "Start speed test")
                    phaseTv.text = er ?: if (cancelled) L("متوقف شد", "Stopped") else L("تمام شد ", "Done")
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

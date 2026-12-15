package com.dnschecker

import android.content.Context
import android.content.res.Configuration
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.view.View
import java.util.Locale
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

// گیج نیم‌دایره‌ای شبیه Speedtest؛ فقط از ترد UI صدا زده شود
class SpeedGauge(c: Context) : View(c) {
    private val levels = floatArrayOf(5f, 10f, 25f, 50f, 100f, 250f, 500f, 1000f, 5000f)
    private var maxV = 10f
    private var v = 0f
    private var unit = "Mbps"
    private var accent = Color.parseColor("#35E0FF")
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val r = RectF()

    fun reset(u: String, color: Int) {
        v = 0f; maxV = 10f; unit = u; accent = color; invalidate()
    }

    fun update(value: Float, u: String, color: Int) {
        v = value; unit = u; accent = color
        if (v > maxV) maxV = levels.firstOrNull { it >= v } ?: v
        invalidate()
    }

    private fun fmt(x: Float): String = when {
        x >= 100f -> String.format(Locale.US, "%.0f", x)
        x >= 10f -> String.format(Locale.US, "%.1f", x)
        else -> String.format(Locale.US, "%.2f", x)
    }

    override fun onDraw(cv: Canvas) {
        val night = (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) != Configuration.UI_MODE_NIGHT_NO
        val ink = if (night) Color.WHITE else Color.parseColor("#0F172A")
        val w = width.toFloat()
        val h = height.toFloat()
        val stroke = min(w, h) * 0.07f
        val d = min(w, h) - stroke * 2.4f
        val cx = w / 2f
        val cy = h / 2f - stroke * 0.3f
        val rad = d / 2f
        r.set(cx - rad, cy - rad, cx + rad, cy + rad)

        p.style = Paint.Style.STROKE
        p.strokeWidth = stroke
        p.strokeCap = Paint.Cap.ROUND
        p.color = Color.parseColor(if (night) "#263B61" else "#D3DCEC")
        cv.drawArc(r, 135f, 270f, false, p)

        val frac = (v / maxV).coerceIn(0f, 1f)
        if (frac > 0.003f) {
            p.color = accent
            p.alpha = 55
            p.strokeWidth = stroke * 1.8f
            cv.drawArc(r, 135f, 270f * frac, false, p)
            p.alpha = 255
            p.strokeWidth = stroke
            cv.drawArc(r, 135f, 270f * frac, false, p)
        }

        // نقطه‌ی سفید روی نوک قوس
        val ang = Math.toRadians((135f + 270f * frac).toDouble())
        val px = cx + rad * cos(ang).toFloat()
        val py = cy + rad * sin(ang).toFloat()
        p.style = Paint.Style.FILL
        p.color = ink
        cv.drawCircle(px, py, stroke * 0.32f, p)

        p.textAlign = Paint.Align.CENTER
        p.color = ink
        p.typeface = Typeface.DEFAULT_BOLD
        p.textSize = d * 0.26f
        cv.drawText(fmt(v), cx, cy + d * 0.07f, p)

        p.typeface = Typeface.DEFAULT
        p.color = Color.parseColor(if (night) "#9AA7C7" else "#5B6B8C")
        p.textSize = d * 0.09f
        cv.drawText(unit, cx, cy + d * 0.21f, p)

        p.textSize = d * 0.065f
        val ly = cy + rad * 0.707f + stroke * 1.7f
        cv.drawText("0", cx - rad * 0.707f, ly, p)
        cv.drawText(fmt(maxV).removeSuffix(".00").removeSuffix(".0"), cx + rad * 0.707f, ly, p)
    }
}

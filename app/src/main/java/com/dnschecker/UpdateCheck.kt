package com.dnschecker

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale

// ---- آدرس فایل اطلاعات نسخه‌ی جدید؛ هر بار که آپدیت می‌دهی این فایل را روی سرورت عوض کن (نمونه: update.json) ----
const val UPDATE_URL = "https://ezzgame.ir/vip/update.json"

// زبان برنامه: اگر کاربر با دکمه‌ی بالای صفحه انتخاب کرده باشد همان، وگرنه از روی زبان گوشی
object Lang {
    private fun prefs(c: Context) = c.getSharedPreferences("app", Context.MODE_PRIVATE)
    fun isFa(c: Context): Boolean = when (prefs(c).getString("lang", null)) {
        "fa" -> true
        "en" -> false
        else -> Locale.getDefault().language == "fa"
    }
    fun set(c: Context, fa: Boolean) { prefs(c).edit().putString("lang", if (fa) "fa" else "en").apply() }
}

class UpdateInfo(val code: Long, val name: String, val url: String, val notes: String)

object UpdateCheck {
    private const val CHANNEL = "updates"
    private const val JOB_ID = 7001
    private const val NOTIF_ID = 7002
    private fun prefs(c: Context) = c.getSharedPreferences("update", Context.MODE_PRIVATE)

    @Suppress("DEPRECATION")
    private fun installedCode(c: Context): Long {
        val i = c.packageManager.getPackageInfo(c.packageName, 0)
        return if (Build.VERSION.SDK_INT >= 28) i.longVersionCode else i.versionCode.toLong()
    }

    // اطلاعات نسخه‌ی جدیدتر از نسخه‌ی نصب‌شده؛ اگر نسخه‌ی جدیدی نبود یا خطا شد null
    fun fetch(c: Context): UpdateInfo? = try {
        val conn = URL(UPDATE_URL).openConnection() as HttpURLConnection
        conn.connectTimeout = 8000; conn.readTimeout = 8000; conn.useCaches = false
        val j = JSONObject(conn.inputStream.bufferedReader().use { it.readText() })
        val code = j.optLong("versionCode", 0L)
        if (code <= installedCode(c)) null else {
            val notes = j.optString(if (Lang.isFa(c)) "notes_fa" else "notes_en").ifEmpty { j.optString("notes") }
            UpdateInfo(code, j.optString("versionName", code.toString()), j.optString("url", "https://ezzdigi.com"), notes)
        }
    } catch (e: Exception) { null }

    fun shouldPrompt(c: Context, u: UpdateInfo) = prefs(c).getLong("prompted", 0L) < u.code
    fun markPrompted(c: Context, u: UpdateInfo) { prefs(c).edit().putLong("prompted", u.code).apply() }

    @Suppress("DEPRECATION")
    fun notifyIfNew(c: Context, u: UpdateInfo) {
        val p = prefs(c)
        if (p.getLong("notified", 0L) >= u.code) return
        if (Build.VERSION.SDK_INT >= 33 && c.checkSelfPermission("android.permission.POST_NOTIFICATIONS") != PackageManager.PERMISSION_GRANTED) return
        val fa = Lang.isFa(c)
        val nm = c.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= 26)
            nm.createNotificationChannel(NotificationChannel(CHANNEL, if (fa) "به‌روزرسانی برنامه" else "App updates", NotificationManager.IMPORTANCE_DEFAULT))
        val open = Intent(Intent.ACTION_VIEW, Uri.parse(u.url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        val pi = PendingIntent.getActivity(c, 0, open, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val title = if (fa) "به‌روزرسانی جدید EzzDNS" else "New EzzDNS update"
        val base = if (fa) "نسخه‌ی ${u.name} آماده‌ی دانلود است" else "Version ${u.name} is ready to download"
        val text = if (u.notes.isNotEmpty()) base + "\n" + u.notes else base
        val b = if (Build.VERSION.SDK_INT >= 26) Notification.Builder(c, CHANNEL) else Notification.Builder(c)
        b.setSmallIcon(android.R.drawable.stat_sys_download_done).setContentTitle(title).setContentText(base)
            .setStyle(Notification.BigTextStyle().bigText(text)).setContentIntent(pi).setAutoCancel(true)
        nm.notify(NOTIF_ID, b.build())
        p.edit().putLong("notified", u.code).apply()
    }

    // بررسی دوره‌ای در پس‌زمینه (حدود هر ۶ ساعت؛ اندروید ممکن است کمی دیرتر اجرا کند)
    fun schedule(c: Context) {
        try {
            val js = c.getSystemService(Context.JOB_SCHEDULER_SERVICE) as JobScheduler
            if (js.allPendingJobs.any { it.id == JOB_ID }) return
            js.schedule(
                JobInfo.Builder(JOB_ID, ComponentName(c, UpdateJob::class.java))
                    .setPeriodic(6 * 60 * 60 * 1000L)
                    .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
                    .setPersisted(true).build()
            )
        } catch (e: Exception) { }
    }
}

class UpdateJob : JobService() {
    override fun onStartJob(p: JobParameters): Boolean {
        Thread {
            try { UpdateCheck.fetch(this)?.let { UpdateCheck.notifyIfNew(this, it) } } catch (e: Exception) { }
            jobFinished(p, false)
        }.start()
        return true
    }
    override fun onStopJob(p: JobParameters): Boolean = true
}

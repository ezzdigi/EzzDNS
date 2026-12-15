plugins { id("com.android.application"); id("org.jetbrains.kotlin.android") }
android {
    namespace = "com.dnschecker"
    compileSdk = 34
    defaultConfig { applicationId = "com.ezz.dns"; minSdk = 24; targetSdk = 34; versionCode = 8; versionName = "1.7" }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
    kotlinOptions { jvmTarget = "17" }
}

// اگر فایل‌های تم/رنگ موقع آپلود به ریپو نرسیده باشند، قبل از بیلد خودکار ساخته می‌شوند (فقط وقتی وجود نداشته باشند)
val ensureRes = tasks.register("ensureRes") {
    doLast {
        fun w(path: String, text: String) {
            val f = file("src/main/res/$path")
            if (!f.exists()) { f.parentFile.mkdirs(); f.writeText(text) }
        }
        w("values/colors.xml", """<?xml version="1.0" encoding="utf-8"?>
<resources><color name="ic_bg">#040B26</color></resources>
""")
        w("values/themes.xml", """<?xml version="1.0" encoding="utf-8"?>
<resources>
    <color name="win_bg">#EEF3FA</color>
    <style name="AppTheme" parent="android:Theme.DeviceDefault.Light.NoActionBar">
        <item name="android:windowBackground">@color/win_bg</item>
    </style>
</resources>
""")
        w("values-night/themes.xml", """<?xml version="1.0" encoding="utf-8"?>
<resources>
    <color name="win_bg">#070B18</color>
    <style name="AppTheme" parent="android:Theme.DeviceDefault.NoActionBar">
        <item name="android:windowBackground">@color/win_bg</item>
    </style>
</resources>
""")
    }
}
tasks.matching { it.name == "preBuild" }.configureEach { dependsOn(ensureRes) }

// RUEX TEAM (Android) — RX.kt · ค่าคงที่ + ตัวช่วย · © 2026 RECO STUDIO
package xyz.xreco.ruexteam

import android.annotation.SuppressLint
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.webkit.WebSettings
import android.webkit.WebView

object RX {
    const val BASE = "https://ruexteam.x-reco.xyz/"
    const val QUICK = "https://ruexteam.x-reco.xyz/quick"
    const val UA_SUFFIX = " RUEXApp/2.2 (Android)"
    val ALLOWED = setOf("ruexteam.x-reco.xyz", "x-reco.xyz", "www.x-reco.xyz")

    /** รหัสเครื่อง (ANDROID_ID) ใช้ผูกคีย์ 1 คีย์ 1 เครื่อง */
    @SuppressLint("HardwareIds")
    fun hwid(ctx: Context): String {
        val id = Settings.Secure.getString(ctx.contentResolver, Settings.Secure.ANDROID_ID) ?: "unknown"
        return "AND" + id.uppercase()
    }

    fun model(): String = (Build.MANUFACTURER.replaceFirstChar { it.uppercase() } + " " + Build.MODEL).replace("'", "")

    /** สคริปต์ที่ฉีดก่อนหน้าเว็บโหลด: บอกเว็บว่าเป็นแอป + สะพาน webkit.messageHandlers.rx */
    fun bootJs(ctx: Context): String =
        "window.RECO_APP=true;window.RECO_HWID='${hwid(ctx)}';window.RECO_DEVICE='${model()}';" +
        "window.webkit=window.webkit||{};window.webkit.messageHandlers={rx:{postMessage:function(m){try{RXAndroid.post(JSON.stringify(m))}catch(e){}}}};"

    @SuppressLint("SetJavaScriptEnabled")
    fun setup(wv: WebView) {
        val s = wv.settings
        s.javaScriptEnabled = true
        s.domStorageEnabled = true
        s.databaseEnabled = true
        s.mediaPlaybackRequiresUserGesture = false
        s.cacheMode = WebSettings.LOAD_DEFAULT
        s.userAgentString = s.userAgentString + UA_SUFFIX
        wv.setBackgroundColor(0x00000000)
        android.webkit.CookieManager.getInstance().setAcceptCookie(true)
        android.webkit.CookieManager.getInstance().setAcceptThirdPartyCookies(wv, true)
    }

    /** เปิดลิงก์ภายนอก (happ://, Safari ฯลฯ) — ถ้ายังไม่มี Happ จะพาไปหน้า Play Store */
    fun openExternal(ctx: Context, url: String) {
        val i = Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        try { ctx.startActivity(i) } catch (e: ActivityNotFoundException) {
            if (url.startsWith("happ", true)) {
                try { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("market://search?q=Happ%20Proxy%20Utility")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                catch (_: Exception) { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://play.google.com/store/search?q=Happ%20Proxy%20Utility")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
            }
        }
    }

    fun canOverlay(ctx: Context) = Build.VERSION.SDK_INT < 23 || Settings.canDrawOverlays(ctx)

    fun startBubble(ctx: Context) {
        if (!canOverlay(ctx)) return
        val i = Intent(ctx, OverlayService::class.java)
        if (Build.VERSION.SDK_INT >= 26) ctx.startForegroundService(i) else ctx.startService(i)
    }

    fun prefs(ctx: Context) = ctx.getSharedPreferences("rx", Context.MODE_PRIVATE)
}

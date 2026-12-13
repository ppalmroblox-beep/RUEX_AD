// RUEX TEAM (Android) — MainActivity.kt · หน้าแอป (WebView) + ขอสิทธิ์ปุ่มลอย · © 2026 RECO STUDIO
package xyz.xreco.ruexteam

import android.Manifest
import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.provider.Settings
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.ProgressBar
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature
import org.json.JSONObject

class MainActivity : Activity() {
    private lateinit var web: WebView
    private lateinit var splash: View
    private var asked = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val root = FrameLayout(this).apply { setBackgroundColor(0xFF080510.toInt()) }
        web = WebView(this)
        RX.setup(web)
        web.addJavascriptInterface(Bridge(), "RXAndroid")
        if (WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT)) {
            WebViewCompat.addDocumentStartJavaScript(web, RX.bootJs(this), setOf("https://ruexteam.x-reco.xyz"))
        }
        web.webChromeClient = WebChromeClient()
        web.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(view: WebView, req: WebResourceRequest): Boolean {
                val u = req.url
                val sc = (u.scheme ?: "").lowercase()
                if (sc != "http" && sc != "https") { RX.openExternal(this@MainActivity, u.toString()); return true }
                val host = (u.host ?: "").lowercase()
                if (!RX.ALLOWED.contains(host)) { RX.openExternal(this@MainActivity, u.toString()); return true }
                // โปรไฟล์ UUID/DNS เป็นของ iPhone — บน Android ให้เปิดในเบราว์เซอร์
                if (u.path?.startsWith("/udid") == true || u.path?.startsWith("/profile") == true) { RX.openExternal(this@MainActivity, u.toString()); return true }
                return false
            }
            override fun onPageStarted(view: WebView, url: String?, favicon: Bitmap?) {
                if (!WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT)) view.evaluateJavascript(RX.bootJs(this@MainActivity), null)
            }
            override fun onPageFinished(view: WebView, url: String?) {
                splash.animate().alpha(0f).setDuration(350).withEndAction { splash.visibility = View.GONE }.start()
            }
        }
        root.addView(web, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))

        // หน้าโหลด (โลโก้)
        splash = FrameLayout(this).apply {
            setBackgroundColor(0xFF080510.toInt())
            addView(ImageView(context).apply { setImageResource(R.drawable.rx_logo) },
                FrameLayout.LayoutParams(dp(200), dp(200), android.view.Gravity.CENTER))
            addView(ProgressBar(context).apply { indeterminateTintList = android.content.res.ColorStateList.valueOf(0xFFE9D5FF.toInt()) },
                FrameLayout.LayoutParams(dp(28), dp(28), android.view.Gravity.CENTER).apply { topMargin = dp(150) })
        }
        root.addView(splash, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        setContentView(root)
        web.loadUrl(RX.BASE)
        handleIntent(intent)
    }

    override fun onNewIntent(intent: Intent) { super.onNewIntent(intent); handleIntent(intent) }
    private fun handleIntent(i: Intent?) { if (i?.data?.scheme == "ruexteam") web.reload() }

    override fun onResume() {
        super.onResume()
        if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 7)
        }
        if (RX.canOverlay(this)) RX.startBubble(this)
        else if (!asked && !RX.prefs(this).getBoolean("skip_overlay", false)) { asked = true; askOverlay() }
    }

    private fun askOverlay() {
        AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
            .setTitle("เปิดปุ่มลอย RUEX TEAM")
            .setMessage("ให้สิทธิ์ \"แสดงทับแอปอื่น\" เพื่อใช้ปุ่มลอยเปิดเมนูตั้งค่าเน็ตได้ทุกแอป รวมถึงตอนเล่นเกม")
            .setPositiveButton("ไปเปิดสิทธิ์") { _, _ ->
                startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
            }
            .setNegativeButton("ไว้ทีหลัง") { _, _ -> RX.prefs(this).edit().putBoolean("skip_overlay", true).apply() }
            .show()
    }

    // แตะ 3 นิ้ว 2 ครั้ง (ในแอป) → เปิดเมนูด่วน
    private var lastTri = 0L
    override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
        if (ev.actionMasked == MotionEvent.ACTION_POINTER_DOWN && ev.pointerCount == 3) {
            val now = SystemClock.uptimeMillis()
            if (now - lastTri < 450) { lastTri = 0; openQuick() } else lastTri = now
        }
        return super.dispatchTouchEvent(ev)
    }

    private fun openQuick() {
        if (RX.canOverlay(this)) startService(Intent(this, OverlayService::class.java).setAction(OverlayService.ACTION_OPEN))
        else askOverlay()
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() { if (web.canGoBack()) web.goBack() else super.onBackPressed() }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    inner class Bridge {
        @JavascriptInterface
        fun post(json: String) {
            try {
                val o = JSONObject(json)
                when (o.optString("type")) {
                    "ready" -> RX.prefs(this@MainActivity).edit().putBoolean("has_key", o.optJSONObject("info") != null).apply()
                    "openQuick" -> runOnUiThread { openQuick() }
                }
            } catch (_: Exception) {}
        }
    }
}

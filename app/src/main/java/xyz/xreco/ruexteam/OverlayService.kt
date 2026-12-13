// RUEX TEAM (Android) — OverlayService.kt
// ปุ่มลอยทำงานเบื้องหลัง (foreground service) แสดงทับทุกแอป · แตะ = เปิดเมนูตั้งค่าเน็ตด่วน
// © 2026 RECO STUDIO
package xyz.xreco.ruexteam

import android.animation.ValueAnimator
import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.PixelFormat
import android.os.Build
import android.os.IBinder
import android.os.VibrationEffect
import android.os.Vibrator
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.view.animation.OvershootInterpolator
import android.webkit.JavascriptInterface
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import android.widget.ImageView
import org.json.JSONObject
import kotlin.math.abs

class OverlayService : Service() {
    companion object {
        const val ACTION_OPEN = "xyz.xreco.ruexteam.OPEN"
        const val ACTION_STOP = "xyz.xreco.ruexteam.STOP"
        private const val CH = "rx_bubble"
    }

    private lateinit var wm: WindowManager
    private var bubble: FrameLayout? = null
    private var bubbleLp: WindowManager.LayoutParams? = null
    private var panel: FrameLayout? = null
    private var panelWeb: WebView? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        wm = getSystemService(WINDOW_SERVICE) as WindowManager
        startFg()
        if (RX.canOverlay(this)) showBubble()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_OPEN -> openPanel()
            ACTION_STOP -> { stopSelf(); return START_NOT_STICKY }
        }
        return START_STICKY
    }

    override fun onDestroy() {
        closePanel()
        bubble?.let { try { wm.removeView(it) } catch (_: Exception) {} }
        bubble = null
        super.onDestroy()
    }

    // ---------- แจ้งเตือน (ให้ทำงานเบื้องหลังได้ตลอด) ----------
    private fun startFg() {
        val nm = getSystemService(NotificationManager::class.java)
        if (Build.VERSION.SDK_INT >= 26) nm.createNotificationChannel(NotificationChannel(CH, "ปุ่มลอย RUEX TEAM", NotificationManager.IMPORTANCE_LOW))
        val pf = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        val open = PendingIntent.getService(this, 1, Intent(this, OverlayService::class.java).setAction(ACTION_OPEN), pf)
        val stop = PendingIntent.getService(this, 2, Intent(this, OverlayService::class.java).setAction(ACTION_STOP), pf)
        val app = PendingIntent.getActivity(this, 3, Intent(this, MainActivity::class.java), pf)
        val b = if (Build.VERSION.SDK_INT >= 26) Notification.Builder(this, CH) else @Suppress("DEPRECATION") Notification.Builder(this)
        val n = b.setSmallIcon(android.R.drawable.ic_menu_compass)
            .setContentTitle("RUEX TEAM ทำงานอยู่")
            .setContentText("แตะปุ่มลอยเพื่อเปิดเมนูตั้งค่าเน็ต")
            .setContentIntent(app)
            .setOngoing(true)
            .addAction(Notification.Action.Builder(null, "เปิดเมนู", open).build())
            .addAction(Notification.Action.Builder(null, "ปิดปุ่มลอย", stop).build())
            .build()
        if (Build.VERSION.SDK_INT >= 34) startForeground(9, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        else startForeground(9, n)
    }

    private fun type() = if (Build.VERSION.SDK_INT >= 26) WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        else @Suppress("DEPRECATION") WindowManager.LayoutParams.TYPE_PHONE

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    // ---------- ปุ่มลอย ----------
    @SuppressLint("ClickableViewAccessibility")
    private fun showBubble() {
        if (bubble != null) return
        val size = dp(58)
        val v = FrameLayout(this).apply {
            setBackgroundResource(R.drawable.bubble_bg)
            elevation = dp(8).toFloat()
            addView(ImageView(context).apply { setImageResource(R.drawable.rx_logo); setPadding(dp(7), dp(7), dp(7), dp(7)) },
                FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
            alpha = 0.92f
        }
        val lp = WindowManager.LayoutParams(size, size, type(),
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT).apply {
            gravity = Gravity.TOP or Gravity.START
            x = RX.prefs(this@OverlayService).getInt("bx", resources.displayMetrics.widthPixels - size - dp(6))
            y = RX.prefs(this@OverlayService).getInt("by", resources.displayMetrics.heightPixels / 3)
        }
        var downX = 0f; var downY = 0f; var sx = 0; var sy = 0; var moved = false
        v.setOnTouchListener { _, e ->
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> { downX = e.rawX; downY = e.rawY; sx = lp.x; sy = lp.y; moved = false
                    v.animate().scaleX(0.9f).scaleY(0.9f).alpha(1f).setDuration(120).start() }
                MotionEvent.ACTION_MOVE -> {
                    val dx = e.rawX - downX; val dy = e.rawY - downY
                    if (abs(dx) > dp(6) || abs(dy) > dp(6)) moved = true
                    if (moved) { lp.x = sx + dx.toInt(); lp.y = sy + dy.toInt(); try { wm.updateViewLayout(v, lp) } catch (_: Exception) {} }
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    v.animate().scaleX(1f).scaleY(1f).alpha(0.92f).setDuration(160).start()
                    if (!moved) { buzz(); openPanel() } else snap(v, lp)
                }
            }
            true
        }
        wm.addView(v, lp)
        bubble = v; bubbleLp = lp
        v.scaleX = 0f; v.scaleY = 0f
        v.animate().scaleX(1f).scaleY(1f).setInterpolator(OvershootInterpolator()).setDuration(380).start()
    }

    private fun snap(v: View, lp: WindowManager.LayoutParams) {
        val w = resources.displayMetrics.widthPixels
        val target = if (lp.x + v.width / 2 < w / 2) dp(6) else w - v.width - dp(6)
        ValueAnimator.ofInt(lp.x, target).apply {
            duration = 260; interpolator = OvershootInterpolator(1.2f)
            addUpdateListener { lp.x = it.animatedValue as Int; try { wm.updateViewLayout(v, lp) } catch (_: Exception) {} }
            start()
        }
        RX.prefs(this).edit().putInt("bx", target).putInt("by", lp.y).apply()
    }

    private fun buzz() {
        try {
            val vb = getSystemService(VIBRATOR_SERVICE) as Vibrator
            if (Build.VERSION.SDK_INT >= 26) vb.vibrate(VibrationEffect.createOneShot(12, 120)) else @Suppress("DEPRECATION") vb.vibrate(12)
        } catch (_: Exception) {}
    }

    // ---------- แผงเมนู (หน้าเว็บ /quick) ----------
    @SuppressLint("SetJavaScriptEnabled")
    private fun openPanel() {
        if (!RX.canOverlay(this)) return
        if (panel != null) { closePanel(); return }
        bubble?.visibility = View.GONE
        val dm = resources.displayMetrics
        val root = FrameLayout(this).apply {
            setBackgroundColor(0x99000000.toInt())
            setOnClickListener { closePanel() }
            alpha = 0f
        }
        val w = minOf(dm.widthPixels - dp(16), dp(420))
        val h = minOf((dm.heightPixels * 0.86).toInt(), dp(760))
        val web = WebView(this)
        RX.setup(web)
        web.addJavascriptInterface(PanelBridge(), "RXAndroid")
        web.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(view: WebView, req: WebResourceRequest): Boolean {
                val sc = (req.url.scheme ?: "").lowercase()
                if (sc != "http" && sc != "https") { RX.openExternal(this@OverlayService, req.url.toString()); closePanel(); return true }
                return false
            }
        }
        web.setOnClickListener { }
        web.loadUrl(RX.QUICK + "?t=" + System.currentTimeMillis())
        root.addView(web, FrameLayout.LayoutParams(w, h, Gravity.CENTER_HORIZONTAL or Gravity.BOTTOM).apply { bottomMargin = dp(10) })
        val lp = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT, type(),
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT)
        wm.addView(root, lp)
        panel = root; panelWeb = web
        root.animate().alpha(1f).setDuration(180).start()
        web.translationY = dp(60).toFloat()
        web.animate().translationY(0f).setInterpolator(OvershootInterpolator(0.9f)).setDuration(320).start()
    }

    private fun closePanel() {
        val p = panel ?: return
        panel = null
        panelWeb?.animate()?.translationY(dp(60).toFloat())?.setDuration(160)?.start()
        p.animate().alpha(0f).setDuration(170).withEndAction {
            try { wm.removeView(p) } catch (_: Exception) {}
            panelWeb?.destroy(); panelWeb = null
            bubble?.visibility = View.VISIBLE
        }.start()
    }

    inner class PanelBridge {
        @JavascriptInterface
        fun post(json: String) {
            val o = try { JSONObject(json) } catch (_: Exception) { return }
            android.os.Handler(mainLooper).post {
                when (o.optString("type")) {
                    "close" -> closePanel()
                    "openApp" -> { closePanel(); startActivity(Intent(this@OverlayService, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                    "happ" -> { val u = o.optString("url"); if (u.isNotEmpty()) RX.openExternal(this@OverlayService, u); closePanel() }
                }
            }
        }
    }
}

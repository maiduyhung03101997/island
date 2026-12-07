package com.example.island

import android.animation.ValueAnimator
import android.app.Notification
import android.app.PendingIntent
import android.content.*
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.os.*
import android.provider.Settings
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.text.TextUtils
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.view.animation.OvershootInterpolator
import android.widget.*

class IslandService : NotificationListenerService() {
    private var wm: WindowManager? = null
    private var holder: FrameLayout? = null
    private lateinit var pill: FrameLayout
    private lateinit var content: LinearLayout
    private lateinit var icon: ImageView
    private lateinit var title: TextView
    private lateinit var body: TextView
    private val h = Handler(Looper.getMainLooper())
    private val collapseTask = Runnable { setExpanded(false) }
    private var expanded = false
    private var action: PendingIntent? = null
    private var anim: ValueAnimator? = null

    private val power = object : BroadcastReceiver() {
        override fun onReceive(c: Context, i: Intent) {
            val bm = getSystemService(BATTERY_SERVICE) as BatteryManager
            val lvl = bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)
            show(null, "Đang sạc ⚡", "Pin $lvl%", null)
        }
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    override fun onListenerConnected() {
        addOverlay()
        val f = IntentFilter(Intent.ACTION_POWER_CONNECTED)
        if (Build.VERSION.SDK_INT >= 33) registerReceiver(power, f, RECEIVER_NOT_EXPORTED) else registerReceiver(power, f)
    }

    override fun onListenerDisconnected() { cleanup() }
    override fun onDestroy() { cleanup(); super.onDestroy() }

    private fun cleanup() {
        runCatching { unregisterReceiver(power) }
        holder?.let { runCatching { wm?.removeView(it) } }
        holder = null
    }

    private fun addOverlay() {
        if (holder != null || !Settings.canDrawOverlays(this)) return
        wm = getSystemService(WINDOW_SERVICE) as WindowManager
        icon = ImageView(this)
        title = TextView(this).apply {
            setTextColor(Color.WHITE); textSize = 14f; setTypeface(null, Typeface.BOLD)
            maxLines = 1; ellipsize = TextUtils.TruncateAt.END
        }
        body = TextView(this).apply {
            setTextColor(0xFFBBBBBB.toInt()); textSize = 12f
            maxLines = 1; ellipsize = TextUtils.TruncateAt.END
        }
        val texts = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            addView(title); addView(body)
        }
        content = LinearLayout(this).apply {
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(16), 0, dp(16), 0)
            alpha = 0f
            addView(icon, LinearLayout.LayoutParams(dp(36), dp(36)))
            addView(texts, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply { marginStart = dp(12) })
        }
        pill = FrameLayout(this).apply {
            background = GradientDrawable().apply { setColor(Color.BLACK); cornerRadius = dp(100).toFloat() }
            addView(content, FrameLayout.LayoutParams(-1, -1))
            setOnClickListener {
                if (expanded) { runCatching { action?.send() }; setExpanded(false) } else setExpanded(true)
            }
        }
        holder = FrameLayout(this).apply { addView(pill, FrameLayout.LayoutParams(dp(110), dp(30))) }
        val lp = WindowManager.LayoutParams(
            -2, -2, WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        ).apply { gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL; y = dp(8) }
        wm?.addView(holder, lp)
    }

    private fun show(d: Drawable?, t: String, b: String, pi: PendingIntent?) {
        if (holder == null) return
        icon.setImageDrawable(d); icon.visibility = if (d == null) View.GONE else View.VISIBLE
        title.text = t; body.text = b; action = pi
        if (expanded) { h.removeCallbacks(collapseTask); h.postDelayed(collapseTask, 4000) } else setExpanded(true)
    }

    private fun setExpanded(e: Boolean) {
        if (holder == null) return
        expanded = e
        h.removeCallbacks(collapseTask)
        val lp = pill.layoutParams
        val w0 = lp.width; val h0 = lp.height
        val w1 = dp(if (e) 340 else 110); val h1 = dp(if (e) 72 else 30)
        val a0 = content.alpha; val a1 = if (e) 1f else 0f
        anim?.cancel()
        anim = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 400
            interpolator = OvershootInterpolator(1.0f)
            addUpdateListener {
                val f = it.animatedValue as Float
                lp.width = (w0 + (w1 - w0) * f).toInt()
                lp.height = (h0 + (h1 - h0) * f).toInt()
                pill.layoutParams = lp
                content.alpha = (a0 + (a1 - a0) * f.coerceIn(0f, 1f))
            }
            start()
        }
        if (e) h.postDelayed(collapseTask, 4000)
    }

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        val n = sbn.notification
        if (n.flags and Notification.FLAG_GROUP_SUMMARY != 0) return
        val ex = n.extras
        if (n.flags and Notification.FLAG_ONGOING_EVENT != 0 &&
            !ex.containsKey(Notification.EXTRA_MEDIA_SESSION)) return
        val t = ex.getCharSequence(Notification.EXTRA_TITLE)?.toString() ?: return
        val b = ex.getCharSequence(Notification.EXTRA_TEXT)?.toString() ?: ""
        val ic = runCatching { packageManager.getApplicationIcon(sbn.packageName) }.getOrNull()
        h.post { show(ic, t, b, n.contentIntent) }
    }
}

package com.example.island

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.widget.*

class MainActivity : Activity() {
    private lateinit var status: TextView

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        val d = resources.displayMetrics.density
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding((24 * d).toInt(), 0, (24 * d).toInt(), 0)
        }
        status = TextView(this).apply { textSize = 16f; gravity = Gravity.CENTER }
        val b1 = Button(this).apply {
            text = "1. Cấp quyền hiển thị trên ứng dụng khác"
            setOnClickListener {
                startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
            }
        }
        val b2 = Button(this).apply {
            text = "2. Cấp quyền truy cập thông báo"
            setOnClickListener { startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) }
        }
        root.addView(status); root.addView(b1); root.addView(b2)
        setContentView(root)
    }

    override fun onResume() {
        super.onResume()
        val overlay = Settings.canDrawOverlays(this)
        val notif = Settings.Secure.getString(contentResolver, "enabled_notification_listeners")
            ?.contains(packageName) == true
        status.text = "Hiển thị trên ứng dụng khác: ${if (overlay) "✅" else "❌"}\n" +
            "Truy cập thông báo: ${if (notif) "✅" else "❌"}\n\n" +
            if (overlay && notif) "Xong! Đảo động sẽ hiện ở đỉnh màn hình khi có thông báo." else "Hãy cấp đủ 2 quyền bên dưới."
    }
}

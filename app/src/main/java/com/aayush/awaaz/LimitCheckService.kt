package com.aayush.awaaz

import android.app.*
import android.content.Intent
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper

// Har 5 min me check karta hai: limit se zyada ho gaya to notification.
// Android battery-saving ki wajah se ye background me har phone par
// hamesha exact time par nahi chalega — ye bhi Android ki seema hai.
class LimitCheckService : Service() {
    private val handler = Handler(Looper.getMainLooper())
    override fun onBind(i: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        val ch = "limitcheck"
        if (Build.VERSION.SDK_INT >= 26) {
            val mgr = getSystemService(NotificationManager::class.java)
            mgr.createNotificationChannel(NotificationChannel(ch, "Time limit nazar rakh raha hai", NotificationManager.IMPORTANCE_MIN))
        }
        startForeground(3, Notification.Builder(this, ch).setContentTitle("Awaaz time limit check kar raha hai")
            .setSmallIcon(android.R.drawable.ic_popup_reminder).build())
        check()
    }
    private fun check() {
        val prefs = getSharedPreferences("awaaz", MODE_PRIVATE)
        Usage.apps.forEach { (name, pkg) ->
            val limit = prefs.getInt("limit_$pkg", 0)
            if (limit > 0) {
                val used = Usage.minutesToday(this, pkg)
                if (used >= limit && !prefs.getBoolean("notified_${pkg}_${used/limit}", false)) {
                    Usage.notify(this, "$name ki limit khatam", "Aaj $used min ho gaya, limit $limit min thi")
                }
            }
        }
        handler.postDelayed({ check() }, 5 * 60 * 1000)
    }
    override fun onDestroy() { handler.removeCallbacksAndMessages(null); super.onDestroy() }
}

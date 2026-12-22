package com.aayush.awaaz

import android.app.AppOpsManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Process
import android.provider.Settings
import java.util.Calendar

// Instagram/YouTube par aaj, aur pichle 30 din, kitna time gaya — ye
// Android khud deta hai (Reels/Shorts ka alag count Android nahi deta,
// sirf poora app-use ka time deta hai).
object Usage {
    val apps = mapOf("Instagram" to "com.instagram.android", "YouTube" to "com.google.android.youtube")

    fun hasPermission(ctx: Context): Boolean {
        val ops = ctx.getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager
        val mode = ops.unsafeCheckOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), ctx.packageName)
        return mode == AppOpsManager.MODE_ALLOWED
    }
    fun askPermission(ctx: Context) = ctx.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))

    fun minutesToday(ctx: Context, pkg: String): Long = minutesSince(ctx, pkg, startOfToday())
    fun minutesLast30Days(ctx: Context, pkg: String): Long =
        minutesSince(ctx, pkg, System.currentTimeMillis() - 30L * 24 * 60 * 60 * 1000)

    private fun startOfToday(): Long = Calendar.getInstance().apply {
        set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
    }.timeInMillis

    private fun minutesSince(ctx: Context, pkg: String, from: Long): Long {
        if (!hasPermission(ctx)) return -1
        val usm = ctx.getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
        val list = usm.queryUsageStats(UsageStatsManager.INTERVAL_DAILY, from, System.currentTimeMillis())
        return (list?.filter { it.packageName == pkg }?.sumOf { it.totalTimeInForeground } ?: 0L) / 60000
    }

    fun notify(ctx: Context, title: String, text: String) {
        val ch = "limit"
        if (Build.VERSION.SDK_INT >= 26) {
            val mgr = ctx.getSystemService(NotificationManager::class.java)
            mgr.createNotificationChannel(NotificationChannel(ch, "Time limit alert", NotificationManager.IMPORTANCE_HIGH))
        }
        val n = android.app.Notification.Builder(ctx, ch).setContentTitle(title).setContentText(text)
            .setSmallIcon(android.R.drawable.ic_popup_reminder).setAutoCancel(true).build()
        (ctx.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager).notify(2, n)
    }
}

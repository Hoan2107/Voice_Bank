package com.vd.bankvoice

import android.app.*
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.service.notification.NotificationListenerService

/** Dịch vụ chạy nền có thông báo cố định → hệ thống không giết tiến trình, BankListener luôn sẵn sàng. */
class KeepAliveService : Service() {
    companion object {
        const val CH = "keepalive"
        fun start(c: Context) {
            val i = Intent(c, KeepAliveService::class.java)
            try { if (Build.VERSION.SDK_INT >= 26) c.startForegroundService(i) else c.startService(i) } catch (_: Exception) {}
        }
        /** Ép hệ thống kết nối lại NotificationListener (máy TQ hay tự ngắt). */
        fun rebind(c: Context) {
            val cn = ComponentName(c, BankListener::class.java)
            if (Build.VERSION.SDK_INT >= 24) try { NotificationListenerService.requestRebind(cn) } catch (_: Exception) {}
        }
    }

    override fun onBind(i: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val nm = getSystemService(NotificationManager::class.java)
        if (Build.VERSION.SDK_INT >= 26)
            nm.createNotificationChannel(NotificationChannel(CH, "Đang lắng nghe biến động", NotificationManager.IMPORTANCE_MIN).apply { setShowBadge(false) })
        val pi = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        val b = if (Build.VERSION.SDK_INT >= 26) Notification.Builder(this, CH) else Notification.Builder(this)
        val n = b.setSmallIcon(android.R.drawable.ic_lock_silent_mode_off)
            .setContentTitle("🔊 Đọc Biến Động đang chạy")
            .setContentText("Sẽ đọc to ngay khi có tiền vào")
            .setOngoing(true).setContentIntent(pi).build()
        if (Build.VERSION.SDK_INT >= 34) startForeground(1, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        else startForeground(1, n)
        rebind(this)
        return START_STICKY
    }

    override fun onTaskRemoved(rootIntent: Intent?) { start(this); super.onTaskRemoved(rootIntent) }
}

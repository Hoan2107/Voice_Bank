package com.vd.bankvoice

import android.app.Notification
import android.content.Context
import android.os.PowerManager
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification

class BankListener : NotificationListenerService() {
    private var speaker: Speaker? = null
    private val recent = LinkedHashMap<String, Long>()

    private fun sp(): Speaker = speaker ?: Speaker(applicationContext).also { speaker = it }

    override fun onListenerConnected() {
        super.onListenerConnected()
        sp()                                // khởi tạo giọng đọc sẵn, không chờ thông báo đầu tiên
        KeepAliveService.start(this)
    }

    override fun onListenerDisconnected() {
        super.onListenerDisconnected()
        KeepAliveService.rebind(this)       // bị ngắt → xin kết nối lại ngay
    }

    override fun onDestroy() { speaker?.shutdown(); speaker = null; super.onDestroy() }

    private fun appName(pkg: String): String = try {
        val pm = packageManager
        pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString()
    } catch (_: Exception) { pkg }

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        try { handle(sbn) } catch (_: Exception) {}
    }

    private fun handle(sbn: StatusBarNotification) {
        val p = Prefs(this)
        if (!p.enabled || sbn.packageName == packageName) return
        val n = sbn.notification
        if (n.flags and Notification.FLAG_GROUP_SUMMARY != 0) return
        val ex = n.extras
        val title = ex.getCharSequence(Notification.EXTRA_TITLE)?.toString() ?: ""
        val body = (ex.getCharSequence(Notification.EXTRA_BIG_TEXT) ?: ex.getCharSequence(Notification.EXTRA_TEXT))?.toString() ?: ""
        val full = "$title. $body"
        // Khối 1: chỉ nhận thông báo từ ngân hàng / ví
        if (!BankFilter.isBank(sbn.packageName, Parser.plain(full), p.keyword)) return
        // Chống đọc trùng
        val now = System.currentTimeMillis()
        val it = recent.entries.iterator()
        while (it.hasNext()) if (now - it.next().value > 60_000) it.remove()
        val key = sbn.packageName + body
        if (recent.containsKey(key)) return
        recent[key] = now
        // Khối 2-4
        val tx = Parser.parse(full) ?: return
        if (!tx.up && !p.readDecrease) return
        val bank = appName(sbn.packageName)
        val text = Parser.sentence(tx, p, bank)
        History.add(this, bank, tx)
        // Giữ CPU thức để đọc xong khi màn hình tắt
        val wl = (getSystemService(Context.POWER_SERVICE) as PowerManager)
            .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "bankvoice:speak")
        wl.acquire(30_000)
        // Khối 5
        sp().say(text)
    }
}

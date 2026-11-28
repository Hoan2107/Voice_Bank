package com.vd.bankvoice

import android.app.Notification
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification

class BankListener : NotificationListenerService() {
    private lateinit var speaker: Speaker
    private val recent = LinkedHashMap<String, Long>()

    override fun onCreate() { super.onCreate(); speaker = Speaker(this) }
    override fun onDestroy() { speaker.shutdown(); super.onDestroy() }

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        val p = Prefs(this)
        if (!p.enabled || sbn.packageName == packageName) return
        val ex = sbn.notification.extras
        val title = ex.getCharSequence(Notification.EXTRA_TITLE)?.toString() ?: ""
        val body = (ex.getCharSequence(Notification.EXTRA_BIG_TEXT) ?: ex.getCharSequence(Notification.EXTRA_TEXT))?.toString() ?: ""
        val full = "$title. $body"
        // Khối 1: điều kiện từ khoá
        if (!full.contains(p.keyword, ignoreCase = true)) return
        // Chống đọc trùng (app ngân hàng hay cập nhật thông báo nhiều lần)
        val now = System.currentTimeMillis()
        recent.entries.removeIf { now - it.value > 60_000 }
        if (recent.containsKey(body)) return
        recent[body] = now
        // Khối 2-4
        val tx = Parser.parse(body) ?: Parser.parse(full) ?: return
        if (!tx.up && !p.readDecrease) return
        // Khối 5
        speaker.say(Parser.sentence(tx, p))
    }
}

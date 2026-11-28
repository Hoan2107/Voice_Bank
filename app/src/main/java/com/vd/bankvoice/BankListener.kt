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
        DebugLog.setConnected(this, true)
        DebugLog.add(this, "✅ Dịch vụ đã kết nối")
        try { sp() } catch (e: Exception) { DebugLog.add(this, "Lỗi giọng: ${e.message}") }
        KeepAliveService.start(this)
    }

    override fun onListenerDisconnected() {
        super.onListenerDisconnected()
        DebugLog.setConnected(this, false)
        DebugLog.add(this, "⚠️ Dịch vụ bị ngắt – đang kết nối lại")
        KeepAliveService.rebind(this)
    }

    override fun onDestroy() { speaker?.shutdown(); speaker = null; super.onDestroy() }

    private fun appName(pkg: String): String = try {
        val pm = packageManager
        pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString()
    } catch (_: Exception) { pkg }

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        try { handle(sbn) } catch (e: Throwable) { DebugLog.add(this, "❌ Lỗi ${sbn.packageName}: ${e.javaClass.simpleName} ${e.message}") }
    }

    private fun textOf(n: Notification): Pair<String, String> {
        val ex = n.extras
        val title = (ex.getCharSequence(Notification.EXTRA_TITLE_BIG) ?: ex.getCharSequence(Notification.EXTRA_TITLE))?.toString() ?: ""
        val parts = mutableListOf<String>()
        ex.getCharSequence(Notification.EXTRA_BIG_TEXT)?.let { parts += it.toString() }
        if (parts.isEmpty()) ex.getCharSequence(Notification.EXTRA_TEXT)?.let { parts += it.toString() }
        ex.getCharSequenceArray(Notification.EXTRA_TEXT_LINES)?.forEach { parts += it.toString() }
        if (parts.isEmpty()) n.tickerText?.let { parts += it.toString() }
        ex.getCharSequence(Notification.EXTRA_SUB_TEXT)?.let { parts += it.toString() }
        return title to parts.joinToString(" ")
    }

    private fun handle(sbn: StatusBarNotification) {
        val pkg = sbn.packageName
        if (pkg == packageName || pkg == "android" || pkg == "com.android.systemui") return
        val p = Prefs(this)
        if (!p.enabled) return
        val (title, body) = textOf(sbn.notification)
        if (title.isBlank() && body.isBlank()) return
        val full = java.text.Normalizer.normalize("$title. $body", java.text.Normalizer.Form.NFC)
        val bank = appName(pkg)

        // Khối 1: chỉ nhận từ ngân hàng / ví
        if (!BankFilter.isBank(pkg, Parser.plain(full), p.keyword)) return

        // Chống đọc trùng 60s
        val now = System.currentTimeMillis()
        val itr = recent.entries.iterator()
        while (itr.hasNext()) if (now - itr.next().value > 60_000) itr.remove()
        val key = pkg + full
        if (recent.containsKey(key)) return
        recent[key] = now

        // Khối 2-4
        val tx = Parser.parse(full)
        if (tx == null) { DebugLog.add(this, "⏭ $bank: không thấy số tiền – \"${full.take(90)}\""); return }
        if (!tx.up && !p.readDecrease) { DebugLog.add(this, "⏭ $bank: tiền giảm (đang tắt đọc)"); return }
        val text = Parser.sentence(tx, p, bank)
        History.add(this, bank, tx)
        DebugLog.add(this, "🔊 $text")

        try {
            (getSystemService(Context.POWER_SERVICE) as PowerManager)
                .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "bankvoice:speak").acquire(30_000)
        } catch (_: Exception) {}
        // Khối 5
        sp().say(text)
    }
}

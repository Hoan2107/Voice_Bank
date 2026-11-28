package com.vd.bankvoice

import android.content.Context
import java.text.SimpleDateFormat
import java.util.*

object History {
    fun add(c: Context, bank: String, tx: Parser.Tx) {
        val p = c.getSharedPreferences("hist", Context.MODE_PRIVATE)
        val t = SimpleDateFormat("HH:mm dd/MM", Locale.US).format(Date())
        val line = "$t\t$bank\t${if (tx.up) "+" else "-"}${"%,d".format(tx.amount).replace(',', '.')}\t${tx.content ?: ""}"
        val list = (listOf(line) + get(c)).take(20)
        p.edit().putString("l", list.joinToString("\n")).apply()
    }
    fun get(c: Context): List<String> =
        c.getSharedPreferences("hist", Context.MODE_PRIVATE).getString("l", "")!!.split("\n").filter { it.isNotBlank() }
}

/** Nhật ký chẩn đoán: mọi thông báo nhận được + lý do bỏ qua / đã đọc. */
object DebugLog {
    fun add(c: Context, msg: String) {
        val p = c.getSharedPreferences("hist", Context.MODE_PRIVATE)
        val t = SimpleDateFormat("HH:mm:ss", Locale.US).format(Date())
        val list = (listOf("$t  $msg".replace("\n", " ").take(160)) + get(c)).take(15)
        p.edit().putString("dbg", list.joinToString("\n")).apply()
    }
    fun get(c: Context): List<String> =
        c.getSharedPreferences("hist", Context.MODE_PRIVATE).getString("dbg", "")!!.split("\n").filter { it.isNotBlank() }
    fun setConnected(c: Context, v: Boolean) =
        c.getSharedPreferences("hist", Context.MODE_PRIVATE).edit().putLong("conn", if (v) System.currentTimeMillis() else 0L).apply()
    fun connected(c: Context) = c.getSharedPreferences("hist", Context.MODE_PRIVATE).getLong("conn", 0L) > 0L
}

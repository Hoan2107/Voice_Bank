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

package com.vd.bankvoice

/** Đổi số sang chữ tiếng Việt. short=true: "sáu năm" thay cho "sáu mươi lăm". Các nhóm ngăn bằng dấu phẩy để giọng đọc ngắt nghỉ. */
object VnNumber {
    private val cs = arrayOf("không","một","hai","ba","bốn","năm","sáu","bảy","tám","chín")
    private val dv = arrayOf("", " nghìn", " triệu", " tỷ")

    private fun group(n: Int, full: Boolean, short: Boolean): String {
        val t = n / 100; val c = n / 10 % 10; val d = n % 10
        val w = mutableListOf<String>()
        if (full || t > 0) w += "${cs[t]} trăm"
        if (c >= 2) {
            if (short && d != 0) {
                w += cs[c]
                w += when (d) { 1 -> "mốt"; 5 -> "lăm"; else -> cs[d] }
                return w.joinToString(" ")
            }
            w += "${cs[c]} mươi"
        } else if (c == 1) w += "mười"
        else if (d > 0 && (full || t > 0)) w += "lẻ"
        if (d > 0) w += when {
            d == 1 && c >= 2 -> "mốt"
            d == 5 && c >= 1 -> "lăm"
            d == 4 && c >= 2 -> "tư"
            else -> cs[d]
        }
        return w.joinToString(" ")
    }

    fun read(num: Long, short: Boolean = false): String {
        if (num == 0L) return "không"
        val g = mutableListOf<Int>(); var x = num
        while (x > 0) { g += (x % 1000).toInt(); x /= 1000 }
        val parts = mutableListOf<String>()
        for (i in g.indices.reversed()) {
            if (g[i] == 0) continue
            val unit = if (i >= 4) dv[i % 4] + " tỷ".repeat(i / 4) else dv[i]
            parts += group(g[i], i < g.size - 1, short) + unit
        }
        return parts.joinToString(", ")
    }
}

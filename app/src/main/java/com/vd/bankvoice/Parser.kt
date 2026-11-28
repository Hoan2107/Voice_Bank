package com.vd.bankvoice

/** Bóc tách: "Số dư tài khoản của bạn vừa tăng 2.000 đ. Nội dung: ... Số dư hiện tại ... là 3.667.147 đ" */
object Parser {
    data class Tx(val up: Boolean, val amount: Long, val content: String?, val balance: Long?)

    private fun num(s: String) = s.replace(".", "").replace(",", "").replace(" ", "").toLongOrNull()
    private const val MONEY = """([\d][\d.,\s]*\d|\d)\s*(?:đ|₫|vnd|đồng)"""

    fun parse(text: String): Tx? {
        val t = text.replace('\n', ' ')
        // Kiểu 1: "tăng 2.000 đ" / "giảm 2.000 đ"
        var up: Boolean? = null; var amount: Long? = null
        Regex("""(tăng|giảm)\s*$MONEY""", RegexOption.IGNORE_CASE).find(t)?.let {
            up = it.groupValues[1].lowercase() == "tăng"; amount = num(it.groupValues[2])
        }
        // Kiểu 2: "+2,000VND" / "-2,000VND"
        if (amount == null) Regex("""([+-])\s*([\d.,]+)\s*(?:VND|đ|₫)""", RegexOption.IGNORE_CASE).find(t)?.let {
            up = it.groupValues[1] == "+"; amount = num(it.groupValues[2])
        }
        val a = amount ?: return null
        val content = Regex("""(?:Nội dung|ND)\s*:?\s*(.+?)(?:\.?\s*Số dư|\.?\s*SD\b|$)""", RegexOption.IGNORE_CASE)
            .find(t)?.groupValues?.get(1)?.trim()?.trimEnd('.')
        val bal = Regex("""(?:Số dư hiện tại[^\d]*?|SD\s*:?\s*|là\s+)$MONEY""", RegexOption.IGNORE_CASE)
            .findAll(t).lastOrNull()?.let { num(it.groupValues[1]) }
        return Tx(up!!, a, content, bal)
    }

    fun sentence(tx: Tx, p: Prefs, bank: String? = null): String {
        val s = p.shortNumber
        val tien = VnNumber.read(tx.amount, s)
        val sb = StringBuilder(
            if (p.readBank && !bank.isNullOrBlank())
                (if (tx.up) "$bank đã nhận $tien đồng." else "$bank vừa trừ $tien đồng.")
            else "Số dư tài khoản vừa ${if (tx.up) "tăng" else "giảm"} $tien đồng.")
        if (p.readContent && !tx.content.isNullOrBlank()) sb.append(" Nội dung: ${tx.content}.")
        if (p.readBalance && tx.balance != null) {
            val before = if (tx.up) tx.balance - tx.amount else tx.balance + tx.amount
            sb.append(" Số dư ${if (tx.up) "tăng lên" else "giảm"} từ ${VnNumber.read(before, s)} đồng, thành ${VnNumber.read(tx.balance, s)} đồng.")
        }
        return sb.toString()
    }
}

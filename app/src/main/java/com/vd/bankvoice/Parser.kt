package com.vd.bankvoice

import java.text.Normalizer

/**
 * Nhận diện thông báo biến động của hầu hết ngân hàng / ví VN:
 *  Cake  : "Số dư tài khoản của bạn vừa tăng 2.000 đ. Nội dung: ... Số dư hiện tại ... là 3.667.147 đ"
 *  VCB   : "Số dư TK VCB 0123 +2,000 VND lúc ... Số dư 3,667,147 VND. Ref ... ND: ..."
 *  MB    : "TK 0xxx|GD: +2,000VND 28/11/26 10:36 |SD: 3,667,147VND|ND: ..."
 *  TCB   : "Số tiền: + VND 2,000  Số dư: VND 3,667,147  Nội dung: ..."
 *  ACB   : "ACB: TK 123(VND) + 2,000 luc ... So du 3,667,147. GD: ..."
 *  BIDV/VTB/TPB/VPB/MoMo: "+2,000VND", "PS:-50,000VND", "Bạn vừa nhận 2.000đ", "trừ 50.000đ"...
 */
object Parser {
    data class Tx(val up: Boolean, val amount: Long, val content: String?, val balance: Long?)

    private const val NUM = """\d{1,3}(?:[.,]\d{3})+(?:[.,]\d{1,2})?|\d+(?:[.,]\d{1,2})?"""
    private const val CUR = """(?:vnd|vnđ|vn d|dong|d(?![a-z])|₫)"""

    /** Bỏ dấu, giữ nguyên độ dài chuỗi để cắt lại chuỗi gốc theo vị trí. */
    fun plain(s: String): String {
        val sb = StringBuilder(s.length)
        for (c in s) {
            val ch = when (c) { 'đ' -> 'd'; 'Đ' -> 'D'; else -> Normalizer.normalize(c.toString(), Normalizer.Form.NFD)[0] }
            sb.append(ch.lowercaseChar())
        }
        return sb.toString()
    }

    fun num(raw: String): Long? {
        var s = raw.trim()
        Regex("""^(.*\d)[.,](\d{1,2})$""").find(s)?.let { m ->
            // "2,000.00" / "2.000,5" → bỏ phần thập phân; nhưng "2.000" là nghìn
            if (m.groupValues[2].length <= 2) s = m.groupValues[1]
        }
        return s.filter { it.isDigit() }.toLongOrNull()?.takeIf { it > 0 }
    }

    private val UP = listOf("tang", "nhan duoc", "nhan", "cong", "ghi co", "duoc cong", "hoan tien", "nap")
    private val DOWN = listOf("giam", "tru", "chuyen di", "chuyen", "thanh toan", "ghi no", "chi", "rut")

    fun parse(text: String): Tx? {
        val orig = text.replace('\n', ' ')
        val t = plain(orig)
        var up: Boolean? = null; var amount: Long? = null; var end = 0

        // 1) Dấu +/- : "+2,000VND", "+ VND 2,000", "(VND) + 2,000", "PS:-50,000"
        val sign = Regex("""(vnd\)?\s*)?([+-])\s*(vnd|vnđ)?\s*($NUM)\s*($CUR)?""")
        for (m in sign.findAll(t)) {
            val before = t.substring(maxOf(0, m.range.first - 30), m.range.first)
            val hasCur = m.groups[1] != null || m.groups[3] != null || m.groups[5] != null
            val ctx = Regex("""(gd|ps|so tien|giao dich|thay doi|bien dong|tk|tai khoan|so du)""").containsMatchIn(before)
            if (!hasCur && !ctx) continue
            val v = num(m.groupValues[4]) ?: continue
            up = m.groupValues[2] == "+"; amount = v; end = m.range.last; break
        }
        // 2) Từ khoá: "tăng 2.000 đ", "nhận 2.000đ", "trừ 50,000 VND", "đã nhận được 2.000đ"
        if (amount == null) {
            val words = (UP + DOWN).sortedByDescending { it.length }.joinToString("|")
            val re = Regex("""\b($words)\b(?:\s*(?:duoc|them|tien|so tien))*\s*:?\s*($NUM)\s*$CUR""")
            re.find(t)?.let { m ->
                val w = m.groupValues[1]
                up = UP.contains(w) || w.startsWith("tang") || w.startsWith("nhan")
                amount = num(m.groupValues[2]); end = m.range.last
            }
        }
        // 3) "Số tiền: 2,000 VND" + có chữ tăng/giảm ở đâu đó
        if (amount == null) Regex("""so tien\s*(?:giao dich)?\s*:?\s*(?:vnd\s*)?($NUM)""").find(t)?.let { m ->
            amount = num(m.groupValues[1]); end = m.range.last
            up = !Regex("""\b(giam|tru|ghi no|chi|thanh toan)\b""").containsMatchIn(t)
        }
        val a = amount ?: return null

        // Số dư sau giao dịch
        val bal = Regex("""(?:so du|sd|balance)(?:\s*(?:hien tai|kha dung|cuoi|moi))?[^0-9+-]{0,45}?($NUM)""")
            .findAll(t).lastOrNull { it.range.first >= end || !t.substring(it.range.first, minOf(t.length, it.range.first + 40)).contains("vua") }
            ?.let { num(it.groupValues[1]) }?.takeIf { it != a }

        // Nội dung
        val cm = Regex("""(?:noi dung|\bnd\b|mo ta|loi nhan|description|dien giai)\s*(?:giao dich)?\s*[:\-]?\s*""").find(t)
        val content = cm?.let {
            val start = it.range.last + 1
            var stop = orig.length
            Regex("""\s*\|""" + "|" + """\.\s*(?:so du|sd\b)|\s+(?:so du|sd)\s*:|\s+luc\s+\d|\s+ma gd|\s+ref\b""").find(t, start)?.let { s -> stop = s.range.first }
            orig.substring(start, stop).trim().trimEnd('.', ',', ';').take(150)
        }?.takeIf { it.isNotBlank() }

        return Tx(up ?: true, a, content, bal)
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

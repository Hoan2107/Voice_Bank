package com.vd.bankvoice

/** Quyết định thông báo có phải từ ngân hàng / ví hay không. */
object BankFilter {
    private val KNOWN = setOf(
        "xyz.be.cake", "com.VCB", "com.mbmobile", "vn.com.techcombank.bb.app", "com.tpb.mb.gprsandroid",
        "com.vietinbank.ipay", "com.vnpay.bidv", "com.bidv.smartbanking", "mobile.acb.com.vn", "com.vnpay.vpbankonline",
        "com.vpbank.neo", "com.sacombank.ewallet", "src.com.sacombank", "com.vib.myvib2", "vn.shb.mbanking",
        "vn.com.msb.smartBanking", "com.ocb.omniextra", "com.hdbank.mobilebanking", "com.vnpay.hdbank", "com.vnpay.Agribank3g",
        "com.seabank.mobile", "com.lpb.lienvietpostbank", "vn.com.lpb.lienviet24h", "com.eximbank.mobilebanking",
        "com.namabank.mobile", "vn.timo.money", "com.mservice.momotransfer", "vn.zalopay.app", "vn.com.vng.zalopay",
        "com.vnpay.wallet", "vn.vnpay.shopeepay", "com.bplus.vtpay", "vn.vietcredit", "com.kienlongbank.app",
        "com.abbank.mobilebanking", "com.pvcombank.retail", "com.baovietbank.mobile", "com.ncb.bank", "com.bacabank.mobile")
    private val PKG_HINT = Regex("""bank|banking|pay|momo|wallet|ewallet|vnpay|mbmobile|vcb|bidv|acb|vib|tpb|cake|timo|money""", RegexOption.IGNORE_CASE)
    private val TEXT_HINT = Regex("""bien dong|so du|\bsd\b|\btk\b|tai khoan|giao dich|\bgd\b|\bps\b|nhan tien|chuyen tien|ghi co|ghi no""")

    fun isBank(pkg: String, plainText: String, extraKeyword: String): Boolean {
        if (extraKeyword.isNotBlank() && plainText.contains(Parser.plain(extraKeyword))) return true
        if (pkg in KNOWN || PKG_HINT.containsMatchIn(pkg)) return true
        return TEXT_HINT.containsMatchIn(plainText)
    }
}

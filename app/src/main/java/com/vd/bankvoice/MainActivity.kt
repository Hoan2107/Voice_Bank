package com.vd.bankvoice

import android.app.Activity
import android.content.ComponentName
import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import android.speech.tts.TextToSpeech
import android.text.Editable
import android.text.TextWatcher
import android.view.Gravity
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.widget.*

class MainActivity : Activity() {
    private lateinit var speaker: Speaker
    private lateinit var p: Prefs
    private lateinit var heroStatus: TextView
    private lateinit var heroDot: View
    private lateinit var setupGrid: LinearLayout
    private lateinit var voiceLine: TextView
    private lateinit var histBox: LinearLayout
    private var voiceOk = true

    private val BG = Color.parseColor("#F2F5F3")
    private val G1 = Color.parseColor("#10B26C")
    private val G2 = Color.parseColor("#06663B")
    private val TEXT = Color.parseColor("#14211A")
    private val SUB = Color.parseColor("#6B7A72")
    private val LINE = Color.parseColor("#E6ECE8")
    private val RED = Color.parseColor("#E5484D")
    private val AMBER = Color.parseColor("#F5A524")

    private val sample = "Số dư tài khoản của bạn vừa tăng 2.000 đ. Nội dung: QR - NGUYEN THE HOAN Chuyen tien. Số dư hiện tại của tài khoản thanh toán là 3.667.147 đ"

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
    private fun round(c: Int, r: Int = 16, stroke: Int? = null) = GradientDrawable().apply {
        setColor(c); cornerRadius = dp(r).toFloat(); stroke?.let { setStroke(dp(1), it) } }
    private fun lp(w: Int = MATCH_PARENT, h: Int = WRAP_CONTENT, weight: Float = 0f, top: Int = 0) =
        LinearLayout.LayoutParams(w, h, weight).apply { topMargin = dp(top) }
    private fun tv(t: String, size: Float, color: Int = TEXT, bold: Boolean = false) = TextView(this).apply {
        text = t; textSize = size; setTextColor(color); if (bold) typeface = Typeface.DEFAULT_BOLD }
    private fun row() = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
    private fun col() = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }

    override fun onCreate(s: Bundle?) {
        super.onCreate(s)
        p = Prefs(this)
        window.statusBarColor = G2
        val root = col().apply { setBackgroundColor(BG) }

        // ================= HERO =================
        val hero = col().apply {
            setPadding(dp(20), dp(22), dp(20), dp(20))
            background = GradientDrawable(GradientDrawable.Orientation.TL_BR, intArrayOf(G1, G2)).apply {
                cornerRadii = floatArrayOf(0f, 0f, 0f, 0f, dp(28).toFloat(), dp(28).toFloat(), dp(28).toFloat(), dp(28).toFloat()) }
        }
        val top = row()
        top.addView(ImageView(this).apply { setImageResource(R.drawable.ic_launcher); layoutParams = LinearLayout.LayoutParams(dp(46), dp(46)) })
        top.addView(col().apply {
            setPadding(dp(12), 0, 0, 0); layoutParams = lp(0, WRAP_CONTENT, 1f)
            addView(tv("Đọc Biến Động", 22f, Color.WHITE, true))
            addView(tv("Đọc to ngay khi tiền vào", 13f, Color.parseColor("#CFF5E2")))
        })
        val master = Switch(this).apply {
            isChecked = p.enabled; scaleX = 1.15f; scaleY = 1.15f
            thumbTintList = ColorStateList.valueOf(Color.WHITE)
            trackTintList = ColorStateList(arrayOf(intArrayOf(android.R.attr.state_checked), intArrayOf()),
                intArrayOf(Color.parseColor("#7FE0B0"), Color.parseColor("#4D000000")))
            setOnCheckedChangeListener { _, c -> p.enabled = c; refresh() }
        }
        top.addView(master)
        hero.addView(top)

        val pill = row().apply { background = round(Color.parseColor("#26FFFFFF"), 14); setPadding(dp(12), dp(10), dp(12), dp(10)); layoutParams = lp(top = 16) }
        heroDot = View(this).apply { layoutParams = LinearLayout.LayoutParams(dp(10), dp(10)).apply { marginEnd = dp(10) } }
        heroStatus = tv("", 14f, Color.WHITE, true).apply { layoutParams = lp(0, WRAP_CONTENT, 1f) }
        pill.addView(heroDot); pill.addView(heroStatus)
        pill.addView(TextView(this).apply {
            text = "▶ Đọc thử"; textSize = 13f; setTextColor(G2); typeface = Typeface.DEFAULT_BOLD
            background = round(Color.WHITE, 20); setPadding(dp(14), dp(7), dp(14), dp(7))
            setOnClickListener { test(sample) } })
        hero.addView(pill)
        voiceLine = tv("Đang kiểm tra giọng đọc…", 12f, Color.parseColor("#CFF5E2")).apply { setPadding(dp(4), dp(8), 0, 0) }
        hero.addView(voiceLine)
        root.addView(hero)

        val body = col().apply { setPadding(dp(16), dp(4), dp(16), dp(28)) }
        root.addView(body)

        // ================= SETUP (lưới 2x2, chỉ hiện mục còn thiếu) =================
        setupGrid = col().apply { layoutParams = lp(top = 14) }
        body.addView(setupGrid)

        // ================= TUỲ CHỌN (chip 2 cột) =================
        body.addView(section("Nội dung sẽ đọc"))
        val opts = listOf(
            Triple("🏦  Tên ngân hàng", { p.readBank }, { v: Boolean -> p.readBank = v }),
            Triple("💬  Nội dung CK", { p.readContent }, { v: Boolean -> p.readContent = v }),
            Triple("📊  Số dư trước→sau", { p.readBalance }, { v: Boolean -> p.readBalance = v }),
            Triple("➖  Khi tiền giảm", { p.readDecrease }, { v: Boolean -> p.readDecrease = v }),
            Triple("🔢  Số nói tắt", { p.shortNumber }, { v: Boolean -> p.shortNumber = v }),
        )
        var r: LinearLayout? = null
        opts.forEachIndexed { i, (label, get, set) ->
            if (i % 2 == 0) { r = row().apply { layoutParams = lp(top = 8) }; body.addView(r) }
            r!!.addView(chip(label, get(), set).apply {
                layoutParams = lp(0, dp(48), 1f).apply { if (i % 2 == 0) marginEnd = dp(8) } })
        }
        if (opts.size % 2 == 1) r!!.addView(Space(this).apply { layoutParams = lp(0, dp(48), 1f) })
        val preview = tv("", 13f, SUB).apply { background = round(Color.WHITE, 12, LINE); setPadding(dp(12), dp(10), dp(12), dp(10)); layoutParams = lp(top = 10) }
        body.addView(preview)
        previewView = preview

        // ================= GIỌNG & TỐC ĐỘ =================
        body.addView(section("Giọng đọc"))
        val seg = row().apply { background = round(Color.parseColor("#E3EAE6"), 14); setPadding(dp(4), dp(4), dp(4), dp(4)); layoutParams = lp(top = 8) }
        val segViews = mutableListOf<TextView>()
        listOf("Tự động", "Trên máy", "Online").forEachIndexed { i, t ->
            val v = tv(t, 14f, TEXT, true).apply { gravity = Gravity.CENTER; layoutParams = lp(0, dp(40), 1f)
                setOnClickListener { p.engine = i; paintSeg(segViews); speaker.report() } }
            segViews += v; seg.addView(v)
        }
        paintSeg(segViews); body.addView(seg)
        val rateRow = row().apply { layoutParams = lp(top = 10) }
        val rateLbl = tv("", 13f, SUB).apply { layoutParams = LinearLayout.LayoutParams(dp(92), WRAP_CONTENT) }
        fun showRate() { rateLbl.text = "Tốc độ ${"%.2f".format(p.rate)}x" }
        showRate()
        rateRow.addView(rateLbl)
        rateRow.addView(SeekBar(this).apply { max = 100; progress = ((p.rate - 0.5f) * 100).toInt(); layoutParams = lp(0, WRAP_CONTENT, 1f)
            progressTintList = ColorStateList.valueOf(G1); thumbTintList = ColorStateList.valueOf(G2)
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(b: SeekBar?, v: Int, u: Boolean) { p.rate = 0.5f + v / 100f; showRate() }
                override fun onStartTrackingTouch(b: SeekBar?) {}
                override fun onStopTrackingTouch(b: SeekBar?) {} }) })
        body.addView(rateRow)

        // ================= LỊCH SỬ =================
        body.addView(section("Giao dịch gần đây"))
        histBox = col().apply { background = round(Color.WHITE, 16, LINE); layoutParams = lp(top = 8) }
        body.addView(histBox)

        // ================= NÂNG CAO (thu gọn) =================
        val adv = col().apply { visibility = View.GONE; background = round(Color.WHITE, 16, LINE); setPadding(dp(14), dp(12), dp(14), dp(14)); layoutParams = lp(top = 8) }
        val advHead = tv("⚙️  Nâng cao  ▾", 14f, SUB, true).apply { setPadding(dp(4), dp(18), 0, dp(4))
            setOnClickListener { adv.visibility = if (adv.visibility == View.GONE) View.VISIBLE else View.GONE } }
        body.addView(advHead); body.addView(adv)
        adv.addView(tv("Từ khoá thêm (nếu app ví/ngân hàng của bạn không được nhận diện)", 12f, SUB))
        adv.addView(EditText(this).apply {
            setText(p.keyword); hint = "VD: biến động"; textSize = 15f; isSingleLine = true
            background = round(Color.parseColor("#F6F8F7"), 10, LINE); setPadding(dp(12), dp(10), dp(12), dp(10)); layoutParams = lp(top = 6)
            addTextChangedListener(watch { p.keyword = it.trim() }) })
        adv.addView(tv("Thử với nội dung thông báo bất kỳ:", 12f, SUB).apply { setPadding(0, dp(12), 0, 0) })
        val input = EditText(this).apply { setText(sample); textSize = 13f; minLines = 3; gravity = Gravity.TOP
            background = round(Color.parseColor("#F6F8F7"), 10, LINE); setPadding(dp(12), dp(10), dp(12), dp(10)); layoutParams = lp(top = 6) }
        adv.addView(input)
        adv.addView(button("▶  Đọc thử nội dung này") { test(input.text.toString()) }.apply { layoutParams = lp(MATCH_PARENT, dp(44), top = 8) })
        adv.addView(button("Cài Google TTS (giọng Việt offline)", false) { openTtsInstall() }.apply { layoutParams = lp(MATCH_PARENT, dp(44), top = 8) })
        adv.addView(button("Khởi động lại dịch vụ nghe thông báo", false) { KeepAliveService.hardRebind(this); setupGrid.postDelayed({ refresh() }, 1500) }.apply { layoutParams = lp(MATCH_PARENT, dp(44), top = 8) })
        adv.addView(tv("Nhật ký thông báo đã bắt (để kiểm tra):", 12f, SUB).apply { setPadding(0, dp(14), 0, dp(4)) })
        dbgView = tv("", 11f, TEXT).apply { background = round(Color.parseColor("#F6F8F7"), 10, LINE); setPadding(dp(10), dp(8), dp(10), dp(8)); setTextIsSelectable(true) }
        adv.addView(dbgView)
        adv.addView(button("Mở cài đặt quyền đọc thông báo", false) { startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) }.apply { layoutParams = lp(MATCH_PARENT, dp(44), top = 8) })

        if (Build.VERSION.SDK_INT >= 33) requestPermissions(arrayOf("android.permission.POST_NOTIFICATIONS"), 1)
        setContentView(ScrollView(this).apply { setBackgroundColor(BG); isFillViewport = true; addView(root) })
        speaker = Speaker(this) { ok, msg -> runOnUiThread { voiceOk = ok; voiceLine.text = (if (ok) "🔊 " else "⚠️ ") + msg; refresh() } }
        updatePreview()
    }

    private var previewView: TextView? = null
    private var dbgView: TextView? = null
    private fun updatePreview() {
        val tx = Parser.parse(sample) ?: return
        previewView?.text = "Ví dụ: “" + Parser.sentence(tx, p, "Cake") + "”"
    }

    private fun watch(f: (String) -> Unit) = object : TextWatcher {
        override fun afterTextChanged(e: Editable?) { f(e?.toString() ?: "") }
        override fun beforeTextChanged(a: CharSequence?, b: Int, c: Int, d: Int) {}
        override fun onTextChanged(a: CharSequence?, b: Int, c: Int, d: Int) {}
    }

    private fun section(t: String) = tv(t, 15f, TEXT, true).apply { setPadding(dp(4), dp(18), 0, 0) }

    private fun chip(label: String, init: Boolean, set: (Boolean) -> Unit): TextView {
        var on = init
        return TextView(this).apply {
            text = label; textSize = 14f; gravity = Gravity.CENTER_VERTICAL; setPadding(dp(12), 0, dp(8), 0); maxLines = 1
            fun paint() {
                background = if (on) round(Color.parseColor("#DDF5E8"), 14, G1) else round(Color.WHITE, 14, LINE)
                setTextColor(if (on) G2 else SUB); typeface = if (on) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
            }
            paint()
            setOnClickListener { on = !on; set(on); paint(); updatePreview() }
        }
    }

    private fun paintSeg(v: List<TextView>) = v.forEachIndexed { i, t ->
        val sel = i == p.engine
        t.background = if (sel) round(Color.WHITE, 11) else null
        t.setTextColor(if (sel) G2 else SUB)
        t.elevation = if (sel) dp(2).toFloat() else 0f
    }

    private fun button(t: String, filled: Boolean = true, f: () -> Unit) = Button(this).apply {
        text = t; isAllCaps = false; textSize = 14f; stateListAnimator = null
        setTextColor(if (filled) Color.WHITE else G2)
        background = if (filled) round(G1, 12) else round(Color.WHITE, 12, G1)
        setOnClickListener { f() }
    }

    private fun tile(icon: String, title: String, sub: String, f: () -> Unit) = col().apply {
        background = round(Color.WHITE, 16, Color.parseColor("#F8D5D6")); setPadding(dp(12), dp(12), dp(12), dp(12))
        elevation = dp(1).toFloat()
        addView(tv(icon, 22f))
        addView(tv(title, 14f, TEXT, true).apply { setPadding(0, dp(6), 0, 0) })
        addView(tv(sub, 12f, RED))
        setOnClickListener { f() }
    }

    private fun test(text: String) {
        val tx = Parser.parse(text)
        if (tx == null) { Toast.makeText(this, "Không tìm thấy số tiền trong nội dung", Toast.LENGTH_SHORT).show(); return }
        val c = Parser.sentence(tx, p, "Cake")
        Toast.makeText(this, c, Toast.LENGTH_LONG).show()
        speaker.say(c)
    }

    private fun listenerOn() = Settings.Secure.getString(contentResolver, "enabled_notification_listeners")
        ?.contains(ComponentName(this, BankListener::class.java).flattenToString()) == true
    private fun batteryOk() = Build.VERSION.SDK_INT < 23 ||
        (getSystemService(POWER_SERVICE) as PowerManager).isIgnoringBatteryOptimizations(packageName)

    private fun refresh() {
        if (!::setupGrid.isInitialized) return
        val items = mutableListOf<View>()
        if (!listenerOn()) items += tile("🔔", "Quyền thông báo", "Chưa cấp – bấm để bật") {
            startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) }
        if (listenerOn() && !DebugLog.connected(this)) items += tile("🔄", "Dịch vụ chưa chạy", "Bấm để khởi động lại") {
            KeepAliveService.hardRebind(this)
            Toast.makeText(this, "Đang khởi động lại… Nếu vẫn chưa được: tắt rồi bật lại quyền đọc thông báo", Toast.LENGTH_LONG).show()
            setupGrid.postDelayed({ refresh() }, 1500) }
        if (!batteryOk()) items += tile("🔋", "Tối ưu pin", "Đang bật – bấm để tắt") {
            try { startActivity(Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:$packageName"))) }
            catch (_: Exception) { try { startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)) } catch (_: Exception) {} } }
        if (!voiceOk) items += tile("🗣️", "Giọng tiếng Việt", "Chưa có – chọn Online") { p.engine = 0; speaker.report() }
        items += tile("🚀", "Tự khởi động", "Bật cho máy TQ") { openAutoStart() }.apply {
            background = round(Color.WHITE, 16, LINE); (getChildAt(2) as TextView).setTextColor(SUB) }

        setupGrid.removeAllViews()
        var r: LinearLayout? = null
        items.forEachIndexed { i, v ->
            if (i % 2 == 0) { r = row().apply { layoutParams = lp(top = if (i == 0) 0 else 8) }; setupGrid.addView(r) }
            v.layoutParams = lp(0, WRAP_CONTENT, 1f).apply { if (i % 2 == 0) marginEnd = dp(8) }
            r!!.addView(v)
        }
        if (items.size % 2 == 1) r!!.addView(Space(this).apply { layoutParams = lp(0, 1, 1f) })

        val missing = items.size - 1
        val (color, msg) = when {
            !p.enabled -> Color.parseColor("#BBBBBB") to "Đã tắt"
            !listenerOn() -> RED to "Chưa cấp quyền đọc thông báo"
            !DebugLog.connected(this) -> RED to "Dịch vụ chưa kết nối"
            missing > 0 -> AMBER to "Đang chạy · còn $missing mục nên bật"
            else -> Color.parseColor("#7CFFB8") to "Đang lắng nghe · sẵn sàng"
        }
        heroDot.background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(color) }
        heroStatus.text = msg

        dbgView?.text = DebugLog.get(this).joinToString("\n").ifBlank { "Chưa nhận được thông báo nào." }
        histBox.removeAllViews()
        val h = History.get(this).take(5)
        if (h.isEmpty()) histBox.addView(tv("Chưa có giao dịch nào. Khi có tiền vào sẽ hiện ở đây.", 13f, SUB).apply { setPadding(dp(14), dp(14), dp(14), dp(14)) })
        h.forEachIndexed { i, line ->
            val f = line.split("\t")
            if (i > 0) histBox.addView(View(this).apply { setBackgroundColor(LINE); layoutParams = lp(MATCH_PARENT, dp(1)) })
            val rr = row().apply { setPadding(dp(14), dp(10), dp(14), dp(10)) }
            rr.addView(col().apply { layoutParams = lp(0, WRAP_CONTENT, 1f)
                addView(tv(f.getOrElse(1) { "" }, 14f, TEXT, true))
                addView(tv(f.getOrElse(0) { "" } + (f.getOrNull(3)?.takeIf { it.isNotBlank() }?.let { " · $it" } ?: ""), 12f, SUB).apply { maxLines = 1; ellipsize = android.text.TextUtils.TruncateAt.END })
            })
            val amt = f.getOrElse(2) { "" }
            rr.addView(tv("$amt đ", 15f, if (amt.startsWith("+")) G1 else RED, true))
            histBox.addView(rr)
        }
    }

    private fun openTtsInstall() {
        val hasGoogle = try { packageManager.getPackageInfo("com.google.android.tts", 0); true } catch (_: Exception) { false }
        val i = if (hasGoogle) Intent(TextToSpeech.Engine.ACTION_INSTALL_TTS_DATA).setPackage("com.google.android.tts")
                else Intent(Intent.ACTION_VIEW, Uri.parse("https://apkpure.com/speech-services-by-google/com.google.android.tts"))
        try { startActivity(i) } catch (_: Exception) { try { startActivity(Intent("com.android.settings.TTS_SETTINGS")) } catch (_: Exception) {} }
    }

    private fun openAutoStart() {
        val list = listOf(
            "com.miui.securitycenter" to "com.miui.permcenter.autostart.AutoStartManagementActivity",
            "com.coloros.safecenter" to "com.coloros.safecenter.permission.startup.StartupAppListActivity",
            "com.coloros.safecenter" to "com.coloros.safecenter.startupapp.StartupAppListActivity",
            "com.oplus.safecenter" to "com.oplus.safecenter.permission.startup.StartupAppListActivity",
            "com.vivo.permissionmanager" to "com.vivo.permissionmanager.activity.BgStartUpManagerActivity",
            "com.iqoo.secure" to "com.iqoo.secure.ui.phoneoptimize.AddWhiteListActivity",
            "com.huawei.systemmanager" to "com.huawei.systemmanager.startupmgr.ui.StartupNormalAppListActivity",
            "com.hihonor.systemmanager" to "com.hihonor.systemmanager.startupmgr.ui.StartupNormalAppListActivity",
            "com.meizu.safe" to "com.meizu.safe.permission.SmartBGActivity")
        for ((pkg, cls) in list) {
            try { startActivity(Intent().setComponent(ComponentName(pkg, cls))); return } catch (_: Exception) {}
        }
        try { startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName"))) } catch (_: Exception) {}
        Toast.makeText(this, "Tìm mục Tự khởi động / Chạy nền và bật cho app", Toast.LENGTH_LONG).show()
    }

    private val ticker = object : Runnable { override fun run() { refresh(); setupGrid.postDelayed(this, 3000) } }
    override fun onPause() { super.onPause(); setupGrid.removeCallbacks(ticker) }
    override fun onResume() {
        super.onResume()
        setupGrid.postDelayed(ticker, 3000)
        KeepAliveService.start(this)
        KeepAliveService.rebind(this)
        refresh()
    }

    override fun onDestroy() { speaker.shutdown(); super.onDestroy() }
}

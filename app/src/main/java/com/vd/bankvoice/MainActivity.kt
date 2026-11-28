package com.vd.bankvoice

import android.app.Activity
import android.content.ComponentName
import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Bundle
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
    private lateinit var permRow: TextView
    private lateinit var voiceRow: TextView
    private lateinit var permBtn: Button

    private val BG = Color.parseColor("#F3F5F9")
    private val CARD = Color.WHITE
    private val PRIMARY = Color.parseColor("#0F9D58")
    private val PRIMARY_DARK = Color.parseColor("#0B7A44")
    private val TEXT = Color.parseColor("#1F2937")
    private val SUB = Color.parseColor("#6B7280")
    private val OK = Color.parseColor("#E7F6EE")
    private val BAD = Color.parseColor("#FDECEC")

    private val sample = "Số dư tài khoản của bạn vừa tăng 2.000 đ. Nội dung: QR - NGUYEN THE HOAN Chuyen tien. Số dư hiện tại của tài khoản thanh toán là 3.667.147 đ"
    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
    private fun round(c: Int, r: Int = 16, stroke: Int? = null) = GradientDrawable().apply {
        setColor(c); cornerRadius = dp(r).toFloat(); stroke?.let { setStroke(dp(1), it) } }

    override fun onCreate(s: Bundle?) {
        super.onCreate(s)
        window.statusBarColor = PRIMARY_DARK
        val p = Prefs(this)
        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setBackgroundColor(BG) }

        // Header
        val header = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; setPadding(dp(20), dp(28), dp(20), dp(28))
            background = GradientDrawable(GradientDrawable.Orientation.TL_BR, intArrayOf(PRIMARY_DARK, PRIMARY))
        }
        header.addView(TextView(this).apply { text = "🔊 Đọc Biến Động"; textSize = 26f; setTextColor(Color.WHITE); typeface = Typeface.DEFAULT_BOLD })
        header.addView(TextView(this).apply { text = "Tự động đọc to khi có tiền vào tài khoản"; textSize = 15f; setTextColor(Color.parseColor("#D1FAE5")); setPadding(0, dp(4), 0, 0) })
        root.addView(header)

        val body = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(14), dp(4), dp(14), dp(24)) }
        root.addView(body)

        fun card(title: String): LinearLayout {
            val c = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL; background = round(CARD, 18); setPadding(dp(16), dp(14), dp(16), dp(14))
                elevation = dp(2).toFloat()
                layoutParams = LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { topMargin = dp(14) }
            }
            c.addView(TextView(this).apply { text = title; textSize = 17f; setTextColor(TEXT); typeface = Typeface.DEFAULT_BOLD; setPadding(0, 0, 0, dp(8)) })
            body.addView(c); return c
        }
        fun button(t: String, filled: Boolean = true, f: () -> Unit) = Button(this).apply {
            text = t; isAllCaps = false; textSize = 15f; stateListAnimator = null
            setTextColor(if (filled) Color.WHITE else PRIMARY_DARK)
            background = if (filled) round(PRIMARY, 12) else round(Color.WHITE, 12, PRIMARY)
            layoutParams = LinearLayout.LayoutParams(MATCH_PARENT, dp(48)).apply { topMargin = dp(8) }
            setOnClickListener { f() }
        }
        fun status() = TextView(this).apply { textSize = 15f; setTextColor(TEXT); setPadding(dp(12), dp(10), dp(12), dp(10)) }
        fun divider() = View(this).apply { setBackgroundColor(Color.parseColor("#EEF0F3"))
            layoutParams = LinearLayout.LayoutParams(MATCH_PARENT, dp(1)) }
        fun toggle(parent: LinearLayout, t: String, sub: String, v: Boolean, f: (Boolean) -> Unit) {
            val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; setPadding(0, dp(10), 0, dp(10)) }
            val txt = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; layoutParams = LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f) }
            txt.addView(TextView(this).apply { text = t; textSize = 16f; setTextColor(TEXT) })
            txt.addView(TextView(this).apply { text = sub; textSize = 13f; setTextColor(SUB) })
            val sw = Switch(this).apply { isChecked = v
                val st = arrayOf(intArrayOf(android.R.attr.state_checked), intArrayOf())
                thumbTintList = ColorStateList(st, intArrayOf(PRIMARY, Color.parseColor("#BDBDBD")))
                trackTintList = ColorStateList(st, intArrayOf(Color.parseColor("#A7DFC2"), Color.parseColor("#E0E0E0")))
                setOnCheckedChangeListener { _, c -> f(c) } }
            row.addView(txt); row.addView(sw)
            row.setOnClickListener { sw.toggle() }
            if (parent.childCount > 1) parent.addView(divider())
            parent.addView(row)
        }

        // 1. Trạng thái
        val c1 = card("① Thiết lập")
        permRow = status(); c1.addView(permRow)
        permBtn = button("Cấp quyền đọc thông báo") { startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) }
        c1.addView(permBtn)
        voiceRow = status().apply { text = "⏳ Đang kiểm tra giọng đọc…"; background = round(Color.parseColor("#F3F4F6"), 10)
            layoutParams = LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { topMargin = dp(12) } }
        c1.addView(voiceRow)
        c1.addView(button("Cài Google TTS (giọng Việt offline – tuỳ chọn)", false) {
            val pm = packageManager
            val hasGoogle = try { pm.getPackageInfo("com.google.android.tts", 0); true } catch (_: Exception) { false }
            val i = if (hasGoogle) Intent(TextToSpeech.Engine.ACTION_INSTALL_TTS_DATA).setPackage("com.google.android.tts")
                    else Intent(Intent.ACTION_VIEW, android.net.Uri.parse("https://apkpure.com/speech-services-by-google/com.google.android.tts"))
            try { startActivity(i) } catch (_: Exception) { try { startActivity(Intent("com.android.settings.TTS_SETTINGS")) } catch (_: Exception) {} } })
        c1.addView(button("Tắt tối ưu pin (chạy nền ổn định)", false) {
            try { startActivity(Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, android.net.Uri.parse("package:$packageName"))) }
            catch (_: Exception) { try { startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)) } catch (_: Exception) {} } })
        c1.addView(button("Bật Tự khởi động (máy Xiaomi/Oppo/Vivo/Huawei…)", false) { openAutoStart() })
        c1.addView(TextView(this).apply { textSize = 13f; setTextColor(SUB); setPadding(0, dp(8), 0, 0)
            text = "Mẹo: mở đa nhiệm, kéo app xuống hoặc bấm biểu tượng ổ khoá để khoá app, tránh bị dọn khi xoá ứng dụng gần đây." })

        // 2. Tuỳ chọn
        val c2 = card("② Tuỳ chọn đọc")
        toggle(c2, "Đọc tên ngân hàng", "VD: “Cake đã nhận hai nghìn đồng”", p.readBank) { p.readBank = it }
        toggle(c2, "Bật đọc thông báo", "Công tắc tổng", p.enabled) { p.enabled = it }
        toggle(c2, "Đọc nội dung chuyển khoản", "VD: QR - NGUYEN VAN A chuyen tien", p.readContent) { p.readContent = it }
        toggle(c2, "Đọc số dư trước → sau", "Tăng lên từ … thành …", p.readBalance) { p.readBalance = it }
        toggle(c2, "Đọc cả khi tiền giảm", "Mặc định chỉ đọc khi tiền vào", p.readDecrease) { p.readDecrease = it }
        toggle(c2, "Đọc số kiểu nói tắt", "“sáu lăm” thay cho “sáu mươi lăm”", p.shortNumber) { p.shortNumber = it }

        // 3. Nâng cao
        val c3 = card("③ Nâng cao")
        c3.addView(TextView(this).apply { text = "Giọng đọc"; setTextColor(SUB); textSize = 13f })
        val rg = RadioGroup(this).apply { setPadding(0, 0, 0, dp(10)) }
        listOf("Tự động (khuyên dùng)", "Chỉ giọng trên máy (offline)", "Giọng Google tiếng Việt online").forEachIndexed { i, t ->
            rg.addView(RadioButton(this).apply { id = 100 + i; text = t; textSize = 15f; setTextColor(TEXT)
                buttonTintList = ColorStateList.valueOf(PRIMARY) }) }
        rg.check(100 + p.engine)
        rg.setOnCheckedChangeListener { _, id -> p.engine = id - 100; speaker.report() }
        c3.addView(rg)
        c3.addView(TextView(this).apply { text = "Từ khoá kích hoạt"; setTextColor(SUB); textSize = 13f })
        c3.addView(EditText(this).apply {
            setText(p.keyword); textSize = 16f; setTextColor(TEXT); background = round(Color.parseColor("#F9FAFB"), 10, Color.parseColor("#E5E7EB"))
            setPadding(dp(12), dp(10), dp(12), dp(10)); isSingleLine = true
            layoutParams = LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { topMargin = dp(4); bottomMargin = dp(12) }
            addTextChangedListener(object : TextWatcher {
                override fun afterTextChanged(e: Editable?) { if (!e.isNullOrBlank()) p.keyword = e.toString().trim() }
                override fun beforeTextChanged(a: CharSequence?, b: Int, c: Int, d: Int) {}
                override fun onTextChanged(a: CharSequence?, b: Int, c: Int, d: Int) {} }) })
        val rateLbl = TextView(this).apply { setTextColor(SUB); textSize = 13f }
        fun showRate() { rateLbl.text = "Tốc độ đọc: ${"%.2f".format(p.rate)}x" }
        showRate(); c3.addView(rateLbl)
        c3.addView(SeekBar(this).apply { max = 100; progress = ((p.rate - 0.5f) * 100).toInt()
            progressTintList = ColorStateList.valueOf(PRIMARY); thumbTintList = ColorStateList.valueOf(PRIMARY)
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(b: SeekBar?, v: Int, u: Boolean) { p.rate = 0.5f + v / 100f; showRate() }
                override fun onStartTrackingTouch(b: SeekBar?) {}
                override fun onStopTrackingTouch(b: SeekBar?) {} }) })

        // 4. Thử
        val c4 = card("④ Đọc thử")
        val input = EditText(this).apply { setText(sample); textSize = 14f; setTextColor(TEXT); minLines = 3; gravity = Gravity.TOP
            background = round(Color.parseColor("#F9FAFB"), 10, Color.parseColor("#E5E7EB")); setPadding(dp(12), dp(10), dp(12), dp(10)) }
        c4.addView(input)
        val out = TextView(this).apply { textSize = 15f; setTextColor(TEXT); visibility = View.GONE
            background = round(OK, 10); setPadding(dp(12), dp(10), dp(12), dp(10))
            layoutParams = LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { topMargin = dp(10) } }
        c4.addView(button("▶  Đọc thử") {
            val tx = Parser.parse(input.text.toString())
            out.visibility = View.VISIBLE
            if (tx == null) { out.background = round(BAD, 10); out.text = "Không tìm thấy số tiền trong nội dung"; return@button }
            val c = Parser.sentence(tx, p, "Cake"); out.background = round(OK, 10); out.text = "🔊 $c"; speaker.say(c) })
        c4.addView(out)

        if (Build.VERSION.SDK_INT >= 33) requestPermissions(arrayOf("android.permission.POST_NOTIFICATIONS"), 1)
        setContentView(ScrollView(this).apply { setBackgroundColor(BG); isFillViewport = true; addView(root) })
        speaker = Speaker(this) { ok, msg -> runOnUiThread {
            val bad = !ok
            voiceRow.text = (if (bad) "⚠️ " else "✅ ") + msg
            voiceRow.background = round(if (bad) BAD else OK, 10) } }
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
            "com.meizu.safe" to "com.meizu.safe.permission.SmartBGActivity",
            "com.letv.android.letvsafe" to "com.letv.android.letvsafe.AutobootManageActivity")
        for ((pkg, cls) in list) {
            try { startActivity(Intent().setComponent(ComponentName(pkg, cls)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); return } catch (_: Exception) {}
        }
        try { startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, android.net.Uri.parse("package:$packageName"))) } catch (_: Exception) {}
        Toast.makeText(this, "Tìm mục Tự khởi động / Chạy nền và bật cho app", Toast.LENGTH_LONG).show()
    }

    override fun onResume() {
        super.onResume()
        KeepAliveService.start(this)
        KeepAliveService.rebind(this)
        val on = Settings.Secure.getString(contentResolver, "enabled_notification_listeners")
            ?.contains(ComponentName(this, BankListener::class.java).flattenToString()) == true
        permRow.text = if (on) "✅ Đã có quyền đọc thông báo" else "❌ Chưa cấp quyền đọc thông báo"
        permRow.background = round(if (on) OK else BAD, 10)
        permBtn.visibility = if (on) View.GONE else View.VISIBLE
    }

    override fun onDestroy() { speaker.shutdown(); super.onDestroy() }
}

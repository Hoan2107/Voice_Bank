package com.vd.bankvoice

import android.app.Activity
import android.content.ComponentName
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.speech.tts.TextToSpeech
import android.text.Editable
import android.text.TextWatcher
import android.view.View
import android.widget.*

class MainActivity : Activity() {
    private lateinit var speaker: Speaker
    private lateinit var status: TextView
    private lateinit var voice: TextView
    private val sample = "Số dư tài khoản của bạn vừa tăng 2.000 đ. Nội dung: QR - NGUYEN THE HOAN Chuyen tien. Số dư hiện tại của tài khoản thanh toán là 3.667.147 đ"

    override fun onCreate(s: Bundle?) {
        super.onCreate(s)
        val p = Prefs(this)
        val pad = (16 * resources.displayMetrics.density).toInt()
        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(pad, pad, pad, pad) }

        fun title(t: String) = TextView(this).apply { text = t; textSize = 18f; setPadding(0, pad, 0, pad / 2) }
        fun btn(t: String, f: () -> Unit) = Button(this).apply { text = t; setOnClickListener { f() } }
        fun sw(t: String, v: Boolean, f: (Boolean) -> Unit) = Switch(this).apply {
            text = t; isChecked = v; textSize = 16f; setPadding(0, pad / 2, 0, pad / 2); setOnCheckedChangeListener { _, c -> f(c) } }

        status = TextView(this).apply { textSize = 15f }
        voice = TextView(this).apply { textSize = 14f; text = "Đang khởi tạo giọng đọc..." }
        root.addView(title("1. Quyền & giọng đọc"))
        root.addView(status)
        root.addView(btn("Cấp quyền đọc thông báo") { startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) })
        root.addView(voice)
        root.addView(btn("Tải giọng Tiếng Việt") {
            try { startActivity(Intent(TextToSpeech.Engine.ACTION_INSTALL_TTS_DATA).setPackage("com.google.android.tts")) }
            catch (_: Exception) { startActivity(Intent("com.android.settings.TTS_SETTINGS")) } })
        root.addView(btn("Tắt tối ưu pin (để app không bị tắt)") {
            try { startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)) } catch (_: Exception) {} })

        root.addView(title("2. Tuỳ chọn đọc"))
        root.addView(sw("Bật đọc thông báo", p.enabled) { p.enabled = it })
        root.addView(sw("Đọc nội dung chuyển khoản", p.readContent) { p.readContent = it })
        root.addView(sw("Đọc số dư trước → sau", p.readBalance) { p.readBalance = it })
        root.addView(sw("Đọc cả khi tiền giảm", p.readDecrease) { p.readDecrease = it })
        root.addView(sw("Đọc số kiểu nói tắt (sáu lăm thay sáu mươi lăm)", p.shortNumber) { p.shortNumber = it })
        root.addView(TextView(this).apply { text = "Từ khoá kích hoạt:" })
        root.addView(EditText(this).apply { setText(p.keyword); addTextChangedListener(object : TextWatcher {
            override fun afterTextChanged(e: Editable?) { if (!e.isNullOrBlank()) p.keyword = e.toString().trim() }
            override fun beforeTextChanged(a: CharSequence?, b: Int, c: Int, d: Int) {}
            override fun onTextChanged(a: CharSequence?, b: Int, c: Int, d: Int) {} }) })
        root.addView(TextView(this).apply { text = "Tốc độ đọc" })
        root.addView(SeekBar(this).apply { max = 100; progress = ((p.rate - 0.5f) * 100).toInt()
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(b: SeekBar?, v: Int, u: Boolean) { p.rate = 0.5f + v / 100f }
                override fun onStartTrackingTouch(b: SeekBar?) {}
                override fun onStopTrackingTouch(b: SeekBar?) {} }) })

        root.addView(title("3. Thử"))
        val input = EditText(this).apply { setText(sample); minLines = 3 }
        root.addView(input)
        val out = TextView(this).apply { textSize = 15f }
        root.addView(btn("Đọc thử") {
            val tx = Parser.parse(input.text.toString())
            if (tx == null) { out.text = "Không tìm thấy số tiền"; return@btn }
            val c = Parser.sentence(tx, p); out.text = c; speaker.say(c) })
        root.addView(out)

        setContentView(ScrollView(this).apply { addView(root) })
        speaker = Speaker(this) { msg -> runOnUiThread { voice.text = msg } }
    }

    override fun onResume() {
        super.onResume()
        val on = Settings.Secure.getString(contentResolver, "enabled_notification_listeners")
            ?.contains(ComponentName(this, BankListener::class.java).flattenToString()) == true
        status.text = if (on) "✅ Đã có quyền đọc thông báo" else "❌ Chưa cấp quyền đọc thông báo"
    }

    override fun onDestroy() { speaker.shutdown(); super.onDestroy() }
}

package com.vd.bankvoice

import android.content.Context
import android.os.Bundle
import android.speech.tts.TextToSpeech
import java.util.Locale

/** Ưu tiên Google TTS + giọng tiếng Việt vi-VN (chọn giọng chất lượng cao nhất, ưu tiên offline). */
class Speaker(private val ctx: Context, private val onReady: ((String) -> Unit)? = null) {
    private val vi = Locale("vi", "VN")
    private var ready = false
    private val pending = mutableListOf<String>()
    private var tts: TextToSpeech

    init {
        val google = "com.google.android.tts"
        val hasGoogle = try { ctx.packageManager.getPackageInfo(google, 0); true } catch (_: Exception) { false }
        tts = if (hasGoogle) TextToSpeech(ctx, ::init, google) else TextToSpeech(ctx, ::init)
    }

    private fun init(status: Int) {
        if (status != TextToSpeech.SUCCESS) { onReady?.invoke("Không khởi tạo được bộ đọc"); return }
        val r = tts.setLanguage(vi)
        val voice = try {
            tts.voices?.filter { it.locale.language == "vi" }
                ?.sortedWith(compareBy({ it.isNetworkConnectionRequired }, { -it.quality }))?.firstOrNull()
        } catch (_: Exception) { null }
        if (voice != null) tts.voice = voice
        tts.setSpeechRate(Prefs(ctx).rate)
        ready = true
        onReady?.invoke(
            if (r == TextToSpeech.LANG_MISSING_DATA || r == TextToSpeech.LANG_NOT_SUPPORTED)
                "CHƯA CÓ GIỌNG TIẾNG VIỆT – hãy tải dữ liệu giọng nói Tiếng Việt"
            else "Giọng: ${voice?.name ?: "vi-VN"} (${tts.defaultEngine})")
        pending.forEach { say(it) }; pending.clear()
    }

    fun say(text: String) {
        if (!ready) { pending += text; return }
        tts.setSpeechRate(Prefs(ctx).rate)
        val b = Bundle().apply { putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME, 1f) }
        tts.speak(text, TextToSpeech.QUEUE_ADD, b, System.nanoTime().toString())
    }

    fun shutdown() = tts.shutdown()
}

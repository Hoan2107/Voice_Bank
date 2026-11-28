package com.vd.bankvoice

import android.content.Context
import android.os.Bundle
import android.speech.tts.TextToSpeech
import java.util.Locale

/**
 * Chọn giọng đọc:
 *  - Có giọng vi-VN trên máy (Google TTS…) → đọc offline.
 *  - Không có (máy nội địa TQ) → tự chuyển sang giọng Google tiếng Việt online.
 */
class Speaker(private val ctx: Context, private val onStatus: ((Boolean, String) -> Unit)? = null) {
    private val vi = Locale("vi", "VN")
    private var ready = false
    var hasLocalVi = false; private set
    private var voiceName = ""
    private val pending = mutableListOf<String>()
    private val online = OnlineTts(ctx)
    private var tts: TextToSpeech

    init {
        online.onError = { onStatus?.invoke(false, it) }
        val google = "com.google.android.tts"
        val hasGoogle = try { ctx.packageManager.getPackageInfo(google, 0); true } catch (_: Exception) { false }
        tts = if (hasGoogle) TextToSpeech(ctx, ::init, google) else TextToSpeech(ctx, ::init)
    }

    private fun init(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            val r = tts.setLanguage(vi)
            val voice = try {
                tts.voices?.filter { it.locale.language == "vi" && !it.features.contains("notInstalled") }
                    ?.sortedWith(compareBy({ it.isNetworkConnectionRequired }, { -it.quality }))?.firstOrNull()
            } catch (_: Exception) { null }
            hasLocalVi = r != TextToSpeech.LANG_MISSING_DATA && r != TextToSpeech.LANG_NOT_SUPPORTED &&
                (voice != null || tts.voice?.locale?.language == "vi")
            if (voice != null) tts.voice = voice
            voiceName = voice?.name ?: "vi-VN"
        }
        ready = true
        report()
        pending.forEach { say(it) }; pending.clear()
    }

    fun report() {
        val mode = Prefs(ctx).engine
        when {
            mode == 2 -> onStatus?.invoke(true, "Đang dùng giọng Google tiếng Việt online (cần mạng)")
            hasLocalVi -> onStatus?.invoke(true, "Giọng tiếng Việt trên máy: $voiceName")
            mode == 1 -> onStatus?.invoke(false, "Máy không có giọng tiếng Việt – hãy chọn chế độ Tự động hoặc Online")
            else -> onStatus?.invoke(true, "Máy không có giọng Việt → tự dùng giọng Google tiếng Việt online (cần mạng)")
        }
    }

    private fun useOnline(): Boolean {
        val m = Prefs(ctx).engine
        return m == 2 || (m == 0 && !hasLocalVi)
    }

    fun say(text: String) {
        if (!ready) { pending += text; return }
        val rate = Prefs(ctx).rate
        if (useOnline()) { online.say(text, rate); return }
        tts.setSpeechRate(rate)
        val b = Bundle().apply { putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME, 1f) }
        tts.speak(text, TextToSpeech.QUEUE_ADD, b, System.nanoTime().toString())
    }

    fun shutdown() { tts.shutdown(); online.shutdown() }
}

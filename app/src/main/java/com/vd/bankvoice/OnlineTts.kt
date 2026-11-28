package com.vd.bankvoice

import android.media.AudioAttributes
import android.media.MediaPlayer
import android.net.Uri
import android.content.Context
import java.net.URLEncoder

/** Giọng tiếng Việt Google online – dùng khi máy không có giọng vi-VN (máy nội địa Trung Quốc). Cần mạng. */
class OnlineTts(private val ctx: Context) {
    private val queue = ArrayDeque<String>()
    private var player: MediaPlayer? = null
    var onError: ((String) -> Unit)? = null

    private fun chunks(text: String): List<String> {
        val out = mutableListOf<String>(); val sb = StringBuilder()
        for (w in text.split(" ")) {
            if (sb.length + w.length + 1 > 180) { out += sb.toString(); sb.clear() }
            if (sb.isNotEmpty()) sb.append(' '); sb.append(w)
        }
        if (sb.isNotEmpty()) out += sb.toString()
        return out
    }

    @Synchronized fun say(text: String, rate: Float) {
        val sp = if (rate < 0.85f) "0.3" else "1"
        chunks(text).forEach {
            queue += "https://translate.google.com/translate_tts?ie=UTF-8&client=tw-ob&tl=vi&ttsspeed=$sp&q=" + URLEncoder.encode(it, "UTF-8")
        }
        if (player == null) next()
    }

    @Synchronized private fun next() {
        player?.release(); player = null
        val url = queue.removeFirstOrNull() ?: return
        val mp = MediaPlayer()
        player = mp
        try {
            mp.setAudioAttributes(AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_NOTIFICATION_EVENT)
                .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build())
            mp.setDataSource(ctx, Uri.parse(url), mapOf("User-Agent" to "Mozilla/5.0"))
            mp.setOnPreparedListener { it.start() }
            mp.setOnCompletionListener { next() }
            mp.setOnErrorListener { _, _, _ -> onError?.invoke("Lỗi phát giọng online (kiểm tra mạng)"); next(); true }
            mp.prepareAsync()
        } catch (e: Exception) { onError?.invoke("Lỗi giọng online: ${e.message}"); next() }
    }

    @Synchronized fun shutdown() { queue.clear(); player?.release(); player = null }
}

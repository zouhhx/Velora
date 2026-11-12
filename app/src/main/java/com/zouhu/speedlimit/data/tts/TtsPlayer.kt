package com.zouhu.speedlimit.data.tts

import android.content.Context
import android.media.MediaPlayer
import android.util.Base64
import com.zouhu.speedlimit.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * Navigation voice (MiMo), phone-direct to the enterprise TTS server. No gateway is
 * used anywhere in this app; the key comes from gitignored local.properties via
 * BuildConfig (user-approved for this personal, self-distributed build).
 */
class TtsPlayer(private val context: Context) {
    private val client = OkHttpClient()
    private var player: MediaPlayer? = null
    private var lastText: String? = null

    suspend fun speak(text: String, enabled: Boolean) {
        if (!enabled || text.isBlank() || text == lastText) return
        lastText = text
        val bytes = withContext(Dispatchers.IO) { runCatching { directWav(text) }.getOrNull() } ?: return
        val file = File(context.cacheDir, "velora-tts.wav")
        withContext(Dispatchers.IO) { runCatching { file.writeBytes(bytes) } }
        withContext(Dispatchers.Main) {
            runCatching {
                player?.release()
                player = MediaPlayer().apply {
                    setDataSource(file.absolutePath)
                    prepare()
                    start()
                }
            }
        }
    }

    private fun directWav(text: String): ByteArray? {
        val key = BuildConfig.MIMO_API_KEY
        if (key.isBlank()) return null
        val body = JSONObject()
            .put("model", "mimo-v2.5-tts")
            .put("messages", JSONArray().put(JSONObject().put("role", "user").put("content", text)))
            .put("audio", JSONObject().put("format", "wav").put("voice", "Chloe"))
            .toString().toRequestBody(JSON)
        val request = Request.Builder()
            .url("https://api.xiaomimimo.com/v1/chat/completions")
            .header("Authorization", "Bearer $key")
            .post(body).build()
        return client.newCall(request).execute().use { resp ->
            if (!resp.isSuccessful) return null
            val json = JSONObject(resp.body?.string() ?: return null)
            val b64 = json.optJSONArray("choices")?.optJSONObject(0)
                ?.optJSONObject("message")?.optJSONObject("audio")?.optString("data") ?: return null
            if (b64.isBlank()) null else Base64.decode(b64, Base64.DEFAULT)
        }
    }

    fun release() {
        player?.release()
        player = null
    }

    private companion object {
        val JSON = "application/json; charset=utf-8".toMediaType()
    }
}
package com.zouhu.speedlimit.data.tts

import android.content.Context
import android.media.MediaPlayer
import android.util.Base64
import android.util.Log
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
import java.util.concurrent.TimeUnit

/**
 * Navigation voice: phone talks directly to Xiaomi MiMo TTS (no gateway), as
 * requested. The key is injected at build time from gitignored local.properties.
 */
class TtsPlayer(private val context: Context) {
    private val client = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .writeTimeout(8, TimeUnit.SECONDS)
        .build()
    private var player: MediaPlayer? = null
    private var lastText: String? = null

    suspend fun speak(text: String, enabled: Boolean) {
        if (!enabled || text.isBlank() || text == lastText) return
        lastText = text
        val bytes = withContext(Dispatchers.IO) {
            runCatching { directWav(text) }
                .onFailure { Log.w(TAG, "tts failed: ${it.javaClass.simpleName}") }
                .getOrNull()
        } ?: return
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
            }.onFailure { Log.w(TAG, "tts playback failed: ${it.message}") }
        }
    }

    private fun directWav(text: String): ByteArray? {
        val key = BuildConfig.MIMO_API_KEY
        if (key.isBlank() || text.length > 500) return null
        val body = JSONObject()
            .put("model", "mimo-v2.5-tts")
            .put(
                "messages",
                JSONArray()
                    // MiMo TTS: user = style instruction, assistant = text to speak.
                    .put(JSONObject().put("role", "user").put("content", "请用自然、清晰的导航播报语气。"))
                    .put(JSONObject().put("role", "assistant").put("content", text)),
            )
            .put("audio", JSONObject().put("format", "wav").put("voice", "mimo_default"))
            .toString()
            .toRequestBody(JSON)
        val request = Request.Builder()
            .url(ENDPOINT)
            .header("Authorization", "Bearer $key")
            .post(body)
            .build()
        return client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                Log.w(TAG, "tts upstream status=${response.code}")
                return null
            }
            val json = JSONObject(response.body?.string() ?: return null)
            val base64 = json.optJSONArray("choices")
                ?.optJSONObject(0)
                ?.optJSONObject("message")
                ?.optJSONObject("audio")
                ?.optString("data")
                .orEmpty()
            if (base64.isBlank()) return null
            Base64.decode(base64, Base64.DEFAULT)
                .takeIf { it.isNotEmpty() && it.size <= 2_000_000 }
        }
    }

    fun release() {
        player?.release()
        player = null
    }

    private companion object {
        const val TAG = "VeloraTts"
        const val ENDPOINT = "https://api.xiaomimimo.com/v1/chat/completions"
        val JSON = "application/json; charset=utf-8".toMediaType()
    }
}

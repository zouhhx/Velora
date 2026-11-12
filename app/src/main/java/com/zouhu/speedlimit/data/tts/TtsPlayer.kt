package com.zouhu.speedlimit.data.tts

import android.content.Context
import android.media.MediaPlayer
import com.zouhu.speedlimit.data.gateway.GatewayConfiguration
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.File

/**
 * Navigation voice via the backend gateway /tts (MiMo). The MiMo key stays on the
 * server; the client only sends text and plays the returned wav. Dedupe repeats.
 */
class TtsPlayer(private val context: Context) {
    private val client = OkHttpClient()
    private var player: MediaPlayer? = null
    private var lastText: String? = null

    suspend fun speak(text: String, gatewayUrl: String, token: String, enabled: Boolean) {
        if (!enabled || text.isBlank() || text == lastText) return
        lastText = text
        val base = GatewayConfiguration.parseUrl(gatewayUrl, allowLocalHttp = true) ?: return
        val url = base.newBuilder().addPathSegment("tts").build()
        val body = JSONObject().put("text", text).toString().toRequestBody("application/json".toMediaType())
        val request = Request.Builder().url(url).header("Authorization", "Bearer $token").post(body).build()
        val bytes = withContext(Dispatchers.IO) {
            runCatching {
                client.newCall(request).execute().use { resp -> if (resp.isSuccessful) resp.body?.bytes() else null }
            }.getOrNull()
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
            }
        }
    }

    fun release() {
        player?.release()
        player = null
    }
}
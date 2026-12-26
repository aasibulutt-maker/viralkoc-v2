package com.viralkoc.app

import android.content.Context
import android.net.Uri
import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.URL

object ApiClient {

    suspend fun callGemini(
        apiKey: String,
        model: String,
        prompt: String,
        mediaBase64: String? = null,
        mimeType: String = "image/jpeg",
        useSearch: Boolean = false
    ): Result<String> = withContext(Dispatchers.IO) {
        try {
            val key = apiKey.trim()
            val primary = model.trim().ifEmpty { "gemini-flash-latest" }.removePrefix("models/")
            var (code, body) = sendRequest(key, primary, prompt, mediaBase64, mimeType)
            if (code in 200..299) {
                val txt = extractText(body)
                return@withContext if (txt.isEmpty()) Result.failure(Exception("Yapay zeka boş yanıt döndü.")) else Result.success(txt)
            }
            if (code == 429 || code == 404 || code == 400) {
                val discovered = discoverModels(key, hasMedia = !mediaBase64.isNullOrBlank())
                val backups = (discovered + listOf("gemini-flash-latest", "gemini-flash-lite-latest"))
                    .distinct().filter { !it.equals(primary, true) }.take(4)
                for (fb in backups) {
                    delay(600)
                    val r = sendRequest(key, fb, prompt, mediaBase64, mimeType)
                    code = r.first; body = r.second
                    if (code in 200..299) {
                        val txt = extractText(body)
                        if (txt.isNotEmpty()) return@withContext Result.success(txt)
                    }
                }
            }
            val errMsg = try { JSONObject(body).optJSONObject("error")?.optString("message") ?: body } catch (_: Exception) { body }
            val prefix = if (code == 429) "Kota Dolu (429 - yedek modeller de denendi): " else "API Hatası ($code): "
            Result.failure(Exception(prefix + errMsg.take(160)))
        } catch (e: Exception) {
            Result.failure(Exception("Bağlantı hatası: ${e.message ?: "İnternetini kontrol et"}"))
        }
    }

    private fun extractText(body: String): String {
        val parts = JSONObject(body).optJSONArray("candidates")?.optJSONObject(0)
            ?.optJSONObject("content")?.optJSONArray("parts") ?: return ""
        return buildString {
            for (i in 0 until parts.length()) {
                append(parts.optJSONObject(i)?.optString("text", "") ?: "")
            }
        }.trim()
    }

    private fun discoverModels(apiKey: String, hasMedia: Boolean): List<String> {
        return try {
            val conn = (URL("https://generativelanguage.googleapis.com/v1beta/models?key=$apiKey").openConnection() as HttpURLConnection).apply {
                connectTimeout = 10000; readTimeout = 10000
            }
            if (conn.responseCode !in 200..299) { conn.disconnect(); return emptyList() }
            val body = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            conn.disconnect()
            val arr = JSONObject(body).optJSONArray("models") ?: return emptyList()
            val flash = mutableListOf<String>()
            val other = mutableListOf<String>()
            val blocked = listOf("tts", "image", "audio", "live", "embedding", "vision", "computer", "robotics")
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                val methods = o.optJSONArray("supportedGenerationMethods")?.toString() ?: ""
                if (!methods.contains("generateContent")) continue
                val name = o.optString("name").removePrefix("models/")
                val low = name.lowercase()
                if (blocked.any { low.contains(it) }) continue
                when {
                    low.contains("flash") -> flash.add(name)
                    !hasMedia && low.contains("gemma") -> other.add(name)
                }
            }
            flash.filter { it.contains("lite", true) } + flash.filterNot { it.contains("lite", true) } + other
        } catch (_: Exception) { emptyList() }
    }

    private fun sendRequest(
        apiKey: String, model: String, prompt: String, mediaBase64: String?, mimeType: String
    ): Pair<Int, String> {
        val url = URL("https://generativelanguage.googleapis.com/v1beta/models/$model:generateContent?key=$apiKey")
        val conn = (url.openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"; connectTimeout = 25000; readTimeout = 90000; doOutput = true
            setRequestProperty("Content-Type", "application/json; charset=UTF-8")
        }
        val parts = JSONArray().put(JSONObject().put("text", prompt))
        if (!mediaBase64.isNullOrBlank()) {
            parts.put(JSONObject().put("inline_data", JSONObject().put("mime_type", mimeType).put("data", mediaBase64)))
        }
        val payload = JSONObject().put("contents", JSONArray().put(JSONObject().put("parts", parts)))
        conn.outputStream.use { it.write(payload.toString().toByteArray(Charsets.UTF_8)) }
        val code = conn.responseCode
        val stream = if (code in 200..299) conn.inputStream else conn.errorStream
        val body = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() } ?: ""
        conn.disconnect()
        return code to body
    }

    suspend fun readMediaBase64(ctx: Context, uri: Uri, maxBytes: Int = 14 * 1024 * 1024): Pair<String, String>? = withContext(Dispatchers.IO) {
        try {
            val mime = ctx.contentResolver.getType(uri) ?: "video/mp4"
            val inp = ctx.contentResolver.openInputStream(uri) ?: return@withContext null
            val out = ByteArrayOutputStream()
            val buf = ByteArray(8192)
            var total = 0
            var tooBig = false
            inp.use {
                while (true) {
                    val r = it.read(buf)
                    if (r <= 0) break
                    total += r
                    if (total > maxBytes) { tooBig = true; break }
                    out.write(buf, 0, r)
                }
            }
            if (tooBig || total == 0) null else Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP) to mime
        } catch (_: Exception) { null }
    }

    suspend fun fetchTrends(geo: String): List<String> = withContext(Dispatchers.IO) {
        val urls = listOf(
            "https://trends.google.com/trending/rss?geo=$geo",
            "https://trends.google.com/trends/trendingsearches/daily/rss?geo=$geo"
        )
        for (u in urls) {
            try {
                val conn = (URL(u).openConnection() as HttpURLConnection).apply {
                    connectTimeout = 10000; readTimeout = 10000; setRequestProperty("User-Agent", "Mozilla/5.0")
                }
                if (conn.responseCode in 200..299) {
                    val xml = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                    conn.disconnect()
                    val rx = Regex("<item>.*?<title>(?:<!\\[CDATA\\[)?(.*?)(?:\\]\\]>)?</title>", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE))
                    val list = rx.findAll(xml).map { it.groupValues[1].trim() }.filter { it.isNotEmpty() }.distinct().take(15).toList()
                    if (list.isNotEmpty()) return@withContext list
                } else conn.disconnect()
            } catch (_: Exception) {}
        }
        emptyList()
    }
}
// SON

package com.viralkoc.app

import android.content.Context
import android.net.Uri
import android.util.Base64
import kotlinx.coroutines.Dispatchers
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
            val cleanModel = model.trim().ifEmpty { "gemini-flash-latest" }.removePrefix("models/")
            var (code, body) = sendRequest(apiKey.trim(), cleanModel, prompt, mediaBase64, mimeType, useSearch)
            if (code == 400 && useSearch) {
                val retry = sendRequest(apiKey.trim(), cleanModel, prompt, mediaBase64, mimeType, false)
                code = retry.first; body = retry.second
            }
            if (code !in 200..299) {
                val errMsg = try { JSONObject(body).optJSONObject("error")?.optString("message") ?: body } catch (_: Exception) { body }
                return@withContext Result.failure(Exception("API Hatası ($code): ${errMsg.take(180)}"))
            }
            val root = JSONObject(body)
            val parts = root.optJSONArray("candidates")?.optJSONObject(0)?.optJSONObject("content")?.optJSONArray("parts")
            val text = buildString {
                if (parts != null) {
                    for (i in 0 until parts.length()) {
                        val t = parts.optJSONObject(i)?.optString("text", "") ?: ""
                        if (t.isNotEmpty()) append(t)
                    }
                }
            }.trim()
            if (text.isEmpty()) Result.failure(Exception("Yapay zeka boş yanıt döndü.")) else Result.success(text)
        } catch (e: Exception) {
            Result.failure(Exception("Bağlantı hatası: ${e.message ?: "İnternetini kontrol et"}"))
        }
    }

    private fun sendRequest(
        apiKey: String,
        model: String,
        prompt: String,
        mediaBase64: String?,
        mimeType: String,
        useSearch: Boolean
    ): Pair<Int, String> {
        val url = URL("https://generativelanguage.googleapis.com/v1beta/models/$model:generateContent?key=$apiKey")
        val conn = (url.openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 25000
            readTimeout = 90000
            doOutput = true
            setRequestProperty("Content-Type", "application/json; charset=UTF-8")
        }
        val parts = JSONArray().put(JSONObject().put("text", prompt))
        if (!mediaBase64.isNullOrBlank()) {
            parts.put(JSONObject().put("inline_data", JSONObject().put("mime_type", mimeType).put("data", mediaBase64)))
        }
        val payload = JSONObject().put("contents", JSONArray().put(JSONObject().put("parts", parts)))
        if (useSearch) {
            payload.put("tools", JSONArray().put(JSONObject().put("google_search", JSONObject())))
        }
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
                    connectTimeout = 10000; readTimeout = 10000
                    setRequestProperty("User-Agent", "Mozilla/5.0")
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

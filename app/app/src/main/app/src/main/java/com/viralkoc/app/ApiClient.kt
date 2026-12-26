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

    suspend fun callAi(
        geminiKeysRaw: String,
        model: String,
        prompt: String,
        groqKey: String = "",
        mediaBase64: String? = null,
        mimeType: String = "image/jpeg"
    ): Result<String> = withContext(Dispatchers.IO) {
        val keys = geminiKeysRaw.split(Regex("[,;\\s\\n]+")).map { it.trim() }.filter { it.length > 10 }.distinct()
        val primary = model.trim().ifEmpty { "gemini-flash-latest" }.removePrefix("models/")
        var lastErr = "API anahtarı bulunamadı."

        for (key in keys) {
            val modelsToTry = mutableListOf(primary)
            if (!primary.equals("gemini-flash-lite-latest", true)) modelsToTry.add("gemini-flash-lite-latest")
            if (!primary.equals("gemini-flash-latest", true)) modelsToTry.add("gemini-flash-latest")

            for (m in modelsToTry.distinct()) {
                val (code, body) = sendGemini(key, m, prompt, mediaBase64, mimeType)
                if (code in 200..299) {
                    val txt = extractGeminiText(body)
                    if (txt.isNotEmpty()) return@withContext Result.success(txt)
                }
                lastErr = "Gemini ($code):${extractErr(body)}"
                if (code == 401 || code == 403) break
                delay(350)
            }
            if (mediaBase64.isNullOrBlank()) {
                val extras = discoverModels(key).filterNot { it in modelsToTry }.take(2)
                for (ex in extras) {
                    val (code, body) = sendGemini(key, ex, prompt, null, mimeType)
                    if (code in 200..299) {
                        val txt = extractGeminiText(body)
                        if (txt.isNotEmpty()) return@withContext Result.success(txt)
                    }
                    lastErr = "Gemini ($code):${extractErr(body)}"
                }
            }
        }

        val cleanGroq = groqKey.trim()
        if (cleanGroq.length > 10 && mediaBase64.isNullOrBlank()) {
            for (gm in listOf("llama-3.3-70b-versatile", "llama-3.1-8b-instant")) {
                val (code, body) = sendGroq(cleanGroq, gm, prompt)
                if (code in 200..299) {
                    val txt = extractGroqText(body)
                    if (txt.isNotEmpty()) return@withContext Result.success(txt)
                }
                lastErr = "Groq ($code):${extractErr(body)}"
                delay(300)
            }
        }
        Result.failure(Exception(lastErr.take(180)))
    }

    suspend fun testConnection(geminiKeysRaw: String, model: String, groqKey: String): Result<String> =
        callAi(geminiKeysRaw, model, "Sadece tek kelime cevap ver: HAZIR", groqKey)

    private fun sendGemini(apiKey: String, model: String, prompt: String, mediaBase64: String?, mimeType: String): Pair<Int, String> = try {
        val conn = (URL("https://generativelanguage.googleapis.com/v1beta/models/$model:generateContent?key=$apiKey").openConnection() as HttpURLConnection).apply {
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
        val body = (if (code in 200..299) conn.inputStream else conn.errorStream)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() } ?: ""
        conn.disconnect()
        code to body
    } catch (e: Exception) { 0 to (e.message ?: "Bağlantı hatası") }

    private fun sendGroq(apiKey: String, model: String, prompt: String): Pair<Int, String> = try {
        val conn = (URL("https://api.groq.com/openai/v1/chat/completions").openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"; connectTimeout = 25000; readTimeout = 90000; doOutput = true
            setRequestProperty("Content-Type", "application/json; charset=UTF-8")
            setRequestProperty("Authorization", "Bearer $apiKey")
        }
        val msgs = JSONArray().put(JSONObject().put("role", "user").put("content", prompt))
        val payload = JSONObject().put("model", model).put("messages", msgs).put("temperature", 0.7)
        conn.outputStream.use { it.write(payload.toString().toByteArray(Charsets.UTF_8)) }
        val code = conn.responseCode
        val body = (if (code in 200..299) conn.inputStream else conn.errorStream)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() } ?: ""
        conn.disconnect()
        code to body
    } catch (e: Exception) { 0 to (e.message ?: "Bağlantı hatası") }

    private fun extractGeminiText(body: String): String = try {
        val parts = JSONObject(body).optJSONArray("candidates")?.optJSONObject(0)?.optJSONObject("content")?.optJSONArray("parts")
        buildString { if (parts != null) for (i in 0 until parts.length()) append(parts.optJSONObject(i)?.optString("text", "") ?: "") }.trim()
    } catch (_: Exception) { "" }

    private fun extractGroqText(body: String): String = try {
        JSONObject(body).optJSONArray("choices")?.optJSONObject(0)?.optJSONObject("message")?.optString("content", "")?.trim() ?: ""
    } catch (_: Exception) { "" }

    private fun extractErr(body: String): String = try {
        JSONObject(body).optJSONObject("error")?.optString("message")?.ifBlank { body } ?: body
    } catch (_: Exception) { body }

    private fun discoverModels(apiKey: String): List<String> {
        return try {
            val conn = (URL("https://generativelanguage.googleapis.com/v1beta/models?key=$apiKey").openConnection() as HttpURLConnection).apply {
                connectTimeout = 8000; readTimeout = 8000
            }
            if (conn.responseCode !in 200..299) {
                conn.disconnect()
                emptyList()
            } else {
                val body = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                conn.disconnect()
                val arr = JSONObject(body).optJSONArray("models") ?: return emptyList()
                val blocked = listOf("tts", "image", "audio", "live", "embedding", "vision", "robotics")
                val out = mutableListOf<String>()
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    val methods = o.optJSONArray("supportedGenerationMethods")?.toString() ?: ""
                    val n = o.optString("name").removePrefix("models/")
                    val low = n.lowercase()
                    if (methods.contains("generateContent") && blocked.none { low.contains(it) } && (low.contains("flash") || low.contains("gemma"))) out.add(n)
                }
                out
            }
        } catch (_: Exception) { emptyList() }
    }

    suspend fun readMediaBase64(ctx: Context, uri: Uri, maxBytes: Int = 14 * 1024 * 1024): Pair<String, String>? = withContext(Dispatchers.IO) {
        try {
            val mime = ctx.contentResolver.getType(uri) ?: "video/mp4"
            val inp = ctx.contentResolver.openInputStream(uri) ?: return@withContext null
            val out = ByteArrayOutputStream(); val buf = ByteArray(8192); var total = 0; var big = false
            inp.use {
                while (true) {
                    val r = it.read(buf); if (r <= 0) break
                    total += r; if (total > maxBytes) { big = true; break }
                    out.write(buf, 0, r)
                }
            }
            if (big || total == 0) null else Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP) to mime
        } catch (_: Exception) { null }
    }

    suspend fun fetchTrends(geo: String): List<String> = withContext(Dispatchers.IO) {
        for (u in listOf("https://trends.google.com/trending/rss?geo=$geo", "https://trends.google.com/trends/trendingsearches/daily/rss?geo=$geo")) {
            try {
                val conn = (URL(u).openConnection() as HttpURLConnection).apply { connectTimeout = 9000; readTimeout = 9000; setRequestProperty("User-Agent", "Mozilla/5.0") }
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

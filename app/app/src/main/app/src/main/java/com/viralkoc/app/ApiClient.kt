package com.viralkoc.app

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory
import java.io.ByteArrayOutputStream
import java.io.OutputStreamWriter
import java.io.StringReader
import java.net.HttpURLConnection
import java.net.URL

object ApiClient {

    suspend fun fetchTrends(geo: String): List<String> = withContext(Dispatchers.IO) {
        val urls = listOf(
            "https://trends.google.com/trending/rss?geo=$geo",
            "https://trends.google.com/trends/trendingsearches/daily/rss?geo=$geo"
        )
        for (rssUrl in urls) {
            try {
                val conn = (URL(rssUrl).openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = 15000
                    readTimeout = 15000
                    setRequestProperty("User-Agent", "Mozilla/5.0 (Android 14; Mobile)")
                }
                if (conn.responseCode in 200..299) {
                    val xml = conn.inputStream.bufferedReader().use { it.readText() }
                    val parsed = parseRssTitles(xml)
                    if (parsed.isNotEmpty()) return@withContext parsed
                }
                conn.disconnect()
            } catch (_: Exception) {
                // Diger yedek adrese gec
            }
        }
        emptyList()
    }

    private fun parseRssTitles(xml: String): List<String> {
        val result = mutableListOf<String>()
        val factory = XmlPullParserFactory.newInstance()
        val parser = factory.newPullParser()
        parser.setInput(StringReader(xml))

        var insideItem = false
        var eventType = parser.eventType
        while (eventType != XmlPullParser.END_DOCUMENT) {
            when (eventType) {
                XmlPullParser.START_TAG -> {
                    if (parser.name == "item") {
                        insideItem = true
                    } else if (insideItem && parser.name == "title") {
                        val title = parser.nextText().trim()
                        if (title.isNotEmpty() && !result.contains(title)) {
                            result.add(title)
                        }
                    }
                }
                XmlPullParser.END_TAG -> {
                    if (parser.name == "item") {
                        insideItem = false
                    }
                }
            }
            eventType = parser.next()
        }
        return result.take(15)
    }

    suspend fun loadPreviewBitmap(context: Context, uri: Uri): Bitmap? = withContext(Dispatchers.IO) {
        try {
            val raw = context.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it)
            } ?: return@withContext null
            scaleDown(raw, 720)
        } catch (_: Exception) {
            null
        }
    }

    suspend fun uriToBase64Jpeg(context: Context, uri: Uri): String? = withContext(Dispatchers.IO) {
        try {
            val raw = context.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it)
            } ?: return@withContext null
            val resized = scaleDown(raw, 1080)
            val baos = ByteArrayOutputStream()
            resized.compress(Bitmap.CompressFormat.JPEG, 82, baos)
            Base64.encodeToString(baos.toByteArray(), Base64.NO_WRAP)
        } catch (_: Exception) {
            null
        }
    }

    private fun scaleDown(bitmap: Bitmap, maxSide: Int): Bitmap {
        val width = bitmap.width
        val height = bitmap.height
        if (width <= maxSide && height <= maxSide) return bitmap
        val ratio = maxSide.toFloat() / maxOf(width, height).toFloat()
        val newW = (width * ratio).toInt().coerceAtLeast(1)
        val newH = (height * ratio).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(bitmap, newW, newH, true)
    }

    suspend fun callGemini(
        apiKey: String,
        model: String,
        prompt: String,
        imageBase64: String? = null
    ): Result<String> = withContext(Dispatchers.IO) {
        try {
            val cleanKey = apiKey.trim()
            val cleanModel = model.trim().ifEmpty { "gemini-2.5-flash" }
            if (cleanKey.isEmpty()) {
                return@withContext Result.failure(Exception("Ayarlar sekmesinden Gemini API anahtarını girmen gerekiyor."))
            }

            val endpoint = "https://generativelanguage.googleapis.com/v1beta/models/$cleanModel:generateContent?key=$cleanKey"
            val parts = JSONArray().apply {
                put(JSONObject().put("text", prompt))
                if (!imageBase64.isNullOrEmpty()) {
                    put(
                        JSONObject().put(
                            "inline_data",
                            JSONObject()
                                .put("mime_type", "image/jpeg")
                                .put("data", imageBase64)
                        )
                    )
                }
            }
            val body = JSONObject().put(
                "contents",
                JSONArray().put(JSONObject().put("parts", parts))
            )

            val conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 25000
                readTimeout = 45000
                doOutput = true
                setRequestProperty("Content-Type", "application/json; charset=UTF-8")
            }

            OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use { writer ->
                writer.write(body.toString())
                writer.flush()
            }

            val code = conn.responseCode
            val responseText = (if (code in 200..299) conn.inputStream else conn.errorStream)
                ?.bufferedReader()
                ?.use { it.readText() }
                ?: ""
            conn.disconnect()

            if (code !in 200..299) {
                val errMsg = try {
                    JSONObject(responseText).optJSONObject("error")?.optString("message")
                        ?.takeIf { it.isNotEmpty() } ?: "HTTP $code hatası"
                } catch (_: Exception) {
                    "HTTP $code hatası"
                }
                return@withContext Result.failure(Exception("API Hatası: $errMsg"))
            }

            val json = JSONObject(responseText)
            val candidates = json.optJSONArray("candidates")
            if (candidates == null || candidates.length() == 0) {
                return@withContext Result.failure(Exception("Yapay zeka boş yanıt döndürdü."))
            }
            val contentParts = candidates.getJSONObject(0)
                .optJSONObject("content")
                ?.optJSONArray("parts")
            val text = contentParts?.optJSONObject(0)?.optString("text")?.trim().orEmpty()
            if (text.isEmpty()) {
                return@withContext Result.failure(Exception("Metin yanıtı alınamadı."))
            }
            Result.success(text)
        } catch (e: Exception) {
            Result.failure(Exception("Bağlantı hatası: ${e.localizedMessage ?: "Bilinmeyen hata"}"))
        }
    }
}

package com.viralkoc.app

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.roundToInt

data class VideoItem(
    val id: String, val title: String, val views: Long,
    val likes: Long = 0L, val comments: Long = 0L, val url: String = "",
    val score: Int = 50, val tag: String = "NORMAL"
)

data class AccountSnapshot(
    val username: String, val followers: Long, val totalLikes: Long,
    val bio: String = "", val scannedAt: Long = System.currentTimeMillis(),
    val videos: List<VideoItem> = emptyList(), val avgViews: Long = 0L,
    val engagementRate: Double = 0.0, val platform: String = "TikTok",
    val sampleComments: List<String> = emptyList()
)

data class SavedScript(
    val id: String = System.currentTimeMillis().toString(),
    val title: String, val hook: String, val body: String, val cta: String,
    val matchInfo: String = "", val hookText: String = "",
    val direction: String = "", val aiPrompt: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

object ProStorage {
    private const val PREF = "viralkoc_pro_db"

    fun parseCount(raw: String): Long {
        val s = raw.trim().uppercase().replace(" ", "")
            .replace("MILYON", "M").replace("MİLYON", "M")
            .replace("BIN", "K").replace("BİN", "K")
        if (s.isEmpty()) return 0L
        val mult = when {
            s.endsWith("MN") || s.endsWith("M") -> 1_000_000.0
            s.endsWith("K") || s.endsWith("B") -> 1_000.0
            else -> 1.0
        }
        val cleaned = s.replace("MN", "").replace("M", "").replace("K", "").replace("B", "")
        return if (mult > 1.0) {
            val num = cleaned.replace(",", ".").filter { it.isDigit() || it == '.' }.toDoubleOrNull() ?: 0.0
            (num * mult).toLong()
        } else {
            cleaned.filter { it.isDigit() }.toLongOrNull() ?: 0L
        }
    }

    fun formatCount(n: Long): String = when {
        n >= 1_000_000L -> String.format("%.1fM", n / 1_000_000.0)
        n >= 1_000L -> String.format("%.1fK", n / 1_000.0)
        else -> n.toString()
    }

    fun estimateSeconds(text: String): Double {
        val words = text.trim().split(Regex("\\s+")).count { it.isNotBlank() }
        return words / 2.5
    }

    fun analyzeSnapshot(
        username: String, followers: Long, totalLikes: Long, bio: String,
        rawVideos: List<VideoItem>, platform: String = "TikTok", comments: List<String> = emptyList()
    ): AccountSnapshot {
        val valid = rawVideos.filter { it.views > 0L }
        val avg = if (valid.isNotEmpty()) valid.sumOf { it.views } / valid.size else 0L
        val base = maxOf(avg, 1L)
        val scored = rawVideos.map { v ->
            val ratio = if (v.views > 0L) v.views.toDouble() / base.toDouble() else 0.5
            val sc = (ratio * 50.0).roundToInt().coerceIn(5, 100)
            val tag = when {
                ratio >= 1.8 -> "VİRAL"
                ratio >= 1.15 -> "İYİ"
                ratio >= 0.65 -> "NORMAL"
                else -> "DÜŞÜK"
            }
            v.copy(score = sc, tag = tag)
        }
        val eng = if (followers > 0 && avg > 0) (avg.toDouble() / followers.toDouble()) * 100.0 else 0.0
        return AccountSnapshot(username.removePrefix("@"), followers, totalLikes, bio, System.currentTimeMillis(), scored, avg, eng, platform, comments.take(25))
    }

    fun saveSnapshot(ctx: Context, snap: AccountSnapshot, isCompetitor: Boolean = false) {
        val prefs = ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE)
        val key = when {
            isCompetitor -> "competitors"
            snap.platform.equals("Instagram", true) -> "ig_history"
            else -> "history"
        }
        val list = if (isCompetitor) {
            getCompetitors(ctx).filterNot { it.username.equals(snap.username, true) && it.platform.equals(snap.platform, true) } + snap
        } else {
            (readSnaps(ctx, key) + snap).takeLast(20)
        }
        val arr = JSONArray().apply { list.forEach { put(snapToJson(it)) } }
        prefs.edit().putString(key, arr.toString()).apply()
    }

    fun getHistory(ctx: Context, platform: String = "TikTok"): List<AccountSnapshot> =
        readSnaps(ctx, if (platform.equals("Instagram", true)) "ig_history" else "history")

    fun getCompetitors(ctx: Context): List<AccountSnapshot> = readSnaps(ctx, "competitors")

    fun removeCompetitor(ctx: Context, username: String, platform: String = "") {
        val list = getCompetitors(ctx).filterNot {
            it.username.equals(username, true) && (platform.isEmpty() || it.platform.equals(platform, true))
        }
        val arr = JSONArray().apply { list.forEach { put(snapToJson(it)) } }
        ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit().putString("competitors", arr.toString()).apply()
    }

    fun saveScript(ctx: Context, script: SavedScript) {
        val list = (listOf(script) + getScripts(ctx).filterNot { it.id == script.id }).take(40)
        writeScripts(ctx, list)
    }

    fun getScripts(ctx: Context): List<SavedScript> {
        val raw = ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE).getString("scripts", null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            List(arr.length()) { i ->
                val o = arr.getJSONObject(i)
                SavedScript(
                    o.optString("id"), o.optString("title"), o.optString("hook"), o.optString("body"), o.optString("cta"),
                    o.optString("matchInfo"), o.optString("hookText"), o.optString("direction"), o.optString("aiPrompt"), o.optLong("createdAt")
                )
            }
        } catch (_: Exception) { emptyList() }
    }

    fun deleteScript(ctx: Context, id: String) = writeScripts(ctx, getScripts(ctx).filterNot { it.id == id })

    private fun writeScripts(ctx: Context, list: List<SavedScript>) {
        val arr = JSONArray().apply {
            list.forEach { s ->
                put(JSONObject().put("id", s.id).put("title", s.title).put("hook", s.hook).put("body", s.body).put("cta", s.cta)
                    .put("matchInfo", s.matchInfo).put("hookText", s.hookText).put("direction", s.direction).put("aiPrompt", s.aiPrompt).put("createdAt", s.createdAt))
            }
        }
        ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit().putString("scripts", arr.toString()).apply()
    }

    private fun readSnaps(ctx: Context, key: String): List<AccountSnapshot> {
        val raw = ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE).getString(key, null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            List(arr.length()) { i -> jsonToSnap(arr.getJSONObject(i)) }
        } catch (_: Exception) { emptyList() }
    }

    private fun snapToJson(s: AccountSnapshot): JSONObject = JSONObject()
        .put("platform", s.platform).put("username", s.username).put("followers", s.followers).put("totalLikes", s.totalLikes)
        .put("bio", s.bio).put("scannedAt", s.scannedAt).put("avgViews", s.avgViews).put("eng", s.engagementRate)
        .put("comments", JSONArray().apply { s.sampleComments.forEach { put(it) } })
        .put("videos", JSONArray().apply {
            s.videos.forEach { v ->
                put(JSONObject().put("id", v.id).put("title", v.title).put("views", v.views).put("likes", v.likes)
                    .put("comments", v.comments).put("url", v.url).put("score", v.score).put("tag", v.tag))
            }
        })

    private fun jsonToSnap(o: JSONObject): AccountSnapshot {
        val vArr = o.optJSONArray("videos") ?: JSONArray()
        val vids = List(vArr.length()) { i ->
            val v = vArr.getJSONObject(i)
            VideoItem(v.optString("id"), v.optString("title"), v.optLong("views"), v.optLong("likes"),
                v.optLong("comments"), v.optString("url"), v.optInt("score", 50), v.optString("tag", "NORMAL"))
        }
        val cArr = o.optJSONArray("comments") ?: JSONArray()
        val comms = List(cArr.length()) { i -> cArr.optString(i) }.filter { it.isNotBlank() }
        return AccountSnapshot(
            o.optString("username"), o.optLong("followers"), o.optLong("totalLikes"),
            o.optString("bio"), o.optLong("scannedAt"), vids, o.optLong("avgViews"),
            o.optDouble("eng", 0.0), o.optString("platform", "TikTok"), comms
        )
    }
}
// SON

package com.viralkoc.app

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.roundToInt

data class VideoItem(
    val id: String, val title: String, val views: Long,
    val likes: Long = 0L, val comments: Long = 0L,
    val shares: Long = 0L, val saves: Long = 0L,
    val durationSec: Int = 0, val sound: String = "",
    val url: String = "", val score: Int = 50, val tag: String = "NORMAL"
)

data class AccountSnapshot(
    val username: String, val followers: Long, val following: Long = 0L,
    val totalLikes: Long = 0L, val bio: String = "",
    val scannedAt: Long = System.currentTimeMillis(),
    val videos: List<VideoItem> = emptyList(),
    val avgViews: Long = 0L, val engagementRate: Double = 0.0,
    val shareRate: Double = 0.0, val saveRate: Double = 0.0,
    val healthScore: Int = 50, val platform: String = "TikTok",
    val sampleComments: List<String> = emptyList()
)

data class GlobalViralItem(
    val id: String, val title: String, val views: Long,
    val likes: Long = 0L, val comments: Long = 0L,
    val shares: Long = 0L, val saves: Long = 0L,
    val query: String = "", val platform: String = "Global",
    val url: String = "", val sampleComments: List<String> = emptyList()
)

data class SavedScript(
    val id: String = System.currentTimeMillis().toString(),
    val title: String, val hook: String, val body: String, val cta: String,
    val matchInfo: String = "", val hookText: String = "",
    val direction: String = "", val pinnedComment: String = "",
    val seoTags: String = "", val loopTip: String = "",
    val aiPrompt: String = "", val goal: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

object ProStorage {
    private const val PREF = "viralkoc_pro_db"
    private const val APP_PREF = "viralkoc_prefs"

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
        } else cleaned.filter { it.isDigit() }.toLongOrNull() ?: 0L
    }

    fun formatCount(n: Long): String = when {
        n >= 1_000_000L -> String.format("%.1fM", n / 1_000_000.0)
        n >= 1_000L -> String.format("%.1fK", n / 1_000.0)
        else -> n.toString()
    }

    fun estimateSeconds(text: String): Double =
        text.trim().split(Regex("\\s+")).count { it.isNotBlank() } / 2.5

    fun analyzeSnapshot(
        username: String, followers: Long, following: Long, totalLikes: Long, bio: String,
        rawVideos: List<VideoItem>, platform: String = "TikTok", comments: List<String> = emptyList()
    ): AccountSnapshot {
        val valid = rawVideos.filter { it.views > 0L }
        val avg = if (valid.isNotEmpty()) valid.sumOf { it.views } / valid.size else 0L
        val base = maxOf(avg, 1L)
        val scored = rawVideos.map { v ->
            val vRatio = if (v.views > 0L) v.views.toDouble() / base.toDouble() else 0.5
            val interact = v.likes + (v.comments * 3) + (v.shares * 5) + (v.saves * 4)
            val iBonus = if (v.views > 0L) ((interact.toDouble() / v.views.toDouble()) * 140.0).coerceAtMost(35.0) else 0.0
            val sc = ((vRatio * 42.0) + iBonus).roundToInt().coerceIn(5, 100)
            val tag = when { sc >= 80 || vRatio >= 1.8 -> "VİRAL"; sc >= 58 -> "İYİ"; sc >= 35 -> "NORMAL"; else -> "DÜŞÜK" }
            v.copy(score = sc, tag = tag)
        }
        val totV = maxOf(valid.sumOf { it.views }, 1L).toDouble()
        val eng = if (followers > 0 && avg > 0) (avg.toDouble() / followers.toDouble()) * 100.0 else 0.0
        val shRate = (valid.sumOf { it.shares } / totV) * 100.0
        val svRate = (valid.sumOf { it.saves } / totV) * 100.0
        val lkRate = (valid.sumOf { it.likes } / totV) * 100.0
        val health = (25 + (eng * 1.4).coerceAtMost(30.0) + (lkRate * 2.2).coerceAtMost(20.0) + ((shRate + svRate) * 8.0).coerceAtMost(25.0)).roundToInt().coerceIn(10, 100)
        return AccountSnapshot(username.removePrefix("@"), followers, following, totalLikes, bio, System.currentTimeMillis(), scored, avg, eng, shRate, svRate, health, platform, comments.take(30))
    }

    fun saveSnapshot(ctx: Context, snap: AccountSnapshot, isCompetitor: Boolean = false) {
        val key = when { isCompetitor -> "competitors"; snap.platform.equals("Instagram", true) -> "ig_history"; else -> "history" }
        val list = if (isCompetitor) getCompetitors(ctx).filterNot { it.username.equals(snap.username, true) && it.platform.equals(snap.platform, true) } + snap
        else (readSnaps(ctx, key) + snap).takeLast(20)
        val arr = JSONArray().apply { list.forEach { put(snapToJson(it)) } }
        ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit().putString(key, arr.toString()).apply()
    }

    fun getHistory(ctx: Context, platform: String = "TikTok"): List<AccountSnapshot> =
        readSnaps(ctx, if (platform.equals("Instagram", true)) "ig_history" else "history")

    fun getCompetitors(ctx: Context): List<AccountSnapshot> = readSnaps(ctx, "competitors")

    fun removeCompetitor(ctx: Context, username: String, platform: String = "") {
        val list = getCompetitors(ctx).filterNot { it.username.equals(username, true) && (platform.isEmpty() || it.platform.equals(platform, true)) }
        val arr = JSONArray().apply { list.forEach { put(snapToJson(it)) } }
        ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit().putString("competitors", arr.toString()).apply()
    }

    fun saveGlobalVirals(ctx: Context, items: List<GlobalViralItem>) {
        val merged = (items + getGlobalVirals(ctx)).distinctBy { it.id }.take(30)
        val arr = JSONArray().apply {
            merged.forEach { g ->
                put(JSONObject().put("id", g.id).put("title", g.title).put("views", g.views).put("likes", g.likes)
                    .put("comments", g.comments).put("shares", g.shares).put("saves", g.saves).put("query", g.query)
                    .put("platform", g.platform).put("url", g.url).put("sc", JSONArray().apply { g.sampleComments.forEach { put(it) } }))
            }
        }
        ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit().putString("global_virals", arr.toString()).apply()
    }

    fun getGlobalVirals(ctx: Context): List<GlobalViralItem> {
        val raw = ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE).getString("global_virals", null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            List(arr.length()) { i ->
                val o = arr.getJSONObject(i)
                val ca = o.optJSONArray("sc") ?: JSONArray()
                GlobalViralItem(o.optString("id"), o.optString("title"), o.optLong("views"), o.optLong("likes"),
                    o.optLong("comments"), o.optLong("shares"), o.optLong("saves"), o.optString("query"),
                    o.optString("platform", "Global"), o.optString("url"), List(ca.length()) { ca.optString(it) })
            }
        } catch (_: Exception) { emptyList() }
    }

    fun clearGlobalVirals(ctx: Context) = ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit().remove("global_virals").apply()

    fun saveScript(ctx: Context, script: SavedScript) = writeScripts(ctx, (listOf(script) + getScripts(ctx).filterNot { it.id == script.id }).take(50))
    fun deleteScript(ctx: Context, id: String) = writeScripts(ctx, getScripts(ctx).filterNot { it.id == id })

    fun getScripts(ctx: Context): List<SavedScript> {
        val raw = ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE).getString("scripts", null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            List(arr.length()) { i ->
                val o = arr.getJSONObject(i)
                SavedScript(o.optString("id"), o.optString("title"), o.optString("hook"), o.optString("body"), o.optString("cta"),
                    o.optString("matchInfo"), o.optString("hookText"), o.optString("direction"), o.optString("pinnedComment"),
                    o.optString("seoTags"), o.optString("loopTip"), o.optString("aiPrompt"), o.optString("goal"), o.optLong("createdAt"))
            }
        } catch (_: Exception) { emptyList() }
    }

    fun exportBackup(ctx: Context): String {
        val root = JSONObject()
        listOf(APP_PREF to "app", PREF to "db").forEach { (pName, key) ->
            val obj = JSONObject()
            ctx.getSharedPreferences(pName, Context.MODE_PRIVATE).all.forEach { (k, v) -> if (v is String) obj.put(k, v) }
            root.put(key, obj)
        }
        return root.toString()
    }

    fun importBackup(ctx: Context, raw: String): Boolean = try {
        val root = JSONObject(raw.trim())
        listOf(APP_PREF to "app", PREF to "db").forEach { (pName, key) ->
            val obj = root.optJSONObject(key) ?: return@forEach
            val ed = ctx.getSharedPreferences(pName, Context.MODE_PRIVATE).edit()
            val it = obj.keys()
            while (it.hasNext()) { val k = it.next(); ed.putString(k, obj.optString(k)) }
            ed.apply()
        }
        true
    } catch (_: Exception) { false }

    private fun writeScripts(ctx: Context, list: List<SavedScript>) {
        val arr = JSONArray().apply {
            list.forEach { s ->
                put(JSONObject().put("id", s.id).put("title", s.title).put("hook", s.hook).put("body", s.body).put("cta", s.cta)
                    .put("matchInfo", s.matchInfo).put("hookText", s.hookText).put("direction", s.direction).put("pinnedComment", s.pinnedComment)
                    .put("seoTags", s.seoTags).put("loopTip", s.loopTip).put("aiPrompt", s.aiPrompt).put("goal", s.goal).put("createdAt", s.createdAt))
            }
        }
        ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit().putString("scripts", arr.toString()).apply()
    }

    private fun readSnaps(ctx: Context, key: String): List<AccountSnapshot> {
        val raw = ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE).getString(key, null) ?: return emptyList()
        return try { val arr = JSONArray(raw); List(arr.length()) { jsonToSnap(arr.getJSONObject(it)) } } catch (_: Exception) { emptyList() }
    }

    private fun snapToJson(s: AccountSnapshot): JSONObject = JSONObject()
        .put("platform", s.platform).put("username", s.username).put("followers", s.followers).put("following", s.following)
        .put("totalLikes", s.totalLikes).put("bio", s.bio).put("scannedAt", s.scannedAt).put("avgViews", s.avgViews)
        .put("eng", s.engagementRate).put("shRate", s.shareRate).put("svRate", s.saveRate).put("health", s.healthScore)
        .put("comments", JSONArray().apply { s.sampleComments.forEach { put(it) } })
        .put("videos", JSONArray().apply {
            s.videos.forEach { v ->
                put(JSONObject().put("id", v.id).put("title", v.title).put("views", v.views).put("likes", v.likes)
                    .put("comments", v.comments).put("shares", v.shares).put("saves", v.saves).put("dur", v.durationSec)
                    .put("sound", v.sound).put("url", v.url).put("score", v.score).put("tag", v.tag))
            }
        })

    private fun jsonToSnap(o: JSONObject): AccountSnapshot {
        val vArr = o.optJSONArray("videos") ?: JSONArray()
        val vids = List(vArr.length()) { i ->
            val v = vArr.getJSONObject(i)
            VideoItem(v.optString("id"), v.optString("title"), v.optLong("views"), v.optLong("likes"), v.optLong("comments"),
                v.optLong("shares"), v.optLong("saves"), v.optInt("dur"), v.optString("sound"), v.optString("url"), v.optInt("score", 50), v.optString("tag", "NORMAL"))
        }
        val cArr = o.optJSONArray("comments") ?: JSONArray()
        return AccountSnapshot(o.optString("username"), o.optLong("followers"), o.optLong("following"), o.optLong("totalLikes"),
            o.optString("bio"), o.optLong("scannedAt"), vids, o.optLong("avgViews"), o.optDouble("eng", 0.0),
            o.optDouble("shRate", 0.0), o.optDouble("svRate", 0.0), o.optInt("health", 50), o.optString("platform", "TikTok"),
            List(cArr.length()) { cArr.optString(it) }.filter { it.isNotBlank() })
    }
}
// SON

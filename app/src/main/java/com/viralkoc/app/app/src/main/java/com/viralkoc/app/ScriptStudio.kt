package com.viralkoc.app

import android.content.Intent
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val SCard = Color(0xFF1A1A24)
private val SPink = Color(0xFFFF2E63)
private val SCyan = Color(0xFF08D9D6)
private val SGold = Color(0xFFFFC93C)
private val STxt = Color(0xFFF4F4F8)
private val SSub = Color(0xFFA0A4B8)

fun parseScriptsFromAi(raw: String, goal: String = ""): List<SavedScript> {
    val blocks = raw.split("===").map { it.trim() }.filter { it.length > 20 }
    val parsed = blocks.mapIndexedNotNull { idx, b ->
        fun pick(key: String): String {
            val rx = Regex("(?iu)$key\\s*:(.*?)(?=(?:BA[ŞS]LIK|E[ŞS]LE[ŞS]ME|EKRAN|Y[ÖO]NETMEN|KANCA|MET[İI]N|KAPANI[ŞS]|D[ÖO]NG[ÜU]|SAB[İI]T|SEO|PROMPT)\\s*:|$)", RegexOption.DOT_MATCHES_ALL)
            return rx.find(b)?.groupValues?.getOrNull(1)?.replace("**", "")?.trim().orEmpty()
        }
        val title = pick("BA[ŞS]LIK").ifBlank { "Global Uyarlama #${idx + 1}" }
        val hook = pick("KANCA")
        val body = pick("MET[İI]N")
        if (hook.isNotBlank() || body.isNotBlank()) {
            SavedScript(
                id = "${System.currentTimeMillis()}_$idx", title = title, hook = hook,
                body = body.ifBlank { b }, cta = pick("KAPANI[ŞS]"), matchInfo = pick("E[ŞS]LE[ŞS]ME"),
                hookText = pick("EKRAN"), direction = pick("Y[ÖO]NETMEN"), pinnedComment = pick("SAB[İI]T"),
                seoTags = pick("SEO"), loopTip = pick("D[ÖO]NG[ÜU]"), aiPrompt = pick("PROMPT"), goal = goal
            )
        } else null
    }
    return parsed.ifEmpty { listOf(SavedScript(title = "Üretim Paketi", hook = "", body = raw.trim(), cta = "", goal = goal)) }
}

@Composable
fun ScriptStudioScreen(
    hasTiktok: Boolean, hasIg: Boolean, globalCount: Int, trendCount: Int,
    isBusy: Boolean, isHookBusy: Boolean, generated: List<SavedScript>,
    archived: List<SavedScript>, hookLabResult: String,
    onGenerate: (goal: String, region: String, topic: String) -> Unit,
    onRunHookLab: (String) -> Unit,
    onArchive: (SavedScript) -> Unit, onDeleteArchive: (String) -> Unit,
    onOpenPrompter: (SavedScript) -> Unit, onToast: (String) -> Unit
) {
    val ctx = LocalContext.current
    val clip = LocalClipboardManager.current
    var goal by remember { mutableStateOf("Paylaşım Patlat") }
    var region by remember { mutableStateOf("Global + TR") }
    var topic by remember { mutableStateOf("") }
    var hookIdea by remember { mutableStateOf("") }

    fun shareText(s: SavedScript) {
        val full = "${s.title}\n\n[EKRAN]: ${s.hookText}\n[KANCA]: ${s.hook}\n[METİN]: ${s.body}\n[KAPANIŞ]: ${s.cta}\n[SABİT YORUM]: ${s.pinnedComment}\n[SEO]: ${s.seoTags}"
        ctx.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, full), "Senaryoyu Paylaş"))
    }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("5'li Global Çeviri Stüdyosu", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = STxt)
        val st = buildList {
            if (hasTiktok) add("✓ TikTok")
            if (hasIg) add("✓ IG")
            if (globalCount > 0) add("✓ $globalCount Global Video")
            if (trendCount > 0) add("✓ $trendCount Trend")
        }.joinToString(" • ").ifEmpty { "İpucu: Kokpit'ten hesabını ve Global Viral Avcısı'nı tara." }
        Text(st, fontSize = 12.sp, color = if (hasTiktok || hasIg) SCyan else SSub)

        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(listOf("Paylaşım Patlat", "Kaydetme Kas", "Takipçi Çek", "Yayın Isıtıcı")) { g ->
                Button(onClick = { goal = g }, colors = ButtonDefaults.buttonColors(containerColor = if (goal == g) SPink else SCard), shape = RoundedCornerShape(18.dp), contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)) {
                    Text(g, color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(listOf("Global + TR", "Sadece Global Çeviri", "Yorumdan Cevap Videosu")) { r ->
                Button(onClick = { region = r }, colors = ButtonDefaults.buttonColors(containerColor = if (region == r) SCyan else SCard), shape = RoundedCornerShape(18.dp), contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)) {
                    Text(r, color = if (region == r) Color.Black else Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
        OutlinedTextField(value = topic, onValueChange = { topic = it }, label = { Text("Özel konu (boşsa en tutan videona göre 5 video seçer)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        Button(
            onClick = { onGenerate(goal, region, topic) }, enabled = !isBusy,
            colors = ButtonDefaults.buttonColors(containerColor = SPink),
            modifier = Modifier.fillMaxWidth().height(50.dp), shape = RoundedCornerShape(12.dp)
        ) { Text(if (isBusy) "5 Global Video Uyarlanıyor..." else "⚡ 5 Hazır 'Bunu Çek' Videosu Üret", color = Color.White, fontWeight = FontWeight.Bold) }

        generated.forEach { s ->
            ScriptCard(s, false, { onOpenPrompter(s) }, { onArchive(s) }, { shareText(s) },
                onCopyText = { clip.setText(AnnotatedString("${s.hook}\n\n${s.body}\n\n${s.cta}".trim())); onToast("Metin kopyalandı!") },
                onCopyPrompt = { clip.setText(AnnotatedString(s.aiPrompt)); onToast("AI Video Promptu kopyalandı!") }
            )
        }

        Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF161D26)), shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("🧪 Hızlı Kanca Laboratuvarı", color = SGold, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                OutlinedTextField(value = hookIdea, onValueChange = { hookIdea = it }, label = { Text("Aklındaki ham giriş cümlesini yaz...") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Button(
                    onClick = { if (hookIdea.isNotBlank()) onRunHookLab(hookIdea) }, enabled = !isHookBusy,
                    colors = ButtonDefaults.buttonColors(containerColor = SGold), modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(10.dp)
                ) { Text(if (isHookBusy) "3 Kanca Puanlanıyor..." else "🧪 3 Viral Kancaya Çevir & Puanla", color = Color.Black, fontWeight = FontWeight.Bold, fontSize = 12.sp) }
                if (hookLabResult.isNotBlank()) Text(hookLabResult, color = STxt, fontSize = 12.sp, lineHeight = 18.sp)
            }
        }

        if (archived.isNotEmpty()) {
            HorizontalDivider(color = Color(0xFF2B2B3B))
            Text("Çekim Arşivi (${archived.size})", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = SCyan)
            archived.forEach { s ->
                ScriptCard(s, true, { onOpenPrompter(s) }, { onDeleteArchive(s.id) }, { shareText(s) },
                    onCopyText = { clip.setText(AnnotatedString("${s.hook}\n\n${s.body}\n\n${s.cta}".trim())); onToast("Kopyalandı!") },
                    onCopyPrompt = { clip.setText(AnnotatedString(s.aiPrompt)); onToast("AI Prompt kopyalandı!") }
                )
            }
        }
    }
}

@Composable
private fun ScriptCard(
    s: SavedScript, isArchived: Boolean, onPrompter: () -> Unit,
    onAction: () -> Unit, onShare: () -> Unit, onCopyText: () -> Unit, onCopyPrompt: () -> Unit
) {
    val sec = ProStorage.estimateSeconds("${s.hook} ${s.body} ${s.cta}")
    Card(colors = CardDefaults.cardColors(containerColor = SCard), shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(13.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                Text(s.title, color = STxt, fontWeight = FontWeight.Bold, fontSize = 15.sp, modifier = Modifier.weight(1f))
                Box(Modifier.clip(RoundedCornerShape(6.dp)).background(SCyan.copy(alpha = 0.18f)).padding(horizontal = 7.dp, vertical = 3.dp)) {
                    Text(String.format("~%.1f sn", sec), color = SCyan, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
            }
            if (s.matchInfo.isNotBlank()) Text("🌍 Eşleşme: ${s.matchInfo}", color = SSub, fontSize = 12.sp)
            if (s.hookText.isNotBlank()) Text("📌 Ekran Yazısı: ${s.hookText}", color = SGold, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            if (s.direction.isNotBlank()) Text("🎥 Bunu Yap: ${s.direction}", color = SCyan, fontSize = 12.sp)
            if (s.hook.isNotBlank()) {
                Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).background(SPink.copy(alpha = 0.16f)).padding(8.dp)) {
                    Text("🎯 0-2 sn Kanca: ${s.hook}", color = SPink, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                }
            }
            Text(s.body, color = STxt, fontSize = 14.sp, lineHeight = 20.sp)
            if (s.cta.isNotBlank()) Text("💬 Kapanış: ${s.cta}", color = SGold, fontSize = 13.sp)
            if (s.loopTip.isNotBlank()) Text("🔁 Döngü (Loop): ${s.loopTip}", color = SCyan, fontSize = 11.sp)
            if (s.pinnedComment.isNotBlank()) Text("📍 Sabit Yorum: ${s.pinnedComment}", color = Color(0xFFB8B8FF), fontSize = 11.sp)
            if (s.seoTags.isNotBlank()) Text("🔎 SEO: ${s.seoTags}", color = SSub, fontSize = 11.sp)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                Button(onClick = onPrompter, colors = ButtonDefaults.buttonColors(containerColor = SCyan), modifier = Modifier.weight(1.2f), contentPadding = PaddingValues(5.dp)) {
                    Text("🎬 Prompter", color = Color.Black, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                }
                OutlinedButton(onClick = onAction, modifier = Modifier.weight(0.9f), contentPadding = PaddingValues(5.dp)) {
                    Text(if (isArchived) "🗑️" else "💾", color = if (isArchived) SPink else STxt, fontSize = 12.sp)
                }
                OutlinedButton(onClick = onCopyText, modifier = Modifier.weight(0.7f), contentPadding = PaddingValues(5.dp)) { Text("📋", color = STxt, fontSize = 12.sp) }
                OutlinedButton(onClick = onShare, modifier = Modifier.weight(0.7f), contentPadding = PaddingValues(5.dp)) { Text("📤", color = SCyan, fontSize = 12.sp) }
                if (s.aiPrompt.isNotBlank()) {
                    OutlinedButton(onClick = onCopyPrompt, modifier = Modifier.weight(0.8f), contentPadding = PaddingValues(5.dp)) { Text("🤖", color = SGold, fontSize = 12.sp) }
                }
            }
        }
    }
}

@Composable
fun TeleprompterOverlay(script: SavedScript, onClose: () -> Unit) {
    val scroll = rememberScrollState()
    val scope = rememberCoroutineScope()
    var playing by remember { mutableStateOf(false) }
    var fontSz by remember { mutableFloatStateOf(28f) }
    var speed by remember { mutableIntStateOf(2) }
    val sec = ProStorage.estimateSeconds("${script.hook} ${script.body} ${script.cta}")

    LaunchedEffect(playing, speed) {
        while (playing) {
            if (scroll.value < scroll.maxValue) scroll.scrollTo((scroll.value + speed).coerceAtMost(scroll.maxValue))
            else playing = false
            delay(30L)
        }
    }
    Column(Modifier.fillMaxSize().background(Color.Black).padding(16.dp)) {
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
            Text(String.format("Prompter (~%.1f sn)", sec), color = SCyan, fontWeight = FontWeight.Bold, fontSize = 16.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedButton(onClick = { fontSz = (fontSz - 3f).coerceAtLeast(18f) }, contentPadding = PaddingValues(6.dp)) { Text("A-", color = STxt) }
                OutlinedButton(onClick = { fontSz = (fontSz + 3f).coerceAtMost(48f) }, contentPadding = PaddingValues(6.dp)) { Text("A+", color = STxt) }
                Button(onClick = onClose, colors = ButtonDefaults.buttonColors(containerColor = SPink), contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)) { Text("Kapat", color = Color.White) }
            }
        }
        Spacer(Modifier.height(10.dp))
        Column(Modifier.weight(1f).verticalScroll(scroll)) {
            if (script.hook.isNotBlank()) { Text(script.hook, color = SCyan, fontSize = fontSz.sp, fontWeight = FontWeight.Bold, lineHeight = (fontSz * 1.4f).sp); Spacer(Modifier.height(16.dp)) }
            Text(script.body, color = Color.White, fontSize = fontSz.sp, lineHeight = (fontSz * 1.45f).sp)
            if (script.cta.isNotBlank()) { Spacer(Modifier.height(16.dp)); Text(script.cta, color = SGold, fontSize = fontSz.sp, fontWeight = FontWeight.SemiBold, lineHeight = (fontSz * 1.4f).sp) }
            Spacer(Modifier.height(220.dp))
        }
        Row(Modifier.fillMaxWidth().padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = { playing = !playing }, colors = ButtonDefaults.buttonColors(containerColor = if (playing) SPink else SCyan), modifier = Modifier.weight(1.3f)) {
                Text(if (playing) "⏸ Durdur" else "▶ Başlat", color = if (playing) Color.White else Color.Black, fontWeight = FontWeight.Bold)
            }
            OutlinedButton(onClick = { speed = when (speed) { 1 -> 2; 2 -> 4; else -> 1 } }, modifier = Modifier.weight(0.9f)) { Text(when (speed) { 1 -> "Yavaş"; 2 -> "Orta"; else -> "Hızlı" }, color = STxt, fontSize = 12.sp) }
            OutlinedButton(onClick = { playing = false; scope.launch { scroll.scrollTo(0) } }, modifier = Modifier.weight(0.8f)) { Text("↺", color = STxt, fontSize = 16.sp) }
        }
    }
}
// SON

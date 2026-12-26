package com.viralkoc.app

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

fun parseScriptsFromAi(raw: String): List<SavedScript> {
    val blocks = raw.split("===").map { it.trim() }.filter { it.length > 20 }
    val parsed = blocks.mapIndexedNotNull { idx, b ->
        fun pick(key: String): String {
            val rx = Regex("(?iu)$key\\s*:(.*?)(?=(?:BA[ŞS]LIK|E[ŞS]LE[ŞS]ME|EKRAN|Y[ÖO]NETMEN|KANCA|MET[İI]N|KAPANI[ŞS]|PROMPT)\\s*:|$)", RegexOption.DOT_MATCHES_ALL)
            return rx.find(b)?.groupValues?.getOrNull(1)?.replace("**", "")?.trim().orEmpty()
        }
        val title = pick("BA[ŞS]LIK").ifBlank { "Çekim Emri #${idx + 1}" }
        val match = pick("E[ŞS]LE[ŞS]ME")
        val screen = pick("EKRAN")
        val dir = pick("Y[ÖO]NETMEN")
        val hook = pick("KANCA")
        val body = pick("MET[İI]N")
        val cta = pick("KAPANI[ŞS]")
        val prompt = pick("PROMPT")
        if (hook.isNotBlank() || body.isNotBlank()) {
            SavedScript("${System.currentTimeMillis()}_$idx", title, hook, body.ifBlank { b }, cta, match, screen, dir, prompt)
        } else null
    }
    return parsed.ifEmpty { listOf(SavedScript(title = "Günün Çekim Emri", hook = "", body = raw.trim(), cta = "")) }
}

@Composable
fun ScriptStudioScreen(
    hasTiktok: Boolean, hasIg: Boolean, hasCompetitors: Boolean, trendCount: Int,
    isBusy: Boolean, generated: List<SavedScript>, archived: List<SavedScript>,
    onGenerate: (platform: String, region: String, topic: String) -> Unit,
    onArchive: (SavedScript) -> Unit, onDeleteArchive: (String) -> Unit,
    onOpenPrompter: (SavedScript) -> Unit, onToast: (String) -> Unit
) {
    val clip = LocalClipboardManager.current
    var plat by remember { mutableStateOf("TikTok + Reels") }
    var region by remember { mutableStateOf("Global + TR") }
    var topic by remember { mutableStateOf("") }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Çekim Emri Stüdyosu (v3)", fontSize = 21.sp, fontWeight = FontWeight.Bold, color = STxt)
        val status = buildList {
            if (hasTiktok) add("✓ TikTok")
            if (hasIg) add("✓ Instagram")
            if (hasCompetitors) add("✓ Rakip")
            if (trendCount > 0) add("✓ $trendCount trend")
        }.joinToString(" • ").ifEmpty { "İpucu: Önce Kokpit'ten TikTok veya Instagram hesabını tara." }
        Text(status, fontSize = 12.sp, color = if (hasTiktok || hasIg) SCyan else SSub)

        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(listOf("TikTok + Reels", "Sadece TikTok", "Sadece Reels")) { p ->
                Button(onClick = { plat = p }, colors = ButtonDefaults.buttonColors(containerColor = if (plat == p) SPink else SCard), shape = RoundedCornerShape(20.dp)) {
                    Text(p, color = Color.White, fontSize = 12.sp)
                }
            }
        }
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(listOf("Global + TR", "Sadece Global", "Sadece TR")) { r ->
                Button(onClick = { region = r }, colors = ButtonDefaults.buttonColors(containerColor = if (region == r) SCyan else SCard), shape = RoundedCornerShape(20.dp)) {
                    Text(r, color = if (region == r) Color.Black else Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
        OutlinedTextField(value = topic, onValueChange = { topic = it }, label = { Text("Özel konu (boş bırakırsan en tutan videona göre seçer)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        Button(
            onClick = { onGenerate(plat, region, topic) }, enabled = !isBusy,
            colors = ButtonDefaults.buttonColors(containerColor = SPink),
            modifier = Modifier.fillMaxWidth().height(52.dp), shape = RoundedCornerShape(14.dp)
        ) { Text(if (isBusy) "Global & TR taranıyor..." else "⚡ Bunu Çek, Bunu Yap Üret", color = Color.White, fontWeight = FontWeight.Bold) }

        generated.forEach { s ->
            ScriptCard(s, false, { onOpenPrompter(s) }, { onArchive(s) },
                onCopyText = { clip.setText(AnnotatedString("${s.hook}\n\n${s.body}\n\n${s.cta}".trim())); onToast("Metin kopyalandı!") },
                onCopyPrompt = { clip.setText(AnnotatedString(s.aiPrompt)); onToast("AI Video Promptu kopyalandı!") }
            )
        }
        if (archived.isNotEmpty()) {
            HorizontalDivider(color = Color(0xFF2B2B3B))
            Text("Çekim Arşivi (${archived.size})", fontSize = 17.sp, fontWeight = FontWeight.Bold, color = SCyan)
            archived.forEach { s ->
                ScriptCard(s, true, { onOpenPrompter(s) }, { onDeleteArchive(s.id) },
                    onCopyText = { clip.setText(AnnotatedString("${s.hook}\n\n${s.body}\n\n${s.cta}".trim())); onToast("Metin kopyalandı!") },
                    onCopyPrompt = { clip.setText(AnnotatedString(s.aiPrompt)); onToast("AI Video Promptu kopyalandı!") }
                )
            }
        }
    }
}

@Composable
private fun ScriptCard(
    s: SavedScript, isArchived: Boolean, onPrompter: () -> Unit,
    onAction: () -> Unit, onCopyText: () -> Unit, onCopyPrompt: () -> Unit
) {
    val sec = ProStorage.estimateSeconds("${s.hook} ${s.body} ${s.cta}")
    Card(colors = CardDefaults.cardColors(containerColor = SCard), shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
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
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Button(onClick = onPrompter, colors = ButtonDefaults.buttonColors(containerColor = SCyan), modifier = Modifier.weight(1.2f), contentPadding = PaddingValues(6.dp)) {
                    Text("🎬 Prompter", color = Color.Black, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                }
                OutlinedButton(onClick = onAction, modifier = Modifier.weight(1f), contentPadding = PaddingValues(6.dp)) {
                    Text(if (isArchived) "🗑️ Sil" else "💾 Arşiv", color = if (isArchived) SPink else STxt, fontSize = 11.sp)
                }
                OutlinedButton(onClick = onCopyText, modifier = Modifier.weight(0.7f), contentPadding = PaddingValues(6.dp)) { Text("📋", color = STxt, fontSize = 12.sp) }
                if (s.aiPrompt.isNotBlank()) {
                    OutlinedButton(onClick = onCopyPrompt, modifier = Modifier.weight(0.9f), contentPadding = PaddingValues(6.dp)) { Text("🤖 AI", color = SGold, fontSize = 11.sp) }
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
            if (script.hook.isNotBlank()) {
                Text(script.hook, color = SCyan, fontSize = fontSz.sp, fontWeight = FontWeight.Bold, lineHeight = (fontSz * 1.4f).sp)
                Spacer(Modifier.height(18.dp))
            }
            Text(script.body, color = Color.White, fontSize = fontSz.sp, lineHeight = (fontSz * 1.45f).sp)
            if (script.cta.isNotBlank()) {
                Spacer(Modifier.height(18.dp))
                Text(script.cta, color = SGold, fontSize = fontSz.sp, fontWeight = FontWeight.SemiBold, lineHeight = (fontSz * 1.4f).sp)
            }
            Spacer(Modifier.height(220.dp))
        }
        Row(Modifier.fillMaxWidth().padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = { playing = !playing }, colors = ButtonDefaults.buttonColors(containerColor = if (playing) SPink else SCyan), modifier = Modifier.weight(1.3f)) {
                Text(if (playing) "⏸ Durdur" else "▶ Akışı Başlat", color = if (playing) Color.White else Color.Black, fontWeight = FontWeight.Bold)
            }
            OutlinedButton(onClick = { speed = when (speed) { 1 -> 2; 2 -> 4; else -> 1 } }, modifier = Modifier.weight(0.9f)) {
                Text(when (speed) { 1 -> "Yavaş"; 2 -> "Orta"; else -> "Hızlı" }, color = STxt, fontSize = 12.sp)
            }
            OutlinedButton(onClick = { playing = false; scope.launch { scroll.scrollTo(0) } }, modifier = Modifier.weight(0.8f)) { Text("↺", color = STxt, fontSize = 16.sp) }
        }
    }
}
// SON

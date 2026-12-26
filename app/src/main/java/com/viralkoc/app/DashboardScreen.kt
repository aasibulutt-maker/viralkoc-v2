package com.viralkoc.app

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*

private val DCard = Color(0xFF1A1A24)
private val DPink = Color(0xFFFF2E63)
private val DCyan = Color(0xFF08D9D6)
private val DGold = Color(0xFFFFC93C)
private val DTxt = Color(0xFFF4F4F8)
private val DSub = Color(0xFFA0A4B8)

@Composable
fun DashboardScreen(
    tiktokUser: String, onTiktokUserChange: (String) -> Unit,
    igUser: String, onIgUserChange: (String) -> Unit,
    ttHistory: List<AccountSnapshot>, igHistory: List<AccountSnapshot>,
    competitors: List<AccountSnapshot>, aiReport: String, videoDoctorReport: String,
    isAiBusy: Boolean, isDoctorBusy: Boolean,
    onScanProfile: (String, String) -> Unit, onScanStudio: () -> Unit,
    onScanCompetitor: (String, String) -> Unit, onRemoveCompetitor: (String, String) -> Unit,
    onRunAiAudit: () -> Unit, onPickVideoForDoctor: () -> Unit
) {
    var activePlat by remember { mutableStateOf("TikTok") }
    var filter by remember { mutableStateOf("TÜMÜ") }
    var compInput by remember { mutableStateOf("") }
    val isIg = activePlat == "Instagram"
    val history = if (isIg) igHistory else ttHistory
    val latest = history.lastOrNull()
    val prev = if (history.size >= 2) history[history.size - 2] else null

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Çift Platform Kokpiti (v3)", fontSize = 21.sp, fontWeight = FontWeight.Bold, color = DTxt)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("TikTok", "Instagram").forEach { p ->
                val sel = activePlat == p
                Button(
                    onClick = { activePlat = p },
                    colors = ButtonDefaults.buttonColors(containerColor = if (sel) (if (p == "Instagram") DGold else DPink) else DCard),
                    modifier = Modifier.weight(1f), shape = RoundedCornerShape(10.dp)
                ) { Text(if (p == "Instagram") "📸 Instagram" else "🎵 TikTok", color = if (sel && p == "Instagram") Color.Black else Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp) }
            }
        }

        Card(colors = CardDefaults.cardColors(containerColor = DCard), shape = RoundedCornerShape(14.dp)) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = if (isIg) igUser else tiktokUser,
                    onValueChange = { if (isIg) onIgUserChange(it) else onTiktokUserChange(it) },
                    label = { Text(if (isIg) "Instagram kullanıcı adın" else "TikTok @kullanıcıadın") },
                    singleLine = true, modifier = Modifier.fillMaxWidth()
                )
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { onScanProfile(if (isIg) igUser else tiktokUser, activePlat) },
                        colors = ButtonDefaults.buttonColors(containerColor = DPink),
                        modifier = Modifier.weight(1f), shape = RoundedCornerShape(10.dp)
                    ) { Text(if (isIg) "📸 Reels Tara" else "📡 Profili Tara", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold) }
                    if (!isIg) {
                        OutlinedButton(onClick = onScanStudio, modifier = Modifier.weight(1f), shape = RoundedCornerShape(10.dp)) {
                            Text("🎛️ Studio Tara", color = DCyan, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF1F182B)), shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("🩺 Yayın Öncesi Video Doktoru", color = DGold, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                Text("Paylaşmadan önce 8–15 sn taslak videonu seç; ilk 2 sn kancası, tempo ve viralite puanını çıkarsın.", color = DSub, fontSize = 12.sp)
                Button(
                    onClick = onPickVideoForDoctor, enabled = !isDoctorBusy,
                    colors = ButtonDefaults.buttonColors(containerColor = DGold),
                    modifier = Modifier.fillMaxWidth().height(44.dp), shape = RoundedCornerShape(10.dp)
                ) { Text(if (isDoctorBusy) "Video izlenip inceleniyor..." else "🎥 Taslak Video Seç ve Puanla", color = Color.Black, fontWeight = FontWeight.Bold, fontSize = 13.sp) }
                if (videoDoctorReport.isNotEmpty()) Text(videoDoctorReport, color = DTxt, fontSize = 12.sp, lineHeight = 18.sp)
            }
        }

        if (latest == null) {
            Card(colors = CardDefaults.cardColors(containerColor = DCard), shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                Text("$activePlat için henüz tarama yok. Yukarıdan kullanıcı adını yazıp tarat.", color = DSub, fontSize = 13.sp, modifier = Modifier.padding(16.dp))
            }
        } else {
            val deltaFl = if (prev != null) latest.followers - prev.followers else 0L
            val deltaStr = when { deltaFl > 0 -> "+${ProStorage.formatCount(deltaFl)}"; deltaFl < 0 -> ProStorage.formatCount(deltaFl); else -> "${latest.sampleComments.size} yorum" }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                KpiBox("Takipçi", ProStorage.formatCount(latest.followers), deltaStr, DCyan, Modifier.weight(1f))
                KpiBox("Ort. İzlenme", ProStorage.formatCount(latest.avgViews), "${latest.videos.size} video", DPink, Modifier.weight(1f))
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                KpiBox("Etkileşim", String.format("%.1f%%", latest.engagementRate), activePlat, DGold, Modifier.weight(1f))
                KpiBox("Beğeni", ProStorage.formatCount(latest.totalLikes), "@${latest.username}", DTxt, Modifier.weight(1f))
            }
            if (latest.videos.isNotEmpty()) {
                val chartVids = latest.videos.take(8)
                val maxV = maxOf(chartVids.maxOf { it.views }, 1L)
                Card(colors = CardDefaults.cardColors(containerColor = DCard), shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(12.dp)) {
                        Text("Son ${chartVids.size} $activePlat Video Grafiği", color = DTxt, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                        Spacer(Modifier.height(10.dp))
                        Row(Modifier.fillMaxWidth().height(92.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.Bottom) {
                            chartVids.forEachIndexed { idx, v ->
                                val hFrac = (v.views.toFloat() / maxV.toFloat()).coerceIn(0.12f, 1f)
                                Column(Modifier.weight(1f).fillMaxHeight(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Bottom) {
                                    Text(ProStorage.formatCount(v.views), color = DSub, fontSize = 9.sp, maxLines = 1)
                                    Box(Modifier.fillMaxWidth().fillMaxHeight(hFrac * 0.76f).clip(RoundedCornerShape(topStart = 5.dp, topEnd = 5.dp)).background(tagColor(v.tag)))
                                    Text("#${idx + 1}", color = DSub, fontSize = 9.sp)
                                }
                            }
                        }
                    }
                }
            }
            Button(
                onClick = onRunAiAudit, enabled = !isAiBusy,
                colors = ButtonDefaults.buttonColors(containerColor = DCyan),
                modifier = Modifier.fillMaxWidth().height(48.dp), shape = RoundedCornerShape(12.dp)
            ) { Text(if (isAiBusy) "Global & TR analiz yapılıyor..." else "🧠 Hesapları Denetle + Global Kıyasla", color = Color.Black, fontWeight = FontWeight.Bold) }
            if (aiReport.isNotEmpty()) {
                Card(colors = CardDefaults.cardColors(containerColor = DCard), shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(14.dp)) {
                        Text("Çift Platform Algoritma Raporu", color = DCyan, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                        Spacer(Modifier.height(6.dp))
                        Text(aiReport, color = DTxt, fontSize = 13.sp, lineHeight = 19.sp)
                    }
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("TÜMÜ", "VİRAL", "DÜŞÜK").forEach { f ->
                    Button(
                        onClick = { filter = f },
                        colors = ButtonDefaults.buttonColors(containerColor = if (filter == f) DPink else DCard),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                        modifier = Modifier.height(34.dp), shape = RoundedCornerShape(16.dp)
                    ) { Text(f, color = Color.White, fontSize = 11.sp) }
                }
            }
            val shown = when (filter) {
                "VİRAL" -> latest.videos.filter { it.tag == "VİRAL" || it.tag == "İYİ" }
                "DÜŞÜK" -> latest.videos.filter { it.tag == "DÜŞÜK" }
                else -> latest.videos
            }
            shown.take(12).forEach { v ->
                Card(colors = CardDefaults.cardColors(containerColor = DCard), shape = RoundedCornerShape(10.dp), modifier = Modifier.fillMaxWidth()) {
                    Row(Modifier.padding(10.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                        Column(Modifier.weight(1f).padding(end = 8.dp)) {
                            Text(v.title, color = DTxt, fontSize = 13.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            Text("${ProStorage.formatCount(v.views)} izlenme • Puan: ${v.score}/100", color = DSub, fontSize = 11.sp)
                        }
                        Box(Modifier.clip(RoundedCornerShape(6.dp)).background(tagColor(v.tag).copy(alpha = 0.2f)).padding(horizontal = 8.dp, vertical = 4.dp)) {
                            Text(v.tag, color = tagColor(v.tag), fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        HorizontalDivider(color = Color(0xFF2B2B3B))
        Text("Rakip & Benzer Hesap Radarı", fontSize = 17.sp, fontWeight = FontWeight.Bold, color = DTxt)
        OutlinedTextField(value = compInput, onValueChange = { compInput = it }, label = { Text("@rakip_hesap") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = { if (compInput.isNotBlank()) { onScanCompetitor(compInput, "TikTok"); compInput = "" } },
                colors = ButtonDefaults.buttonColors(containerColor = DPink), modifier = Modifier.weight(1f), shape = RoundedCornerShape(10.dp)
            ) { Text("🎵 TikTok Rakip Tara", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold) }
            OutlinedButton(
                onClick = { if (compInput.isNotBlank()) { onScanCompetitor(compInput, "Instagram"); compInput = "" } },
                modifier = Modifier.weight(1f), shape = RoundedCornerShape(10.dp)
            ) { Text("📸 IG Rakip Tara", color = DGold, fontSize = 12.sp, fontWeight = FontWeight.Bold) }
        }
        competitors.forEach { c ->
            val top = c.videos.maxByOrNull { it.views }
            Card(colors = CardDefaults.cardColors(containerColor = DCard), shape = RoundedCornerShape(10.dp), modifier = Modifier.fillMaxWidth()) {
                Row(Modifier.padding(12.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("[${c.platform}] @${c.username} • ${ProStorage.formatCount(c.followers)}", color = DCyan, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        Text("Ort: ${ProStorage.formatCount(c.avgViews)} • En iyi: ${top?.title?.take(45) ?: "-"}", color = DSub, fontSize = 11.sp, maxLines = 2)
                    }
                    TextButton(onClick = { onRemoveCompetitor(c.username, c.platform) }) { Text("Sil", color = DPink, fontSize = 12.sp) }
                }
            }
        }
    }
}

@Composable
private fun KpiBox(title: String, value: String, sub: String, color: Color, modifier: Modifier) {
    Card(colors = CardDefaults.cardColors(containerColor = DCard), shape = RoundedCornerShape(12.dp), modifier = modifier) {
        Column(Modifier.padding(12.dp)) {
            Text(title, color = DSub, fontSize = 11.sp)
            Text(value, color = color, fontSize = 20.sp, fontWeight = FontWeight.Bold)
            Text(sub, color = DSub, fontSize = 11.sp, maxLines = 1)
        }
    }
}

private fun tagColor(tag: String): Color = when (tag) {
    "VİRAL" -> DPink
    "İYİ" -> DCyan
    "DÜŞÜK" -> Color(0xFFFF6B6B)
    else -> DGold
}
// SON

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
    username: String,
    onUsernameChange: (String) -> Unit,
    history: List<AccountSnapshot>,
    competitors: List<AccountSnapshot>,
    aiReport: String,
    isAiBusy: Boolean,
    onScanProfile: (String) -> Unit,
    onScanStudio: () -> Unit,
    onScanCompetitor: (String) -> Unit,
    onRemoveCompetitor: (String) -> Unit,
    onRunAiAudit: () -> Unit
) {
    val latest = history.lastOrNull()
    val prev = if (history.size >= 2) history[history.size - 2] else null
    var filter by remember { mutableStateOf("TÜMÜ") }
    var compInput by remember { mutableStateOf("") }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Hesap Kokpiti (PRO)", fontSize = 21.sp, fontWeight = FontWeight.Bold, color = DTxt)
        Card(colors = CardDefaults.cardColors(containerColor = DCard), shape = RoundedCornerShape(14.dp)) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = username, onValueChange = onUsernameChange,
                    label = { Text("TikTok @kullanıcıadın") },
                    singleLine = true, modifier = Modifier.fillMaxWidth()
                )
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { onScanProfile(username) },
                        colors = ButtonDefaults.buttonColors(containerColor = DPink),
                        modifier = Modifier.weight(1f), shape = RoundedCornerShape(10.dp)
                    ) { Text("📡 Profili Tara", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold) }
                    OutlinedButton(
                        onClick = onScanStudio,
                        modifier = Modifier.weight(1f), shape = RoundedCornerShape(10.dp)
                    ) { Text("🎛️ Studio Tara", color = DCyan, fontSize = 12.sp, fontWeight = FontWeight.Bold) }
                }
            }
        }

        if (latest == null) {
            Card(colors = CardDefaults.cardColors(containerColor = DCard), shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                Text("Henüz tarama yok. Yukarıya @kullanıcıadını yazıp 'Profili Tara' veya 'Studio Tara' butonuna bas.", color = DSub, fontSize = 13.sp, modifier = Modifier.padding(16.dp))
            }
        } else {
            val deltaFl = if (prev != null) latest.followers - prev.followers else 0L
            val deltaStr = when { deltaFl > 0 -> "+${ProStorage.formatCount(deltaFl)}"; deltaFl < 0 -> "${ProStorage.formatCount(deltaFl)}"; else -> "Takipte" }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                KpiBox("Takipçi", ProStorage.formatCount(latest.followers), deltaStr, DCyan, Modifier.weight(1f))
                KpiBox("Ort. İzlenme", ProStorage.formatCount(latest.avgViews), "${latest.videos.size} video", DPink, Modifier.weight(1f))
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                KpiBox("Etkileşim", String.format("%.1f%%", latest.engagementRate), "İzlenme/Takipçi", DGold, Modifier.weight(1f))
                KpiBox("Toplam Beğeni", ProStorage.formatCount(latest.totalLikes), "@${latest.username}", DTxt, Modifier.weight(1f))
            }

            if (latest.videos.isNotEmpty()) {
                val chartVids = latest.videos.take(8)
                val maxV = maxOf(chartVids.maxOf { it.views }, 1L)
                Card(colors = CardDefaults.cardColors(containerColor = DCard), shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(12.dp)) {
                        Text("Son ${chartVids.size} Video İzlenme Grafiği", color = DTxt, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                        Spacer(Modifier.height(10.dp))
                        Row(Modifier.fillMaxWidth().height(95.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.Bottom) {
                            chartVids.forEachIndexed { idx, v ->
                                val hFrac = (v.views.toFloat() / maxV.toFloat()).coerceIn(0.12f, 1f)
                                Column(Modifier.weight(1f).fillMaxHeight(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Bottom) {
                                    Text(ProStorage.formatCount(v.views), color = DSub, fontSize = 9.sp, maxLines = 1)
                                    Box(Modifier.fillMaxWidth().fillMaxHeight(hFrac * 0.78f).clip(RoundedCornerShape(topStart = 5.dp, topEnd = 5.dp)).background(tagColor(v.tag)))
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
            ) { Text(if (isAiBusy) "Yapay zeka inceliyor..." else "🧠 Hesabımı Yapay Zekayla Denetle", color = Color.Black, fontWeight = FontWeight.Bold) }

            if (aiReport.isNotEmpty()) {
                Card(colors = CardDefaults.cardColors(containerColor = DCard), shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(14.dp)) {
                        Text("Algoritma Teşhis Raporu", color = DCyan, fontWeight = FontWeight.Bold, fontSize = 14.sp)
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
            shown.take(15).forEach { v ->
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
        Text("Rakip & Niş Radarı", fontSize = 17.sp, fontWeight = FontWeight.Bold, color = DTxt)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(value = compInput, onValueChange = { compInput = it }, label = { Text("@rakip_hesap") }, singleLine = true, modifier = Modifier.weight(1f))
            Button(
                onClick = { if (compInput.isNotBlank()) { onScanCompetitor(compInput); compInput = "" } },
                colors = ButtonDefaults.buttonColors(containerColor = DPink), shape = RoundedCornerShape(10.dp)
            ) { Text("Tara", color = Color.White, fontWeight = FontWeight.Bold) }
        }
        competitors.forEach { c ->
            val top = c.videos.maxByOrNull { it.views }
            Card(colors = CardDefaults.cardColors(containerColor = DCard), shape = RoundedCornerShape(10.dp), modifier = Modifier.fillMaxWidth()) {
                Row(Modifier.padding(12.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("@${c.username} • ${ProStorage.formatCount(c.followers)} takipçi", color = DCyan, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        Text("Ort: ${ProStorage.formatCount(c.avgViews)} • En iyi: ${top?.title?.take(45) ?: "-"}", color = DSub, fontSize = 11.sp, maxLines = 2)
                    }
                    TextButton(onClick = { onRemoveCompetitor(c.username) }) { Text("Sil", color = DPink, fontSize = 12.sp) }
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

package com.viralkoc.app

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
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
    competitors: List<AccountSnapshot>, globalVirals: List<GlobalViralItem>,
    aiReport: String, videoDoctorReport: String,
    isAiBusy: Boolean, isDoctorBusy: Boolean,
    onScanProfile: (String, String) -> Unit, onScanStudio: () -> Unit,
    onScanCompetitor: (String, String) -> Unit, onRemoveCompetitor: (String, String) -> Unit,
    onScanGlobal: (String) -> Unit, onCloneLink: (String) -> Unit,
    onClearGlobal: () -> Unit, onRunAiAudit: () -> Unit, onPickVideoForDoctor: () -> Unit
) {
    var activePlat by remember { mutableStateOf("TikTok") }
    var filter by remember { mutableStateOf("TÜMÜ") }
    var compInput by remember { mutableStateOf("") }
    var linkInput by remember { mutableStateOf("") }
    var globalQuery by remember { mutableStateOf("") }
    val isIg = activePlat == "Instagram"
    val history = if (isIg) igHistory else ttHistory
    val latest = history.lastOrNull()

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Komuta Merkezi (v4 Master)", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = DTxt)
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
                    ) { Text(if (isIg) "📸 Reels Röntgen" else "📡 Profil Röntgen", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold) }
                    if (!isIg) {
                        OutlinedButton(onClick = onScanStudio, modifier = Modifier.weight(1f), shape = RoundedCornerShape(10.dp)) {
                            Text("🎛️ Studio Tara", color = DCyan, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        if (latest != null) {
            Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF161826)), shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    HealthGauge(latest.healthScore)
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text("@${latest.username} ($activePlat)", color = DCyan, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                        Text("Takipçi: ${ProStorage.formatCount(latest.followers)} • Ort: ${ProStorage.formatCount(latest.avgViews)}", color = DTxt, fontSize = 12.sp)
                        Text("Paylaşım: " + String.format("%.2f", latest.shareRate) + "% • Kaydetme: " + String.format("%.2f", latest.saveRate) + "%", color = DGold, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                        Text("${latest.videos.size} video • ${latest.sampleComments.size} yorum yakalandı", color = DSub, fontSize = 11.sp)
                    }
                }
            }
            Button(
                onClick = onRunAiAudit, enabled = !isAiBusy,
                colors = ButtonDefaults.buttonColors(containerColor = DCyan),
                modifier = Modifier.fillMaxWidth().height(48.dp), shape = RoundedCornerShape(12.dp)
            ) { Text(if (isAiBusy) "Röntgen & Neden Tuttu analizi yapılıyor..." else "🧠 Derin Röntgen: Neden Tuttu / Neden Düştü?", color = Color.Black, fontWeight = FontWeight.Bold, fontSize = 13.sp) }

            if (aiReport.isNotEmpty()) {
                Card(colors = CardDefaults.cardColors(containerColor = DCard), shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(14.dp)) {
                        Text("Derin Algoritma Teşhis Raporu", color = DCyan, fontWeight = FontWeight.Bold, fontSize = 14.sp)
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
                        modifier = Modifier.height(32.dp), shape = RoundedCornerShape(16.dp)
                    ) { Text(f, color = Color.White, fontSize = 11.sp) }
                }
            }
            val shown = when (filter) {
                "VİRAL" -> latest.videos.filter { it.tag == "VİRAL" || it.tag == "İYİ" }
                "DÜŞÜK" -> latest.videos.filter { it.tag == "DÜŞÜK" }
                else -> latest.videos
            }
            shown.take(10).forEach { v ->
                Card(colors = CardDefaults.cardColors(containerColor = DCard), shape = RoundedCornerShape(10.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                            Text(v.title, color = DTxt, fontSize = 13.sp, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f).padding(end = 6.dp))
                            Box(Modifier.clip(RoundedCornerShape(6.dp)).background(tagColor(v.tag).copy(alpha = 0.2f)).padding(horizontal = 7.dp, vertical = 3.dp)) {
                                Text("${v.tag} ${v.score}", color = tagColor(v.tag), fontSize = 10.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                        Text("👁️ ${ProStorage.formatCount(v.views)}  ❤️ ${ProStorage.formatCount(v.likes)}  💬 ${ProStorage.formatCount(v.comments)}  ↗️ ${ProStorage.formatCount(v.shares)}  🔖 ${ProStorage.formatCount(v.saves)}", color = DSub, fontSize = 11.sp)
                    }
                }
            }
        } else {
            Card(colors = CardDefaults.cardColors(containerColor = DCard), shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                Text("$activePlat için henüz röntgen yok. Yukarıdan kullanıcı adını yazıp tarat.", color = DSub, fontSize = 13.sp, modifier = Modifier.padding(14.dp))
            }
        }

        Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF142129)), shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                    Text("🌍 Global Viral Avcısı (${globalVirals.size} video)", color = DCyan, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    if (globalVirals.isNotEmpty()) TextButton(onClick = onClearGlobal) { Text("Temizle", color = DPink, fontSize = 11.sp) }
                }
                OutlinedTextField(value = globalQuery, onValueChange = { globalQuery = it }, label = { Text("İngilizce/Global arama (boşsa nişinden arar)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Button(onClick = { onScanGlobal(globalQuery) }, colors = ButtonDefaults.buttonColors(containerColor = DCyan), modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(10.dp)) {
                    Text("🌍 Dünyadan Benzer Viral Video Topla", color = Color.Black, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                }
                OutlinedTextField(value = linkInput, onValueChange = { linkInput = it }, label = { Text("🔗 Tek Linkle Klonla (TikTok / Reels linki)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedButton(
                    onClick = { if (linkInput.isNotBlank()) { onCloneLink(linkInput); linkInput = "" } },
                    modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(10.dp)
                ) { Text("🔗 Linki Sök ve Havuza Ekle", color = DGold, fontWeight = FontWeight.Bold, fontSize = 12.sp) }
            }
        }

        Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF1F182B)), shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("🩺 Yayın Öncesi Video Doktoru (MP4)", color = DGold, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                Button(
                    onClick = onPickVideoForDoctor, enabled = !isDoctorBusy,
                    colors = ButtonDefaults.buttonColors(containerColor = DGold),
                    modifier = Modifier.fillMaxWidth().height(44.dp), shape = RoundedCornerShape(10.dp)
                ) { Text(if (isDoctorBusy) "Video izlenip inceleniyor..." else "🎥 Taslak Video Seç ve Puanla", color = Color.Black, fontWeight = FontWeight.Bold, fontSize = 13.sp) }
                if (videoDoctorReport.isNotEmpty()) Text(videoDoctorReport, color = DTxt, fontSize = 12.sp, lineHeight = 18.sp)
            }
        }

        HorizontalDivider(color = Color(0xFF2B2B3B))
        Text("Rakip Radarı", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = DTxt)
        OutlinedTextField(value = compInput, onValueChange = { compInput = it }, label = { Text("@rakip_hesap") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = { if (compInput.isNotBlank()) { onScanCompetitor(compInput, "TikTok"); compInput = "" } }, colors = ButtonDefaults.buttonColors(containerColor = DPink), modifier = Modifier.weight(1f)) { Text("🎵 TikTok Rakip", color = Color.White, fontSize = 12.sp) }
            OutlinedButton(onClick = { if (compInput.isNotBlank()) { onScanCompetitor(compInput, "Instagram"); compInput = "" } }, modifier = Modifier.weight(1f)) { Text("📸 IG Rakip", color = DGold, fontSize = 12.sp) }
        }
        competitors.forEach { c ->
            Card(colors = CardDefaults.cardColors(containerColor = DCard), shape = RoundedCornerShape(10.dp), modifier = Modifier.fillMaxWidth()) {
                Row(Modifier.padding(10.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("[${c.platform}] @${c.username} • ${ProStorage.formatCount(c.followers)}", color = DCyan, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        Text("Ort: ${ProStorage.formatCount(c.avgViews)} • Sağlık: ${c.healthScore}/100", color = DSub, fontSize = 11.sp)
                    }
                    TextButton(onClick = { onRemoveCompetitor(c.username, c.platform) }) { Text("Sil", color = DPink, fontSize = 12.sp) }
                }
            }
        }
    }
}

@Composable
private fun HealthGauge(score: Int) {
    val col = when { score >= 75 -> DCyan; score >= 50 -> DGold; else -> DPink }
    Box(Modifier.size(66.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            drawArc(Color(0xFF2B2B3B), -90f, 360f, false, style = Stroke(width = 7.dp.toPx(), cap = StrokeCap.Round))
            drawArc(col, -90f, (score.coerceIn(0, 100) / 100f) * 360f, false, style = Stroke(width = 7.dp.toPx(), cap = StrokeCap.Round))
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text("$score", color = col, fontWeight = FontWeight.Bold, fontSize = 17.sp)
            Text("PUAN", color = DSub, fontSize = 8.sp)
        }
    }
}

private fun tagColor(tag: String): Color = when (tag) {
    "VİRAL" -> DPink; "İYİ" -> DCyan; "DÜŞÜK" -> Color(0xFFFF6B6B); else -> DGold
}
// SON

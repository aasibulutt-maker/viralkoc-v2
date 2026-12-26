package com.viralkoc.app

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.*
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.*
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.*
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.*
import androidx.compose.ui.unit.*
import kotlinx.coroutines.launch

private val Bg = Color(0xFF0E0E12)
private val CardBg = Color(0xFF1A1A24)
private val Pink = Color(0xFFFF2E63)
private val Cyan = Color(0xFF08D9D6)
private val Txt = Color(0xFFF4F4F8)
private val Sub = Color(0xFFA0A4B8)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme(darkColorScheme(primary = Pink, secondary = Cyan, background = Bg, surface = CardBg, onBackground = Txt, onSurface = Txt)) {
                ViralKocApp()
            }
        }
    }
}

@Composable
fun ViralKocApp() {
    val ctx = LocalContext.current
    val clip = LocalClipboardManager.current
    val scope = rememberCoroutineScope()
    val prefs = remember { ctx.getSharedPreferences("viralkoc_prefs", Context.MODE_PRIVATE) }
    fun msg(s: String) = Toast.makeText(ctx, s, Toast.LENGTH_LONG).show()

    var tab by remember { mutableIntStateOf(0) }
    var apiKey by remember { mutableStateOf(prefs.getString("api_key", "") ?: "") }
    var model by remember { mutableStateOf(prefs.getString("model_name", "gemini-2.5-flash") ?: "gemini-2.5-flash") }
    var niche by remember { mutableStateOf(prefs.getString("niche", "") ?: "") }
    var tone by remember { mutableStateOf(prefs.getString("tone", "Samimi, merak uyandırıcı, net") ?: "") }
    var profile by remember { mutableStateOf(prefs.getString("account_profile", "") ?: "") }
    var script by remember { mutableStateOf(prefs.getString("last_script", "") ?: "") }
    var trList by remember { mutableStateOf<List<String>>(emptyList()) }
    var glbList by remember { mutableStateOf<List<String>>(emptyList()) }
    var selTrends by remember { mutableStateOf<Set<String>>(emptySet()) }
    var busy by remember { mutableStateOf(false) }
    var plat by remember { mutableStateOf("TikTok + Reels") }
    var topic by remember { mutableStateOf("") }
    var reader by remember { mutableStateOf(false) }
    var fontSz by remember { mutableFloatStateOf(26f) }
    var imgUri by remember { mutableStateOf<Uri?>(null) }
    var preview by remember { mutableStateOf<Bitmap?>(null) }
    var showKey by remember { mutableStateOf(false) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) { imgUri = uri; scope.launch { preview = ApiClient.loadPreviewBitmap(ctx, uri) } }
    }

    if (reader) {
        Column(Modifier.fillMaxSize().background(Color.Black).padding(16.dp)) {
            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                Text("Okuma Modu", color = Cyan, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { fontSz = (fontSz - 3f).coerceAtLeast(16f) }) { Text("A-", color = Txt) }
                    OutlinedButton(onClick = { fontSz = (fontSz + 3f).coerceAtMost(44f) }) { Text("A+", color = Txt) }
                    Button(onClick = { reader = false }, colors = ButtonDefaults.buttonColors(containerColor = Pink)) { Text("Kapat", color = Color.White) }
                }
            }
            Spacer(Modifier.height(14.dp))
            Box(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
                Text(script.ifEmpty { "Henüz metin yok." }, color = Color.White, fontSize = fontSz.sp, lineHeight = (fontSz * 1.45f).sp)
            }
        }
        return
    }

    Scaffold(
        containerColor = Bg,
        bottomBar = {
            NavigationBar(containerColor = CardBg) {
                listOf("🎬 Bugün", "📊 Analiz", "🌍 Trendler", "⚙️ Ayarlar").forEachIndexed { i, t ->
                    NavigationBarItem(
                        selected = tab == i, onClick = { tab = i },
                        icon = { Text(t.substringBefore(" "), fontSize = 18.sp) },
                        label = { Text(t.substringAfter(" "), fontSize = 11.sp) }
                    )
                }
            }
        }
    ) { pad ->
        Column(Modifier.fillMaxSize().padding(pad).padding(14.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            when (tab) {
                0 -> {
                    Text("ViralKoç — Video Motoru", fontSize = 21.sp, fontWeight = FontWeight.Bold, color = Txt)
                    Text(if (profile.isNotEmpty()) "Hesap hafızan aktif." else "Önce Analiz sekmesinden istatistik okutabilirsin.", fontSize = 13.sp, color = if (profile.isNotEmpty()) Cyan else Sub)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(listOf("TikTok + Reels", "Sadece TikTok", "Sadece Reels")) { p ->
                            Button(onClick = { plat = p }, colors = ButtonDefaults.buttonColors(containerColor = if (plat == p) Pink else CardBg), shape = RoundedCornerShape(20.dp)) {
                                Text(p, color = Color.White, fontSize = 12.sp)
                            }
                        }
                    }
                    OutlinedTextField(value = topic, onValueChange = { topic = it }, label = { Text("Özel konu (isteğe bağlı)") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                    Button(
                        onClick = {
                            if (apiKey.isBlank()) { msg("Önce Ayarlar'dan API anahtarını gir."); tab = 3; return@Button }
                            scope.launch {
                                busy = true
                                if (trList.isEmpty() && glbList.isEmpty()) { trList = ApiClient.fetchTrends("TR"); glbList = ApiClient.fetchTrends("US") }
                                val tr = if (selTrends.isNotEmpty()) selTrends.joinToString(", ") else (trList.take(6) + glbList.take(4)).joinToString(", ")
                                val p = "Sen TikTok ve Instagram Reels algoritma koçusun. Platform: $plat. Alan: $niche. Tarz: $tone. Hesap: $profile. Trendler: $tr. Özel Konu: $topic. Bugün çekebileceğim 3 FARKLI 10-15 sn video önerisi ve 30-45 kelimelik okuma metni yaz. Klişe giriş yapma, ilk 2 sn kancasıyla başla. Format: 1) VİDEO FİKRİ 2) İLK 2 SN KANCA 3) 10-15 SN OKUMA METNİ 4) YORUM/KAYDETME KAPANIŞI."
                                ApiClient.callGemini(apiKey, model, p).onSuccess {
                                    script = it; prefs.edit().putString("last_script", it).apply()
                                }.onFailure { msg(it.message ?: "Hata") }
                                busy = false
                            }
                        },
                        enabled = !busy, colors = ButtonDefaults.buttonColors(containerColor = Pink),
                        modifier = Modifier.fillMaxWidth().height(52.dp), shape = RoundedCornerShape(14.dp)
                    ) { Text(if (busy) "Hazırlanıyor..." else "⚡ Bugünün 10-15 sn Metnini Üret", color = Color.White, fontWeight = FontWeight.Bold) }
                    if (script.isNotEmpty()) {
                        Card(colors = CardDefaults.cardColors(containerColor = CardBg), shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(14.dp)) {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(onClick = { reader = true }, colors = ButtonDefaults.buttonColors(containerColor = Cyan), modifier = Modifier.weight(1f)) { Text("📖 Oku", color = Color.Black, fontWeight = FontWeight.Bold) }
                                    OutlinedButton(onClick = { clip.setText(AnnotatedString(script)); msg("Kopyalandı!") }, modifier = Modifier.weight(1f)) { Text("📋 Kopyala", color = Txt) }
                                }
                                Spacer(Modifier.height(10.dp))
                                Text(script, color = Txt, fontSize = 14.sp, lineHeight = 20.sp)
                            }
                        }
                    }
                }
                1 -> {
                    Text("Hesap & İstatistik Okuyucu", fontSize = 21.sp, fontWeight = FontWeight.Bold, color = Txt)
                    Button(onClick = { picker.launch("image/*") }, colors = ButtonDefaults.buttonColors(containerColor = CardBg), modifier = Modifier.fillMaxWidth().height(48.dp)) {
                        Text("🖼️ İstatistik Ekran Görüntüsü Seç", color = Cyan, fontWeight = FontWeight.Bold)
                    }
                    preview?.let { bmp ->
                        Image(bmp.asImageBitmap(), null, contentScale = ContentScale.Fit, modifier = Modifier.fillMaxWidth().height(200.dp).clip(RoundedCornerShape(10.dp)).background(Color.Black))
                        Button(
                            onClick = {
                                if (apiKey.isBlank()) { msg("Önce API anahtarını gir."); tab = 3; return@Button }
                                val uri = imgUri ?: return@Button
                                scope.launch {
                                    busy = true
                                    val b64 = ApiClient.uriToBase64Jpeg(ctx, uri)
                                    if (b64 == null) { busy = false; msg("Görsel okunamadı."); return@launch }
                                    val p = "Bu TikTok/Instagram istatistik görselindeki tüm sayıları ve video konularını oku. Önceki hafıza: $profile. Yeni veriyi birleştirip 4 başlıkta kısa Türkçe özet ver: 1) METRİKLER 2) EN ÇOK TUTAN İÇERİK 3) ZAYIF NOKTA 4) ALGORİTMA STRATEJİSİ."
                                    ApiClient.callGemini(apiKey, model, p, b64).onSuccess {
                                        profile = it; prefs.edit().putString("account_profile", it).apply(); msg("Hafıza güncellendi!")
                                    }.onFailure { msg(it.message ?: "Hata") }
                                    busy = false
                                }
                            },
                            enabled = !busy, colors = ButtonDefaults.buttonColors(containerColor = Pink), modifier = Modifier.fillMaxWidth().height(50.dp)
                        ) { Text(if (busy) "Görsel okunuyor..." else "🔍 Analiz Et ve Hafızaya Ekle", color = Color.White, fontWeight = FontWeight.Bold) }
                    }
                    HorizontalDivider(color = Color(0xFF2B2B3B))
                    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                        Text("Kayıtlı Hesap Hafızan", fontWeight = FontWeight.Bold, color = Cyan)
                        if (profile.isNotEmpty()) TextButton(onClick = { profile = ""; prefs.edit().remove("account_profile").apply() }) { Text("Temizle", color = Pink) }
                    }
                    OutlinedTextField(value = profile, onValueChange = { profile = it; prefs.edit().putString("account_profile", it).apply() }, modifier = Modifier.fillMaxWidth().heightIn(min = 140.dp))
                }
                2 -> {
                    Text("Günün Trend Radarı", fontSize = 21.sp, fontWeight = FontWeight.Bold, color = Txt)
                    Button(
                        onClick = {
                            scope.launch {
                                busy = true; trList = ApiClient.fetchTrends("TR"); glbList = ApiClient.fetchTrends("US"); busy = false
                                if (trList.isEmpty() && glbList.isEmpty()) msg("Trendlere ulaşılamadı.")
                            }
                        },
                        enabled = !busy, colors = ButtonDefaults.buttonColors(containerColor = Cyan), modifier = Modifier.fillMaxWidth().height(48.dp)
                    ) { Text(if (busy) "Çekiliyor..." else "🔄 TR & Global Trendleri Çek", color = Color.Black, fontWeight = FontWeight.Bold) }
                    if (selTrends.isNotEmpty()) Text("Seçili (${selTrends.size}): ${selTrends.joinToString(", ")}", color = Pink, fontSize = 12.sp)
                    if (trList.isNotEmpty()) {
                        Text("🇹🇷 Türkiye", fontWeight = FontWeight.Bold, color = Txt)
                        trList.forEach { t -> TrendRow(t, selTrends.contains(t)) { selTrends = if (selTrends.contains(t)) selTrends - t else selTrends + t } }
                    }
                    if (glbList.isNotEmpty()) {
                        Text("🌍 Global", fontWeight = FontWeight.Bold, color = Txt)
                        glbList.forEach { t -> TrendRow(t, selTrends.contains(t)) { selTrends = if (selTrends.contains(t)) selTrends - t else selTrends + t } }
                    }
                }
                3 -> {
                    Text("Ayarlar", fontSize = 21.sp, fontWeight = FontWeight.Bold, color = Txt)
                    OutlinedTextField(
                        value = apiKey, onValueChange = { apiKey = it }, label = { Text("Gemini API Anahtarı") },
                        visualTransformation = if (showKey) VisualTransformation.None else PasswordVisualTransformation(),
                        trailingIcon = { Text(if (showKey) "Gizle" else "Göster", color = Cyan, fontSize = 12.sp, modifier = Modifier.clickable { showKey = !showKey }.padding(end = 10.dp)) },
                        modifier = Modifier.fillMaxWidth(), singleLine = true
                    )
                    OutlinedTextField(value = model, onValueChange = { model = it }, label = { Text("Model Adı") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                    OutlinedTextField(value = niche, onValueChange = { niche = it }, label = { Text("İçerik Alanın / Nişin") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = tone, onValueChange = { tone = it }, label = { Text("Konuşma Tarzın") }, modifier = Modifier.fillMaxWidth())
                    Button(
                        onClick = {
                            prefs.edit().putString("api_key", apiKey.trim()).putString("model_name", model.trim().ifEmpty { "gemini-2.5-flash" }).putString("niche", niche.trim()).putString("tone", tone.trim()).apply()
                            msg("Ayarlar kaydedildi!")
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = Pink), modifier = Modifier.fillMaxWidth().height(50.dp)
                    ) { Text("💾 Kaydet", color = Color.White, fontWeight = FontWeight.Bold) }
                }
            }
        }
    }
}

@Composable
private fun TrendRow(title: String, sel: Boolean, onClick: () -> Unit) {
    Card(colors = CardDefaults.cardColors(containerColor = if (sel) Color(0xFF2F1826) else CardBg), shape = RoundedCornerShape(10.dp), modifier = Modifier.fillMaxWidth().clickable { onClick() }) {
        Row(Modifier.fillMaxWidth().padding(12.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) {
            Text(title, color = Txt, fontSize = 14.sp, modifier = Modifier.weight(1f))
            Text(if (sel) "✓" else "+", color = if (sel) Pink else Cyan, fontWeight = FontWeight.Bold)
        }
    }
}
// SON

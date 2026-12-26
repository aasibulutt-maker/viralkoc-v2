package com.viralkoc.app

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch

private val BgDark = Color(0xFF0E0E12)
private val CardDark = Color(0xFF1A1A24)
private val AccentPink = Color(0xFFFF2E63)
private val AccentCyan = Color(0xFF08D9D6)
private val TextMain = Color(0xFFF4F4F8)
private val TextSub = Color(0xFFA0A4B8)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme(
                colorScheme = darkColorScheme(
                    primary = AccentPink,
                    secondary = AccentCyan,
                    background = BgDark,
                    surface = CardDark,
                    onBackground = TextMain,
                    onSurface = TextMain
                )
            ) {
                ViralKocApp()
            }
        }
    }
}

@Composable
fun ViralKocApp() {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()
    val prefs = remember { context.getSharedPreferences("viralkoc_prefs", Context.MODE_PRIVATE) }

    var selectedTab by remember { mutableIntStateOf(0) }

    var apiKey by remember { mutableStateOf(prefs.getString("api_key", "") ?: "") }
    var modelName by remember { mutableStateOf(prefs.getString("model_name", "gemini-2.5-flash") ?: "gemini-2.5-flash") }
    var niche by remember { mutableStateOf(prefs.getString("niche", "") ?: "") }
    var tone by remember { mutableStateOf(prefs.getString("tone", "Samimi, merak uyandırıcı, net ve akıcı") ?: "") }
    var accountProfile by remember { mutableStateOf(prefs.getString("account_profile", "") ?: "") }
    var generatedScript by remember { mutableStateOf(prefs.getString("last_script", "") ?: "") }

    var trendsTr by remember { mutableStateOf<List<String>>(emptyList()) }
    var trendsGlobal by remember { mutableStateOf<List<String>>(emptyList()) }
    var selectedTrends by remember { mutableStateOf<Set<String>>(emptySet()) }
    var isFetchingTrends by remember { mutableStateOf(false) }

    var selectedPlatform by remember { mutableStateOf("TikTok + Reels") }
    var extraTopic by remember { mutableStateOf("") }
    var isGenerating by remember { mutableStateOf(false) }
    var showReader by remember { mutableStateOf(false) }
    var readerFontSize by remember { mutableFloatStateOf(26f) }

    var pickedImageUri by remember { mutableStateOf<Uri?>(null) }
    var previewBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var isAnalyzing by remember { mutableStateOf(false) }

    val imagePicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            pickedImageUri = uri
            scope.launch {
                previewBitmap = ApiClient.loadPreviewBitmap(context, uri)
            }
        }
    }

    if (showReader) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
                .padding(18.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Okuma Modu", color = AccentCyan, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { readerFontSize = (readerFontSize - 3f).coerceAtLeast(16f) }) {
                        Text("A-", color = TextMain)
                    }
                    OutlinedButton(onClick = { readerFontSize = (readerFontSize + 3f).coerceAtMost(44f) }) {
                        Text("A+", color = TextMain)
                    }
                    Button(
                        onClick = { showReader = false },
                        colors = ButtonDefaults.buttonColors(containerColor = AccentPink)
                    ) {
                        Text("Kapat", color = Color.White)
                    }
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
            Box(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
            ) {
                Text(
                    text = generatedScript.ifEmpty { "Henüz üretilmiş metin yok." },
                    color = Color.White,
                    fontSize = readerFontSize.sp,
                    lineHeight = (readerFontSize * 1.45f).sp
                )
            }
        }
        return
    }

    Scaffold(
        containerColor = BgDark,
        bottomBar = {
            NavigationBar(containerColor = CardDark) {
                val tabs = listOf("🎬 Bugün", "📊 Analiz", "🌍 Trendler", "⚙️ Ayarlar")
                tabs.forEachIndexed { index, label ->
                    NavigationBarItem(
                        selected = selectedTab == index,
                        onClick = { selectedTab = index },
                        icon = { Text(label.substringBefore(" "), fontSize = 18.sp) },
                        label = { Text(label.substringAfter(" "), fontSize = 11.sp) }
                    )
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            when (selectedTab) {
                0 -> {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = "ViralKoç — Günün Video Motoru",
                            fontSize = 22.sp,
                            fontWeight = FontWeight.Bold,
                            color = TextMain
                        )
                        Text(
                            text = if (accountProfile.isNotEmpty())
                                "Hesap hafızan aktif. İstatistiklerin + günün trendleri eşleştirilecek."
                            else
                                "İpucu: Daha nokta atışı öneriler için önce Analiz sekmesinden istatistik ekran görüntünü okut.",
                            fontSize = 13.sp,
                            color = if (accountProfile.isNotEmpty()) AccentCyan else TextSub
                        )

                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(listOf("TikTok + Reels", "Sadece TikTok", "Sadece Instagram Reels")) { p ->
                                val active = selectedPlatform == p
                                Button(
                                    onClick = { selectedPlatform = p },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = if (active) AccentPink else CardDark
                                    ),
                                    shape = RoundedCornerShape(20.dp)
                                ) {
                                    Text(p, color = Color.White, fontSize = 12.sp)
                                }
                            }
                        }

                        OutlinedTextField(
                            value = extraTopic,
                            onValueChange = { extraTopic = it },
                            label = { Text("İsteğe bağlı bugünün özel konusu / notu") },
                            placeholder = { Text("Boş bırakırsan hesabına ve trendlere göre kendi seçer") },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true
                        )

                        Button(
                            onClick = {
                                if (apiKey.isBlank()) {
                                    Toast.makeText(context, "Önce Ayarlar'dan API anahtarını gir.", Toast.LENGTH_LONG).show()
                                    selectedTab = 3
                                    return@Button
                                }
                                scope.launch {
                                    isGenerating = true
                                    if (trendsTr.isEmpty() && trendsGlobal.isEmpty()) {
                                        trendsTr = ApiClient.fetchTrends("TR")
                                        trendsGlobal = ApiClient.fetchTrends("US")
                                    }
                                    val activeTrends = if (selectedTrends.isNotEmpty()) {
                                        selectedTrends.joinToString(", ")
                                    } else {
                                        (trendsTr.take(6) + trendsGlobal.take(4)).joinToString(", ")
                                    }

                                    val prompt = buildString {
                                        appendLine("Sen deneyimli bir TikTok ve Instagram Reels kısa video algoritma koçusun.")
                                        appendLine("Görev: Bana BUGÜN çekebileceğim, izlenme, yorum, kaydetme ve paylaşım getirecek 3 FARKLI 10-15 saniyelik kısa video önerisi ve birebir okuma metni hazırla.")
                                        appendLine("Platform: $selectedPlatform")
                                        if (niche.isNotBlank()) appendLine("İçerik Üreticisinin Alanı / Nişi: $niche")
                                        if (tone.isNotBlank()) appendLine("Konuşma Tarzı: $tone")
                                        if (accountProfile.isNotBlank()) {
                                            appendLine("Hesap İstatistik ve Algoritma Hafızası:")
                                            appendLine(accountProfile)
                                        }
                                        if (activeTrends.isNotBlank()) {
                                            appendLine("Bugün Türkiye ve Dünyada Yükselen Trend Başlıkları: $activeTrends")
                                            appendLine("Mümkünse bu trendlerin ruhunu veya merak tetikleyicisini üreticinin alanıyla doğal şekilde eşleştir.")
                                        }
                                        if (extraTopic.isNotBlank()) {
                                            appendLine("Kullanıcının Bugün İçin Özel İsteği: $extraTopic")
                                        }
                                        appendLine()
                                        appendLine("KURALLAR:")
                                        appendLine("- Her okuma metni KESİNLİKLE 30 ile 45 kelime arasında olsun (kameraya okunduğunda tam 10-15 saniye sürsün).")
                                        appendLine("- Yapay, robotik veya klişe girişler (Merhaba arkadaşlar vb.) kullanma. Doğrudan vurucu ilk 2 saniye kancasıyla başla.")
                                        appendLine("- Türkçe, akıcı, doğal konuşma dili kullan.")
                                        appendLine("- Her 3 öneriyi şu formatta ver:")
                                        appendLine("1) VİDEO FİKRİ VE NEDEN TUTAR?")
                                        appendLine("2) İLK 2 SANİYE KANCA:")
                                        appendLine("3) 10-15 SANİYELİK OKUMA METNİ:")
                                        appendLine("4) YORUM / KAYDETME KAPANIŞI:")
                                    }

                                    val res = ApiClient.callGemini(apiKey, modelName, prompt)
                                    isGenerating = false
                                    res.onSuccess { text ->
                                        generatedScript = text
                                        prefs.edit().putString("last_script", text).apply()
                                    }.onFailure { err ->
                                        Toast.makeText(context, err.message, Toast.LENGTH_LONG).show()
                                    }
                                }
                            },
                            enabled = !isGenerating,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(54.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = AccentPink),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            if (isGenerating) {
                                CircularProgressIndicator(color = Color.White, modifier = Modifier.size(22.dp), strokeWidth = 2.dp)
                                Spacer(modifier = Modifier.width(10.dp))
                                Text("Algoritma eşleştiriliyor...", color = Color.White)
                            } else {
                                Text("⚡ Bugünün 10-15 sn Metnini Üret", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                            }
                        }

                        if (generatedScript.isNotEmpty()) {
                            Card(
                                colors = CardDefaults.cardColors(containerColor = CardDark),
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(16.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Button(
                                            onClick = { showReader = true },
                                            colors = ButtonDefaults.buttonColors(containerColor = AccentCyan),
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Text("📖 Tam Ekran Oku", color = Color.Black, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                        }
                                        OutlinedButton(
                                            onClick = {
                                                clipboard.setText(AnnotatedString(generatedScript))
                                                Toast.makeText(context, "Metin kopyalandı!", Toast.LENGTH_SHORT).show()
                                            },
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Text("📋 Kopyala", color = TextMain, fontSize = 12.sp)
                                        }
                                    }
                                    Spacer(modifier = Modifier.height(14.dp))
                                    Text(
                                        text = generatedScript,
                                        color = TextMain,
                                        fontSize = 14.sp,
                                        lineHeight = 21.sp
                                    )
                                }
                            }
                        }
                    }
                }

                1 -> {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = "Hesap & İstatistik Okuyucu",
                            fontSize = 22.sp,
                            fontWeight = FontWeight.Bold,
                            color = TextMain
                        )
                        Text(
                            text = "TikTok Studio veya Instagram İstatistik ekranının görüntüsünü yükle. Uygulama izlenme, beğeni, yorum, paylaşım ve hangi videonun neden patladığını okuyup hafızaya ekler.",
                            fontSize = 13.sp,
                            color = TextSub
                        )

                        Button(
                            onClick = { imagePicker.launch("image/*") },
                            colors = ButtonDefaults.buttonColors(containerColor = CardDark),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text("🖼️ Galeriden İstatistik Ekran Görüntüsü Seç", color = AccentCyan, fontWeight = FontWeight.Bold)
                        }

                        previewBitmap?.let { bmp ->
                            Image(
                                bitmap = bmp.asImageBitmap(),
                                contentDescription = "Seçilen İstatistik",
                                contentScale = ContentScale.Fit,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(220.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(Color.Black)
                            )

                            Button(
                                onClick = {
                                    if (apiKey.isBlank()) {
                                        Toast.makeText(context, "Önce Ayarlar'dan API anahtarını gir.", Toast.LENGTH_LONG).show()
                                        selectedTab = 3
                                        return@Button
                                    }
                                    val uri = pickedImageUri ?: return@Button
                                    scope.laun

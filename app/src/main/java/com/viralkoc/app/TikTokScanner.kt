package com.viralkoc.app

import android.annotation.SuppressLint
import android.webkit.*
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import org.json.JSONObject
import org.json.JSONTokener

private const val EXTRACT_JS = """
(function(){
  var u='', fl='0', lk='0', bio='', vids=[], seen={};
  try {
    var sc = document.getElementById('__UNIVERSAL_DATA_FOR_REHYDRATION__');
    if (sc && sc.textContent) {
      var d = JSON.parse(sc.textContent);
      var ds = d['__DEFAULT_SCOPE__'] || {};
      var ud = ds['webapp.user-detail'] && ds['webapp.user-detail'].userInfo;
      if (ud) {
        if (ud.user) { u = ud.user.uniqueId || ''; bio = ud.user.signature || ''; }
        if (ud.stats) { fl = String(ud.stats.followerCount || 0); lk = String(ud.stats.heartCount || 0); }
      }
    }
  } catch(e){}
  function txt(sel){ var el = document.querySelector(sel); return el ? el.innerText.trim() : ''; }
  if (!u) u = txt('[data-e2e="user-title"]') || (location.pathname.match(/@([^\/?]+)/)||['',''])[1] || '';
  if (fl === '0') fl = txt('[data-e2e="followers-count"]') || '0';
  if (lk === '0') lk = txt('[data-e2e="likes-count"]') || '0';
  if (!bio) bio = txt('[data-e2e="user-bio"]') || '';
  var links = document.querySelectorAll('a[href*="/video/"]');
  for (var i=0; i<links.length; i++) {
    var a = links[i], href = a.href || '';
    var m = href.match(/\/video\/(\d+)/);
    var id = m ? m[1] : ('v'+i);
    if (seen[id]) continue; seen[id] = true;
    var img = a.querySelector('img');
    var vEl = a.querySelector('[data-e2e="video-views"], strong');
    var title = (img && img.alt) ? img.alt.trim() : (a.getAttribute('title') || a.innerText || '').replace(/\s+/g,' ').trim();
    var views = vEl ? vEl.innerText.trim() : '0';
    if (!title || title === views) title = 'Video #' + (vids.length + 1);
    vids.push({id:id, title:title.slice(0,140), views:views, url:href});
  }
  if (vids.length === 0) {
    var rows = document.querySelectorAll('tr, [role="row"]');
    for (var r=0; r<rows.length; r++) {
      var t = (rows[r].innerText || '').replace(/\s+/g,' ').trim();
      if (t.length > 8 && vids.length < 25) vids.push({id:'s'+r, title:t.slice(0,140), views:'0', url:location.href});
    }
  }
  if (!bio && location.href.indexOf('studio') !== -1) bio = (document.body.innerText || '').replace(/\s+/g,' ').slice(0,600);
  return JSON.stringify({username:u, followers:fl, likes:lk, bio:bio, videos:vids});
})();
"""

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun TikTokScannerScreen(
    targetUsername: String,
    startInStudio: Boolean = false,
    isCompetitor: Boolean = false,
    onScanned: (AccountSnapshot) -> Unit,
    onClose: () -> Unit
) {
    val ctx = LocalContext.current
    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    var statusText by remember { mutableStateOf("Sayfa yükleniyor... Doğrulama çıkarsa geçip Tara'ya bas.") }
    val cleanUser = targetUsername.trim().removePrefix("@")
    val initialUrl = if (startInStudio || cleanUser.isEmpty()) "https://www.tiktok.com/tiktokstudio/content" else "https://www.tiktok.com/@$cleanUser"

    Column(Modifier.fillMaxSize().background(Color(0xFF0E0E12))) {
        Row(
            Modifier.fillMaxWidth().background(Color(0xFF1A1A24)).padding(horizontal = 10.dp, vertical = 8.dp),
            Arrangement.SpaceBetween, Alignment.CenterVertically
        ) {
            Text(if (isCompetitor) "Rakip Tarayıcı" else "TikTok Tarayıcı", color = Color(0xFF08D9D6), fontWeight = FontWeight.Bold, fontSize = 15.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (cleanUser.isNotEmpty()) {
                    TextButton(onClick = { webViewRef?.loadUrl("https://www.tiktok.com/@$cleanUser") }) { Text("@Profil", color = Color.White, fontSize = 12.sp) }
                }
                TextButton(onClick = { webViewRef?.loadUrl("https://www.tiktok.com/tiktokstudio/content") }) { Text("Studio", color = Color(0xFF08D9D6), fontSize = 12.sp) }
                TextButton(onClick = { onClose() }) { Text("Kapat", color = Color(0xFFFF2E63), fontSize = 12.sp) }
            }
        }
        Text(statusText, color = Color(0xFFA0A4B8), fontSize = 11.sp, modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp))
        AndroidView(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            factory = { c ->
                WebView(c).apply {
                    settings.javaScriptEnabled = true
                    settings.domStorageEnabled = true
                    settings.databaseEnabled = true
                    settings.useWideViewPort = true
                    settings.loadWithOverviewMode = true
                    settings.userAgentString = "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36"
                    CookieManager.getInstance().setAcceptCookie(true)
                    CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
                    webViewClient = object : WebViewClient() {
                        override fun onPageFinished(view: WebView?, url: String?) {
                            statusText = "Hazır: Videolar görününce aşağıdaki 'Tara ve Kaydet' butonuna bas."
                        }
                    }
                    loadUrl(initialUrl)
                    webViewRef = this
                }
            }
        )
        Row(
            Modifier.fillMaxWidth().background(Color(0xFF1A1A24)).padding(10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(
                onClick = {
                    webViewRef?.evaluateJavascript("window.scrollBy(0, 1400);", null)
                    statusText = "Aşağı kaydırıldı, daha fazla video yükleniyor..."
                },
                modifier = Modifier.weight(1f), shape = RoundedCornerShape(10.dp)
            ) { Text("⬇️ Video Yükle", color = Color.White, fontSize = 12.sp) }
            Button(
                onClick = {
                    val wv = webViewRef ?: return@Button
                    statusText = "Veriler taranıyor..."
                    wv.evaluateJavascript(EXTRACT_JS) { raw ->
                        try {
                            if (raw.isNullOrBlank() || raw == "null") throw Exception("Boş veri")
                            val jsonStr = JSONTokener(raw).nextValue()?.toString() ?: "{}"
                            val o = JSONObject(jsonStr)
                            val uname = o.optString("username").ifBlank { cleanUser.ifBlank { "tiktok_hesap" } }
                            val fl = ProStorage.parseCount(o.optString("followers", "0"))
                            val lk = ProStorage.parseCount(o.optString("likes", "0"))
                            val bio = o.optString("bio", "")
                            val arr = o.optJSONArray("videos")
                            val vids = mutableListOf<VideoItem>()
                            if (arr != null) {
                                for (i in 0 until arr.length()) {
                                    val v = arr.getJSONObject(i)
                                    vids.add(VideoItem(v.optString("id"), v.optString("title"), ProStorage.parseCount(v.optString("views", "0")), url = v.optString("url")))
                                }
                            }
                            if (fl == 0L && vids.isEmpty() && bio.isBlank()) {
                                Toast.makeText(ctx, "Sayfa tam yüklenmedi veya doğrulama ekranında.", Toast.LENGTH_LONG).show()
                                statusText = "Veri bulunamadı: Sayfanın açılmasını bekleyip tekrar dene."
                            } else {
                                onScanned(ProStorage.analyzeSnapshot(uname, fl, lk, bio, vids))
                            }
                        } catch (_: Exception) {
                            Toast.makeText(ctx, "Tarama okunamadı, sayfa tam açılınca tekrar dene.", Toast.LENGTH_LONG).show()
                            statusText = "Tekrar deneyin."
                        }
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFF2E63)),
                modifier = Modifier.weight(1.3f), shape = RoundedCornerShape(10.dp)
            ) { Text("📡 Tara ve Kaydet", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp) }
        }
    }
}
// SON

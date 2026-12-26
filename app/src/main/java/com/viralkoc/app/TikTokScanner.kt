package com.viralkoc.app

import android.annotation.SuppressLint
import android.webkit.*
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import androidx.compose.ui.viewinterop.AndroidView
import org.json.JSONObject
import org.json.JSONTokener

private const val EXTRACT_JS = """
(function(){
  var isIg = location.hostname.indexOf('instagram') !== -1;
  var u='', fl='0', lk='0', bio='', vids=[], comms=[], seen={};
  function txt(sel){ var el = document.querySelector(sel); return el ? (el.innerText||'').trim() : ''; }
  if (isIg) {
    var segs = location.pathname.split('/').filter(Boolean);
    if (segs.length > 0 && segs[0] !== 'reel' && segs[0] !== 'p' && segs[0] !== 'explore') u = segs[0];
    var meta = document.querySelector('meta[name="description"]');
    var md = meta ? (meta.getAttribute('content') || '') : '';
    var fm = md.match(/([\d.,]+\s*[KMBkmb]?)\s*(?:Followers|Takip)/i);
    if (fm) fl = fm[1];
    if (fl === '0') {
      var fa = document.querySelector('a[href*="/followers/"] span, header ul li:nth-child(2) span');
      if (fa) fl = (fa.getAttribute('title') || fa.innerText || '0').trim();
    }
    bio = txt('header section') || md.slice(0, 300);
    var items = document.querySelectorAll('a[href*="/reel/"], a[href*="/p/"]');
    for (var i=0; i<items.length; i++) {
      var a = items[i], href = a.href || '';
      var m = href.match(/\/(?:reel|p)\/([^\/?]+)/);
      var id = m ? m[1] : ('ig'+i);
      if (seen[id]) continue; seen[id] = true;
      var img = a.querySelector('img');
      var rawTxt = (a.innerText || '').replace(/\s+/g,' ').trim();
      var vm = rawTxt.match(/(\d[\d.,]*\s*(?:[KMBkmb]|Bin|Mn|Milyon)?)/i);
      var views = vm ? vm[1].trim() : '0';
      var title = ((img && img.alt) || a.getAttribute('aria-label') || rawTxt || '').replace(/\s+/g,' ').trim();
      if (!title || title === views) title = 'Reels #' + (vids.length + 1);
      vids.push({id:id, title:title.slice(0,140), views:views, url:href});
    }
    var cEls = document.querySelectorAll('ul li span[dir="auto"]');
    for (var ci=0; ci<cEls.length && comms.length<25; ci++) {
      var ct = (cEls[ci].innerText||'').replace(/\s+/g,' ').trim();
      if (ct.length >= 6 && ct.length <= 160 && comms.indexOf(ct) === -1) comms.push(ct);
    }
  } else {
    try {
      var sc = document.getElementById('__UNIVERSAL_DATA_FOR_REHYDRATION__');
      if (sc && sc.textContent) {
        var d = JSON.parse(sc.textContent);
        var ud = d['__DEFAULT_SCOPE__'] && d['__DEFAULT_SCOPE__']['webapp.user-detail'] && d['__DEFAULT_SCOPE__']['webapp.user-detail'].userInfo;
        if (ud) {
          if (ud.user) { u = ud.user.uniqueId || ''; bio = ud.user.signature || ''; }
          if (ud.stats) { fl = String(ud.stats.followerCount || 0); lk = String(ud.stats.heartCount || 0); }
        }
      }
    } catch(e){}
    if (!u) u = txt('[data-e2e="user-title"]') || (location.pathname.match(/@([^\/?]+)/)||['',''])[1] || '';
    if (fl === '0') fl = txt('[data-e2e="followers-count"]') || '0';
    if (lk === '0') lk = txt('[data-e2e="likes-count"]') || '0';
    if (!bio) bio = txt('[data-e2e="user-bio"]') || '';
    var cards = document.querySelectorAll('[data-e2e="user-post-item"], a[href*="/video/"], a[href*="/photo/"]');
    for (var j=0; j<cards.length; j++) {
      var c = cards[j];
      var la = c.tagName === 'A' ? c : c.querySelector('a[href*="/video/"], a[href*="/photo/"]');
      if (!la) continue;
      var lhref = la.href || '';
      var lm = lhref.match(/\/(?:video|photo)\/(\d+)/);
      var lid = lm ? lm[1] : ('v'+j);
      if (seen[lid]) continue; seen[lid] = true;
      var vEl = c.querySelector('[data-e2e="video-views"], strong');
      var descEl = c.querySelector('[data-e2e="user-post-item-desc"]');
      var limg = c.querySelector('img');
      var lt = ((descEl && descEl.innerText) || (limg && limg.alt) || la.getAttribute('title') || '').replace(/\s+/g,' ').trim();
      var lv = vEl ? vEl.innerText.trim() : '0';
      if (!lt || lt === lv) lt = 'Video #' + (vids.length + 1);
      vids.push({id:lid, title:lt.slice(0,140), views:lv, url:lhref});
    }
    if (vids.length === 0) {
      var rows = document.querySelectorAll('tr, [role="row"]');
      for (var r=0; r<rows.length; r++) {
        var rt = (rows[r].innerText || '').replace(/\s+/g,' ').trim();
        if (rt.length > 8 && vids.length < 25) vids.push({id:'s'+r, title:rt.slice(0,140), views:'0', url:location.href});
      }
    }
    var tc = document.querySelectorAll('[data-e2e="comment-level-1"], [data-e2e="comment-text"]');
    for (var k=0; k<tc.length && comms.length<25; k++) {
      var tct = (tc[k].innerText||'').replace(/\s+/g,' ').trim();
      if (tct.length >= 4 && comms.indexOf(tct) === -1) comms.push(tct.slice(0,160));
    }
    if (!bio && location.href.indexOf('studio') !== -1) bio = (document.body.innerText || '').replace(/\s+/g,' ').slice(0,600);
  }
  return JSON.stringify({username:u, followers:fl, likes:lk, bio:bio, videos:vids, comments:comms});
})();
"""

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun TikTokScannerScreen(
    targetUsername: String,
    platform: String = "TikTok",
    startInStudio: Boolean = false,
    isCompetitor: Boolean = false,
    onScanned: (AccountSnapshot) -> Unit,
    onClose: () -> Unit
) {
    val ctx = LocalContext.current
    val isIg = platform.equals("Instagram", true)
    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    var statusText by remember { mutableStateOf(if (isIg) "Instagram açılıyor... Gerekirse giriş yapıp Reels görününce Tara'ya bas." else "TikTok açılıyor... Videolar yüklenince Tara'ya bas.") }
    val cleanUser = targetUsername.trim().removePrefix("@")
    val initialUrl = when {
        isIg && cleanUser.isNotEmpty() -> "https://www.instagram.com/$cleanUser/reels/"
        isIg -> "https://www.instagram.com/"
        startInStudio || cleanUser.isEmpty() -> "https://www.tiktok.com/tiktokstudio/content"
        else -> "https://www.tiktok.com/@$cleanUser"
    }

    Column(Modifier.fillMaxSize().background(Color(0xFF0E0E12))) {
        Row(
            Modifier.fillMaxWidth().background(Color(0xFF1A1A24)).padding(horizontal = 10.dp, vertical = 8.dp),
            Arrangement.SpaceBetween, Alignment.CenterVertically
        ) {
            Text(if (isCompetitor) "Rakip ($platform)" else "$platform Tarayıcı", color = Color(0xFF08D9D6), fontWeight = FontWeight.Bold, fontSize = 14.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                if (isIg && cleanUser.isNotEmpty()) {
                    TextButton(onClick = { webViewRef?.loadUrl("https://www.instagram.com/$cleanUser/reels/") }) { Text("Reels", color = Color.White, fontSize = 12.sp) }
                    TextButton(onClick = { webViewRef?.loadUrl("https://www.instagram.com/$cleanUser/") }) { Text("Profil", color = Color(0xFF08D9D6), fontSize = 12.sp) }
                } else if (!isIg) {
                    if (cleanUser.isNotEmpty()) TextButton(onClick = { webViewRef?.loadUrl("https://www.tiktok.com/@$cleanUser") }) { Text("@Profil", color = Color.White, fontSize = 12.sp) }
                    TextButton(onClick = { webViewRef?.loadUrl("https://www.tiktok.com/tiktokstudio/content") }) { Text("Studio", color = Color(0xFF08D9D6), fontSize = 12.sp) }
                }
                TextButton(onClick = onClose) { Text("Kapat", color = Color(0xFFFF2E63), fontSize = 12.sp) }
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
                    settings.builtInZoomControls = true
                    settings.displayZoomControls = false
                    settings.userAgentString = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/128.0.0.0 Safari/537.36"
                    CookieManager.getInstance().setAcceptCookie(true)
                    CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
                    webViewClient = object : WebViewClient() {
                        override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                            val u = request?.url?.toString() ?: return false
                            return !(u.startsWith("http://") || u.startsWith("https://"))
                        }
                        override fun onPageFinished(view: WebView?, url: String?) {
                            statusText = "Hazır: Videolar (veya yorumlar) görününce 'Tara ve Kaydet'e bas."
                        }
                    }
                    loadUrl(initialUrl)
                    webViewRef = this
                }
            }
        )
        Row(Modifier.fillMaxWidth().background(Color(0xFF1A1A24)).padding(10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(
                onClick = { webViewRef?.evaluateJavascript("window.scrollBy(0, 1400);", null); statusText = "Aşağı kaydırıldı..." },
                modifier = Modifier.weight(1f), shape = RoundedCornerShape(10.dp)
            ) { Text("⬇️ Video Yükle", color = Color.White, fontSize = 12.sp) }
            Button(
                onClick = {
                    val wv = webViewRef ?: return@Button
                    statusText = "Veriler taranıyor..."
                    wv.evaluateJavascript(EXTRACT_JS) { raw ->
                        try {
                            if (raw.isNullOrBlank() || raw == "null") throw Exception("Boş veri")
                            val o = JSONObject(JSONTokener(raw).nextValue()?.toString() ?: "{}")
                            val uname = o.optString("username").ifBlank { cleanUser.ifBlank { platform.lowercase() } }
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
                            val cArr = o.optJSONArray("comments")
                            val comms = mutableListOf<String>()
                            if (cArr != null) { for (i in 0 until cArr.length()) { cArr.optString(i).takeIf { it.isNotBlank() }?.let { comms.add(it) } } }
                            if (fl == 0L && vids.isEmpty() && bio.isBlank() && comms.isEmpty()) {
                                Toast.makeText(ctx, "Sayfa tam yüklenmedi veya giriş/doğrulama bekliyor.", Toast.LENGTH_LONG).show()
                                statusText = "Sayfanın açılmasını bekleyip tekrar dene."
                            } else {
                                onScanned(ProStorage.analyzeSnapshot(uname, fl, lk, bio, vids, platform, comms))
                            }
                        } catch (_: Exception) {
                            Toast.makeText(ctx, "Tarama okunamadı, tekrar dene.", Toast.LENGTH_LONG).show()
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

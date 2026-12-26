package com.viralkoc.app

import android.annotation.SuppressLint
import android.graphics.Bitmap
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
import java.net.URLEncoder

enum class ScanMode { PROFILE, STUDIO, GLOBAL, LINK }

private const val HOOK_JS = """
(function(){
  if (window.__vkHooked) return;
  window.__vkHooked = true;
  window.__vkNet = { vids: {}, comms: [], user: null };
  function addVid(id, title, v, l, c, sh, sv, dur, snd, url) {
    if (!id) return;
    var cur = window.__vkNet.vids[id] || {};
    window.__vkNet.vids[id] = {
      id: String(id),
      title: (title || cur.title || '').slice(0, 160),
      views: Math.max(Number(v)||0, Number(cur.views)||0),
      likes: Math.max(Number(l)||0, Number(cur.likes)||0),
      comments: Math.max(Number(c)||0, Number(cur.comments)||0),
      shares: Math.max(Number(sh)||0, Number(cur.shares)||0),
      saves: Math.max(Number(sv)||0, Number(cur.saves)||0),
      dur: Number(dur) || Number(cur.dur) || 0,
      sound: snd || cur.sound || '',
      url: url || cur.url || ''
    };
  }
  function scanObj(o, depth) {
    if (!o || typeof o !== 'object' || depth > 7) return;
    if (Array.isArray(o)) { for (var i=0; i<o.length && i<60; i++) scanObj(o[i], depth+1); return; }
    if (o.stats && (o.id || o.aweme_id)) {
      var st = o.stats, aid = o.id || o.aweme_id;
      var au = (o.author && o.author.uniqueId) ? o.author.uniqueId : '';
      var u = au ? ('https://www.tiktok.com/@'+au+'/video/'+aid) : '';
      addVid(aid, o.desc || '', st.playCount, st.diggCount, st.commentCount, st.shareCount, st.collectCount, o.video && o.video.duration, o.music && o.music.title, u);
    }
    if (o.code && (o.play_count || o.like_count || o.comment_count)) {
      var cap = (o.caption && o.caption.text) ? o.caption.text : '';
      addVid(o.code, cap, o.play_count || o.view_count || 0, o.like_count || 0, o.comment_count || 0, o.reshare_count || 0, 0, o.video_duration || 0, '', 'https://www.instagram.com/reel/'+o.code+'/');
    }
    if (o.text && typeof o.text === 'string' && (o.cid || o.digg_count !== undefined) && window.__vkNet.comms.length < 30) {
      var ct = o.text.replace(/\s+/g,' ').trim();
      if (ct.length >= 3 && window.__vkNet.comms.indexOf(ct) === -1) window.__vkNet.comms.push(ct.slice(0,160));
    }
    if (o.userInfo && o.userInfo.stats && o.userInfo.user) window.__vkNet.user = o.userInfo;
    var ks = Object.keys(o);
    for (var k=0; k<ks.length && k<35; k++) {
      var val = o[ks[k]];
      if (val && typeof val === 'object') scanObj(val, depth+1);
    }
  }
  var ofetch = window.fetch;
  if (ofetch) {
    window.fetch = function() {
      return ofetch.apply(this, arguments).then(function(res){
        try { res.clone().text().then(function(t){ if (t && t[0]==='{') scanObj(JSON.parse(t), 0); }).catch(function(){}); } catch(e){}
        return res;
      });
    };
  }
  var oxhr = XMLHttpRequest.prototype.send;
  XMLHttpRequest.prototype.send = function() {
    this.addEventListener('load', function(){
      try { if (this.responseText && this.responseText[0]==='{') scanObj(JSON.parse(this.responseText), 0); } catch(e){}
    });
    return oxhr.apply(this, arguments);
  };
})();
"""

private const val EXTRACT_JS = """
(function(){
  var host = location.hostname;
  var isIg = host.indexOf('instagram') !== -1;
  var isYt = host.indexOf('youtube') !== -1;
  var u='', fl='0', flg='0', lk='0', bio='', vids=[], comms=[], seen={};
  function txt(sel){ var el = document.querySelector(sel); return el ? (el.innerText||'').trim() : ''; }
  var net = window.__vkNet || { vids: {}, comms: [], user: null };
  if (net.comms && net.comms.length) comms = net.comms.slice(0, 30);
  if (net.user) {
    if (net.user.user) { u = net.user.user.uniqueId || ''; bio = net.user.user.signature || ''; }
    if (net.user.stats) { fl = String(net.user.stats.followerCount||0); flg = String(net.user.stats.followingCount||0); lk = String(net.user.stats.heartCount||0); }
  }
  try {
    var sc = document.getElementById('__UNIVERSAL_DATA_FOR_REHYDRATION__');
    if (sc && sc.textContent) {
      var d = JSON.parse(sc.textContent);
      var ds = d['__DEFAULT_SCOPE__'] || {};
      var ud = ds['webapp.user-detail'] && ds['webapp.user-detail'].userInfo;
      if (ud) {
        if (ud.user) { u = u || ud.user.uniqueId || ''; bio = bio || ud.user.signature || ''; }
        if (ud.stats) { fl = String(ud.stats.followerCount||fl); flg = String(ud.stats.followingCount||flg); lk = String(ud.stats.heartCount||lk); }
      }
      var vd = ds['webapp.video-detail'] && ds['webapp.video-detail'].itemInfo && ds['webapp.video-detail'].itemInfo.itemStruct;
      if (vd && vd.id) {
        var st = vd.stats || {};
        net.vids[vd.id] = { id:vd.id, title:(vd.desc||'').slice(0,160), views:st.playCount||0, likes:st.diggCount||0, comments:st.commentCount||0, shares:st.shareCount||0, saves:st.collectCount||0, dur:(vd.video&&vd.video.duration)||0, sound:(vd.music&&vd.music.title)||'', url:location.href };
      }
    }
  } catch(e){}
  Object.keys(net.vids).forEach(function(k){
    var v = net.vids[k];
    seen[v.id] = true;
    vids.push({ id:v.id, title:v.title||('Video #'+v.id), views:String(v.views||0), likes:String(v.likes||0), comments:String(v.comments||0), shares:String(v.shares||0), saves:String(v.saves||0), dur:v.dur||0, sound:v.sound||'', url:v.url||location.href });
  });
  if (isYt) {
    var ycards = document.querySelectorAll('ytd-video-renderer, ytm-video-with-context-renderer, a[href*="/shorts/"]');
    for (var yi=0; yi<ycards.length && vids.length<25; yi++) {
      var yc = ycards[yi], ya = yc.tagName==='A' ? yc : yc.querySelector('a[href*="/shorts/"], a#video-title');
      if (!ya) continue;
      var yh = ya.href || '', ym = yh.match(/(?:shorts\/|v=)([\w-]+)/), yid = ym ? ym[1] : ('yt'+yi);
      if (seen[yid]) continue; seen[yid] = true;
      var ytTxt = (yc.innerText || ya.getAttribute('title') || '').replace(/\s+/g,' ').trim();
      var yv = (ytTxt.match(/(\d[\d.,]*\s*(?:[KMBkmb]|Mn|Bin|B))/i)||['','0'])[1];
      vids.push({ id:yid, title:ytTxt.slice(0,150), views:yv, likes:'0', comments:'0', shares:'0', saves:'0', dur:15, sound:'', url:yh });
    }
  } else if (isIg) {
    var segs = location.pathname.split('/').filter(Boolean);
    if (!u && segs.length && ['reel','p','explore'].indexOf(segs[0])===-1) u = segs[0];
    var md = (document.querySelector('meta[name="description"]')||{}).content || '';
    var fm = md.match(/([\d.,]+\s*[KMBkmb]?)\s*(?:Followers|Takip)/i);
    if (fl === '0' && fm) fl = fm[1];
    bio = bio || txt('header section') || md.slice(0,280);
    var igA = document.querySelectorAll('a[href*="/reel/"], a[href*="/p/"]');
    for (var i=0; i<igA.length; i++) {
      var a = igA[i], href = a.href || '', m = href.match(/\/(?:reel|p)\/([^\/?]+)/), id = m ? m[1] : ('ig'+i);
      if (seen[id]) continue; seen[id] = true;
      var img = a.querySelector('img'), rt = (a.innerText||'').replace(/\s+/g,' ').trim();
      var vm = rt.match(/(\d[\d.,]*\s*(?:[KMBkmb]|Bin|Mn|Milyon)?)/i);
      var ttl = ((img&&img.alt)||a.getAttribute('aria-label')||rt||'Reels #'+(vids.length+1)).replace(/\s+/g,' ').trim();
      vids.push({ id:id, title:ttl.slice(0,150), views:vm?vm[1]:'0', likes:'0', comments:'0', shares:'0', saves:'0', dur:0, sound:'', url:href });
    }
    var igC = document.querySelectorAll('ul li span[dir="auto"]');
    for (var ci=0; ci<igC.length && comms.length<30; ci++) {
      var ctt = (igC[ci].innerText||'').replace(/\s+/g,' ').trim();
      if (ctt.length>=5 && ctt.length<=160 && comms.indexOf(ctt)===-1) comms.push(ctt);
    }
  } else {
    if (!u) u = txt('[data-e2e="user-title"]') || (location.pathname.match(/@([^\/?]+)/)||['',''])[1] || '';
    if (fl === '0') fl = txt('[data-e2e="followers-count"]') || '0';
    if (flg === '0') flg = txt('[data-e2e="following-count"]') || '0';
    if (lk === '0') lk = txt('[data-e2e="likes-count"]') || '0';
    if (!bio) bio = txt('[data-e2e="user-bio"]') || '';
    var cards = document.querySelectorAll('[data-e2e="user-post-item"], [data-e2e="search_top-item"], a[href*="/video/"]');
    for (var j=0; j<cards.length; j++) {
      var c = cards[j], la = c.tagName==='A' ? c : c.querySelector('a[href*="/video/"]');
      if (!la) continue;
      var lh = la.href || '', lm = lh.match(/\/video\/(\d+)/), lid = lm ? lm[1] : ('v'+j);
      if (seen[lid]) continue; seen[lid] = true;
      var vEl = c.querySelector('[data-e2e="video-views"], strong');
      var dEl = c.querySelector('[data-e2e="user-post-item-desc"], [data-e2e="search-card-video-caption"]');
      var limg = c.querySelector('img');
      var lt = ((dEl&&dEl.innerText)||(limg&&limg.alt)||la.getAttribute('title')||'').replace(/\s+/g,' ').trim();
      var lv = vEl ? vEl.innerText.trim() : '0';
      vids.push({ id:lid, title:(lt||('Video #'+(vids.length+1))).slice(0,150), views:lv, likes:txt('[data-e2e="like-count"]')||'0', comments:txt('[data-e2e="comment-count"]')||'0', shares:txt('[data-e2e="share-count"]')||'0', saves:txt('[data-e2e="undefined-count"]')||'0', dur:0, sound:'', url:lh });
    }
    var tc = document.querySelectorAll('[data-e2e="comment-level-1"], [data-e2e="comment-text"]');
    for (var k=0; k<tc.length && comms.length<30; k++) {
      var tct = (tc[k].innerText||'').replace(/\s+/g,' ').trim();
      if (tct.length>=3 && comms.indexOf(tct)===-1) comms.push(tct.slice(0,160));
    }
    if (!bio && location.href.indexOf('studio') !== -1) bio = (document.body.innerText||'').replace(/\s+/g,' ').slice(0,700);
  }
  return JSON.stringify({ username:u, followers:fl, following:flg, likes:lk, bio:bio, videos:vids, comments:comms });
})();
"""

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun TikTokScannerScreen(
    mode: ScanMode,
    target: String,
    platform: String = "TikTok",
    isCompetitor: Boolean = false,
    onAccountScanned: (AccountSnapshot) -> Unit,
    onGlobalScanned: (List<GlobalViralItem>) -> Unit,
    onClose: () -> Unit
) {
    val ctx = LocalContext.current
    val isIg = platform.equals("Instagram", true)
    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    var statusText by remember { mutableStateOf("Sayfa yükleniyor... Studio siyah kalırsa '@Profil'e bas.") }
    val cleanTarget = target.trim().removePrefix("@")
    val encodedQ = remember(cleanTarget) { URLEncoder.encode(cleanTarget.ifBlank { "viral psychology facts" }, "UTF-8") }

    val initialUrl = when (mode) {
        ScanMode.LINK -> if (target.trim().startsWith("http")) target.trim() else "https://${target.trim()}"
        ScanMode.GLOBAL -> "https://www.tiktok.com/search/video?q=$encodedQ"
        ScanMode.STUDIO -> if (cleanTarget.isNotEmpty()) "https://www.tiktok.com/@$cleanTarget" else "https://www.tiktok.com/tiktokstudio/content"
        ScanMode.PROFILE -> when {
            isIg && cleanTarget.isNotEmpty() -> "https://www.instagram.com/$cleanTarget/reels/"
            isIg -> "https://www.instagram.com/"
            cleanTarget.isNotEmpty() -> "https://www.tiktok.com/@$cleanTarget"
            else -> "https://www.tiktok.com/"
        }
    }

    Column(Modifier.fillMaxSize().background(Color(0xFF0E0E12))) {
        Row(
            Modifier.fillMaxWidth().background(Color(0xFF1A1A24)).padding(horizontal = 10.dp, vertical = 8.dp),
            Arrangement.SpaceBetween, Alignment.CenterVertically
        ) {
            val hdr = when (mode) {
                ScanMode.GLOBAL -> "🌍 Global Viral Avcısı"
                ScanMode.LINK -> "🔗 Video Klon Tarayıcı"
                ScanMode.STUDIO -> "🎛️ TikTok Röntgen"
                ScanMode.PROFILE -> if (isCompetitor) "Rakip ($platform)" else "📡 $platform Röntgen"
            }
            Text(hdr, color = Color(0xFF08D9D6), fontWeight = FontWeight.Bold, fontSize = 13.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                if (mode == ScanMode.GLOBAL) {
                    TextButton(onClick = { webViewRef?.loadUrl("https://www.tiktok.com/search/video?q=$encodedQ") }) { Text("TikTok", color = Color.White, fontSize = 11.sp) }
                    TextButton(onClick = { webViewRef?.loadUrl("https://www.youtube.com/results?search_query=$encodedQ+%23shorts") }) { Text("Shorts", color = Color(0xFFFFC93C), fontSize = 11.sp) }
                } else if (mode == ScanMode.PROFILE || mode == ScanMode.STUDIO) {
                    if (isIg && cleanTarget.isNotEmpty()) {
                        TextButton(onClick = { webViewRef?.loadUrl("https://www.instagram.com/$cleanTarget/reels/") }) { Text("Reels", color = Color.White, fontSize = 11.sp) }
                    } else if (!isIg) {
                        if (cleanTarget.isNotEmpty()) TextButton(onClick = { webViewRef?.loadUrl("https://www.tiktok.com/@$cleanTarget") }) { Text("@Profil", color = Color.White, fontSize = 11.sp) }
                        TextButton(onClick = { webViewRef?.loadUrl("https://www.tiktok.com/tiktokstudio/content") }) { Text("Studio", color = Color(0xFF08D9D6), fontSize = 11.sp) }
                    }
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
                    settings.loadWithOverviewMode = true
                    settings.useWideViewPort = true
                    settings.mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
                    settings.mediaPlaybackRequiresUserGesture = false
                    settings.userAgentString = "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/128.0.0.0 Mobile Safari/537.36"
                    CookieManager.getInstance().setAcceptCookie(true)
                    CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
                    webChromeClient = WebChromeClient()
                    webViewClient = object : WebViewClient() {
                        override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                            val u = request?.url?.toString() ?: return false
                            return !(u.startsWith("http://") || u.startsWith("https://"))
                        }
                        override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                            view?.evaluateJavascript(HOOK_JS, null)
                        }
                        override fun onPageFinished(view: WebView?, url: String?) {
                            view?.evaluateJavascript(HOOK_JS, null)
                            statusText = "Hazır: 'Daha Fazla' ile kaydırıp 'Derin Tara'ya bas."
                        }
                    }
                    loadUrl(initialUrl)
                    webViewRef = this
                }
            }
        )
        Row(Modifier.fillMaxWidth().background(Color(0xFF1A1A24)).padding(10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(
                onClick = {
                    webViewRef?.evaluateJavascript(HOOK_JS, null)
                    webViewRef?.evaluateJavascript("window.scrollBy(0, 1500);", null)
                    statusText = "Kaydırıldı, yeni video metrikleri yakalanıyor..."
                },
                modifier = Modifier.weight(1f), shape = RoundedCornerShape(10.dp)
            ) { Text("⬇️ Daha Fazla", color = Color.White, fontSize = 12.sp) }
            Button(
                onClick = {
                    val wv = webViewRef ?: return@Button
                    statusText = "Tüm butonlar ve metrikler okunuyor..."
                    wv.evaluateJavascript(EXTRACT_JS) { raw ->
                        try {
                            if (raw.isNullOrBlank() || raw == "null") throw Exception("Boş")
                            val o = JSONObject(JSONTokener(raw).nextValue()?.toString() ?: "{}")
                            val uname = o.optString("username").ifBlank { cleanTarget.ifBlank { platform.lowercase() } }
                            val fl = ProStorage.parseCount(o.optString("followers", "0"))
                            val flg = ProStorage.parseCount(o.optString("following", "0"))
                            val lk = ProStorage.parseCount(o.optString("likes", "0"))
                            val bio = o.optString("bio", "")
                            val arr = o.optJSONArray("videos")
                            val vids = mutableListOf<VideoItem>()
                            if (arr != null) {
                                for (i in 0 until arr.length()) {
                                    val v = arr.getJSONObject(i)
                                    vids.add(VideoItem(
                                        id = v.optString("id"), title = v.optString("title"),
                                        views = ProStorage.parseCount(v.optString("views", "0")),
                                        likes = ProStorage.parseCount(v.optString("likes", "0")),
                                        comments = ProStorage.parseCount(v.optString("comments", "0")),
                                        shares = ProStorage.parseCount(v.optString("shares", "0")),
                                        saves = ProStorage.parseCount(v.optString("saves", "0")),
                                        durationSec = v.optInt("dur", 0), sound = v.optString("sound", ""),
                                        url = v.optString("url", "")
                                    ))
                                }
                            }
                            val cArr = o.optJSONArray("comments")
                            val comms = mutableListOf<String>()
                            if (cArr != null) for (i in 0 until cArr.length()) cArr.optString(i).takeIf { it.isNotBlank() }?.let { comms.add(it) }

                            if (mode == ScanMode.GLOBAL || mode == ScanMode.LINK) {
                                val gList = vids.sortedByDescending { it.views + it.likes * 4 + it.shares * 10 }.take(15).map { v ->
                                    GlobalViralItem(v.id, v.title, v.views, v.likes, v.comments, v.shares, v.saves, cleanTarget, if (mode == ScanMode.LINK) "KlonLink" else "Global", v.url, comms.take(10))
                                }
                                if (gList.isEmpty() && comms.isEmpty()) {
                                    Toast.makeText(ctx, "Henüz video yakalanmadı; sayfayı kaydırıp tekrar dene.", Toast.LENGTH_LONG).show()
                                } else {
                                    onGlobalScanned(gList.ifEmpty { listOf(GlobalViralItem("link_${System.currentTimeMillis()}", bio.ifBlank { cleanTarget }, 0, 0, 0, 0, 0, cleanTarget, "KlonLink", initialUrl, comms.take(15))) })
                                }
                            } else {
                                if (fl == 0L && vids.isEmpty() && bio.isBlank()) {
                                    Toast.makeText(ctx, "Sayfa tam yüklenmedi; '@Profil'e basıp dene.", Toast.LENGTH_LONG).show()
                                } else {
                                    onAccountScanned(ProStorage.analyzeSnapshot(uname, fl, flg, lk, bio, vids, platform, comms))
                                }
                            }
                        } catch (_: Exception) {
                            Toast.makeText(ctx, "Tarama okunamadı, tekrar dene.", Toast.LENGTH_LONG).show()
                        }
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFF2E63)),
                modifier = Modifier.weight(1.3f), shape = RoundedCornerShape(10.dp)
            ) { Text("📡 Derin Tara", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp) }
        }
    }
}
// SON

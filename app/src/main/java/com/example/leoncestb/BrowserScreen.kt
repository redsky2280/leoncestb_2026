package com.example.leoncestb

import android.app.DownloadManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.os.Build
import android.util.Log
import android.webkit.CookieManager
import android.webkit.DownloadListener
import android.webkit.JavascriptInterface
import android.webkit.URLUtil
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.Image
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.layout.heightIn
import androidx.compose.animation.core.animateFloat
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import kotlinx.coroutines.launch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayInputStream
import java.net.URLEncoder
import java.text.DateFormat
import java.util.Date
import java.util.Locale
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.ScrollState
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.composed
import androidx.compose.runtime.mutableStateMapOf
import android.os.SystemClock
import android.view.MotionEvent
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.ui.geometry.CornerRadius
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.foundation.Canvas
import kotlinx.coroutines.delay
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.zIndex
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.ui.text.font.FontFamily

private const val CURSOR_STEP = 36f

/** The page's poster image: the video's poster attribute, or the page's og:image / twitter:image. */
private const val POSTER_JS = "(function(){var v=document.querySelector('video');if(v&&v.poster)return v.poster;var m=document.querySelector(\"meta[property='og:image']\")||document.querySelector(\"meta[name='twitter:image']\");if(m&&m.content)return m.content;return '';})();"

/** Turns the script's answer into a full http(s) address, or "" when there is none. */
private fun resolvePoster(raw: String, pageUrl: String): String {
    val value = raw.trim().removeSurrounding("\"")
    if (value.isBlank() || value == "null") return ""
    return runCatching { java.net.URI(pageUrl).resolve(value).toString() }.getOrNull()
        ?.takeIf { it.startsWith("http") }.orEmpty()
}

/** Reports how far the page window and its most-scrolled box are scrolled (for the scroll debug readout). */
private const val DEBUG_SCROLL_JS = "(function(){var w=Math.round(window.scrollY||document.documentElement.scrollTop||0);var best=null,bv=0;var all=document.querySelectorAll('*');for(var i=0;i<all.length;i++){var e=all[i];if(e.scrollTop>bv){bv=e.scrollTop;best=e;}}var name='none';if(best){var c=best.className;name=best.tagName+'.'+(typeof c==='string'?c:'').slice(0,40);}var vv=window.visualViewport;var z=vv?('  zoom='+vv.scale.toFixed(2)+' vvTop='+Math.round(vv.offsetTop)):'';return 'window='+w+'  inner='+Math.round(bv)+'  '+name+z;})();"

/** Scrolls the page window and every scrolled box inside the page back to the very top. */
private const val SCROLL_TOP_JS = "(function(){function toTop(){try{window.scrollTo(0,0);}catch(e){}var root=document.scrollingElement||document.documentElement;if(root)root.scrollTop=0;if(document.body)document.body.scrollTop=0;var all=document.querySelectorAll('*');for(var i=0;i<all.length;i++){var e=all[i];if(e.scrollTop>0)e.scrollTop=0;}}toTop();var n=0;var t=setInterval(function(){toTop();if(++n>=6)clearInterval(t);},250);return 'top';})()"

/** True when a large floating box (at least 15% of the screen) covers the page. */
private const val DETECT_POPUP_JS = """
(function(){
  var best=null,area=0,vw=innerWidth,vh=innerHeight;
  var els=document.querySelectorAll('body *');
  for(var i=0;i<els.length;i++){
    var el=els[i],cs=getComputedStyle(el);
    if(cs.position!=='fixed'&&cs.position!=='absolute')continue;
    if(!(parseInt(cs.zIndex,10)>=10||el.getAttribute('role')==='dialog'||el.getAttribute('aria-modal')==='true'||(cs.position!=='static'&&(cs.zIndex||'')!=='auto')))continue;
    if(cs.display==='none'||cs.visibility==='hidden')continue;
    var r=el.getBoundingClientRect();
    if(r.width<=0||r.height<=0)continue;
    var a=r.width*r.height;
    if(a>area){area=a;best=el;}
  }
  return !!best && area>=0.04*vw*vh;
})()
"""

/** Presses the pop-up's own close control if it has one; otherwise removes the pop-up box. */
private const val CLOSE_POPUP_JS = """
(function(){
  var best=null,area=0,vw=innerWidth,vh=innerHeight;
  var els=document.querySelectorAll('body *');
  for(var i=0;i<els.length;i++){
    var el=els[i],cs=getComputedStyle(el);
    if(cs.position!=='fixed'&&cs.position!=='absolute')continue;
    if(!(parseInt(cs.zIndex,10)>=10||el.getAttribute('role')==='dialog'||el.getAttribute('aria-modal')==='true'||(cs.position!=='static'&&(cs.zIndex||'')!=='auto')))continue;
    if(cs.display==='none'||cs.visibility==='hidden')continue;
    var r=el.getBoundingClientRect();
    if(r.width<=0||r.height<=0)continue;
    var a=r.width*r.height;
    if(a>area){area=a;best=el;}
  }
  if(!best||area<0.04*vw*vh)return 'none';
  var cands=best.querySelectorAll('button,a,div,span,i,svg,img');
  for(var j=0;j<cands.length;j++){
    var c=cands[j];
    var t=(c.innerText||'').trim();
    var lab=(c.getAttribute('aria-label')||'')+' '+(c.getAttribute('class')||'')+' '+(c.id||'');
    if(/^(x|\u00d7|\u2715|\u2716|close|skip|no thanks|cancel|not now|later)$/i.test(t)||/close|dismiss|skip|cancel/i.test(lab)){
      c.click();
      return 'clicked';
    }
  }
  best.remove();
  return 'removed';
})()
"""

/** Full-screen flag for the browser: while it is open, the app hides its side menu and header. */
object BrowserFullscreen {
    var active by mutableStateOf(false)
}

/** Where each browser button and card is on screen, and what pressing it does, so the remote cursor can press it. */
object BrowserCursor {
    val rects = mutableStateMapOf<Any, Rect>()
    val actions = HashMap<Any, () -> Unit>()
}

/** Makes a button or card pressable by the remote cursor, as well as by focus and touch. */
fun Modifier.cursorTarget(enabled: Boolean = true, onClick: () -> Unit): Modifier = composed {
    val key = remember { Any() }
    if (enabled) BrowserCursor.actions[key] = onClick else BrowserCursor.actions.remove(key)
    DisposableEffect(key) {
        onDispose { BrowserCursor.rects.remove(key); BrowserCursor.actions.remove(key) }
    }
    this.onGloballyPositioned { coords ->
        if (enabled) {
            BrowserCursor.rects[key] = Rect(coords.positionInRoot(), Size(coords.size.width.toFloat(), coords.size.height.toFloat()))
        } else {
            BrowserCursor.rects.remove(key)
        }
    }
}

/** Ad blocking switch (☰ menu): on by default. Controls pop-up removal, ad-host blocking and ad-box hiding. */
object BrowserSettings {
    var blockAds by mutableStateOf(true)
    /** TV edge margin (☰ menu): off by default; remembered between sessions. */
    var tvMargin by mutableStateOf(false)
    /** Desktop site (☰ menu): off by default; remembered between sessions and used by every tab. */
    var desktopSite by mutableStateOf(false)
    /** Auto take-over (☰ menu): off by default; remembered. On sends a page's first detected video straight to the built-in player. */
    var autoTakeOver by mutableStateOf(false)
    /** Websites where ads are allowed (☰ "Ads on this site"); remembered. Ad blocking stays on everywhere else. */
    var adsAllowedSites by mutableStateOf(emptySet<String>())
    /** Page zoom in percent (A− / A+ buttons on the page): 100 by default; remembered. */
    var pageZoom by mutableIntStateOf(100)
    /** Auto-hide toolbar (☰ menu): on by default; remembered. The toolbar slides away while browsing with the pointer. */
    var autoHideToolbar by mutableStateOf(true)
}

/** Where the built-in player stopped (milliseconds), reported by MainActivity when the player closes. -1 = not known. */
object BrowserResume {
    @Volatile var positionMs: Long = -1L
}

/** Ad and pop-up remover (Block ads: On). Runs on every page, from the moment it starts loading, for as long as it is open.
 *  1. Large floating boxes: removed, or their own close control is pressed when they are part of the site.
 *  2. Small floating ads (bubbles, corner boxes, fake notifications): removed, together with their close mark.
 *  3. Anything removed once is also hidden by a style rule, so it does not flash back when the ad script adds it again. */
private const val AUTO_POPUP_JS = """
(function(){
  if(window.__leonceAutoPopup)return;
  window.__leonceAutoPopup=true;
  var MAXZ=2147480000;
  var CLOSE_TEXT=/^(x|\u00d7|\u2715|\u2716|\u2573|\u2a2f|close|skip|no thanks|cancel|not now|later)${'$'}/i;
  function base(h){h=(h||'').toLowerCase();var p=h.split('.');return p.length>2?p.slice(-2).join('.'):h;}
  var site=base(location.hostname);
  function third(u){
    if(!u)return false;
    try{var x=new URL(u,location.href);if(x.protocol!=='http:'&&x.protocol!=='https:')return false;return base(x.hostname)!==site;}catch(e){return false;}
  }
  function frames(el){return el.tagName==='IFRAME'?[el]:el.querySelectorAll('iframe');}
  function isPlayer(el){
    if(el.tagName==='VIDEO'||el.querySelector('video'))return true;
    var f=frames(el);
    for(var i=0;i<f.length;i++){if(f[i].hasAttribute('allowfullscreen')||/fullscreen/i.test(f[i].getAttribute('allow')||''))return true;}
    return false;
  }
  function adFrame(el){
    var f=frames(el);
    for(var i=0;i<f.length;i++){var u=f[i].getAttribute('src')||'';if(!u||u==='about:blank'||/^javascript:/i.test(u)||third(u))return true;}
    return false;
  }
  function adLink(el){
    var a=el.tagName==='A'?[el]:el.querySelectorAll('a[href]');
    for(var i=0;i<a.length;i++){if(third(a[i].getAttribute('href')))return true;}
    var m=el.tagName==='IMG'?[el]:el.querySelectorAll('img');
    for(var j=0;j<m.length;j++){if(third(m[j].currentSrc||m[j].getAttribute('src')))return true;}
    return false;
  }
  function hasPicture(el,cs){
    if(cs.backgroundImage&&cs.backgroundImage!=='none')return true;
    return el.tagName==='IMG'||el.tagName==='CANVAS'||!!el.querySelector('img,picture,canvas');
  }
  var hidden={};
  var sheet=null;
  function hideRule(el){
    var sel='';
    if(el.id&&/^[A-Za-z][\w-]*${'$'}/.test(el.id))sel='#'+el.id;
    else{
      var c=(typeof el.className==='string'?el.className:'').trim().split(/\s+/).filter(function(k){return /^[A-Za-z][\w-]*${'$'}/.test(k);});
      if(c.length)sel=el.tagName.toLowerCase()+'.'+c.join('.');
      // A class rule is used only when nothing else on the page carries the same classes, so page content is never hidden by it.
      try{if(sel&&document.querySelectorAll(sel).length>1)sel='';}catch(e){sel='';}
    }
    if(!sel||hidden[sel])return;
    hidden[sel]=true;
    try{
      if(!sheet||!sheet.isConnected){sheet=document.createElement('style');sheet.setAttribute('data-leonce','ads');(document.head||document.documentElement).appendChild(sheet);}
      sheet.textContent+=sel+'{display:none!important;visibility:hidden!important;pointer-events:none!important;}';
    }catch(e){}
  }
  function kill(el){
    var target=el;
    // An ad placed inside an empty holder: the holder goes too, so its close mark does not stay behind.
    while(target.parentElement&&target.parentElement!==document.body&&target.parentElement!==document.documentElement){
      var pr=target.parentElement.getBoundingClientRect();
      if(pr.width*pr.height>0)break;
      target=target.parentElement;
    }
    hideRule(target);
    report(target);
    try{target.remove();}catch(e){}
  }
  // Each different ad box is counted once, however often the site puts it back.
  var counted={};
  function report(el){
    var sig=(el.tagName+'#'+(el.id||'')+'.'+(typeof el.className==='string'?el.className:'')).replace(/[0-9]+/g,'');
    if(counted[sig])return;
    counted[sig]=true;
    try{LeonceMagnet.ad();}catch(e){}
  }
  function findClose(el){
    var cands=el.querySelectorAll('button,a,div,span,i,svg,img');
    for(var j=0;j<cands.length;j++){
      var c=cands[j];
      var t=(c.innerText||'').trim();
      var lab=(c.getAttribute('aria-label')||'')+' '+(c.getAttribute('class')||'')+' '+(c.id||'');
      if(CLOSE_TEXT.test(t)||/close|dismiss|skip|cancel/i.test(lab))return c;
    }
    return null;
  }
  function check(el,vw,vh){
    do{
      if(!el.isConnected)continue;
      var tag=el.tagName;
      if(tag==='HTML'||tag==='HEAD'||tag==='BODY'||tag==='SCRIPT'||tag==='STYLE'||tag==='LINK'||tag==='META'||tag==='TITLE')continue;
      var cs=getComputedStyle(el);
      var pos=cs.position;
      if(pos!=='fixed'&&pos!=='absolute')continue;
      if(cs.display==='none'||cs.visibility==='hidden')continue;
      var z=parseInt(cs.zIndex,10);
      var hasZ=!isNaN(z);
      var dialog=el.getAttribute('role')==='dialog'||el.getAttribute('aria-modal')==='true';
      var r=el.getBoundingClientRect();
      var area=r.width*r.height;
      if(area>=0.04*vw*vh){
        // Large floating box.
        if(!(hasZ||dialog))continue;
        if(el.querySelectorAll('a').length>40)continue;
        if(isPlayer(el))continue;
        if(adFrame(el)||(hasZ&&z>=MAXZ)){kill(el);continue;}
        var close=findClose(el);
        if(el.getAttribute('data-leonce-swept')==='1'){el.remove();continue;}
        report(el);
        if(close){el.setAttribute('data-leonce-swept','1');close.click();}else{el.remove();}
        continue;
      }
      // Small floating ad: a bubble, corner box or fake notification that stays on screen while the page scrolls.
      if(pos!=='fixed'||!hasZ)continue;
      if(r.width<16||r.height<16)continue;
      if(isPlayer(el))continue;
      var text=(el.innerText||'').trim();
      var ad=false;
      if(z>=MAXZ)ad=true;
      else if(adFrame(el)||el.shadowRoot)ad=true;
      else if(z>=100&&adLink(el))ad=true;
      else if(z>=9999&&text.length<=3&&(hasPicture(el,cs)||(cs.animationName&&cs.animationName!=='none')))ad=true;
      else if(z>=9999&&CLOSE_TEXT.test(text)&&r.width<=64&&r.height<=64)ad=true;
      if(ad)kill(el);
    }while(false);
  }
  function sweep(){
    var vw=innerWidth,vh=innerHeight;
    var els=document.querySelectorAll('*');
    for(var i=0;i<els.length;i++)check(els[i],vw,vh);
  }
  // Boxes a script adds to the page are checked the moment they are added, before they are drawn.
  function added(list){
    var vw=innerWidth,vh=innerHeight;
    for(var i=0;i<list.length;i++){
      // A box already on the page that is restyled into a floating ad is checked straight away too.
      if(list[i].type==='attributes'){try{check(list[i].target,vw,vh);}catch(e){}continue;}
      var nodes=list[i].addedNodes;
      for(var j=0;j<nodes.length;j++){
        var n=nodes[j];
        if(n.nodeType!==1)continue;
        try{
          var inner=n.querySelectorAll('*');
          check(n,vw,vh);
          if(inner.length<=200)for(var k=0;k<inner.length;k++)check(inner[k],vw,vh);
        }catch(e){}
      }
    }
    soon();
  }
  var timer=0,last=0;
  function soon(){
    if(timer)return;
    var wait=Math.max(250,1000-(Date.now()-last));
    timer=setTimeout(function(){timer=0;last=Date.now();try{sweep();}catch(e){}},wait);
  }
  soon();
  setInterval(soon,2000);
  document.addEventListener('DOMContentLoaded',soon);
  try{new MutationObserver(added).observe(document.documentElement,{childList:true,subtree:true,attributes:true,attributeFilter:['style','class']});}catch(e){}
})();
"""

private val BrowserBackground = Color(0xFF07090D)
private val BrowserPanel = Color(0xFF111722)
private val BrowserPanel2 = Color(0xFF192331)
private val BrowserAccent = Color(0xFFFFD21F)
private val BrowserText = Color(0xFFF5F7FB)
private val BrowserMuted = Color(0xFF9BA8BC)
private val BrowserError = Color(0xFFFF7474)

private data class BrowserBookmark(val title: String, val url: String, val added: Long)
private data class BrowserHistory(val title: String, val url: String, val visited: Long)
private data class DetectedMagnet(
    val title: String,
    val url: String,
    val thumbnailUrl: String = "",
    val runtime: String = "",
    val plot: String = ""
)

/** A video stream URL sniffed from the page (HLS/DASH/MP4), offered to the built-in player. */
private data class StreamFound(val url: String, val referer: String) {
    private val parsed: Uri? get() = runCatching { Uri.parse(url) }.getOrNull()
    val host: String get() = parsed?.host.orEmpty()
    val path: String get() = parsed?.path.orEmpty()
    /** The same video asked for again (new token, new range) counts as one stream. */
    val key: String get() = host + path
    /** True when the stream can carry several picture qualities (an HLS or DASH list). */
    val hasQualities: Boolean get() = kind == "HLS" || kind == "DASH"
    /** Short name of the stream type, shown on its badge. */
    val kind: String get() {
        val p = path.lowercase(Locale.US)
        return when {
            p.contains(".m3u8") -> "HLS"
            p.contains(".mpd") -> "DASH"
            p.contains(".mkv") -> "MKV"
            p.contains(".webm") -> "WEBM"
            p.contains(".mov") -> "MOV"
            else -> "MP4"
        }
    }
}

private data class BrowserWebsiteShortcut(
    val icon: String,
    val title: String,
    val url: String,
    val subtitle: String
)

private val browserWebsiteShortcuts = listOf(
    BrowserWebsiteShortcut("▣", "Movies New Released", "https://1moreseed.org/movies?order_by=released", "Recently released movies"),
    BrowserWebsiteShortcut("▤", "TV Series Recently Aired", "https://1moreseed.org/series?", "Recently aired series"),
    BrowserWebsiteShortcut("◈", "Galaxy HD New Movies", "https://torrentgalaxy.info/get-posts/category:Movies:year_min:2025:nocam:1:order:-a/", "Galaxy HD movie releases"),
    BrowserWebsiteShortcut("◉", "Galaxy HD New Series", "https://torrentgalaxy.info/get-posts/category:TV#results", "Galaxy HD TV releases")
)

private class BrowserTab(val id: Int, initialUrl: String) {
    var webView: WebView? = null
    var url: String = initialUrl
    var title: String = "New tab"
    var progress: Int = 0
    /** The tab whose link opened this one (0 = opened by the user). Back at this tab's first page returns there. */
    var openerId: Int = 0
    /** Video streams caught on this tab's current page, in the order they were found. */
    val streams = mutableStateListOf<StreamFound>()
    /** Streams of this page judged to be short clips (adverts, previews), by stream key. Auto play skips them. */
    val shortClips = mutableStateMapOf<String, Boolean>()
    /** True once Auto play has sent a video of this page to the player; it does not do so again until another page opens. */
    var autoDone = false
    /** Ads and pop-ups stopped on this tab's current page. */
    val blocked = mutableIntStateOf(0)
}

/** Tells Watch It whether its browser is open. Kept outside the screen so the browser is still open after the player closes. */
object WatchItBrowser {
    var open by mutableStateOf(false)
}

/** The browser's tabs and pages. They live here, not in the screen, so they survive while the built-in player is on top. */
private object BrowserSession {
    val tabs = mutableStateListOf(BrowserTab(1, ""))
    val nextTabId = mutableIntStateOf(2)
    val activeId = mutableIntStateOf(1)
    val address = mutableStateOf("")
    val showHome = mutableStateOf(true)
    /** True while the built-in player has taken over: the pages are paused and kept, not closed. */
    var keep = false
    /** The tab whose page video was handed to the built-in player (0 = none). On return that video continues where the player stopped. */
    var resumeTabId = 0
    /** When the browser last came back from the player. Auto take-over waits a moment after this, so it cannot loop. */
    var returnedAt = 0L

    // The pages report to whichever browser screen is on display now.
    var changed: () -> Unit = {}
    var state: (Int, String) -> Unit = { _, _ -> }
    var magnet: (String) -> Unit = {}
    var shelf: (List<DetectedMagnet>) -> Unit = {}
    var stream: (Int, String, String) -> Unit = { _, _, _ -> }
    var newTab: (String) -> Unit = {}

    /** Closes every page and starts again with one empty tab. */
    fun close() {
        tabs.forEach { t ->
            t.webView?.let { web ->
                runCatching {
                    (web.parent as? android.view.ViewGroup)?.removeView(web)
                    web.stopLoading()
                    web.destroy()
                }
            }
            t.webView = null
        }
        tabs.clear()
        tabs.add(BrowserTab(1, ""))
        nextTabId.intValue = 2
        activeId.intValue = 1
        address.value = ""
        showHome.value = true
        keep = false
        resumeTabId = 0
    }
}

/** Pauses every video and sound in the page (and in frames of the same site), so only the built-in player plays. */
private const val STOP_MEDIA_JS =
    "(function(){function stop(d){try{var m=d.querySelectorAll('video,audio');for(var i=0;i<m.length;i++){try{m[i].__leonceWasPlaying=!m[i].paused;m[i].pause();}catch(e){}}" +
    "var f=d.querySelectorAll('iframe');for(var j=0;j<f.length;j++){try{if(f[j].contentDocument)stop(f[j].contentDocument);}catch(e){}}}catch(e){}}stop(document);})()"

private object BrowserStore {
    private const val PREFS = "leoncestb_browser"
    private const val BOOKMARKS = "bookmarks"
    private const val HISTORY = "history"
    private const val RECORD_HISTORY = "record_history"

    fun recordHistory(context: Context, title: String, url: String) {
        if (!context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(RECORD_HISTORY, true)) return
        val list = loadHistory(context).filterNot { it.url == url }.toMutableList()
        list.add(0, BrowserHistory(title.ifBlank { url }, url, System.currentTimeMillis()))
        saveHistory(context, list.take(200))
    }

    fun loadHistory(context: Context): List<BrowserHistory> = try {
        val array = JSONArray(context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(HISTORY, "[]"))
        (0 until array.length()).map { i ->
            val o = array.getJSONObject(i)
            BrowserHistory(o.optString("title"), o.optString("url"), o.optLong("visited"))
        }
    } catch (_: Throwable) { emptyList() }

    fun saveHistory(context: Context, list: List<BrowserHistory>) {
        val array = JSONArray()
        list.forEach { array.put(JSONObject().apply { put("title", it.title); put("url", it.url); put("visited", it.visited) }) }
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(HISTORY, array.toString()).apply()
    }

    fun loadBookmarks(context: Context): List<BrowserBookmark> = try {
        val array = JSONArray(context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(BOOKMARKS, "[]"))
        (0 until array.length()).map { i ->
            val o = array.getJSONObject(i)
            BrowserBookmark(o.optString("title"), o.optString("url"), o.optLong("added"))
        }
    } catch (_: Throwable) { emptyList() }

    fun saveBookmarks(context: Context, list: List<BrowserBookmark>) {
        val array = JSONArray()
        list.forEach { array.put(JSONObject().apply { put("title", it.title); put("url", it.url); put("added", it.added) }) }
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(BOOKMARKS, array.toString()).apply()
    }

    fun setRecordHistory(context: Context, enabled: Boolean) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean(RECORD_HISTORY, enabled).apply()
    }
}

private fun displayUrl(input: String): String {
    val value = input.trim()
    if (value.isEmpty()) return "https://www.google.com"
    if (value.startsWith("http://", true) || value.startsWith("https://", true)) return value
    if (value.contains(" ") || !value.contains(".")) {
        return "https://www.google.com/search?q=" + URLEncoder.encode(value, "UTF-8")
    }
    return "https://$value"
}

private fun isWebUrl(url: String): Boolean = url.startsWith("http://", true) || url.startsWith("https://", true)

/** Advertising, pop-up and tracking hosts. Requests, page jumps and new windows to these are stopped while Block ads is On. */
private val AD_HOSTS = listOf(
    "doubleclick.net", "googlesyndication.com", "googletagservices.com", "googleadservices.com", "adservice.google.com", "imasdk.googleapis.com",
    "adnxs.com", "advertising.com", "adsrvr.org", "adform.net", "scorecardresearch.com", "taboola.com", "outbrain.com", "revcontent.com", "mgid.com",
    "criteo.com", "criteo.net", "pubmatic.com", "rubiconproject.com", "openx.net", "smartadserver.com", "amazon-adsystem.com", "media.net", "zedo.com",
    "popads.net", "popcash.net", "popmyads.com", "poptm.com", "popunder.net", "ad-maven.net", "admaven.com", "adcash.com", "adskeeper.com", "adskeeper.co.uk",
    "propellerads.com", "propellerclick.com", "propu.sh", "monetag.com", "onclickads.net", "onclkds.com", "onclickmax.com", "onclasrv.com", "pushwhy.com",
    "adsterra.com", "adsterratools.com", "hilltopads.net", "hilltopads.com", "clickadu.com", "clickadu.net", "clickaine.com", "exoclick.com", "exosrv.com", "exdynsrv.com",
    "juicyads.com", "trafficjunky.net", "trafficjunky.com", "trafficstars.com", "tsyndicate.com", "trafficfactory.biz", "adxpansion.com", "plugrush.com", "ero-advertising.com",
    "a-ads.com", "bidvertiser.com", "richads.com", "richpush.co", "evadav.com", "galaksion.com", "adspyglass.com", "yllix.com", "ad.plus", "kadam.net",
    "pushengage.com", "push.house", "megapu.sh", "notix.io", "notix.co", "pushnami.com", "subscribers.com", "izooto.com", "sendpulse.com", "aimtell.com",
    "coinzilla.io", "coinzillatag.com", "bitmedia.io", "cointraffic.io", "adbtc.top",
    "highperformanceformat.com", "highrevenuegate.com", "highcpmgate.com", "highcpmrevenuegate.com", "effectivegatecpm.com", "profitablegatecpm.com", "profitabledisplaynetwork.com",
    "toprevenuegate.com", "topcreativeformat.com", "alternativecpmgate.com", "effectiveratecpm.com", "profitableratecpm.com", "displaycontentnetwork.com",
    "glizauvo.net", "whoursie.com", "thubanoa.com", "alwingulla.com", "ofgogoatan.com", "aclib.net", "acscdn.com", "acint.net", "adcashcdn.com",
    "intellipopup.com", "betterads.co", "adblockanalytics.com", "histats.com", "mc.yandex.ru", "an.yandex.ru", "disqusads.com", "adsco.re", "adscore.com"
)

private fun blockedHost(url: String): Boolean {
    val host = runCatching { Uri.parse(url).host?.lowercase(Locale.US).orEmpty() }.getOrDefault("")
    if (host.isBlank()) return false
    val blocked = AD_HOSTS
    return blocked.any { host == it || host.endsWith(".$it") }
}

private const val BROWSER_LOG_TAG = "LeonceBrowser"

/** True when a request URL looks like a video stream rather than a web page. */
private fun isMediaRequest(url: String): Boolean {
    if (url.startsWith("blob:", true)) return false
    val path = runCatching { Uri.parse(url).path?.lowercase(Locale.US).orEmpty() }.getOrDefault("")
    return listOf(".m3u8", ".mpd", ".mp4", ".mkv", ".webm", ".mov").any { path.contains(it) }
}

private fun magnetDisplayTitle(uri: String): String {
    val encoded = runCatching { Uri.parse(uri).getQueryParameter("dn") }.getOrNull().orEmpty()
    if (encoded.isNotBlank()) return encoded.replace(Regex("[._]+"), " ").trim()
    val hash = Regex("btih:([A-Za-z0-9]+)", RegexOption.IGNORE_CASE).find(uri)?.groupValues?.getOrNull(1).orEmpty()
    return if (hash.isNotBlank()) "Magnet ${hash.take(10)}" else "Detected magnet"
}

private fun desktopUserAgent(): String =
    "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Safari/537.36"

/** The normal (mobile) identity: the device's own WebView user agent, presented as Chrome. */
private fun mobileUserAgent(context: Context): String =
    WebSettings.getDefaultUserAgent(context).replace("; wv", "", ignoreCase = true)

/** Width, in page pixels, that sites are laid out at in Desktop site mode. Wide enough for the full computer layout and top menu. */
private const val DESKTOP_PAGE_WIDTH = 1280

/** Desktop site: replaces the page's "fit to phone width" instruction with a fixed computer width,
 *  and keeps it that way if the site rewrites it later. */
private fun desktopViewportJs(): String {
    // Zoom in Desktop site: the page is laid out narrower (or wider), so everything gets bigger (or smaller) and still fits the screen.
    val width = (DESKTOP_PAGE_WIDTH * 100 / BrowserSettings.pageZoom.coerceIn(50, 200))
    return "(function(){window.__leonceW='width=" + width + "';" +
        "function fix(){var W=window.__leonceW;var h=document.head||document.documentElement;if(!h)return;" +
        "var ms=document.querySelectorAll('meta[name=viewport]');var m=ms[0];" +
        "for(var i=1;i<ms.length;i++){if(ms[i].parentNode)ms[i].parentNode.removeChild(ms[i]);}" +
        "if(!m){m=document.createElement('meta');m.setAttribute('name','viewport');h.appendChild(m);}" +
        "if(m.getAttribute('content')!==W)m.setAttribute('content',W);}" +
        "fix();if(window.__leonceDesktop)return;window.__leonceDesktop=true;" +
        "document.addEventListener('DOMContentLoaded',fix);" +
        "try{new MutationObserver(fix).observe(document.documentElement,{childList:true,subtree:true,attributes:true,attributeFilter:['content']});}catch(e){}" +
        "})()"
}

/** Applies the page zoom to one tab. Normal layout: text size. Desktop site: the width the page is laid out at. */
private fun applyPageZoom(web: WebView) {
    val zoom = BrowserSettings.pageZoom.coerceIn(50, 200)
    if (BrowserSettings.desktopSite) {
        web.settings.textZoom = 100
        web.evaluateJavascript(desktopViewportJs(), null)
    } else {
        web.settings.textZoom = zoom
    }
}

/** Switches one tab between the computer layout (Desktop site) and the normal layout. */
private fun applyDesktopMode(web: WebView, on: Boolean) {
    web.settings.apply {
        userAgentString = if (on) desktopUserAgent() else mobileUserAgent(web.context)
        // Lets the page be laid out wider than the screen and shrunk to fit, like a computer browser window.
        useWideViewPort = on
        loadWithOverviewMode = on
    }
    applyPageZoom(web)
}

/** Scrolls the page by the given amount in whatever container is actually scrolled:
 *  the window first, then the inner box with the largest scroll offset (many sites scroll a div, not the window). */
private fun scrollPageJs(dy: Int): String =
    "(function(){var d=$dy;var w0=window.scrollY||0;try{window.scrollBy(0,d);}catch(e){}" +
    "if(Math.abs((window.scrollY||0)-w0)>=1)return 'moved';" +
    "var best=null,bv=0,room=null,rv=0;var all=document.querySelectorAll('*');" +
    "for(var i=0;i<all.length;i++){var e=all[i];if(e.scrollHeight<=e.clientHeight+40)continue;" +
    "if(e.scrollTop>bv){bv=e.scrollTop;best=e;}" +
    "if(d>0&&!best){var oy=getComputedStyle(e).overflowY;var r=e.scrollHeight-e.clientHeight;if((oy==='auto'||oy==='scroll')&&r>rv){rv=r;room=e;}}}" +
    "var box=best||room;if(!box)return 'edge';var b0=box.scrollTop;box.scrollTop+=d;" +
    "return Math.abs(box.scrollTop-b0)>=1?'moved':'edge';})()"

/** Brings the page back to its very top: undoes any zoom, resets the WebView's own scroll, then the page's script scroll. */
private fun scrollWebToTop(web: WebView) {
    var n = 0
    while (n++ < 8 && web.zoomOut()) { /* zoom back to the page's normal size so its top strip is not panned off screen */ }
    web.scrollTo(0, 0)
    web.evaluateJavascript(SCROLL_TOP_JS, null)
}

@Composable
fun WatchItBrowserScreen(
    onPlay: (PlaybackRequest) -> Unit,
    onExit: () -> Unit,
    onHome: () -> Unit = onExit,
    onCatchUp: () -> Unit = onHome
) {
    val context = LocalContext.current
    val appContext = context.applicationContext
    val scope = rememberCoroutineScope()
    // Tabs and pages are held by BrowserSession, so they are still here after the built-in player closes.
    val tabs = BrowserSession.tabs
    var nextTabId by BrowserSession.nextTabId
    var activeId by BrowserSession.activeId
    var address by BrowserSession.address
    var homeQuery by remember { mutableStateOf("") }
    var hideShortcutAddress by remember { mutableStateOf(false) }
    var showHome by BrowserSession.showHome
    var progress by remember { mutableIntStateOf(0) }
    var invalidate by remember { mutableIntStateOf(0) }
    var menuOpen by remember { mutableStateOf(false) }
    var fullScreen by remember { mutableStateOf(false) }
    var showTabs by remember { mutableStateOf(false) }
    var showBookmarks by remember { mutableStateOf(false) }
    var showHistory by remember { mutableStateOf(false) }
    var showDownloads by remember { mutableStateOf(false) }
    var showSettings by remember { mutableStateOf(false) }
    var showErrorLog by remember { mutableStateOf(false) }
    var errorLogText by remember { mutableStateOf("") }
    var showMagnetShelf by remember { mutableStateOf(false) }
    // The shelf list shows ten magnets at a time; "Load more" adds the next ten.
    var shelfVisible by remember { mutableIntStateOf(5) }
    // The magnet banner shows for a while when a page has magnets; ⚡ and its Open list button open the list.
    var magnetBanner by remember { mutableStateOf(false) }
    var magnetShelfQuery by remember { mutableStateOf("") }
    fun openShelf() { shelfVisible = 5; showMagnetShelf = true }
    fun closeShelf() { showMagnetShelf = false; shelfVisible = 5; magnetShelfQuery = "" }
    var detectedMagnets by remember { mutableStateOf(emptyList<DetectedMagnet>()) }
    var showMagnet by remember { mutableStateOf<String?>(null) }
    var magnetInfo by remember { mutableStateOf<MagnetInfo?>(null) }
    var magnetBusy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }
    var cameFromShelf by remember { mutableStateOf(false) }
    var swarm by remember { mutableStateOf<SwarmReport?>(null) }
    var swarmChecking by remember { mutableStateOf(false) }
    fun closeConfirm() {
        showMagnet = null
        magnetInfo = null
        error = ""
        if (cameFromShelf) {
            cameFromShelf = false
            showMagnetShelf = true
        }
    }
    var bookmarks by remember { mutableStateOf(BrowserStore.loadBookmarks(appContext)) }
    var history by remember { mutableStateOf(BrowserStore.loadHistory(appContext)) }
    val addressFocus = remember { FocusRequester() }
    val browserPrefs = remember { appContext.getSharedPreferences("leoncestb_browser", Context.MODE_PRIVATE) }
    LaunchedEffect(Unit) {
        BrowserSettings.tvMargin = browserPrefs.getBoolean("tv_margin", false)
        BrowserSettings.autoTakeOver = browserPrefs.getBoolean("auto_take_over", false)
        BrowserSettings.pageZoom = browserPrefs.getInt("page_zoom", 100).coerceIn(50, 200)
        BrowserSettings.autoHideToolbar = browserPrefs.getBoolean("auto_hide_toolbar", true)
        tabs.forEach { t -> t.webView?.let(::applyPageZoom) }
        BrowserSettings.adsAllowedSites = browserPrefs.getStringSet("ads_allowed_sites", emptySet())?.toSet() ?: emptySet()
        val desktop = browserPrefs.getBoolean("desktop_site", false)
        if (desktop != BrowserSettings.desktopSite) {
            BrowserSettings.desktopSite = desktop
            tabs.forEach { t -> t.webView?.let { applyDesktopMode(it, desktop) } }
        }
    }
    // While the browser is open, the app hides its side menu and header (see MainActivity).
    DisposableEffect(Unit) {
        BrowserFullscreen.active = true
        onDispose { BrowserFullscreen.active = false }
    }

    fun changed() { invalidate++ }
    fun activeTab(): BrowserTab? = tabs.firstOrNull { it.id == activeId }
    fun openUrl(url: String) {
        val normalized = displayUrl(url)
        hideShortcutAddress = false
        showHome = false
        // Show the loading bar straight away; the WebView starts the load when it is created if it does not exist yet.
        progress = 5
        activeTab()?.let { it.url = normalized; it.progress = 5; it.webView?.loadUrl(normalized) }
        address = normalized
    }
    fun openShortcut(url: String) {
        openUrl(url)
        hideShortcutAddress = true
        address = ""
    }
    // A link that asks for a new window opens in a new Watch It tab; the page it came from stays open in its own tab.
    fun openInNewTab(url: String) {
        if (tabs.size >= 10) {
            Toast.makeText(appContext, "10 tabs are open, so the link opened in this tab. Close a tab in ▣ to open more.", Toast.LENGTH_LONG).show()
            openUrl(url)
            return
        }
        val tab = BrowserTab(nextTabId++, url)
        tab.progress = 5
        tab.openerId = activeId
        tabs.add(tab); activeId = tab.id; showHome = false; address = url; progress = 5; changed()
        Toast.makeText(appContext, "Opened in a new tab (${tabs.size} open)", Toast.LENGTH_SHORT).show()
    }
    fun requestMagnet(uri: String) {
        if (BrowserMagnetAdapter.isSupported(uri)) showMagnet = uri
        else Toast.makeText(appContext, "Unsupported magnet link", Toast.LENGTH_SHORT).show()
    }

    // Video streams the pages load (HLS/DASH/MP4) are listed per tab. The ▶ toolbar button shows how many the current page has.
    var showStreams by remember { mutableStateOf(false) }
    var streamBanner by remember { mutableStateOf<StreamFound?>(null) }
    var takingOver by remember { mutableStateOf(false) }
    var autoStream by remember { mutableStateOf<StreamFound?>(null) }
    /** The stream is asked for the way the page asked for it: same page address, same browser identity, same cookies. */
    fun streamHeaders(stream: StreamFound): Map<String, String> {
        val headers = LinkedHashMap<String, String>()
        if (isWebUrl(stream.referer)) headers["Referer"] = stream.referer
        runCatching { activeTab()?.webView?.settings?.userAgentString }.getOrNull()?.takeIf { it.isNotBlank() }?.let { headers["User-Agent"] = it }
        runCatching { CookieManager.getInstance().getCookie(stream.url) }.getOrNull()?.takeIf { it.isNotBlank() }?.let { headers["Cookie"] = it }
        return headers
    }
    fun onStreamFound(tabId: Int, url: String, referer: String) {
        val tab = tabs.firstOrNull { it.id == tabId } ?: return
        val found = StreamFound(url, referer)
        if (tab.streams.size >= 15 || tab.streams.any { it.key == found.key }) return
        tab.streams.add(found)
        // The first stream of a page shows the "Stream detected" card. It does not interrupt what the user is doing.
        if (tabId != activeId || showStreams || takingOver || showHome) return
        val justReturned = SystemClock.elapsedRealtime() - BrowserSession.returnedAt < 8000
        if (!BrowserSettings.autoTakeOver || justReturned) {
            if (tab.streams.size == 1) streamBanner = found
            return
        }
        // Auto play streams: each stream is checked first. Short clips (adverts, previews) are skipped;
        // the first full-length or live video of the page goes straight to the built-in player.
        if (tab.autoDone) return
        val headers = streamHeaders(found)
        scope.launch {
            val short = withContext(Dispatchers.IO) { isShortClip(found, headers) }
            if (!tab.streams.contains(found)) return@launch
            if (short) {
                tab.shortClips[found.key] = true
                // Nothing plays by itself for a short clip; the card still offers it.
                if (tab.id == activeId && streamBanner == null && !takingOver && !tab.autoDone) streamBanner = found
                return@launch
            }
            if (tab.autoDone || tab.id != activeId || takingOver || showStreams || showHome) return@launch
            tab.autoDone = true
            streamBanner = null
            autoStream = found
        }
    }
    LaunchedEffect(streamBanner) {
        if (streamBanner != null) { delay(12_000); streamBanner = null }
    }

    /** Hands playback to the built-in player safely: the pages stop playing and are paused first, and are kept for when the player closes. */
    fun handOver(headers: Map<String, String>?, request: () -> PlaybackRequest) {
        if (takingOver) return
        takingOver = true
        showStreams = false
        streamBanner = null
        // Two players decoding at once can exhaust a TV box's video decoders and stop the app, so the page's own video stops first.
        tabs.forEach { t ->
            t.webView?.let { web -> runCatching { web.evaluateJavascript(STOP_MEDIA_JS, null); web.onPause() } }
        }
        BrowserSession.keep = true
        scope.launch {
            // A short wait lets the page release its video decoder before the built-in player asks for one.
            delay(450)
            runCatching {
                if (headers != null) SharedPlayer.setHeaders(headers)
                onPlay(request())
            }.onFailure {
                BrowserSession.keep = false
                takingOver = false
                tabs.forEach { t -> t.webView?.let { web -> runCatching { web.onResume() } } }
                Toast.makeText(appContext, "The built-in player could not start this video.", Toast.LENGTH_LONG).show()
            }
        }
    }
    /** height: the picture quality chosen in the stream list (720, 1080, 2160...), or null for automatic. */
    fun takeOver(stream: StreamFound, height: Int? = null) {
        val tab = activeTab()
        val title = tab?.title?.ifBlank { null } ?: "Stream"
        val headers = streamHeaders(stream)
        // On return, this tab's page video continues from where the player stopped.
        BrowserSession.resumeTabId = tab?.id ?: 0
        BrowserResume.positionMs = -1L
        val start: (String) -> Unit = { poster ->
            WebResume.pending = WebResumePending(stream.url, title, stream.referer, poster)
            android.util.Log.i("WebResume", "stream marked for saving: ${stream.url} title=$title")
            handOver(headers) {
                PlaybackRequest(entries = listOf(PlaylistEntry(title = title) {
                    SharedPlayer.setHeaders(headers)
                    SharedPlayer.pendingVideoHeight = height
                    stream.url
                }), startIndex = 0, player = PlayerChoice.BUILT_IN)
            }
        }
        // The page's own poster image (video poster, or og:image) becomes the card's picture.
        val web = tab?.webView
        if (web == null) start("") else web.evaluateJavascript(POSTER_JS) { raw -> start(resolvePoster(raw, tab?.url.orEmpty())) }
    }
    // Auto play streams: started from here, not from the page's report, so it runs with the screen's own state.
    LaunchedEffect(autoStream) {
        val stream = autoStream ?: return@LaunchedEffect
        autoStream = null
        Toast.makeText(appContext, "Stream detected. Opening the built-in player…", Toast.LENGTH_SHORT).show()
        takeOver(stream)
    }

    // Remote cursor: the arrows move a pointer, and OK presses what is under it. Pages and the Home page scroll at the edges.
    var cursorMode by remember { mutableStateOf(true) }
    var cursorRoot by remember { mutableStateOf<Offset?>(null) }
    var rootOrigin by remember { mutableStateOf(Offset.Zero) }
    var rootSize by remember { mutableStateOf(IntSize.Zero) }
    var pageRect by remember { mutableStateOf<Rect?>(null) }
    var addressHasFocus by remember { mutableStateOf(false) }
    var searchTyping by remember { mutableStateOf(false) }
    var scrollDebug by remember { mutableStateOf(false) }
    var debugScroll by remember { mutableStateOf("") }
    LaunchedEffect(scrollDebug, activeId) {
        while (scrollDebug) {
            activeTab()?.webView?.evaluateJavascript(DEBUG_SCROLL_JS) { debugScroll = it.trim('"') }
            delay(1000)
        }
    }
    var popupFound by remember { mutableStateOf(false) }
    LaunchedEffect(detectedMagnets.size, showHome) {
        if (detectedMagnets.isNotEmpty() && !showHome) {
            magnetBanner = true
            delay(12_000)
            magnetBanner = false
        }
    }
    LaunchedEffect(activeId) {
        while (true) {
            delay(3000)
            activeTab()?.webView?.evaluateJavascript(DETECT_POPUP_JS) { popupFound = it == "true" }
        }
    }
    fun closePopup() {
        activeTab()?.webView?.evaluateJavascript(CLOSE_POPUP_JS) { popupFound = false }
    }
    LaunchedEffect(showHome) { if (!showHome) searchTyping = false }
    val homeScroll = rememberScrollState()
    val rootFocus = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { rootFocus.requestFocus() } }
    val cursorKeys = setOf(Key.DirectionUp, Key.DirectionDown, Key.DirectionLeft, Key.DirectionRight, Key.DirectionCenter, Key.Enter)

    // Auto-hide toolbar: false while the toolbar (and the tab strip) has slid away.
    var barVisible by remember { mutableStateOf(true) }
    // Counts remote presses, so the hide timer starts again after each one.
    var remoteTick by remember { mutableIntStateOf(0) }

    fun selectTab(tab: BrowserTab) {
        activeId = tab.id
        showHome = tab.url.isBlank()
        address = if (showHome) "" else tab.url
        progress = tab.progress
        streamBanner = null
        changed()
    }
    fun closeTab(tab: BrowserTab) {
        if (tabs.size <= 1) return
        val index = tabs.indexOf(tab)
        tab.webView?.let { web -> runCatching { (web.parent as? android.view.ViewGroup)?.removeView(web); web.stopLoading(); web.destroy() } }
        tab.webView = null
        tabs.remove(tab)
        // Closing the tab on display shows its neighbour.
        if (activeId == tab.id) selectTab(tabs[(index - 1).coerceIn(0, tabs.size - 1)]) else changed()
    }

    fun dialogOpen(): Boolean = showStreams || showTabs || showBookmarks || showHistory || showDownloads || showMagnetShelf || showMagnet != null

    fun moveCursor(dx: Float, dy: Float) {
        val p = cursorRoot ?: return
        val page = pageRect
        val web = activeTab()?.webView
        if (showHome) {
            if (dy > 0f && p.y >= rootOrigin.y + rootSize.height - 60f) { scope.launch { homeScroll.scrollBy(120f) }; return }
            if (dy < 0f && p.y <= rootOrigin.y + 60f) { scope.launch { homeScroll.scrollBy(-120f) }; return }
        } else if (page != null && web != null && page.contains(p)) {
            // Toolbar hidden: the cursor reaching the top edge brings it back. The press is used for that, not for scrolling.
            if (!barVisible && dy < 0f && p.y <= page.top + 40f) { barVisible = true; return }
            if (dy > 0f && p.y >= page.bottom - 40f) {
                // Scrolling down the page: the toolbar slides away at once.
                if (BrowserSettings.autoHideToolbar && cursorMode && !fullScreen && !menuOpen && progress !in 1..99) barVisible = false
                web.evaluateJavascript(scrollPageJs(160)) { r ->
                    if (r?.trim('"') != "moved" && web.canScrollVertically(1)) web.scrollBy(0, 160)
                }
                return
            }
            if (dy < 0f && p.y <= page.top + 40f) {
                web.evaluateJavascript(scrollPageJs(-160)) { r ->
                    if (r?.trim('"') == "moved") return@evaluateJavascript
                    if (web.canScrollVertically(-1)) {
                        // Zoomed or natively scrolled page: scroll the WebView itself.
                        web.scrollBy(0, -160)
                    } else if (!fullScreen) {
                        // Already at the very top: Up moves the cursor onto the toolbar.
                        val now = cursorRoot ?: p
                        cursorRoot = Offset(now.x, (page.top - CURSOR_STEP).coerceAtLeast(rootOrigin.y))
                    }
                }
                return
            }
        }
        val x = (p.x + dx).coerceIn(rootOrigin.x, rootOrigin.x + rootSize.width)
        val y = (p.y + dy).coerceIn(rootOrigin.y, rootOrigin.y + rootSize.height)
        cursorRoot = Offset(x, y)
    }

    fun clickAtCursor() {
        val p = cursorRoot ?: return
        val target = BrowserCursor.rects.entries.lastOrNull { it.value.contains(p) }
        if (target != null) {
            BrowserCursor.actions[target.key]?.invoke()
            return
        }
        val page = pageRect
        val web = activeTab()?.webView
        if (!showHome && page != null && web != null && page.contains(p)) {
            val x = p.x - page.left
            val y = p.y - page.top
            val now = SystemClock.uptimeMillis()
            val down = MotionEvent.obtain(now, now, MotionEvent.ACTION_DOWN, x, y, 0)
            val up = MotionEvent.obtain(now, now + 80, MotionEvent.ACTION_UP, x, y, 0)
            web.dispatchTouchEvent(down)
            web.dispatchTouchEvent(up)
            down.recycle()
            up.recycle()
        }
    }

    fun cursorCanClick(): Boolean {
        val p = cursorRoot ?: return false
        if (BrowserCursor.rects.values.any { it.contains(p) }) return true
        val page = pageRect ?: return false
        return !showHome && page.contains(p)
    }

    fun onRemoteKey(event: KeyEvent): Boolean {
        if (!cursorMode || addressHasFocus || searchTyping || dialogOpen() || event.key !in cursorKeys) return false
        // OK or Enter with nothing under the cursor is left to the focused control (search, Start browsing, buttons).
        if ((event.key == Key.DirectionCenter || event.key == Key.Enter) && !cursorCanClick()) return false
        if (event.type == KeyEventType.KeyDown) {
            remoteTick++
            when (event.key) {
                Key.DirectionUp -> moveCursor(0f, -CURSOR_STEP)
                Key.DirectionDown -> moveCursor(0f, CURSOR_STEP)
                Key.DirectionLeft -> moveCursor(-CURSOR_STEP, 0f)
                Key.DirectionRight -> moveCursor(CURSOR_STEP, 0f)
                else -> clickAtCursor()
            }
        }
        // Consumed on key down and key up, so the focused control does not react as well.
        return true
    }

    fun DrawScope.drawRemoteCursor() {
        val p = cursorRoot ?: return
        if (!cursorMode) return
        // Emerald outline around whatever the cursor is on: the toolbar, menu items and Home page cards.
        val hover = BrowserCursor.rects.values.lastOrNull { it.contains(p) }
        if (hover != null) {
            drawRoundRect(
                color = AppTheme.focus,
                topLeft = Offset(hover.left - rootOrigin.x, hover.top - rootOrigin.y),
                size = hover.size,
                cornerRadius = CornerRadius(10.dp.toPx()),
                style = Stroke(width = 3.dp.toPx())
            )
        }
        val c = Offset(p.x - rootOrigin.x, p.y - rootOrigin.y)
        drawCircle(Color.Black.copy(alpha = 0.45f), radius = 9.dp.toPx(), center = c)
        drawCircle(Color.White, radius = 9.dp.toPx(), center = c, style = Stroke(width = 1.5.dp.toPx()))
        drawCircle(Color(0xFF38BDF8), radius = 2.5.dp.toPx(), center = c)
    }

    // Back: previous page of this tab, then Home, and only from Home does it leave the browser.
    fun goBackOrHome() {
        val web = activeTab()?.webView
        if (!showHome && web != null && goBackPage(web)) return
        // A tab opened by a link: Back at its first page closes it and returns to the page the link was on.
        val current = activeTab()
        val opener = current?.let { c -> tabs.firstOrNull { it.id == c.openerId } }
        if (!showHome && current != null && opener != null) {
            current.webView?.destroy()
            tabs.remove(current)
            activeId = opener.id
            showHome = opener.url.isBlank()
            address = if (showHome) "" else opener.url
            progress = opener.progress
            changed()
            return
        }
        if (!showHome) {
            showHome = true
            address = ""
            homeQuery = ""
        } else {
            onExit()
        }
    }

    BackHandler {
        if (!fullScreen && menuOpen) menuOpen = false
        else if (showMagnetShelf) closeShelf()
        else if (fullScreen) fullScreen = false
        else goBackOrHome()
    }

    // The pages report to this screen.
    BrowserSession.changed = ::changed
    BrowserSession.state = { tabId, url -> if (tabId == activeId) { if (!hideShortcutAddress) address = url; progress = activeTab()?.progress ?: 0 } }
    BrowserSession.magnet = { requestMagnet(it) }
    BrowserSession.shelf = { detectedMagnets = it }
    BrowserSession.stream = ::onStreamFound
    BrowserSession.newTab = ::openInNewTab

    DisposableEffect(Unit) {
        // Back from the built-in player: the kept pages wake up again.
        if (BrowserSession.keep) {
            BrowserSession.keep = false
            BrowserSession.returnedAt = SystemClock.elapsedRealtime()
            tabs.forEach { t -> t.webView?.let { web -> runCatching { web.onResume() } } }
            // The page's own video continues from where the built-in player stopped.
            val resumeTab = tabs.firstOrNull { it.id == BrowserSession.resumeTabId }
            val seconds = BrowserResume.positionMs / 1000.0
            BrowserSession.resumeTabId = 0
            if (resumeTab != null && seconds > 0) {
                scope.launch {
                    // The page needs a moment to wake up before its video can be moved.
                    delay(700)
                    runCatching {
                        resumeTab.webView?.evaluateJavascript(resumeMediaJs(seconds)) { result ->
                            if (result?.trim('"') == "resumed" && resumeTab.id == activeId) {
                                val total = (seconds).toLong()
                                Toast.makeText(appContext, "Page video continues from ${total / 60}:${(total % 60).toString().padStart(2, '0')}", Toast.LENGTH_SHORT).show()
                            }
                        }
                    }
                }
            }
        }
        onDispose {
            // Player taking over: pages stay, paused. Leaving the browser: pages are closed.
            if (!BrowserSession.keep) BrowserSession.close()
        }
    }

    Box(
        Modifier
            .fillMaxSize()
            .background(BrowserBackground)
            // TVs that cut off the screen edges (overscan): a safe margin keeps the toolbar and page fully visible.
            .padding(if (BrowserSettings.tvMargin) PaddingValues(horizontal = 32.dp, vertical = 18.dp) else PaddingValues(0.dp))
            .onGloballyPositioned { coords ->
                rootOrigin = coords.positionInRoot()
                rootSize = coords.size
                if (cursorRoot == null) {
                    cursorRoot = Offset(rootOrigin.x + coords.size.width / 2f, rootOrigin.y + coords.size.height / 2f)
                }
            }
            .focusRequester(rootFocus)
            .focusable()
            .onPreviewKeyEvent { onRemoteKey(it) }
    ) {
    // Auto-hide toolbar: with the pointer on a page, the toolbar slides away a moment after the cursor has left the top of the page.
    // It stays while a page is loading, while the menu or a list is open, while typing, on Home and in Focus mode.
    val barMayHide = BrowserSettings.autoHideToolbar && cursorMode && !showHome && !fullScreen && !menuOpen && !addressHasFocus && !searchTyping && !dialogOpen() && progress !in 1..99
    LaunchedEffect(barMayHide, remoteTick, pageRect?.top) {
        if (!barMayHide) { barVisible = true; return@LaunchedEffect }
        val p = cursorRoot
        val page = pageRect
        if (barVisible && p != null && page != null && p.y > page.top + 80f) {
            delay(2500)
            barVisible = false
        }
    }
    Column(Modifier.fillMaxSize().background(BrowserBackground)) {
        androidx.compose.animation.AnimatedVisibility(
            visible = !fullScreen && barVisible,
            modifier = Modifier.zIndex(1f),
            enter = androidx.compose.animation.expandVertically() + androidx.compose.animation.fadeIn(),
            exit = androidx.compose.animation.shrinkVertically() + androidx.compose.animation.fadeOut()
        ) {
          Column(Modifier.fillMaxWidth()) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .zIndex(1f)
                    .background(Brush.horizontalGradient(listOf(Color(0xFF0A111C), Color(0xFF14263A), Color(0xFF0A111C))))
                    .border(1.dp, Color(0x332F5A7E))
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                BrowserButton("Home", onHome, true)
                BrowserButton("Catch up", onCatchUp, true)
                BrowserButton("‹", { goBackOrHome() }, !showHome)
                BrowserButton("›", { activeTab()?.webView?.goForward() }, activeTab()?.webView?.canGoForward() == true)
                BrowserButton("↻", { activeTab()?.webView?.reload() }, true)
                // Plain address box: the text sits inside it, and the hint shows only while it is empty.
                Box(
                    Modifier
                        // Keep the address field at its normal TV width when Catch up is added.
                        .weight(1f)
                        .widthIn(min = 360.dp)
                        .height(44.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color(0xFF0B1220))
                        .border(1.dp, if (addressHasFocus) BrowserAccent else Color(0x664F6F8D), RoundedCornerShape(10.dp))
                        .padding(horizontal = 12.dp),
                    contentAlignment = Alignment.CenterStart
                ) {
                    BasicTextField(
                        value = address,
                        onValueChange = { hideShortcutAddress = false; address = it },
                        singleLine = true,
                        textStyle = TextStyle(color = Color.White, fontSize = 12.sp),
                        cursorBrush = SolidColor(BrowserAccent),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                        keyboardActions = KeyboardActions(onGo = { openUrl(address) }),
                        modifier = Modifier
                            .fillMaxWidth()
                            .focusRequester(addressFocus)
                            .cursorTarget { addressFocus.requestFocus() }
                            .onFocusChanged { addressHasFocus = it.isFocused },
                        decorationBox = { inner ->
                            Box(contentAlignment = Alignment.CenterStart) {
                                if (address.isEmpty()) Text("Address or search", color = BrowserMuted, fontSize = 12.sp)
                                inner()
                            }
                        }
                    )
                }
                BrowserButton("Go", { openUrl(address) }, true)
                BrowserButton("+", {
                    val tab = BrowserTab(nextTabId++, "")
                    tabs.add(tab); activeId = tab.id; address = ""; homeQuery = ""; showHome = true; showTabs = false; changed()
                }, tabs.size < 10)
                BrowserButton("▣", { showTabs = true }, true)
                val magnetCount = if (showHome) 0 else detectedMagnets.size
                BrowserButton("⚡ $magnetCount", {}, magnetCount > 0, Modifier.sizeIn(minWidth = 44.dp))
                // Streams found on this page. Opens the list to play one in the built-in player.
                val streamCount = if (showHome) 0 else activeTab()?.streams?.size ?: 0
                BrowserButton("▶ $streamCount", { streamBanner = null; showStreams = true }, streamCount > 0, Modifier.sizeIn(minWidth = 44.dp))
                BrowserButton("★", {
                    val tab = activeTab()
                    if (tab != null && tab.url.isNotBlank()) {
                        val updated = (bookmarks.filterNot { it.url == tab.url } + BrowserBookmark(tab.title, tab.url, System.currentTimeMillis()))
                        bookmarks = updated; BrowserStore.saveBookmarks(appContext, updated)
                        Toast.makeText(appContext, "Bookmark saved", Toast.LENGTH_SHORT).show()
                    }
                }, activeTab()?.url?.let(::isWebUrl) == true)
                // Ads and pop-ups stopped on this page. "off" when ads are allowed here.
                val shieldTab = if (showHome) null else activeTab()
                val shieldOn = shieldTab != null && adsBlocked(shieldTab.url)
                val shieldCount = shieldTab?.blocked?.intValue ?: 0
                BrowserButton(if (shieldTab == null) "⊘ 0" else if (shieldOn) "⊘ $shieldCount" else "⊘ off", {
                    Toast.makeText(appContext, when {
                        !shieldOn -> "Ad blocking is off for this website."
                        shieldCount == 1 -> "1 ad or pop-up blocked on this page."
                        else -> "$shieldCount ads and pop-ups blocked on this page."
                    }, Toast.LENGTH_SHORT).show()
                }, shieldTab != null, Modifier.sizeIn(minWidth = 44.dp))
                BrowserButton("☰", { menuOpen = !menuOpen }, true)
            }
            if (progress in 1..99) {
                Box(Modifier.fillMaxWidth().height(6.dp).background(Color(0xFF203044))) {
                    Box(Modifier.fillMaxWidth(progress / 100f).height(6.dp).background(Brush.horizontalGradient(listOf(BrowserAccent, Color(0xFFFFF0A4)))))
                }
            }
            // Tab strip: with two or more tabs open, each tab is one press away. × closes a tab.
            if (tabs.size > 1) {
                androidx.compose.foundation.lazy.LazyRow(
                    Modifier.fillMaxWidth().background(Color(0xFF0B131F)).padding(horizontal = 10.dp, vertical = 3.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    items(tabs, key = { it.id }) { stripTab ->
                        val active = stripTab.id == activeId
                        val shape = RoundedCornerShape(16.dp)
                        Row(
                            Modifier
                                .clip(shape)
                                .background(if (active) Color(0x55FFD21F) else Color.Transparent)
                                .border(1.dp, if (active) BrowserAccent else Color.Transparent, shape)
                                .padding(horizontal = 3.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            val name = stripTab.title.ifBlank { if (stripTab.url.isBlank()) "New tab" else stripTab.url }
                            BrowserButton((if (active) "● " else "") + (if (name.length > 24) name.take(23) + "…" else name), { selectTab(stripTab) }, true)
                            BrowserButton("×", { closeTab(stripTab) }, true)
                        }
                    }
                }
            }
          }
        }

        // The page area starts where the toolbar ends and takes only the space left below it; nothing draws under the toolbar.
        Box(Modifier.weight(1f).fillMaxWidth().clipToBounds().onGloballyPositioned { c -> pageRect = Rect(c.positionInRoot(), Size(c.size.width.toFloat(), c.size.height.toFloat())) }) {
            val tab = activeTab()
            if (showHome) {
                BrowserHomePage(
                    scrollState = homeScroll,
                    query = homeQuery,
                    onQueryChange = { homeQuery = it },
                    onStart = { if (homeQuery.isNotBlank()) openUrl(homeQuery) },
                    onShelf = { openShelf() },
                    shortcuts = browserWebsiteShortcuts,
                    onShortcut = { openShortcut(it) },
                    recent = history.take(2),
                    onRecent = { openUrl(it) },
                    onTypingChange = { searchTyping = it }
                )
            }
            if (tab != null && !showHome) {
                // One page view per tab: switching tabs (or opening a new one) shows that tab's own page.
                androidx.compose.runtime.key(tab.id) {
                    AndroidView(
                        factory = { viewContext ->
                            tab.webView?.also { (it.parent as? android.view.ViewGroup)?.removeView(it) }
                                ?: createBrowserWebView(viewContext, tab, { BrowserSession.changed() }, { BrowserSession.state(tab.id, it) }, { BrowserSession.magnet(it) }, { BrowserSession.shelf(it) }, { u, r -> BrowserSession.stream(tab.id, u, r) }, { BrowserSession.newTab(it) })
                        },
                        update = { web -> tab.webView = web },
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
            if (scrollDebug && !showHome) {
                Text(debugScroll.ifBlank { "reading scroll…" }, color = Color.White, fontSize = 12.sp,
                    modifier = Modifier.align(Alignment.TopStart).background(Color(0xCC000000)).padding(6.dp))
            }
            if (!showHome && tab != null) {
                // Page zoom (A− / A+), the current size (press to return to 100%), and back to the top of the page.
                Row(Modifier.align(Alignment.BottomEnd).padding(12.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    fun setZoom(value: Int) {
                        val zoom = value.coerceIn(50, 200)
                        if (zoom == BrowserSettings.pageZoom) return
                        BrowserSettings.pageZoom = zoom
                        browserPrefs.edit().putInt("page_zoom", zoom).apply()
                        tabs.forEach { t -> t.webView?.let(::applyPageZoom) }
                    }
                    BrowserButton("A−", { setZoom(BrowserSettings.pageZoom - 10) }, BrowserSettings.pageZoom > 50)
                    BrowserButton("${BrowserSettings.pageZoom}%", { setZoom(100) }, true, Modifier.sizeIn(minWidth = 46.dp))
                    BrowserButton("A+", { setZoom(BrowserSettings.pageZoom + 10) }, BrowserSettings.pageZoom < 200)
                    BrowserButton("⤒ Top", { tab.webView?.let(::scrollWebToTop) }, true)
                }
            }
            val bannerStream = streamBanner
            if (bannerStream != null && !showHome && tab != null && tab.streams.contains(bannerStream)) {
                StreamDetectedCard(
                    stream = bannerStream,
                    count = tab.streams.size,
                    onPlay = { takeOver(bannerStream) },
                    onList = { streamBanner = null; showStreams = true },
                    onDismiss = { streamBanner = null },
                    modifier = Modifier.align(Alignment.BottomStart).padding(12.dp)
                )
            }
            if (magnetBanner && detectedMagnets.isNotEmpty() && !showHome) {
                MagnetDetectedCard(
                    count = detectedMagnets.size,
                    onOpen = { magnetBanner = false; openShelf() },
                    onDismiss = { magnetBanner = false },
                    modifier = Modifier.align(Alignment.BottomEnd).padding(12.dp)
                )
            }
            if (popupFound) {
                BrowserButton("✕ Close pop-up", { closePopup() }, true, Modifier.align(Alignment.TopEnd).padding(12.dp))
            }
            if (fullScreen) {
                BrowserButton("Exit fullscreen", { fullScreen = false }, true, Modifier.align(Alignment.TopEnd).padding(12.dp))
            }
            if (menuOpen && !fullScreen) {
                Column(
                    Modifier
                        .align(Alignment.TopEnd)
                        .width(240.dp)
                        // Keep the complete menu visible on normal TV-sized screens.
                        // Smaller screens can still scroll this panel vertically.
                        .heightIn(max = 760.dp)
                        .background(BrowserPanel)
                        .padding(10.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    MenuAction("Home") { showHome = true; address = ""; homeQuery = ""; menuOpen = false }
                    MenuAction("Bookmarks") { showBookmarks = true; menuOpen = false }
                    MenuAction("Downloads") { showDownloads = true; menuOpen = false }
                    MenuAction("History") { history = BrowserStore.loadHistory(appContext); showHistory = true; menuOpen = false }
                    // Keep Settings near the top so it is reachable even when the menu must scroll.
                    MenuAction("Settings") { showSettings = true; menuOpen = false }
                    // One trusted website can show its ads while blocking stays on everywhere else.
                    val menuSite = if (showHome) "" else siteOf(activeTab()?.url.orEmpty())
                    if (BrowserSettings.blockAds && menuSite.isNotBlank()) {
                        val allowed = menuSite in BrowserSettings.adsAllowedSites
                        MenuAction("Ads on $menuSite: ${if (allowed) "Allowed" else "Blocked"}") {
                            val updated = if (allowed) BrowserSettings.adsAllowedSites - menuSite else BrowserSettings.adsAllowedSites + menuSite
                            BrowserSettings.adsAllowedSites = updated
                            browserPrefs.edit().putStringSet("ads_allowed_sites", updated).apply()
                            // The page loads again so the change applies to it from the start.
                            activeTab()?.webView?.reload()
                            menuOpen = false
                        }
                    }
                    MenuAction("Auto-hide toolbar: ${if (BrowserSettings.autoHideToolbar) "On" else "Off"}") {
                        BrowserSettings.autoHideToolbar = !BrowserSettings.autoHideToolbar
                        browserPrefs.edit().putBoolean("auto_hide_toolbar", BrowserSettings.autoHideToolbar).apply()
                        menuOpen = false
                    }
                    MenuAction("Auto play streams: ${if (BrowserSettings.autoTakeOver) "On" else "Off"}") {
                        BrowserSettings.autoTakeOver = !BrowserSettings.autoTakeOver
                        browserPrefs.edit().putBoolean("auto_take_over", BrowserSettings.autoTakeOver).apply()
                        menuOpen = false
                    }
                    MenuAction("TV edge margin: ${if (BrowserSettings.tvMargin) "On" else "Off"}") {
                        BrowserSettings.tvMargin = !BrowserSettings.tvMargin
                        browserPrefs.edit().putBoolean("tv_margin", BrowserSettings.tvMargin).apply()
                        menuOpen = false
                    }
                    MenuAction("Magnet Shelf") { openShelf(); menuOpen = false }
                    MenuAction(if (fullScreen) "Exit fullscreen" else "Fullscreen") { fullScreen = !fullScreen; menuOpen = false }
                    MenuAction("Clear history") { BrowserStore.saveHistory(appContext, emptyList()); history = emptyList(); menuOpen = false }
                }
            }
        }
    }
    // The cursor is drawn last, so it stays above the web page and the pop-ups.
    Canvas(Modifier.fillMaxSize()) { drawRemoteCursor() }
    }

    if (showSettings) {
        Dialog(
            onDismissRequest = { showSettings = false },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Column(
                Modifier
                    .width(560.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(BrowserPanel)
                    .border(1.dp, Color(0x445F86AA), RoundedCornerShape(18.dp))
                    .padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("Browser settings", color = BrowserText, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                BrowserButton("Block ads: ${if (BrowserSettings.blockAds) "On" else "Off"}", { BrowserSettings.blockAds = !BrowserSettings.blockAds }, true, Modifier.fillMaxWidth())
                BrowserButton("Remote: ${if (cursorMode) "Pointer" else "Focus"}", { cursorMode = !cursorMode }, true, Modifier.fillMaxWidth())
                BrowserButton("Scroll debug: ${if (scrollDebug) "On" else "Off"}", { scrollDebug = !scrollDebug }, true, Modifier.fillMaxWidth())
                BrowserButton("Desktop site: ${if (BrowserSettings.desktopSite) "On" else "Off"}", {
                    val on = !BrowserSettings.desktopSite
                    BrowserSettings.desktopSite = on
                    browserPrefs.edit().putBoolean("desktop_site", on).apply()
                    // Every open tab switches layout; each page is loaded again so the site sends the right version.
                    tabs.forEach { t -> t.webView?.let { web -> applyDesktopMode(web, on); web.reload() } }
                }, true, Modifier.fillMaxWidth())
                BrowserButton("Error log", { errorLogText = ErrorLog.read(); showErrorLog = true }, true, Modifier.fillMaxWidth())
                BrowserButton("Close", { showSettings = false }, true, Modifier.fillMaxWidth())
            }
        }
    }

    if (showErrorLog) {
        Dialog(
            onDismissRequest = { showErrorLog = false },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Column(
                Modifier
                    .width(860.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(BrowserPanel)
                    .border(1.dp, Color(0x445F86AA), RoundedCornerShape(18.dp))
                    .padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("Error log", color = BrowserText, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                Text(
                    if (errorLogText.isBlank()) "No errors recorded." else "Latest errors and crashes, newest at the bottom.",
                    color = BrowserMuted,
                    fontSize = 13.sp
                )
                Text(
                    errorLogText,
                    color = BrowserText,
                    fontSize = 11.sp,
                    fontFamily = FontFamily.Monospace,
                    modifier = Modifier.fillMaxWidth().height(400.dp).verticalScroll(rememberScrollState())
                )
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    BrowserButton("Clear", { ErrorLog.clear(); errorLogText = "" }, true)
                    BrowserButton("Close", { showErrorLog = false }, true)
                }
            }
        }
    }

    if (showTabs) {
        AlertDialog(onDismissRequest = { showTabs = false }, title = { Text("Open tabs") }, text = {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                items(tabs, key = { it.id }) { tab ->
                    Row(Modifier.fillMaxWidth().clickable { selectTab(tab); showTabs = false }.padding(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(tab.title.ifBlank { "New tab" }, Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        TextButton(onClick = { closeTab(tab) }) { Text("×") }
                    }
                }
            }
        }, confirmButton = { TextButton(onClick = { showTabs = false }) { Text("Close") } })
    }
    if (showBookmarks) BrowserListDialog("Bookmarks", bookmarks.map { it.title to it.url }, { url -> openUrl(url); showBookmarks = false }, { showBookmarks = false })
    if (showHistory) BrowserListDialog("History", history.map { it.title to it.url }, { url -> openUrl(url); showHistory = false }, { showHistory = false })
    if (showDownloads) BrowserDownloadsDialog(
        onPlay = { title, uri ->
            showDownloads = false
            handOver(emptyMap()) { PlaybackRequest(entries = listOf(PlaylistEntry(title = title) { SharedPlayer.setHeaders(emptyMap()); uri }), startIndex = 0, player = PlayerChoice.BUILT_IN) }
        },
        onClose = { showDownloads = false }
    )
    if (showMagnetShelf) {
        val filteredMagnets = detectedMagnets.filter {
            magnetShelfQuery.isBlank() || it.title.contains(magnetShelfQuery, true) || it.url.contains(magnetShelfQuery, true)
        }
        Dialog(onDismissRequest = { closeShelf() }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(Modifier.fillMaxSize().background(BrowserBackground).padding(22.dp)) {
            Column(Modifier.fillMaxSize()) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Magnet Shelf", color = BrowserText, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                    Text("${minOf(shelfVisible, filteredMagnets.size)} of ${detectedMagnets.size}", color = BrowserMuted, fontSize = 13.sp)
                    Spacer(Modifier.weight(1f))
                    OutlinedTextField(value = magnetShelfQuery, onValueChange = { magnetShelfQuery = it; shelfVisible = 5 }, modifier = Modifier.width(360.dp), singleLine = true, label = { Text("Search magnets") })
                    BrowserButton("Close", { closeShelf() }, true)
                }
                Spacer(Modifier.height(12.dp))
                if (filteredMagnets.isEmpty()) {
                    Text("No magnet links were found on this page.", color = BrowserMuted, fontSize = 16.sp)
                } else {
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxSize()) {
                        itemsIndexed(filteredMagnets.take(shelfVisible), key = { _, m -> m.url }) { index, magnet ->
                            Column(
                                Modifier
                                    .fillMaxWidth()
                                    .background(BrowserPanel, RoundedCornerShape(10.dp))
                                    .onFocusChanged { if (it.isFocused && index == shelfVisible - 1 && shelfVisible < filteredMagnets.size) shelfVisible += 5 }
                                    .clickable { showMagnetShelf = false; cameFromShelf = true; requestMagnet(magnet.url) }
                                    .focusable()
                                    .padding(horizontal = 14.dp, vertical = 10.dp)
                            ) {
                                Text(magnet.title.ifBlank { magnetDisplayTitle(magnet.url) }, color = BrowserText, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(magnet.url, color = BrowserMuted, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            }
        }
        }
    }

    showMagnet?.let { uri ->
        val info = detectedMagnets.find { it.url == uri }
        // Seeders are checked before the user sends the magnet on.
        LaunchedEffect(uri) {
            swarm = null
            swarmChecking = true
            swarm = runCatching { TorrentHealth.check(uri) }.getOrNull()
            swarmChecking = false
        }
        // The movie poster: the page's image, else a TMDB poster when a key is saved.
        LaunchedEffect(uri, TmdbKey.value) {
            val title = info?.title?.ifBlank { null } ?: magnetDisplayTitle(uri)
            if (info?.thumbnailUrl.isNullOrBlank() && TmdbKey.value.isNotBlank() && !MagnetPosters.posters.containsKey(uri)) {
                runCatching { TmdbLookup.posterFor(TmdbKey.value, TmdbLookup.cleanTitle(title)) }.getOrNull()?.let { MagnetPosters.posters[uri] = it }
            }
        }
        val title = info?.title?.ifBlank { null } ?: magnetDisplayTitle(uri)
        val quality = Regex("2160p|1080p|720p|480p|4K", RegexOption.IGNORE_CASE).find(title)?.value
        val source = Regex("WEB-?DL|WEBRip|BluRay|BDRip|HDTV|DVDRip|REMUX", RegexOption.IGNORE_CASE).find(title)?.value
        val files = magnetInfo?.files?.size?.let { "$it playable file${if (it == 1) "" else "s"}" } ?: "Checking files…"
        val details = listOf(
            info?.runtime?.ifBlank { null } ?: "Runtime unavailable",
            listOfNotNull(quality, source).joinToString(" ").ifBlank { "Quality unknown" },
            files
        ).joinToString("  ·  ")
        Dialog(
            onDismissRequest = { if (!magnetBusy) closeConfirm() },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Column(
                Modifier
                    .width(860.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(BrowserPanel)
                    .border(1.dp, Color(0x445F86AA), RoundedCornerShape(18.dp))
                    .padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text("Send to Magnet Engine", color = BrowserText, fontSize = 24.sp, fontWeight = FontWeight.Bold)
                Text(
                    "A magnet link was detected in the embedded browser. Review the selected release before sending it to the existing Magnet Engine.",
                    color = BrowserMuted,
                    fontSize = 14.sp
                )
                Row(
                    Modifier
                        .fillMaxWidth()
                        .background(Color(0x66172B42), RoundedCornerShape(14.dp))
                        .border(1.dp, Color(0x665F86AA), RoundedCornerShape(14.dp))
                        .padding(14.dp),
                    horizontalArrangement = Arrangement.spacedBy(20.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val posterUrl = info?.thumbnailUrl?.takeIf { it.isNotBlank() } ?: MagnetPosters.posters[uri].orEmpty()
                    if (posterUrl.isNotBlank()) PosterThumbnail(
                        posterUrl,
                        Modifier.width(142.dp).height(213.dp).clip(RoundedCornerShape(8.dp))
                    )
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(title, color = BrowserText, fontSize = 20.sp, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        Text(details, color = BrowserAccent, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(
                            info?.plot?.ifBlank { null } ?: "Select Send to Player to resolve this magnet and open it in the built-in player.",
                            color = BrowserText,
                            fontSize = 14.sp,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text("File: ${magnetInfo?.files?.firstOrNull()?.name ?: title}", color = BrowserMuted, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                Row {
                    Text("No playback starts automatically.", color = BrowserAccent, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    Text(
                        " Cancel returns to the shelf. Send to Player resolves the magnet and opens the built-in player.",
                        color = BrowserMuted,
                        fontSize = 12.sp
                    )
                }
                SwarmLine(checking = swarmChecking, report = swarm)
                if (error.isNotBlank()) Text(error, color = BrowserError, fontSize = 12.sp)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
                    BrowserButton("Cancel", { closeConfirm() }, !magnetBusy)
                    Spacer(Modifier.width(12.dp))
                    BrowserButton("Add to list", {
                        MagnetList.add(appContext, uri)
                        Toast.makeText(appContext, "Added to Added Magnets", Toast.LENGTH_SHORT).show()
                        closeConfirm()
                    }, !magnetBusy)
                    Spacer(Modifier.width(12.dp))
                    BrowserButton(if (magnetBusy) "Resolving…" else "Send to Player", {
                        magnetBusy = true
                        error = ""
                        scope.launch {
                            try {
                                val resolved = magnetInfo ?: BrowserMagnetAdapter.inspect(appContext, uri).also { magnetInfo = it }
                                val file = resolved.files.firstOrNull() ?: throw IllegalStateException("No playable file found")
                                showMagnet = null
                                magnetInfo = null
                                cameFromShelf = false
                                handOver(null) { BrowserMagnetAdapter.playbackRequest(appContext, uri, file) }
                            } catch (e: Throwable) {
                                error = e.message ?: "Magnet processing failed"
                            } finally {
                                magnetBusy = false
                            }
                        }
                    }, !magnetBusy)
                }
            }
        }
    }

    // ▶ button: the streams found on this page. Choosing one hands the video to the built-in player.
    if (showStreams) {
        StreamDetectedDialog(
            streams = activeTab()?.streams?.toList().orEmpty(),
            shortKeys = activeTab()?.shortClips?.keys?.toSet().orEmpty(),
            pageTitle = activeTab()?.title.orEmpty(),
            busy = takingOver,
            headersFor = { streamHeaders(it) },
            onPlay = { stream, height -> takeOver(stream, height) },
            onClose = { showStreams = false }
        )
    }
}

@Composable
private fun BrowserButton(label: String, onClick: () -> Unit, enabled: Boolean, modifier: Modifier = Modifier) {
    var focused by remember { mutableStateOf(false) }
    TextButton(
        enabled = enabled,
        onClick = onClick,
        modifier = modifier
            .height(34.dp)
            .cursorTarget(enabled, onClick)
            .onFocusChanged { focused = it.isFocused }
            .border(
                if (focused) 3.dp else 1.dp,
                if (focused) Color(0xFFFFD86B) else Color(0x886C83A0),
                RoundedCornerShape(12.dp)
            ),
        shape = RoundedCornerShape(12.dp),
        colors = ButtonDefaults.textButtonColors(
            contentColor = if (focused) Color(0xFF111820) else BrowserText,
            disabledContentColor = BrowserMuted,
            containerColor = if (focused) Color(0xFFFFD86B) else Color(0xCC17283A)
        ),
        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp)
    ) {
        Text(label, fontSize = 11.sp, color = if (focused) Color(0xFF111820) else if (enabled) BrowserText else BrowserMuted, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun MenuAction(label: String, onClick: () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    TextButton(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .onFocusChanged { focused = it.isFocused }
            .border(
                if (focused) 3.dp else 0.dp,
                if (focused) AppTheme.focus else Color.Transparent,
                RoundedCornerShape(10.dp)
            )
            .focusable()
            .cursorTarget { onClick() }
    ) { Text(label, color = BrowserText, modifier = Modifier.fillMaxWidth()) }
}

private val StreamGlow = Color(0xFF37E0FF)
private val StreamHot = Color(0xFFFF4D6D)

/** A dot that breathes, like an "on air" light. */
@Composable
private fun StreamPulse(size: androidx.compose.ui.unit.Dp) {
    val transition = androidx.compose.animation.core.rememberInfiniteTransition(label = "streamPulse")
    val glow by transition.animateFloat(
        initialValue = 0.35f,
        targetValue = 1f,
        animationSpec = androidx.compose.animation.core.infiniteRepeatable(
            animation = androidx.compose.animation.core.tween(durationMillis = 800),
            repeatMode = androidx.compose.animation.core.RepeatMode.Reverse
        ),
        label = "streamPulseGlow"
    )
    Box(Modifier.size(size), contentAlignment = Alignment.Center) {
        Box(Modifier.size(size).clip(androidx.compose.foundation.shape.CircleShape).background(StreamHot.copy(alpha = glow * 0.35f)))
        Box(Modifier.size(size * 0.55f).clip(androidx.compose.foundation.shape.CircleShape).background(StreamHot.copy(alpha = 0.55f + glow * 0.45f)))
    }
}

/** Coloured tag with the stream type (HLS, DASH, MP4...). */
@Composable
private fun StreamBadge(kind: String) {
    Text(
        kind,
        color = Color(0xFF06131C),
        fontSize = 9.sp,
        fontWeight = FontWeight.Bold,
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(Brush.horizontalGradient(listOf(StreamGlow, BrowserAccent)))
            .padding(horizontal = 7.dp, vertical = 2.dp)
    )
}

/** The card that appears at the bottom of the page when its first stream is found. It leaves after a few seconds. */
@Composable
private fun StreamDetectedCard(stream: StreamFound, count: Int, onPlay: () -> Unit, onList: () -> Unit, onDismiss: () -> Unit, modifier: Modifier = Modifier) {
    // Slides up and fades in.
    val shown = remember { androidx.compose.animation.core.Animatable(0f) }
    LaunchedEffect(Unit) { shown.animateTo(1f, androidx.compose.animation.core.tween(durationMillis = 320)) }
    val shape = RoundedCornerShape(18.dp)
    Row(
        modifier = modifier
            .graphicsLayer { alpha = shown.value; translationY = (1f - shown.value) * 48f }
            .clip(shape)
            .background(Brush.horizontalGradient(listOf(Color(0xF2101B2E), Color(0xF2081019))))
            .border(1.5.dp, Brush.horizontalGradient(listOf(StreamHot, BrowserAccent, StreamGlow)), shape)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        StreamPulse(18.dp)
        Column {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("STREAM DETECTED", color = BrowserText, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp)
                StreamBadge(stream.kind)
            }
            Text(stream.host.ifBlank { "Video on this page" }, color = BrowserMuted, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.width(190.dp))
        }
        BrowserButton("▶ Play in player", onPlay, true)
        BrowserButton(if (count > 1) "Streams $count" else "Quality", onList, true)
        BrowserButton("✕", onDismiss, true)
    }
}

/** The magnet banner: the same look as the stream banner, for magnets found on the page. */
@Composable
private fun MagnetDetectedCard(count: Int, onOpen: () -> Unit, onDismiss: () -> Unit, modifier: Modifier = Modifier) {
    val shown = remember { androidx.compose.animation.core.Animatable(0f) }
    LaunchedEffect(Unit) { shown.animateTo(1f, androidx.compose.animation.core.tween(durationMillis = 320)) }
    val shape = RoundedCornerShape(18.dp)
    Row(
        modifier = modifier
            .graphicsLayer { alpha = shown.value; translationY = (1f - shown.value) * 48f }
            .clip(shape)
            .background(Brush.horizontalGradient(listOf(Color(0xF2101B2E), Color(0xF2081019))))
            .border(1.5.dp, Brush.horizontalGradient(listOf(StreamHot, BrowserAccent, StreamGlow)), shape)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        StreamPulse(18.dp)
        Column {
            Text("MAGNET DETECTED", color = BrowserText, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp)
            Text(
                if (count == 1) "1 magnet on this page" else "$count magnets on this page",
                color = BrowserMuted,
                fontSize = 10.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.width(190.dp)
            )
        }
        BrowserButton("⚡ Open list", onOpen, true)
        BrowserButton("✕", onDismiss, true)
    }
}

/** One stream in the list. The row lights up when the remote is on it. */
@Composable
private fun StreamRow(stream: StreamFound, index: Int, enabled: Boolean, short: Boolean = false, modifier: Modifier = Modifier, onPlay: () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(14.dp)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .onFocusChanged { focused = it.isFocused }
            .clip(shape)
            .background(if (focused) Color(0xFF1D3350) else Color(0xFF111B2A))
            .border(if (focused) 2.dp else 1.dp, if (focused) BrowserAccent else Color(0x334F6F8D), shape)
            .clickable(enabled = enabled, onClick = onPlay)
            .padding(horizontal = 12.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text("${index + 1}", color = BrowserMuted, fontSize = 11.sp, fontWeight = FontWeight.Bold)
        StreamBadge(stream.kind)
        // Judged by Auto play to be an advert or preview.
        if (short) Text("SHORT CLIP", color = StreamHot, fontSize = 9.sp, fontWeight = FontWeight.Bold)
        Column(Modifier.weight(1f)) {
            Text(stream.host.ifBlank { "Video stream" }, color = BrowserText, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(stream.path.substringAfterLast('/').ifBlank { stream.path }, color = BrowserMuted, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Text("▶ PLAY", color = if (focused) BrowserAccent else StreamGlow, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
    }
}

/** One quality choice (Auto, 4K, 1080p, 720p...). Lights up when the remote is on it. */
@Composable
private fun QualityChip(label: String, note: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(16.dp)
    Column(
        modifier = modifier
            .onFocusChanged { focused = it.isFocused }
            .clip(shape)
            .background(if (focused) Brush.verticalGradient(listOf(BrowserAccent, Color(0xFFFFA63D))) else Brush.verticalGradient(listOf(Color(0xFF16243A), Color(0xFF0E1726))))
            .border(if (focused) 2.dp else 1.dp, if (focused) Color.White else Color(0x554F6F8D), shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 9.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(label, color = if (focused) Color(0xFF111820) else BrowserText, fontSize = 15.sp, fontWeight = FontWeight.Bold)
        if (note.isNotBlank()) Text(note, color = if (focused) Color(0xFF2A2F36) else BrowserMuted, fontSize = 9.sp)
    }
}

/** ▶ toolbar button: the streams found on the page. Choosing one, then a picture quality, hands the video to the built-in player. */
@Composable
private fun StreamDetectedDialog(
    streams: List<StreamFound>,
    shortKeys: Set<String>,
    pageTitle: String,
    busy: Boolean,
    headersFor: (StreamFound) -> Map<String, String>,
    onPlay: (StreamFound, Int?) -> Unit,
    onClose: () -> Unit
) {
    val firstRow = remember { FocusRequester() }
    val firstChip = remember { FocusRequester() }
    // The stream whose qualities are being chosen (null = the stream list is showing).
    var picked by remember { mutableStateOf<StreamFound?>(null) }
    // null = still reading the stream's qualities.
    var qualities by remember { mutableStateOf<List<Int>?>(null) }
    LaunchedEffect(streams.size, picked) {
        // The remote starts on the first stream.
        if (picked == null) repeat(10) {
            if (streams.isEmpty() || runCatching { firstRow.requestFocus() }.isSuccess) return@LaunchedEffect
            delay(50)
        }
    }
    LaunchedEffect(picked) {
        val stream = picked ?: return@LaunchedEffect
        qualities = null
        val headers = headersFor(stream)
        val found = withContext(Dispatchers.IO) { readStreamQualities(stream.url, headers) }
        // One quality or none to choose from: play straight away.
        if (found.size < 2) { onPlay(stream, null); return@LaunchedEffect }
        qualities = found
        repeat(10) {
            if (runCatching { firstChip.requestFocus() }.isSuccess) return@LaunchedEffect
            delay(50)
        }
    }
    Dialog(onDismissRequest = { if (picked != null && !busy) picked = null else onClose() }) {
        val shape = RoundedCornerShape(24.dp)
        Column(
            modifier = Modifier
                .width(520.dp)
                .clip(shape)
                .background(Brush.verticalGradient(listOf(Color(0xFF13203A), Color(0xFF080C14))))
                .border(1.5.dp, Brush.linearGradient(listOf(StreamHot, BrowserAccent, StreamGlow)), shape)
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            val chosen = picked
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                StreamPulse(26.dp)
                Column(Modifier.weight(1f)) {
                    Text(
                        when { busy -> "STARTING PLAYER…"; chosen != null -> "CHOOSE QUALITY"; else -> "STREAM DETECTED" },
                        color = BrowserText, fontSize = 17.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp
                    )
                    Text(pageTitle.ifBlank { "This page" }, color = BrowserMuted, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Text(
                    "${streams.size}",
                    color = Color(0xFF06131C),
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.clip(RoundedCornerShape(10.dp)).background(BrowserAccent).padding(horizontal = 10.dp, vertical = 3.dp)
                )
            }
            Box(Modifier.fillMaxWidth().height(1.dp).background(Brush.horizontalGradient(listOf(StreamHot, BrowserAccent, StreamGlow, Color.Transparent))))
            if (chosen == null) {
                Text(
                    if (streams.isEmpty()) "No video stream has been found on this page yet. Start the video on the page, then open this list again."
                    else "Choose a stream. The built-in player takes over and the page stops playing. The page is still here when you come back.",
                    color = BrowserMuted,
                    fontSize = 11.sp
                )
                if (streams.isNotEmpty()) {
                    LazyColumn(Modifier.fillMaxWidth().heightIn(max = 230.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(streams.size) { index ->
                            val stream = streams[index]
                            StreamRow(stream, index, enabled = !busy, short = stream.key in shortKeys, modifier = if (index == 0) Modifier.focusRequester(firstRow) else Modifier) {
                                // HLS and DASH streams can carry several qualities; other files play as they are.
                                if (stream.hasQualities) picked = stream else onPlay(stream, null)
                            }
                        }
                    }
                }
            } else {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StreamBadge(chosen.kind)
                    Text(chosen.host, color = BrowserText, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                val list = qualities
                if (list == null) {
                    Text(if (busy) "Starting the built-in player…" else "Reading the picture qualities of this stream…", color = BrowserMuted, fontSize = 11.sp)
                } else {
                    Text("Auto changes quality with your connection. A fixed quality stays at that picture size.", color = BrowserMuted, fontSize = 11.sp)
                    androidx.compose.foundation.lazy.LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        item { QualityChip("Auto", "best for connection", Modifier.focusRequester(firstChip)) { if (!busy) onPlay(chosen, null) } }
                        items(list.size) { index ->
                            val height = list[index]
                            QualityChip(qualityLabel(height), if (height >= 2000) "${height}p" else if (height >= 1080) "Full HD" else if (height >= 720) "HD" else "SD") { if (!busy) onPlay(chosen, height) }
                        }
                    }
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                if (chosen != null && !busy) TextButton(onClick = { picked = null }) { Text("‹ Streams", color = BrowserText, fontWeight = FontWeight.Bold) }
                TextButton(onClick = onClose) { Text("Close", color = BrowserText, fontWeight = FontWeight.Bold) }
            }
        }
    }
}

/** One file downloaded by the Watch It browser. */
private class BrowserDownload(val id: Long, val title: String, val status: Int, val done: Long, val total: Long, val mime: String, val playUri: String?)

private val PLAYABLE_EXTENSIONS = setOf("mp4", "mkv", "webm", "avi", "mov", "m4v", "ts", "m2ts", "mpg", "mpeg", "3gp", "flv", "wmv", "mp3", "m4a", "aac", "flac", "ogg", "opus", "wav")

private fun BrowserDownload.playable(): Boolean =
    playUri != null && (mime.startsWith("video/", true) || mime.startsWith("audio/", true) || title.substringAfterLast('.', "").lowercase() in PLAYABLE_EXTENSIONS)

private fun downloadSizeText(bytes: Long): String = when {
    bytes < 0 -> ""
    bytes >= 1_073_741_824L -> String.format(java.util.Locale.US, "%.2f GB", bytes / 1_073_741_824.0)
    bytes >= 1_048_576L -> String.format(java.util.Locale.US, "%.1f MB", bytes / 1_048_576.0)
    else -> "${bytes / 1024} KB"
}

private fun BrowserDownload.statusText(): String = when (status) {
    DownloadManager.STATUS_SUCCESSFUL -> listOf("Finished", downloadSizeText(total)).filter { it.isNotBlank() }.joinToString(" · ")
    DownloadManager.STATUS_FAILED -> "Failed"
    DownloadManager.STATUS_PAUSED -> "Paused"
    DownloadManager.STATUS_PENDING -> "Waiting"
    else -> if (total > 0) "Downloading ${(done * 100 / total).toInt()}% · ${downloadSizeText(done)} of ${downloadSizeText(total)}" else "Downloading ${downloadSizeText(done)}"
}

/** The browser's downloads, newest first. Finished files get the address the built-in player reads them from. */
private fun loadBrowserDownloads(context: Context): List<BrowserDownload> {
    val manager = context.getSystemService(Context.DOWNLOAD_SERVICE) as? DownloadManager ?: return emptyList()
    val out = ArrayList<BrowserDownload>()
    runCatching {
        manager.query(DownloadManager.Query())?.use { c ->
            val idCol = c.getColumnIndexOrThrow(DownloadManager.COLUMN_ID)
            val titleCol = c.getColumnIndexOrThrow(DownloadManager.COLUMN_TITLE)
            val statusCol = c.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS)
            val doneCol = c.getColumnIndexOrThrow(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR)
            val totalCol = c.getColumnIndexOrThrow(DownloadManager.COLUMN_TOTAL_SIZE_BYTES)
            val mimeCol = c.getColumnIndexOrThrow(DownloadManager.COLUMN_MEDIA_TYPE)
            val localCol = c.getColumnIndexOrThrow(DownloadManager.COLUMN_LOCAL_URI)
            while (c.moveToNext()) {
                val id = c.getLong(idCol)
                val status = c.getInt(statusCol)
                var playUri: String? = null
                if (status == DownloadManager.STATUS_SUCCESSFUL) {
                    val local = c.getString(localCol).orEmpty()
                    val path = if (local.startsWith("file:", true)) Uri.parse(local).path else null
                    playUri = if (path != null && java.io.File(path).canRead()) local
                    else runCatching { manager.getUriForDownloadedFile(id)?.toString() }.getOrNull()
                }
                out.add(BrowserDownload(id, c.getString(titleCol).orEmpty().ifBlank { "Download $id" }, status, c.getLong(doneCol), c.getLong(totalCol), c.getString(mimeCol).orEmpty(), playUri))
            }
        }
    }
    return out.sortedByDescending { it.id }
}

/** ☰ > Downloads: the files this browser downloaded. Finished videos and audio play in the built-in player. */
@Composable
private fun BrowserDownloadsDialog(onPlay: (String, String) -> Unit, onClose: () -> Unit) {
    val context = LocalContext.current.applicationContext
    var downloads by remember { mutableStateOf<List<BrowserDownload>?>(null) }
    var refresh by remember { mutableIntStateOf(0) }
    // The list is read again every second while it is open, so progress and finished files show up by themselves.
    LaunchedEffect(refresh) {
        while (true) {
            downloads = withContext(Dispatchers.IO) { loadBrowserDownloads(context) }
            delay(1000)
        }
    }
    AlertDialog(onDismissRequest = onClose, title = { Text("Downloads") }, text = {
        val list = downloads
        when {
            list == null -> Text("Loading…")
            list.isEmpty() -> Text("No downloads yet. Files you download in this browser are listed here.")
            else -> LazyColumn(Modifier.height(420.dp).width(480.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                items(list, key = { it.id }) { item ->
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        TextButton(onClick = {
                            val uri = item.playUri
                            when {
                                item.status != DownloadManager.STATUS_SUCCESSFUL -> Toast.makeText(context, "This download is not finished yet.", Toast.LENGTH_SHORT).show()
                                uri == null -> Toast.makeText(context, "The file is no longer on this device.", Toast.LENGTH_SHORT).show()
                                !item.playable() -> Toast.makeText(context, "This file is not a video or audio file, so it cannot be played here.", Toast.LENGTH_LONG).show()
                                else -> onPlay(item.title, uri)
                            }
                        }, modifier = Modifier.weight(1f)) {
                            Column(Modifier.fillMaxWidth()) {
                                Text((if (item.playable()) "▶ " else "") + item.title, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(item.statusText(), fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                        TextButton(onClick = {
                            // Removes the entry and deletes its file.
                            runCatching { (context.getSystemService(Context.DOWNLOAD_SERVICE) as? DownloadManager)?.remove(item.id) }
                            downloads = list.filter { it.id != item.id }
                            refresh++
                        }) { Text("Delete") }
                    }
                }
            }
        }
    }, confirmButton = { TextButton(onClick = onClose) { Text("Close") } })
}

@Composable
private fun BrowserListDialog(title: String, entries: List<Pair<String, String>>, onOpen: (String) -> Unit, onClose: () -> Unit) {
    AlertDialog(onDismissRequest = onClose, title = { Text(title) }, text = {
        if (entries.isEmpty()) Text("Nothing saved yet.") else LazyColumn(Modifier.height(420.dp).width(480.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            items(entries) { item -> TextButton(onClick = { onOpen(item.second) }, modifier = Modifier.fillMaxWidth()) { Text(item.first.ifBlank { item.second }, maxLines = 1, overflow = TextOverflow.Ellipsis) } }
        }
    }, confirmButton = { TextButton(onClick = onClose) { Text("Close") } })
}

/** Continues the page's video from the given second: the video that was playing when the player took over, otherwise the largest one. */
private fun resumeMediaJs(seconds: Double): String =
    "(function(t){function go(d){try{var m=d.querySelectorAll('video');var best=null;" +
    "for(var i=0;i<m.length;i++){var v=m[i];if(v.__leonceWasPlaying){best=v;break;}" +
    "if(!best||v.clientWidth*v.clientHeight>best.clientWidth*best.clientHeight)best=v;}" +
    "if(best){try{if(isFinite(best.duration)&&t>0&&t<best.duration-2)best.currentTime=t;}catch(e){}" +
    "try{var p=best.play();if(p&&p.catch)p.catch(function(){});}catch(e){}return true;}" +
    "var f=d.querySelectorAll('iframe');for(var j=0;j<f.length;j++){try{if(f[j].contentDocument&&go(f[j].contentDocument))return true;}catch(e){}}" +
    "}catch(e){}return false;}return go(document)?'resumed':'none';})(" + seconds + ")"

/** Picture heights (for example 2160, 1080, 720) offered by an HLS or DASH stream, highest first. Empty when it cannot be read. */
private fun readStreamQualities(url: String, headers: Map<String, String>): List<Int> {
    val heights = sortedSetOf<Int>()
    runCatching {
        val connection = java.net.URL(url).openConnection() as java.net.HttpURLConnection
        try {
            connection.connectTimeout = 6000
            connection.readTimeout = 6000
            connection.instanceFollowRedirects = true
            headers.forEach { (name, value) -> connection.setRequestProperty(name, value) }
            if (connection.responseCode !in 200..299) return@runCatching
            // Stream lists are small text files; only the first part is read.
            val buffer = CharArray(300_000)
            val text = connection.inputStream.bufferedReader().use { reader ->
                var total = 0
                while (total < buffer.size) {
                    val n = reader.read(buffer, total, buffer.size - total)
                    if (n <= 0) break
                    total += n
                }
                String(buffer, 0, total)
            }
            // HLS: RESOLUTION=1920x1080 on each quality line. DASH: height="1080" on each picture version.
            Regex("RESOLUTION=\\d+x(\\d+)", RegexOption.IGNORE_CASE).findAll(text).forEach { m -> m.groupValues[1].toIntOrNull()?.let(heights::add) }
            if (text.contains("<MPD", ignoreCase = true)) {
                Regex("\\bheight=\"(\\d+)\"").findAll(text).forEach { m -> m.groupValues[1].toIntOrNull()?.let(heights::add) }
            }
        } finally {
            connection.disconnect()
        }
    }
    return heights.filter { it in 100..4500 }.sortedDescending()
}

/** Downloads the start of a small text file (a stream list). Empty when it cannot be read. */
private fun fetchStreamText(url: String, headers: Map<String, String>, limit: Int = 300_000): String =
    runCatching {
        val connection = java.net.URL(url).openConnection() as java.net.HttpURLConnection
        try {
            connection.connectTimeout = 6000
            connection.readTimeout = 6000
            connection.instanceFollowRedirects = true
            headers.forEach { (name, value) -> connection.setRequestProperty(name, value) }
            if (connection.responseCode !in 200..299) "" else {
                val buffer = CharArray(limit)
                connection.inputStream.bufferedReader().use { reader ->
                    var total = 0
                    while (total < buffer.size) {
                        val n = reader.read(buffer, total, buffer.size - total)
                        if (n <= 0) break
                        total += n
                    }
                    String(buffer, 0, total)
                }
            }
        } finally {
            connection.disconnect()
        }
    }.getOrDefault("")

/** Size in bytes of a video file on the web, or -1 when the server does not say. Only the first byte is asked for. */
private fun fetchStreamSize(url: String, headers: Map<String, String>): Long =
    runCatching {
        val connection = java.net.URL(url).openConnection() as java.net.HttpURLConnection
        try {
            connection.connectTimeout = 6000
            connection.readTimeout = 6000
            connection.instanceFollowRedirects = true
            headers.forEach { (name, value) -> connection.setRequestProperty(name, value) }
            connection.setRequestProperty("Range", "bytes=0-0")
            val code = connection.responseCode
            val range = connection.getHeaderField("Content-Range").orEmpty()
            when {
                code == 206 && range.contains('/') -> range.substringAfterLast('/').trim().toLongOrNull() ?: -1L
                code == 200 -> connection.getHeaderField("Content-Length")?.trim()?.toLongOrNull() ?: -1L
                else -> -1L
            }
        } finally {
            connection.disconnect()
        }
    }.getOrDefault(-1L)

/** Videos shorter than this many seconds count as short clips (adverts, previews). */
private const val SHORT_CLIP_SECONDS = 120.0
/** Single video files smaller than this count as short clips. */
private const val SHORT_CLIP_BYTES = 12L * 1024 * 1024

private val ADVERT_ADDRESS = Regex("(^|[/_.=&?-])(ads?|adv|advert[a-z]*|preroll|midroll|postroll|vast|vpaid|sponsor[a-z]*|promo)([/_.=&?-]|$)", RegexOption.IGNORE_CASE)

/** Total length in seconds of an HLS list, or -1 when it is live or cannot be read. A main list is followed to its first quality. */
private fun hlsSeconds(url: String, headers: Map<String, String>, depth: Int = 0): Double {
    val text = fetchStreamText(url, headers)
    if (!text.contains("#EXTM3U")) return -1.0
    val lines = text.lines().map { it.trim() }
    if (text.contains("#EXT-X-STREAM-INF")) {
        if (depth > 0) return -1.0
        val at = lines.indexOfFirst { it.startsWith("#EXT-X-STREAM-INF") }
        val next = lines.drop(at + 1).firstOrNull { it.isNotBlank() && !it.startsWith("#") } ?: return -1.0
        val child = runCatching { java.net.URL(java.net.URL(url), next).toString() }.getOrNull() ?: return -1.0
        return hlsSeconds(child, headers, depth + 1)
    }
    // No end mark: a live stream.
    if (!text.contains("#EXT-X-ENDLIST")) return -1.0
    return lines.filter { it.startsWith("#EXTINF:") }.sumOf { it.removePrefix("#EXTINF:").substringBefore(',').trim().toDoubleOrNull() ?: 0.0 }
}

/** Total length in seconds written in a DASH list, or -1 when it is live or not stated. */
private fun dashSeconds(url: String, headers: Map<String, String>): Double {
    val text = fetchStreamText(url, headers, 60_000)
    if (text.contains("type=\"dynamic\"")) return -1.0
    val m = Regex("mediaPresentationDuration=\"PT(?:(\\d+)H)?(?:(\\d+)M)?(?:([\\d.]+)S)?\"").find(text) ?: return -1.0
    val h = m.groupValues[1].toDoubleOrNull() ?: 0.0
    val min = m.groupValues[2].toDoubleOrNull() ?: 0.0
    val sec = m.groupValues[3].toDoubleOrNull() ?: 0.0
    return h * 3600 + min * 60 + sec
}

/** True when the stream looks like an advert or preview: an advertising address, or a video shorter than two minutes.
 *  Live streams and streams that cannot be measured count as real videos. Runs off the main thread. */
private fun isShortClip(stream: StreamFound, headers: Map<String, String>): Boolean {
    if (blockedHost(stream.url)) return true
    if (ADVERT_ADDRESS.containsMatchIn(stream.host + stream.path)) return true
    return when (stream.kind) {
        "HLS" -> hlsSeconds(stream.url, headers).let { it >= 0 && it < SHORT_CLIP_SECONDS }
        "DASH" -> dashSeconds(stream.url, headers).let { it >= 0 && it < SHORT_CLIP_SECONDS }
        else -> fetchStreamSize(stream.url, headers).let { it in 0 until SHORT_CLIP_BYTES }
    }
}

private fun qualityLabel(height: Int): String = when {
    height >= 2000 -> "4K"
    height >= 1400 -> "1440p"
    else -> "${height}p"
}

private fun siteOf(url: String): String {
    val host = runCatching { Uri.parse(url).host?.lowercase(Locale.US).orEmpty() }.getOrDefault("")
    val parts = host.split('.')
    return if (parts.size > 2) parts.takeLast(2).joinToString(".") else host
}

/** True when both addresses belong to the same website (same main domain). */
private fun sameSite(a: String, b: String): Boolean {
    val first = siteOf(a)
    return first.isNotBlank() && first == siteOf(b)
}

/** True when ads and pop-ups are blocked for the page at this address: Block ads is On and the site is not on the allowed list. */
private fun adsBlocked(pageUrl: String): Boolean =
    BrowserSettings.blockAds && siteOf(pageUrl) !in BrowserSettings.adsAllowedSites

/** Web address hidden inside an "open in another app" link (intent://...), or null when it has none. */
private fun inAppAddressOf(url: String): String? {
    if (!url.startsWith("intent:", true)) return null
    val intent = runCatching { android.content.Intent.parseUri(url, android.content.Intent.URI_INTENT_SCHEME) }.getOrNull() ?: return null
    val fallback = intent.getStringExtra("browser_fallback_url")
    if (fallback != null && isWebUrl(fallback)) return fallback
    return intent.dataString?.takeIf(::isWebUrl)
}

/** Every link stays in the Watch It browser. Web pages load in this tab. Links meant for another app or an outside
 *  browser are never handed over: their web address is opened here when they carry one, otherwise they are stopped.
 *  Returns true when the link was handled here instead of by the WebView. */
private fun keepLinkInApp(view: WebView, url: String, tellUser: Boolean): Boolean {
    if (isWebUrl(url)) return false
    val inApp = inAppAddressOf(url)
    if (inApp != null) view.loadUrl(inApp)
    else if (tellUser) Toast.makeText(view.context, "This link opens another app. Watch It keeps everything in this browser.", Toast.LENGTH_SHORT).show()
    return true
}

private fun createBrowserWebView(
    context: Context,
    tab: BrowserTab,
    changed: () -> Unit,
    onState: (String) -> Unit,
    onMagnet: (String) -> Unit,
    onMagnetShelf: (List<DetectedMagnet>) -> Unit,
    onStream: (String, String) -> Unit,
    onNewTab: (String) -> Unit
): WebView = WebView(context).apply {
    tab.webView = this
    setBackgroundColor(android.graphics.Color.rgb(7, 9, 13))
    settings.apply {
        javaScriptEnabled = true
        domStorageEnabled = true
        databaseEnabled = true
        builtInZoomControls = false
        displayZoomControls = false
        javaScriptCanOpenWindowsAutomatically = false
        // Links the user presses that ask for a new window open in a new Watch It tab (see onCreateWindow).
        // Pages still cannot open windows by themselves; nothing is sent to another browser.
        setSupportMultipleWindows(true)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) safeBrowsingEnabled = true
        allowFileAccess = false
        allowContentAccess = false
        // Streaming sites load video from plain-HTTP CDNs; strict blocking breaks playback.
        mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
        // Pages start video with scripts after a player click; no gesture requirement.
        mediaPlaybackRequiresUserGesture = false
        // Some sites refuse streams to a WebView user agent; present as Chrome.
        userAgentString?.let { ua -> if (ua.contains("; wv", true)) userAgentString = ua.replace("; wv", "", ignoreCase = true) }
    }
    // New tabs open in the layout chosen in the menu (Desktop site On/Off).
    if (BrowserSettings.desktopSite) applyDesktopMode(this, true) else applyPageZoom(this)
    CookieManager.getInstance().setAcceptThirdPartyCookies(this, false)
    addJavascriptInterface(object {
        // The page's ad remover reports each ad box it removed.
        @JavascriptInterface fun ad() { Handler(Looper.getMainLooper()).post { tab.blocked.intValue++ } }
        @JavascriptInterface fun magnet(uri: String) { Handler(Looper.getMainLooper()).post { onMagnet(uri) } }
        @JavascriptInterface fun shelf(json: String) {
            Handler(Looper.getMainLooper()).post {
                val unique = LinkedHashMap<String, DetectedMagnet>()
                runCatching {
                    val array = JSONArray(json)
                    for (i in 0 until array.length()) {
                        val item = array.getJSONObject(i)
                        val uri = item.optString("url").trim()
                        if (BrowserMagnetAdapter.isSupported(uri)) unique.putIfAbsent(
                            uri.lowercase(Locale.US),
                            DetectedMagnet(item.optString("title").ifBlank { magnetDisplayTitle(uri) }, uri, item.optString("thumbnail"), item.optString("runtime"), item.optString("plot"))
                        )
                    }
                }
                onMagnetShelf(unique.values.take(100))
            }
        }
    }, "LeonceMagnet")
    webViewClient = object : WebViewClient() {
        override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
            val uri = request.url.toString()
            if (uri.startsWith("magnet:", true)) { onMagnet(uri); return true }
            if (adsBlocked(tab.url) && blockedHost(uri)) { tab.blocked.intValue++; return true }
            return keepLinkInApp(view, uri, request.isForMainFrame && request.hasGesture())
        }
        override fun shouldOverrideUrlLoading(view: WebView, url: String): Boolean {
            if (url.startsWith("magnet:", true)) { onMagnet(url); return true }
            if (adsBlocked(tab.url) && blockedHost(url)) { tab.blocked.intValue++; return true }
            return keepLinkInApp(view, url, false)
        }
        override fun doUpdateVisitedHistory(view: WebView, url: String?, isReload: Boolean) {
            // The address changed inside the same page (site navigation): the previous page's streams no longer apply.
            if (!isReload && url != null && url != tab.url) {
                tab.streams.clear()
                tab.shortClips.clear()
                tab.url = url
            }
            super.doUpdateVisitedHistory(view, url, isReload)
        }
        override fun onPageStarted(view: WebView, url: String, favicon: Bitmap?) {
            // A new page: the streams of the page before no longer apply.
            tab.streams.clear()
            tab.shortClips.clear()
            tab.autoDone = false
            tab.blocked.intValue = 0
            tab.url = url; tab.progress = 5; onState(url); changed()
            if (BrowserSettings.desktopSite) view.evaluateJavascript(desktopViewportJs(), null)
        }
        override fun onPageCommitVisible(view: WebView, url: String) {
            if (BrowserSettings.desktopSite) view.evaluateJavascript(desktopViewportJs(), null)
            // The ad remover starts as soon as the page first shows, not only when it has finished loading.
            if (adsBlocked(url)) view.evaluateJavascript(AUTO_POPUP_JS, null)
        }
        override fun onPageFinished(view: WebView, url: String) {
            if (BrowserSettings.desktopSite) view.evaluateJavascript(desktopViewportJs(), null)
            if (adsBlocked(url)) view.evaluateJavascript(AUTO_POPUP_JS, null)
            tab.url = url; tab.title = view.title.orEmpty().ifBlank { url }; tab.progress = 100; onState(url); changed()
            BrowserStore.recordHistory(context.applicationContext, tab.title, url)
            // Known ad boxes are hidden only where ads are blocked. Magnet links are collected on every page.
            if (adsBlocked(url)) view.evaluateJavascript("(function(){var css=document.createElement('style');css.textContent='[id^=google_ads],[id*=ad-container],[class*=adsbygoogle],[class*=popup-ad],[class*=popunder],[class*=ad-banner],iframe[src*=doubleclick],ins.adsbygoogle,[id^=div-gpt-ad],[class*=in-page-push],[class*=inpage-push],[id*=inpage-push],[class*=push-notification-ad],[class*=sticky-ad],[id*=sticky-ad],[class*=floating-ad],[id*=floating-ad],[class*=ad-overlay],[id*=ad-overlay]{display:none!important;visibility:hidden!important;}';document.documentElement.appendChild(css);})();", null)
            view.evaluateJavascript("(function(){var out=[];document.querySelectorAll('a[href]').forEach(function(a){var h=a.href||'';if(h.toLowerCase().indexOf('magnet:?')===0){var box=a.closest('article,li,.card,.item,.release,div')||a.parentElement||a;var img=box.querySelector('img');var raw=(box.innerText||a.innerText||'').replace(/\\s+/g,' ').trim();var title=(a.innerText||a.getAttribute('title')||a.getAttribute('aria-label')||box.querySelector('h1,h2,h3,h4,.title,.name')?.innerText||'').replace(/\\s+/g,' ').trim();if(!title)title='Detected magnet';var runtime=(raw.match(/\\b\\d{1,3}\\s*(?:h|hr|hrs|hour|hours|m|min|mins|minute|minutes)\\b/i)||[''])[0];var plot=raw.replace(title,'').replace(h,'').replace(runtime,'').trim().slice(0,240);out.push({title:title,url:h,thumbnail:img?img.src:'',runtime:runtime,plot:plot});a.addEventListener('click',function(e){e.preventDefault();LeonceMagnet.magnet(h);});}});LeonceMagnet.shelf(JSON.stringify(out));})();", null)
        }
        override fun onReceivedError(view: WebView, request: WebResourceRequest, error: android.webkit.WebResourceError) { tab.progress = 100; changed() }
        override fun onReceivedSslError(view: WebView, handler: android.webkit.SslErrorHandler, error: android.net.http.SslError) { handler.cancel() }
        override fun shouldInterceptRequest(view: WebView, request: WebResourceRequest): WebResourceResponse? {
            val url = request.url.toString()
            if (adsBlocked(tab.url) && blockedHost(url)) { Handler(Looper.getMainLooper()).post { tab.blocked.intValue++ }; return WebResourceResponse("text/plain", "utf-8", ByteArrayInputStream(ByteArray(0))) }
            if (isMediaRequest(url)) {
                val referer = request.requestHeaders?.get("Referer") ?: tab.url
                Log.i(BROWSER_LOG_TAG, "Media stream detected: $url (referer: $referer)")
                Handler(Looper.getMainLooper()).post { onStream(url, referer) }
            } else if (url.startsWith("blob:")) {
                Log.w(BROWSER_LOG_TAG, "blob: stream cannot be handed to the player: $url")
            }
            return super.shouldInterceptRequest(view, request)
        }
        override fun shouldInterceptRequest(view: WebView, url: String): WebResourceResponse? {
            if (adsBlocked(tab.url) && blockedHost(url)) { Handler(Looper.getMainLooper()).post { tab.blocked.intValue++ }; return WebResourceResponse("text/plain", "utf-8", ByteArrayInputStream(ByteArray(0))) }
            if (isMediaRequest(url)) {
                Log.i(BROWSER_LOG_TAG, "Media stream detected: $url (referer: ${tab.url})")
                Handler(Looper.getMainLooper()).post { onStream(url, tab.url) }
            }
            return super.shouldInterceptRequest(view, url)
        }
    }
    webChromeClient = object : WebChromeClient() {
        override fun onProgressChanged(view: WebView, newProgress: Int) { tab.progress = newProgress; onState(tab.url); changed() }
        override fun onReceivedTitle(view: WebView, title: String?) { tab.title = title.orEmpty(); changed() }
        override fun onCreateWindow(view: WebView, isDialog: Boolean, isUserGesture: Boolean, resultMsg: android.os.Message?): Boolean {
            // Only a link the user pressed may open a tab. Windows a page opens by itself stay blocked.
            val transport = resultMsg?.obj as? WebView.WebViewTransport
            if (!isUserGesture || transport == null) return false
            // A short-lived helper view receives the new window only to read its address; the address then opens in a new tab.
            val probe = WebView(view.context)
            val main = Handler(Looper.getMainLooper())
            // The link under the cursor when it was pressed, and the page it is on. Used to tell a real link from an ad window.
            val pressed = runCatching { view.hitTestResult }.getOrNull()
                ?.takeIf { it.type == WebView.HitTestResult.SRC_ANCHOR_TYPE || it.type == WebView.HitTestResult.SRC_IMAGE_ANCHOR_TYPE }?.extra.orEmpty()
            val pageUrl = tab.url
            var taken = false
            fun finish() { main.post { runCatching { probe.stopLoading(); probe.destroy() } } }
            fun take(url: String) {
                if (taken || url.isBlank() || url == "about:blank") return
                taken = true
                when {
                    url.startsWith("magnet:", true) -> onMagnet(url)
                    adsBlocked(pageUrl) && blockedHost(url) -> tab.blocked.intValue++
                    // Block ads: a press may open a new tab only for the link that was pressed, or for a page of the same site.
                    // Ad windows that a page opens on any press ("pop-unders") go to another site and are dropped.
                    adsBlocked(pageUrl) && isWebUrl(url) && !sameSite(url, pageUrl) && !sameSite(url, pressed) -> {
                        tab.blocked.intValue++
                        Toast.makeText(view.context, "Blocked an ad window", Toast.LENGTH_SHORT).show()
                    }
                    isWebUrl(url) -> onNewTab(url)
                    else -> inAppAddressOf(url)?.let(onNewTab)
                }
                finish()
            }
            probe.webViewClient = object : WebViewClient() {
                override fun shouldOverrideUrlLoading(v: WebView, request: WebResourceRequest): Boolean { take(request.url.toString()); return true }
                override fun shouldOverrideUrlLoading(v: WebView, url: String): Boolean { take(url); return true }
                override fun onPageStarted(v: WebView, url: String, favicon: Bitmap?) { take(url) }
            }
            // A window that never gets an address is thrown away.
            main.postDelayed({ if (!taken) { taken = true; finish() } }, 10_000)
            transport.webView = probe
            resultMsg.sendToTarget()
            return true
        }
    }
    setDownloadListener(DownloadListener { url, userAgent, contentDisposition, mimeType, _ ->
        if (!isWebUrl(url)) return@DownloadListener
        val request = DownloadManager.Request(Uri.parse(url)).apply {
            setMimeType(mimeType); addRequestHeader("User-Agent", userAgent); setTitle(URLUtil.guessFileName(url, contentDisposition, mimeType)); setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED); setDestinationInExternalFilesDir(context.applicationContext, Environment.DIRECTORY_DOWNLOADS, URLUtil.guessFileName(url, contentDisposition, mimeType))
        }
        (context.getSystemService(Context.DOWNLOAD_SERVICE) as? DownloadManager)?.enqueue(request)
        Toast.makeText(context, "Download started. Find it in ☰ > Downloads.", Toast.LENGTH_SHORT).show()
    })
    loadUrl(tab.url)
}


@Composable
private fun MagnetShelfCard(item: DetectedMagnet, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(BrowserPanel, RoundedCornerShape(12.dp))
            .border(1.dp, BrowserPanel2, RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .focusable()
            .padding(8.dp)
    ) {
        PosterThumbnail(item.thumbnailUrl, Modifier.fillMaxWidth().height(190.dp))
        Spacer(Modifier.height(7.dp))
        Text(item.title.ifBlank { magnetDisplayTitle(item.url) }, color = BrowserText, fontSize = 15.sp, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
        Text(item.runtime.ifBlank { "Runtime unavailable" }, color = BrowserAccent, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(item.plot.ifBlank { "Select to inspect this release and send it to the existing Magnet Engine." }, color = BrowserMuted, fontSize = 11.sp, lineHeight = 14.sp, maxLines = 3, overflow = TextOverflow.Ellipsis)
    }
}

/** Shared poster cache: each image is downloaded once, downsampled, and at most three download at a time. */
private object PosterCache {
    private val cache = object : android.util.LruCache<String, Bitmap>(((Runtime.getRuntime().maxMemory() / 1024) / 16).toInt()) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount / 1024
    }
    private val slots = kotlinx.coroutines.sync.Semaphore(3)

    fun get(url: String): Bitmap? = cache.get(url)

    suspend fun load(url: String): Bitmap? {
        cache.get(url)?.let { return it }
        val bitmap = slots.withPermit {
            withContext(Dispatchers.IO) {
                runCatching {
                    val connection = java.net.URL(url).openConnection() as java.net.HttpURLConnection
                    connection.connectTimeout = 6000
                    connection.readTimeout = 8000
                    val bytes = connection.inputStream.use { it.readBytes() }
                    connection.disconnect()
                    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
                    var sample = 1
                    while (bounds.outWidth / (sample * 2) >= 360) sample *= 2
                    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, BitmapFactory.Options().apply { inSampleSize = sample })
                }.getOrNull()
            }
        }
        if (bitmap != null) cache.put(url, bitmap)
        return bitmap
    }
}

@Composable
private fun PosterThumbnail(url: String, modifier: Modifier = Modifier) {
    var bitmap by remember(url) { mutableStateOf<Bitmap?>(PosterCache.get(url)) }
    LaunchedEffect(url) {
        if (bitmap == null && isWebUrl(url)) bitmap = PosterCache.load(url)
    }
    Box(modifier.background(BrowserPanel2, RoundedCornerShape(8.dp)), contentAlignment = Alignment.Center) {
        bitmap?.let { Image(bitmap = it.asImageBitmap(), contentDescription = "Poster", modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop) }
            ?: Text("⚡", color = BrowserAccent, fontSize = 34.sp, fontWeight = FontWeight.Black)
    }
}

/** Goes back to the previous real page: skips duplicate and blank history entries (redirects). */
private fun goBackPage(web: WebView): Boolean {
    val list = web.copyBackForwardList()
    val current = list.currentItem?.url
    var i = list.currentIndex - 1
    while (i >= 0) {
        val url = list.getItemAtIndex(i)?.url
        if (!url.isNullOrBlank() && url != current && url != "about:blank") break
        i--
    }
    if (i < 0) return false
    web.goBackOrForward(i - list.currentIndex)
    return true
}


@Composable
private fun BrowserHomePage(
    scrollState: ScrollState,
    query: String,
    onQueryChange: (String) -> Unit,
    onStart: () -> Unit,
    onShelf: () -> Unit,
    shortcuts: List<BrowserWebsiteShortcut>,
    onShortcut: (String) -> Unit,
    recent: List<BrowserHistory>,
    onRecent: (String) -> Unit,
    onTypingChange: (Boolean) -> Unit
) {
    val searchFocus = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { searchFocus.requestFocus() } }
    Box(
        Modifier
            .fillMaxSize()
            .background(Brush.radialGradient(listOf(Color(0xFF183C58), Color(0xFF0B1726), BrowserBackground)))
    ) {
        Column(Modifier.fillMaxSize().verticalScroll(scrollState).padding(horizontal = 24.dp, vertical = 18.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text("Watch It", color = Color(0xFFFFD86B), fontSize = 30.sp, fontWeight = FontWeight.Black, modifier = Modifier.padding(top = 6.dp))
            Text("Stream HD to 4K Quality content of your choice directly & Save to continue from Catch Up.", color = BrowserMuted, fontSize = 13.sp, modifier = Modifier.padding(top = 4.dp, bottom = 16.dp))
            Row(Modifier.width(760.dp).background(Color(0xE6172A40), RoundedCornerShape(12.dp)).border(1.dp, Color(0x996384A1), RoundedCornerShape(12.dp)).padding(3.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("⌕", color = BrowserAccent, fontSize = 16.sp, modifier = Modifier.padding(horizontal = 10.dp))
                BasicTextField(
                    value = query,
                    onValueChange = onQueryChange,
                    singleLine = true,
                    textStyle = TextStyle(color = BrowserText, fontSize = 13.sp),
                    cursorBrush = SolidColor(BrowserAccent),
                    modifier = Modifier.weight(1f).height(28.dp).focusRequester(searchFocus).cursorTarget { searchFocus.requestFocus() }.onFocusChanged { onTypingChange(it.isFocused) },
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                    keyboardActions = KeyboardActions(onGo = { onStart() }),
                    decorationBox = { inner ->
                        Box(contentAlignment = Alignment.CenterStart) {
                            if (query.isEmpty()) Text("Enter a website address or search the web", color = BrowserMuted, fontSize = 13.sp)
                            inner()
                        }
                    }
                )
                Button(
                    onClick = { if (query.isBlank()) runCatching { searchFocus.requestFocus() } else onStart() },
                    colors = ButtonDefaults.buttonColors(containerColor = BrowserAccent, contentColor = Color(0xFF111820)),
                    shape = RoundedCornerShape(8.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                    modifier = Modifier.height(28.dp).cursorTarget { if (query.isBlank()) runCatching { searchFocus.requestFocus() } else onStart() }
                ) { Text("Start browsing", fontSize = 11.sp, fontWeight = FontWeight.Black) }
            }
            Column(Modifier.width(760.dp).padding(top = 22.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) { Text("Quick access to my Movies & Series", color = BrowserText, fontSize = 19.sp, fontWeight = FontWeight.Bold); Text("Use the remote to choose", color = BrowserMuted, fontSize = 13.sp) }
                LazyVerticalGrid(
                    columns = GridCells.Fixed(4),
                    modifier = Modifier.fillMaxWidth().height(186.dp).padding(top = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    userScrollEnabled = false
                ) {
                    items(shortcuts, key = { it.url }) { shortcut ->
                        HomeQuickTile(shortcut.icon, shortcut.title, shortcut.subtitle, { onShortcut(shortcut.url) })
                    }
                }
                Row(Modifier.fillMaxWidth().padding(top = 27.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) { Text("Continue browsing", color = BrowserText, fontSize = 19.sp, fontWeight = FontWeight.Bold); Text("Private to this device", color = BrowserMuted, fontSize = 13.sp) }
                Row(Modifier.fillMaxWidth().padding(top = 13.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    if (recent.isEmpty()) {
                        HomeRecentCard("◉", "No recent pages yet", "Your visited sites will appear here", {}, Modifier.weight(1f))
                        HomeRecentCard("⌕", "Start with a search", "Enter a URL or search term above", {}, Modifier.weight(1f))
                    } else recent.forEach { item -> HomeRecentCard("◉", item.title, item.url, { onRecent(item.url) }, Modifier.weight(1f)) }
                }
            }
        }
    }
}

@Composable
private fun HomeQuickTile(icon: String, title: String, subtitle: String, onClick: () -> Unit, highlighted: Boolean = false) {
    var focused by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth().height(84.dp).background(if (focused || highlighted) Color(0xFF1B3047) else Color(0xC6172A40), RoundedCornerShape(14.dp)).border(if (focused || highlighted) 2.dp else 1.dp, if (focused || highlighted) BrowserAccent else Color(0x664F6F8D), RoundedCornerShape(14.dp)).onFocusChanged { focused = it.isFocused }.clickable(onClick = onClick).focusable().cursorTarget(onClick = onClick), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Text(icon, color = BrowserAccent, fontSize = 20.sp, fontWeight = FontWeight.Black)
        Text(title, color = BrowserText, fontSize = 14.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 7.dp))
        Text(subtitle, color = BrowserMuted, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun HomeRecentCard(icon: String, title: String, subtitle: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Row(modifier.height(67.dp).background(Color(0xB815293D), RoundedCornerShape(12.dp)).border(1.dp, Color(0x55395670), RoundedCornerShape(12.dp)).clickable(onClick = onClick).focusable().cursorTarget(onClick = onClick).padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(36.dp).background(Color(0xFF223D59), RoundedCornerShape(9.dp)), contentAlignment = Alignment.Center) { Text(icon, color = Color(0xFF6FBCFF), fontSize = 17.sp) }
        Column(Modifier.padding(start = 11.dp)) { Text(title, color = BrowserText, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis); Text(subtitle, color = BrowserMuted, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 4.dp)) }
    }
}

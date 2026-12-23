package com.linkup.app.ui.miron.live

import android.annotation.SuppressLint
import android.graphics.Color as AndroidColor
import android.view.ViewGroup
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import coil.compose.AsyncImage
import com.linkup.app.R
import com.linkup.app.data.BookItem
import com.linkup.app.data.BookPage
import com.linkup.app.data.BookPageBlockRow
import com.linkup.app.data.CourseVisualAsset
import com.linkup.app.data.LinkUpConfig
import com.linkup.app.ui.components.sleekCard
import com.linkup.app.ui.components.MironVoiceEqualizer
import com.linkup.app.ui.reader.BookHtmlBuilder
import com.linkup.app.ui.theme.LinkUpIcons
import com.linkup.app.ui.theme.LinkUpTheme
import org.json.JSONObject

@Composable
fun MironSoundwaveStage(
    sectionTitle: String,
    isSpeaking: Boolean,
    isBuffering: Boolean,
    t: (String, String) -> String
) {
    val colors = LinkUpTheme.colors
    val infinite = rememberInfiniteTransition(label = "soundwave")
    val pulse by infinite.animateFloat(
        initialValue = 1f,
        targetValue = if (isSpeaking) 1.18f else 1.03f,
        animationSpec = infiniteRepeatable(tween(1100), RepeatMode.Reverse),
        label = "swPulse"
    )
    val ringAlpha by infinite.animateFloat(
        initialValue = 0.55f,
        targetValue = 0.1f,
        animationSpec = infiniteRepeatable(tween(1400), RepeatMode.Reverse),
        label = "swAlpha"
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(28.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(modifier = Modifier.size(144.dp), contentAlignment = Alignment.Center) {
            Box(
                modifier = Modifier
                    .size(136.dp)
                    .scale(pulse)
                    .alpha(if (isSpeaking) ringAlpha else 0.18f)
                    .clip(CircleShape)
                    .border(2.dp, colors.accentTeal, CircleShape)
            )
            Box(
                modifier = Modifier
                    .size(110.dp)
                    .clip(CircleShape)
                    .background(Brush.radialGradient(listOf(colors.accentTeal.copy(alpha = 0.2f), Color.Transparent)))
                    .border(2.dp, colors.accentTeal.copy(alpha = 0.55f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                AsyncImage(
                    model = LinkUpConfig.MIRON_AVATAR_URL,
                    contentDescription = "Miron",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(94.dp)
                        .clip(CircleShape)
                )
            }
        }
        Spacer(Modifier.height(22.dp))
        Text(
            text = sectionTitle,
            color = colors.textPrimary,
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = FontFamily.Serif,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = if (isBuffering) {
                t("ml_buffering_audio", "Buffering Miron audio...")
            } else {
                t("ml_listening", "Listening to Miron explanation...")
            },
            color = if (isBuffering) colors.warning else colors.accentTeal,
            fontSize = 12.5.sp,
            fontWeight = FontWeight.Medium
        )
    }
}

@Composable
fun MironBookendStageCard(
    cardData: LiveStageCardData,
    isSpeaking: Boolean,
    t: (String, String) -> String
) {
    val colors = LinkUpTheme.colors
    val isSummary = cardData.mode == "summary"
    val accent = if (isSummary) colors.linkoinGold else colors.accentTeal

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp, vertical = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .sleekCard(
                    shape = RoundedCornerShape(24.dp),
                    containerColor = colors.surfaceElevated,
                    accentGlow = accent
                )
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(99.dp))
                        .background(accent.copy(alpha = 0.14f))
                        .border(1.dp, accent.copy(alpha = 0.4f), RoundedCornerShape(99.dp))
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        if (isSummary) LinkUpIcons.Bookmark else LinkUpIcons.Compass,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(13.dp)
                    )
                    Text(
                        text = cardData.badge ?: if (isSummary) t("ml_recap_badge", "KEY TAKEAWAYS RECAP") else t("ml_section_roadmap", "SECTION ROADMAP"),
                        color = accent,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(99.dp))
                        .background(if (isSpeaking) colors.accentTeal.copy(alpha = 0.16f) else colors.bg)
                        .padding(horizontal = 9.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    MironVoiceEqualizer(
                        isSpeaking = isSpeaking,
                        barColor = if (isSpeaking) colors.accentTeal else colors.textSecondary
                    )
                    Text(
                        text = if (isSpeaking) t("ml_card_speaking", "Speaking") else t("ml_card_paused", "Paused"),
                        color = if (isSpeaking) colors.accentTeal else colors.textSecondary,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            Text(
                text = cardData.title,
                color = colors.textPrimary,
                fontSize = 19.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Serif
            )

            if (!cardData.body.isNullOrBlank()) {
                Text(
                    text = cardData.body,
                    color = colors.textSecondary,
                    fontSize = 13.5.sp,
                    lineHeight = 20.sp
                )
            }

            cardData.items.forEachIndexed { idx, item ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(colors.bg.copy(alpha = 0.55f))
                        .border(1.dp, colors.border, RoundedCornerShape(12.dp))
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (isSummary) {
                        Icon(LinkUpIcons.CheckCircle, contentDescription = null, tint = colors.accentTeal, modifier = Modifier.size(16.dp))
                    } else {
                        Box(
                            modifier = Modifier
                                .size(24.dp)
                                .clip(CircleShape)
                                .background(accent.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("${idx + 1}", color = accent, fontFamily = FontFamily.Monospace, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                    Text(item, color = colors.textPrimary, fontSize = 13.5.sp, lineHeight = 19.sp, modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun MironSvgDiagramStage(
    asset: CourseVisualAsset,
    focusedNodeSlug: String?,
    modifier: Modifier = Modifier
) {
    val colors = LinkUpTheme.colors
    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    val latestFocusSlug = remember(focusedNodeSlug) { focusedNodeSlug }
    val webBgInt = if (colors.isDark) AndroidColor.parseColor("#090E18") else AndroidColor.parseColor("#F8FAFC")

    val htmlDoc = remember(asset.id, asset.contentPayload, colors.isDark) {
        val bg = if (colors.isDark) "#090e18" else "#f8fafc"
        val fg = if (colors.isDark) "#f8fafc" else "#0f172a"
        val themeClass = if (colors.isDark) "theme-dark" else "theme-light"
        """
<!DOCTYPE html>
<html class="$themeClass">
<head>
<meta charset="utf-8" />
<meta name="viewport" content="width=device-width, initial-scale=1.0, maximum-scale=2.5, user-scalable=yes" />
<link rel="preconnect" href="https://fonts.googleapis.com" />
<link rel="preconnect" href="https://fonts.gstatic.com" crossorigin />
<link href="https://fonts.googleapis.com/css2?family=Noto+Sans+Ethiopic:wght@400;600;700&family=Poppins:wght@400;500;600;700;800&family=Roboto+Mono:wght@500;700&display=swap" rel="stylesheet" />
<style>
  :root {
    --vis-bg: #090e18;
    --vis-surface: #111827;
    --vis-surface-card: #162032;
    --vis-border: #24324a;
    --vis-blue: #38bdf8;
    --vis-blue-dim: rgba(56, 189, 248, 0.12);
    --vis-green: #10b981;
    --vis-green-dim: rgba(16, 185, 129, 0.12);
    --vis-purple: #a855f7;
    --vis-purple-dim: rgba(168, 85, 247, 0.12);
    --vis-amber: #f59e0b;
    --vis-amber-dim: rgba(245, 158, 11, 0.12);
    --vis-rose: #f43f5e;
    --vis-rose-dim: rgba(244, 63, 94, 0.12);
    --vis-text: #f8fafc;
    --vis-text-muted: #94a3b8;
  }
  * { box-sizing: border-box; }
  html, body {
    margin: 0;
    padding: 8px;
    width: 100%;
    height: 100%;
    background: $bg;
    color: $fg;
    font-family: 'Poppins', 'Noto Sans Ethiopic', -apple-system, BlinkMacSystemFont, sans-serif;
    display: flex;
    align-items: center;
    justify-content: center;
    overflow: hidden;
    -webkit-font-smoothing: antialiased;
  }
  .vis-card {
    background: transparent !important;
    border: none !important;
    border-radius: 0 !important;
    padding: 0 !important;
    margin: 0 auto !important;
    width: 100% !important;
    height: 100% !important;
    max-width: 100% !important;
    display: flex !important;
    flex-direction: column !important;
    align-items: center !important;
    justify-content: center !important;
    box-shadow: none !important;
  }
  .vis-head, .vis-badge, .vis-title { display: none !important; }
  .vis-box {
    width: 100% !important;
    height: 100% !important;
    border-radius: 0 !important;
    background: transparent !important;
    border: none !important;
    overflow: hidden;
    display: flex !important;
    flex-direction: column !important;
    justify-content: center !important;
    align-items: center !important;
    padding: 0 !important;
  }
  svg.vis-desktop { display: none !important; }
  svg.vis-mobile { display: block !important; }
  svg:only-of-type { display: block !important; }
  svg {
    width: 100% !important;
    height: 100% !important;
    max-width: 100% !important;
    max-height: 100% !important;
    display: block;
    object-fit: contain;
    font-family: 'Poppins', 'Noto Sans Ethiopic', sans-serif;
  }
  svg text {
    font-family: 'Poppins', 'Noto Sans Ethiopic', sans-serif;
  }
  .vis-card .vis-node {
    transition: opacity 0.28s ease;
    transform-box: fill-box;
    transform-origin: center;
  }
  .vis-card[data-active-node] .vis-node:not(.is-focused) {
    opacity: 0.16 !important;
    pointer-events: none;
  }
  .vis-card[data-active-node] .vis-node.is-focused {
    opacity: 1 !important;
    transform: none;
  }
  .theme-light .vis-box text[fill="#fff"],
  .theme-light .vis-box text[fill="#ffffff"],
  .theme-light .vis-box text[fill="#f8fafc"] { fill: #0f172a !important; }
  .theme-light .vis-box text[fill="#94a3b8"] { fill: #475569 !important; }
  .theme-light .vis-box line[stroke="#253554"],
  .theme-light .vis-box line[stroke="#273754"] { stroke: #cbd5e1 !important; }
  .theme-light .vis-box circle[fill="#0f172a"],
  .theme-light .vis-box circle[fill="#090e18"] { fill: #f1f5f9 !important; stroke: #0284c7 !important; }
  .theme-light .vis-box circle[fill="#0d1b30"] { fill: #e0f2fe !important; }
  .theme-light .vis-box circle[fill="#251233"],
  .theme-light .vis-box circle[fill="#2d123d"] { fill: #f3e8ff !important; }
  .theme-light .vis-box rect[fill="#1b253b"],
  .theme-light .vis-box rect[fill="#162032"],
  .theme-light .vis-box rect[fill="#1a253a"] { fill: #f1f5f9 !important; stroke: #0284c7 !important; }
  .theme-light .vis-box rect[fill="#0d233a"] { fill: #e0f2fe !important; }
  .theme-light .vis-box rect[fill="#3b270c"] { fill: #fef3c7 !important; }
  .theme-light .vis-box rect[fill="#073024"] { fill: #d1fae5 !important; }
  .theme-light .vis-box path[stroke="#223352"],
  .theme-light .vis-box path[stroke="#253554"] { stroke: #94a3b8 !important; }
</style>
</head>
<body>
${asset.contentPayload.orEmpty()}
<script>
  var camAnim = null;
  window.__diagramReady = false;
  window.__pendingFocusSlug = null;

  function findActiveSvg() {
    return document.querySelector('svg.vis-mobile') || document.querySelector('svg');
  }

  function animateBox(svg, targetStr) {
    if (!svg || !targetStr) return;
    var t = String(targetStr).trim().split(/\s+/).map(Number);
    if (t.length !== 4 || t.some(isNaN)) return;
    cancelAnimationFrame(camAnim);
    var curStr = svg.getAttribute('viewBox') || targetStr;
    var s = curStr.trim().split(/\s+/).map(Number);
    if (s.length !== 4 || s.some(isNaN)) { svg.setAttribute('viewBox', targetStr); return; }
    var st = performance.now();
    function step(now) {
      var p = Math.min(1, (now - st) / 620);
      var e = 1 - Math.pow(1 - p, 3);
      svg.setAttribute('viewBox', [
        (s[0] + (t[0] - s[0]) * e).toFixed(2),
        (s[1] + (t[1] - s[1]) * e).toFixed(2),
        (s[2] + (t[2] - s[2]) * e).toFixed(2),
        (s[3] + (t[3] - s[3]) * e).toFixed(2)
      ].join(' '));
      if (p < 1) camAnim = requestAnimationFrame(step);
    }
    camAnim = requestAnimationFrame(step);
  }

  function applyFocusNow(slug) {
    var card = document.querySelector('.vis-card') || document.body;
    var svg = findActiveSvg();
    if (svg) {
      svg.setAttribute('preserveAspectRatio', 'xMidYMid meet');
      if (!svg.getAttribute('data-default-view')) {
        var initVb = svg.getAttribute('viewBox');
        if (!initVb && typeof svg.getBBox === 'function') {
          try {
            var fb = svg.getBBox();
            if (fb && fb.width > 0 && fb.height > 0) {
              initVb = [fb.x - 16, fb.y - 16, fb.width + 32, fb.height + 32].map(function(v){ return v.toFixed(2); }).join(' ');
            }
          } catch (e) {}
        }
        svg.setAttribute('data-default-view', initVb || '0 0 360 520');
      }
    }
    var defView = svg ? svg.getAttribute('data-default-view') : null;
    if (!slug || slug === 'overview' || slug === 'reset' || slug === 'none') {
      card.removeAttribute('data-active-node');
      card.querySelectorAll('.vis-node').forEach(function(n){ n.classList.remove('is-focused'); });
      if (svg && defView) animateBox(svg, defView);
      return;
    }

    var norm = String(slug).trim().toLowerCase();
    var targetEl = null;
    card.querySelectorAll('.vis-node').forEach(function(n) {
      var a = (n.getAttribute('data-node') || '').trim().toLowerCase();
      if (a === norm || a === 'node-' + norm || 'node-' + a === norm) {
        if (!targetEl || (svg && svg.contains(n))) targetEl = n;
      }
    });

    if (!targetEl) {
      card.removeAttribute('data-active-node');
      card.querySelectorAll('.vis-node').forEach(function(n){ n.classList.remove('is-focused'); });
      if (svg && defView) animateBox(svg, defView);
      return;
    }

    card.setAttribute('data-active-node', slug);
    card.querySelectorAll('.vis-node').forEach(function(n) {
      var a = (n.getAttribute('data-node') || '').trim().toLowerCase();
      var m = (a === norm || a === 'node-' + norm || 'node-' + a === norm);
      n.classList.toggle('is-focused', m);
    });

    if (svg) {
      var boxStr = null;
      if (typeof targetEl.getBBox === 'function') {
        try {
          var rawBox = targetEl.getBBox();
          if (rawBox && rawBox.width > 0 && rawBox.height > 0) {
            var tx = 0;
            var ty = 0;
            if (targetEl.transform && targetEl.transform.baseVal && targetEl.transform.baseVal.numberOfItems > 0) {
              for (var i = 0; i < targetEl.transform.baseVal.numberOfItems; i++) {
                var item = targetEl.transform.baseVal.getItem(i);
                if (item.type === 2) {
                  tx += item.matrix.e;
                  ty += item.matrix.f;
                }
              }
            }
            var bx = rawBox.x + tx;
            var by = rawBox.y + ty;
            var bw = rawBox.width;
            var bh = rawBox.height;
            var padX = Math.max(24, bw * 0.18);
            var padY = Math.max(20, bh * 0.16);
            var vx = bx - padX;
            var vy = by - padY;
            var vw = bw + padX * 2;
            var vh = bh + padY * 2;
            if (defView) {
              var d = defView.trim().split(/\s+/).map(Number);
              if (d.length === 4 && !d.some(isNaN)) {
                var left = Math.max(d[0] - 12, vx);
                var right = Math.min(d[0] + d[2] + 12, vx + vw);
                var top = Math.max(d[1] - 12, vy);
                var bottom = Math.min(d[1] + d[3] + 12, vy + vh);
                vx = left;
                vy = top;
                vw = Math.max(bw + 44, right - left);
                vh = Math.max(bh + 36, bottom - top);
              }
            }
            boxStr = [vx, vy, vw, vh].map(function(v){ return v.toFixed(2); }).join(' ');
          }
        } catch (e) {}
      }
      if (!boxStr) boxStr = targetEl.getAttribute('data-focus-box');
      if (boxStr) animateBox(svg, boxStr);
    }
  }

  window.focusDiagramNode = function(slug) {
    window.__pendingFocusSlug = slug;
    if (!window.__diagramReady) return;
    applyFocusNow(slug);
  };

  window.__markDiagramReady = function() {
    window.__diagramReady = true;
    applyFocusNow(window.__pendingFocusSlug);
  };

  window.addEventListener('DOMContentLoaded', function() {
    if (document.fonts && document.fonts.ready) {
      document.fonts.ready.then(function() {
        window.__markDiagramReady();
      }).catch(function() {
        window.__markDiagramReady();
      });
    }
    setTimeout(window.__markDiagramReady, 220);
  });
</script>
</body>
</html>
        """.trimIndent()
    }

    LaunchedEffect(focusedNodeSlug, webViewRef, htmlDoc) {
        val arg = if (focusedNodeSlug.isNullOrBlank()) "null" else JSONObject.quote(focusedNodeSlug)
        webViewRef?.evaluateJavascript("window.focusDiagramNode && window.focusDiagramNode($arg);", null)
    }

    DisposableEffect(Unit) {
        onDispose { webViewRef?.destroy() }
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(if (colors.isDark) Color(0xFF090E18) else Color(0xFFF8FAFC))
    ) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx ->
                WebView(ctx).apply {
                    layoutParams = ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                    )
                    setBackgroundColor(webBgInt)
                    settings.javaScriptEnabled = true
                    settings.domStorageEnabled = false
                    settings.useWideViewPort = true
                    settings.loadWithOverviewMode = true
                    settings.textZoom = 100
                    webViewClient = object : WebViewClient() {
                        override fun onPageFinished(view: WebView?, url: String?) {
                            val arg = if (latestFocusSlug.isNullOrBlank()) "null" else JSONObject.quote(latestFocusSlug)
                            view?.evaluateJavascript(
                                "window.__pendingFocusSlug = $arg; window.__markDiagramReady && window.__markDiagramReady();",
                                null
                            )
                        }
                    }
                    tag = htmlDoc
                    loadDataWithBaseURL("https://linkup.local/", htmlDoc, "text/html", "UTF-8", null)
                    webViewRef = this
                }
            },
            update = { view ->
                view.setBackgroundColor(webBgInt)
                if (view.tag != htmlDoc) {
                    view.tag = htmlDoc
                    view.loadDataWithBaseURL("https://linkup.local/", htmlDoc, "text/html", "UTF-8", null)
                }
            }
        )
    }
}
@Composable
fun MironSpecimenImageCard(
    asset: CourseVisualAsset,
    onImageError: ((String) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val colors = LinkUpTheme.colors
    val proxied = proxyMironUrl(asset.imageUrl)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(colors.surface)
            .border(1.dp, colors.border, RoundedCornerShape(18.dp))
    ) {
        AsyncImage(
            model = proxied,
            contentDescription = asset.title,
            contentScale = ContentScale.Fit,
            onError = { if (proxied.isNotBlank()) onImageError?.invoke(proxied) },
            modifier = Modifier.fillMaxSize().padding(8.dp)
        )
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(10.dp)
                .clip(RoundedCornerShape(99.dp))
                .background(Color.Black.copy(alpha = 0.72f))
                .border(1.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(99.dp))
                .padding(horizontal = 12.dp, vertical = 5.dp)
        ) {
            Text(
                text = asset.title?.takeIf { it.isNotBlank() } ?: "Scene Concept",
                color = Color.White,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun MironTextbookStageView(
    book: BookItem,
    customCss: String?,
    explicitPrefix: String?,
    pageOffset: Int,
    pageRow: BookPageBlockRow,
    blockCue: LiveBlockCue,
    singleBlockOnly: Boolean = false,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val colors = LinkUpTheme.colors
    val baseCss = remember {
        try {
            context.resources.openRawResource(R.raw.book_reader_base).bufferedReader().use { it.readText() }
        } catch (_: Exception) {
            ""
        }
    }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }

    val (highlightedContent, effectiveBlockIdx) = remember(pageRow.contentJson, blockCue.blockIndex, blockCue.sentencePhrase, blockCue.sentenceIndex, singleBlockOnly) {
        val (fullHighlighted, resolvedIdx) = applyLiveHighlightWithIndex(
            blocksJson = pageRow.contentJson,
            blockIndex = blockCue.blockIndex,
            phrase = blockCue.sentencePhrase,
            sentenceIndex = blockCue.sentenceIndex,
            autoLocateBlock = true
        )
        if (!singleBlockOnly || resolvedIdx < 0) {
            fullHighlighted to resolvedIdx
        } else {
            try {
                val arrStr = fullHighlighted?.toString().orEmpty()
                val arr = org.json.JSONArray(arrStr)
                val single = org.json.JSONArray()
                if (resolvedIdx in 0 until arr.length()) {
                    single.put(arr.get(resolvedIdx))
                }
                if (single.length() > 0) {
                    kotlinx.serialization.json.Json.parseToJsonElement(single.toString()) to 0
                } else fullHighlighted to resolvedIdx
            } catch (_: Exception) {
                fullHighlighted to resolvedIdx
            }
        }
    }

    val webBgInt = if (colors.isDark) AndroidColor.parseColor("#141416") else AndroidColor.parseColor("#FFFFFF")

    val htmlDoc = remember(pageRow.pageNumber, highlightedContent, effectiveBlockIdx, singleBlockOnly, colors.isDark, customCss) {
        val extraCss = """
            ${customCss.orEmpty()}
            html, body { width: 100% !important; max-width: 100% !important; overflow-x: hidden !important; background-color: var(--page-bg) !important; }
            #book-layer { width: 100% !important; max-width: 100% !important; padding: 8px 0 44px 0 !important; gap: 0 !important; }
            .page-wrapper { width: 100% !important; content-visibility: visible !important; contain-intrinsic-size: none !important; gap: 0 !important; }
            .page-canvas { width: 100% !important; max-width: 100% !important; min-height: auto !important; padding: 18px 16px 28px 16px !important; box-shadow: none !important; border: none !important; }
            .page-canvas .book-block { font-size: 15px !important; line-height: 1.58 !important; word-break: break-word; }
            .page-canvas.is-spotlight-active .block-target-wrapper:not(.is-focused) { opacity: 0.4; transition: opacity 0.25s ease; }
            .block-target-wrapper.is-focused { opacity: 1 !important; border-left: 3.5px solid #38bdf8; padding-left: 12px !important; margin-left: -12px !important; background: linear-gradient(90deg, rgba(56, 189, 248, 0.12) 0%, transparent 100%); border-radius: 4px; }
            mark.miron-active-sentence, .miron-active-sentence {
                background-color: rgba(254, 240, 138, 0.88) !important;
                color: #000000 !important;
                -webkit-text-fill-color: #000000 !important;
                border-radius: 3px;
                padding: 1px 4px;
                box-decoration-break: clone;
                -webkit-box-decoration-break: clone;
                box-shadow: 0 0 8px rgba(254, 240, 138, 0.45);
                font-weight: 600;
            }
        """.trimIndent()

        val rawDoc = BookHtmlBuilder.buildDocumentHtml(
            pages = listOf(
                BookPage(
                    id = "live-${pageRow.pageNumber}",
                    pageNumber = pageRow.pageNumber,
                    pageKey = "page-${pageRow.pageNumber}",
                    contentJson = highlightedContent,
                    isCover = singleBlockOnly
                )
            ),
            bookTitle = book.title,
            courseCode = book.courseCode,
            explicitPrefix = explicitPrefix,
            pageOffset = pageOffset,
            customCss = extraCss,
            aiExploreEnabled = false,
            questionsByPageKey = emptyMap(),
            baseCss = baseCss,
            theme = if (colors.isDark) "dark" else "light",
            initialPage = 1
        )
        val mobileDoc = rawDoc.replace(
            Regex("""<meta\s+name="viewport"[^>]*>""", RegexOption.IGNORE_CASE),
            """<meta name="viewport" content="width=device-width, initial-scale=1.0, minimum-scale=0.5, maximum-scale=3.0, user-scalable=yes" />"""
        )
        val focusIdx = if (singleBlockOnly) -1 else effectiveBlockIdx
        val focusHook = """
            <script>
              (function() {
                var targetIdx = $focusIdx;
                setTimeout(function() {
                  var wraps = document.querySelectorAll('.block-target-wrapper');
                  var canvas = document.querySelector('.page-canvas');
                  if (targetIdx >= 0 && targetIdx < wraps.length) {
                    if (canvas) canvas.classList.add('is-spotlight-active');
                    wraps[targetIdx].classList.add('is-focused');
                  }
                  var m = document.querySelector('.miron-active-sentence') || document.querySelector('.block-target-wrapper.is-focused');
                  if (m && m.scrollIntoView) m.scrollIntoView({ behavior: 'smooth', block: 'center' });
                }, 140);
              })();
            </script>
        """.trimIndent()
        mobileDoc.replace("</body>", "$focusHook</body>")
    }

    LaunchedEffect(htmlDoc, webViewRef) {
        val wv = webViewRef ?: return@LaunchedEffect
        if (wv.tag != htmlDoc) {
            wv.tag = htmlDoc
            wv.loadDataWithBaseURL(LinkUpConfig.GATEWAY_BASE, htmlDoc, "text/html", "UTF-8", null)
        }
    }

    DisposableEffect(Unit) {
        onDispose { webViewRef?.destroy() }
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(if (colors.isDark) Color(0xFF141416) else Color.White)
            .border(1.dp, colors.border, RoundedCornerShape(18.dp))
    ) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx ->
                WebView(ctx).apply {
                    layoutParams = ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                    )
                    setBackgroundColor(webBgInt)
                    settings.javaScriptEnabled = true
                    settings.domStorageEnabled = true
                    settings.useWideViewPort = true
                    settings.loadWithOverviewMode = true
                    settings.textZoom = 100
                    tag = htmlDoc
                    loadDataWithBaseURL(LinkUpConfig.GATEWAY_BASE, htmlDoc, "text/html", "UTF-8", null)
                    webViewRef = this
                }
            },
            update = { view ->
                view.setBackgroundColor(webBgInt)
            }
        )
    }
}
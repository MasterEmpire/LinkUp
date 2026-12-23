package com.linkup.app.ui.miron.live

import android.annotation.SuppressLint
import android.graphics.Color as AndroidColor
import android.view.ViewGroup
import android.webkit.WebView
import android.webkit.WebViewClient
import android.view.GestureDetector
import android.view.MotionEvent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import com.linkup.app.util.AppDebugLog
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
import androidx.compose.runtime.rememberUpdatedState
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
            .padding(start = 10.dp, end = 10.dp, top = 48.dp, bottom = 18.dp),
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
    onStageTap: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val colors = LinkUpTheme.colors
    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    val currentFocusSlug by rememberUpdatedState(focusedNodeSlug)
    val currentOnStageTap by rememberUpdatedState(onStageTap)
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
<meta name="viewport" content="width=device-width, initial-scale=1.0, maximum-scale=1.0, user-scalable=no" />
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
    padding: 2px;
    width: 100%;
    height: 100%;
    background: $bg;
    color: $fg;
    font-family: 'Poppins', 'Noto Sans Ethiopic', -apple-system, BlinkMacSystemFont, sans-serif;
    display: flex;
    align-items: center;
    justify-content: center;
    overflow: hidden;
    touch-action: none;
    user-select: none;
    -webkit-user-select: none;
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
    touch-action: none;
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
  window.__currentTargetSlug = null;
  window.__userInteracting = false;
  window.__userOverrideActive = false;
  window.__resumeTimer = null;

  function findActiveSvg() {
    return document.querySelector('svg.vis-mobile') || document.querySelector('svg');
  }

  function ensureDefaultView(svg) {
    if (!svg) return null;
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
    return svg.getAttribute('data-default-view');
  }

  function parseVb(str) {
    if (!str) return null;
    var p = String(str).trim().split(/\s+/).map(Number);
    return (p.length === 4 && !p.some(isNaN)) ? p : null;
  }

  function setVb(svg, arr) {
    if (!svg || !arr || arr.length !== 4) return;
    svg.setAttribute('viewBox', arr.map(function(v){ return v.toFixed(2); }).join(' '));
  }

  function animateBox(svg, targetStr) {
    if (!svg || !targetStr) return;
    var t = parseVb(targetStr);
    if (!t) return;
    cancelAnimationFrame(camAnim);
    var curStr = svg.getAttribute('viewBox') || targetStr;
    var s = parseVb(curStr);
    if (!s) { svg.setAttribute('viewBox', targetStr); return; }
    var st = performance.now();
    function step(now) {
      if (window.__userInteracting) return;
      var p = Math.min(1, (now - st) / 620);
      var e = 1 - Math.pow(1 - p, 3);
      setVb(svg, [
        s[0] + (t[0] - s[0]) * e,
        s[1] + (t[1] - s[1]) * e,
        s[2] + (t[2] - s[2]) * e,
        s[3] + (t[3] - s[3]) * e
      ]);
      if (p < 1) camAnim = requestAnimationFrame(step);
    }
    camAnim = requestAnimationFrame(step);
  }

  function updateSpotlightOnly(slug) {
    var card = document.querySelector('.vis-card') || document.body;
    var svg = findActiveSvg();
    var defView = ensureDefaultView(svg);

    if (!slug || slug === 'overview' || slug === 'reset' || slug === 'none') {
      card.removeAttribute('data-active-node');
      card.querySelectorAll('.vis-node').forEach(function(n){ n.classList.remove('is-focused'); });
      return { svg: svg, defView: defView, targetEl: null };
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
      return { svg: svg, defView: defView, targetEl: null };
    }

    card.setAttribute('data-active-node', slug);
    card.querySelectorAll('.vis-node').forEach(function(n) {
      var a = (n.getAttribute('data-node') || '').trim().toLowerCase();
      var m = (a === norm || a === 'node-' + norm || 'node-' + a === norm);
      n.classList.toggle('is-focused', m);
    });
    return { svg: svg, defView: defView, targetEl: targetEl };
  }

  function computeNodeTargetBox(svg, defView, targetEl) {
    if (!targetEl) return defView;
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
          var d = parseVb(defView);
          if (d) {
            var left = Math.max(d[0] - 12, vx);
            var right = Math.min(d[0] + d[2] + 12, vx + vw);
            var top = Math.max(d[1] - 12, vy);
            var bottom = Math.min(d[1] + d[3] + 12, vy + vh);
            vx = left;
            vy = top;
            vw = Math.max(bw + 44, right - left);
            vh = Math.max(bh + 36, bottom - top);
          }
          boxStr = [vx, vy, vw, vh].map(function(v){ return v.toFixed(2); }).join(' ');
        }
      } catch (e) {}
    }
    if (!boxStr) boxStr = targetEl.getAttribute('data-focus-box');
    return boxStr || defView;
  }

  function applyFocusNow(slug) {
    window.__currentTargetSlug = slug;
    var info = updateSpotlightOnly(slug);
    if (window.__userInteracting || window.__userOverrideActive) return;
    if (info.svg) {
      var targetBox = computeNodeTargetBox(info.svg, info.defView, info.targetEl);
      if (targetBox) animateBox(info.svg, targetBox);
    }
  }

  function scheduleResumeTracking(delayMs) {
    clearTimeout(window.__resumeTimer);
    window.__resumeTimer = setTimeout(function() {
      if (window.__userInteracting) return;
      window.__userOverrideActive = false;
      applyFocusNow(window.__currentTargetSlug);
    }, delayMs);
  }

  window.resetDiagramPanZoom = function() {
    clearTimeout(window.__resumeTimer);
    window.__userInteracting = false;
    window.__userOverrideActive = false;
    applyFocusNow(window.__currentTargetSlug);
  };

  window.focusDiagramNode = function(slug) {
    window.__pendingFocusSlug = slug;
    window.__currentTargetSlug = slug;
    if (!window.__diagramReady) return;
    var info = updateSpotlightOnly(slug);
    if (window.__userInteracting) return;
    if (window.__userOverrideActive) {
      scheduleResumeTracking(1600);
      return;
    }
    if (info.svg) {
      var targetBox = computeNodeTargetBox(info.svg, info.defView, info.targetEl);
      if (targetBox) animateBox(info.svg, targetBox);
    }
  };

  window.__markDiagramReady = function() {
    window.__diagramReady = true;
    applyFocusNow(window.__pendingFocusSlug);
  };

  (function attachCanvasGestures() {
    var mode = 'none';
    var startX = 0, startY = 0;
    var lastX = 0, lastY = 0;
    var lastDist = 0;
    var lastMidX = 0, lastMidY = 0;
    var hasDragged = false;

    function touchDist(t1, t2) {
      var dx = t2.clientX - t1.clientX;
      var dy = t2.clientY - t1.clientY;
      return Math.sqrt(dx * dx + dy * dy);
    }

    function clampVb(svg, vb) {
      var d = parseVb(ensureDefaultView(svg));
      if (!d) return vb;
      var minW = d[2] * 0.25, maxW = d[2] * 2.2;
      var w = Math.max(minW, Math.min(maxW, vb[2]));
      var h = w * (d[3] / Math.max(1, d[2]));
      var minX = d[0] - d[2] * 0.65, maxX = d[0] + d[2] * 1.65 - w;
      var minY = d[1] - d[3] * 0.65, maxY = d[1] + d[3] * 1.65 - h;
      var x = Math.max(Math.min(minX, maxX), Math.min(Math.max(minX, maxX), vb[0]));
      var y = Math.max(Math.min(minY, maxY), Math.min(Math.max(minY, maxY), vb[1]));
      return [x, y, w, h];
    }

    document.addEventListener('touchstart', function(e) {
      var svg = findActiveSvg();
      if (!svg) return;
      ensureDefaultView(svg);
      clearTimeout(window.__resumeTimer);
      window.__userInteracting = true;
      cancelAnimationFrame(camAnim);

      if (e.touches.length === 1) {
        mode = 'pan';
        hasDragged = false;
        startX = lastX = e.touches[0].clientX;
        startY = lastY = e.touches[0].clientY;
      } else if (e.touches.length >= 2) {
        mode = 'pinch';
        hasDragged = true;
        window.__userOverrideActive = true;
        lastDist = touchDist(e.touches[0], e.touches[1]);
        lastMidX = (e.touches[0].clientX + e.touches[1].clientX) / 2;
        lastMidY = (e.touches[0].clientY + e.touches[1].clientY) / 2;
      }
    }, { passive: true });

    document.addEventListener('touchmove', function(e) {
      var svg = findActiveSvg();
      if (!svg) return;
      var rect = svg.getBoundingClientRect();
      if (rect.width <= 0 || rect.height <= 0) return;
      var vb = parseVb(svg.getAttribute('viewBox') || ensureDefaultView(svg));
      if (!vb) return;

      if (mode === 'pan' && e.touches.length === 1) {
        var cx = e.touches[0].clientX;
        var cy = e.touches[0].clientY;
        if (!hasDragged && ((cx - startX) * (cx - startX) + (cy - startY) * (cy - startY)) > 36) {
          hasDragged = true;
          window.__userOverrideActive = true;
        }
        if (hasDragged) {
          e.preventDefault();
          var dx = cx - lastX;
          var dy = cy - lastY;
          var unitsPerPx = Math.max(vb[2] / rect.width, vb[3] / rect.height);
          vb[0] -= dx * unitsPerPx;
          vb[1] -= dy * unitsPerPx;
          setVb(svg, clampVb(svg, vb));
        }
        lastX = cx;
        lastY = cy;
      } else if (e.touches.length >= 2) {
        e.preventDefault();
        mode = 'pinch';
        hasDragged = true;
        window.__userOverrideActive = true;
        var dist = touchDist(e.touches[0], e.touches[1]);
        var midX = (e.touches[0].clientX + e.touches[1].clientX) / 2;
        var midY = (e.touches[0].clientY + e.touches[1].clientY) / 2;
        if (lastDist > 5 && dist > 5) {
          var scale = lastDist / dist;
          var d = parseVb(ensureDefaultView(svg));
          var newW = vb[2] * scale;
          var newH = vb[3] * scale;
          if (d) {
            newW = Math.max(d[2] * 0.25, Math.min(d[2] * 2.2, newW));
            newH = newW * (vb[3] / Math.max(1, vb[2]));
          }
          var normX = (midX - rect.left) / rect.width;
          var normY = (midY - rect.top) / rect.height;
          var anchorX = vb[0] + normX * vb[2];
          var anchorY = vb[1] + normY * vb[3];
          var panDx = (midX - lastMidX) * (vb[2] / rect.width);
          var panDy = (midY - lastMidY) * (vb[3] / rect.height);
          var nextVb = [
            anchorX - normX * newW - panDx,
            anchorY - normY * newH - panDy,
            newW,
            newH
          ];
          setVb(svg, clampVb(svg, nextVb));
        }
        lastDist = dist;
        lastMidX = midX;
        lastMidY = midY;
      }
    }, { passive: false });

    function onTouchEnd(e) {
      if (e.touches.length === 1) {
        mode = 'pan';
        lastX = e.touches[0].clientX;
        lastY = e.touches[0].clientY;
      } else if (e.touches.length === 0) {
        mode = 'none';
        window.__userInteracting = false;
        if (window.__userOverrideActive) {
          scheduleResumeTracking(3500);
        }
      }
    }

    document.addEventListener('touchend', onTouchEnd, { passive: true });
    document.addEventListener('touchcancel', onTouchEnd, { passive: true });
  })();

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
            .clip(RoundedCornerShape(12.dp))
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
                    val detector = GestureDetector(ctx, object : GestureDetector.SimpleOnGestureListener() {
                        override fun onSingleTapConfirmed(e: MotionEvent): Boolean {
                            currentOnStageTap?.invoke()
                            return true
                        }

                        override fun onDoubleTap(e: MotionEvent): Boolean {
                            evaluateJavascript("window.resetDiagramPanZoom && window.resetDiagramPanZoom();", null)
                            return true
                        }
                    })
                    setOnTouchListener { v, ev ->
                        when (ev.actionMasked) {
                            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN ->
                                v.parent?.requestDisallowInterceptTouchEvent(true)
                            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL ->
                                v.parent?.requestDisallowInterceptTouchEvent(false)
                        }
                        detector.onTouchEvent(ev)
                        false
                    }
                    webViewClient = object : WebViewClient() {
                        override fun onPageFinished(view: WebView?, url: String?) {
                            val arg = if (currentFocusSlug.isNullOrBlank()) "null" else JSONObject.quote(currentFocusSlug)
                            view?.evaluateJavascript(
                                "window.__pendingFocusSlug = $arg; window.__markDiagramReady && window.__markDiagramReady();",
                                null
                            )
                        }

                        override fun onReceivedError(view: WebView?, request: WebResourceRequest?, error: WebResourceError?) {
                            if (request?.isForMainFrame == true) {
                                AppDebugLog.e("DiagramWeb", "Load error: ${error?.description}")
                            }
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
    onStageTap: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val colors = LinkUpTheme.colors
    val proxied = proxyMironUrl(asset.imageUrl)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(colors.surface)
            .border(1.dp, colors.border, RoundedCornerShape(16.dp))
            .then(
                if (onStageTap != null) {
                    Modifier.clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onStageTap
                    )
                } else Modifier
            )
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
    onStageTap: (() -> Unit)? = null,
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

    val currentOnStageTap by rememberUpdatedState(onStageTap)
    val stageBgColor = if (colors.isDark) Color(0xFF090E18) else Color(0xFFEEF2F7)
    val webBgInt = if (colors.isDark) AndroidColor.parseColor("#090E18") else AndroidColor.parseColor("#EEF2F7")

    val htmlDoc = remember(pageRow.pageNumber, highlightedContent, effectiveBlockIdx, singleBlockOnly, colors.isDark, customCss) {
        val stageBgHex = if (colors.isDark) "#090e18" else "#eef2f7"
        val extraCss = """
            ${customCss.orEmpty()}
            html, body {
                margin: 0 !important;
                padding: 0 !important;
                width: 100% !important;
                overflow-x: hidden !important;
                background-color: $stageBgHex !important;
            }
            #book-layer {
                width: 794px !important;
                padding: 8px 0 64px 0 !important;
                gap: 0 !important;
                margin: 0 !important;
                transform-origin: 0 0;
            }
            .page-wrapper {
                width: 794px !important;
                content-visibility: visible !important;
                contain-intrinsic-size: none !important;
                gap: 0 !important;
            }
            .page-canvas {
                --bg-color: #e0e0e0;
                --page-bg: #ffffff;
                --text-color: #000000;
                --accent: #007bff;
                --border: #cccccc;
                --book-border: #000000;
                background-color: #ffffff !important;
                background-image: linear-gradient(#ffffff, #ffffff) !important;
                color: #000000 !important;
                width: 794px !important;
                min-height: ${if (singleBlockOnly) "auto" else "1123px"} !important;
                padding: ${if (singleBlockOnly) "24px 64px" else "52px 64px 40px 64px"} !important;
                border-radius: ${if (singleBlockOnly) "14px" else "10px"} !important;
                box-shadow: 0 12px 40px rgba(0, 0, 0, 0.55) !important;
                border: 1px solid rgba(255, 255, 255, 0.08) !important;
            }
            .page-canvas.is-spotlight-active .block-target-wrapper {
                width: 100%;
                border-left: 4px solid transparent;
                padding-left: 16px;
                margin-left: -20px;
                border-radius: 2px;
                opacity: 1 !important;
                transition: border-color 0.25s ease, background-color 0.25s ease;
            }
            .page-canvas.is-spotlight-active .block-target-wrapper.is-focused {
                border-left-color: #38bdf8 !important;
                background: linear-gradient(90deg, rgba(56, 189, 248, 0.09) 0%, transparent 100%) !important;
            }
            mark.miron-active-sentence, .miron-active-sentence {
                background-color: rgba(254, 240, 138, 0.88) !important;
                color: #000000 !important;
                -webkit-text-fill-color: #000000 !important;
                border-radius: 3px;
                padding: 1px 4px;
                box-decoration-break: clone;
                -webkit-box-decoration-break: clone;
                box-shadow: 0 0 8px rgba(254, 240, 138, 0.5);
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
            theme = "light",
            initialPage = 1
        )
        val mobileDoc = rawDoc.replace(
            Regex("""<meta\s+name="viewport"[^>]*>""", RegexOption.IGNORE_CASE),
            """<meta name="viewport" content="width=device-width, initial-scale=1.0, minimum-scale=1.0, maximum-scale=3.0, user-scalable=yes" />"""
        )
        val focusIdx = if (singleBlockOnly) -1 else effectiveBlockIdx
        val a4ScaleAndFocusHook = """
            <script>
              (function() {
                var targetIdx = $focusIdx;
                function fitA4() {
                  var layer = document.getElementById('book-layer');
                  if (!layer) return 1;
                  var vw = window.innerWidth || document.documentElement.clientWidth || 360;
                  var scale = Math.min((vw - 12) / 794, 1.0);
                  var leftPad = Math.max(0, (vw - (794 * scale)) / 2);
                  layer.style.transformOrigin = '0 0';
                  layer.style.transform = 'translateX(' + leftPad.toFixed(1) + 'px) scale(' + scale.toFixed(5) + ')';
                  var unscaledH = layer.offsetHeight || 1123;
                  document.body.style.height = Math.ceil(unscaledH * scale) + 'px';
                  return scale;
                }
                function applyFocusAndScroll() {
                  var scale = fitA4();
                  var wraps = document.querySelectorAll('.block-target-wrapper');
                  var canvas = document.querySelector('.page-canvas');
                  if (targetIdx >= 0 && targetIdx < wraps.length) {
                    if (canvas) canvas.classList.add('is-spotlight-active');
                    wraps[targetIdx].classList.add('is-focused');
                  }
                  setTimeout(function() {
                    var m = document.querySelector('.miron-active-sentence') || document.querySelector('.block-target-wrapper.is-focused');
                    if (m) {
                      var rect = m.getBoundingClientRect();
                      var targetTop = window.scrollY + rect.top - (window.innerHeight * 0.28);
                      window.scrollTo({ top: Math.max(0, targetTop), behavior: 'smooth' });
                    }
                  }, 120);
                }
                window.addEventListener('resize', fitA4);
                if (document.readyState === 'loading') {
                  document.addEventListener('DOMContentLoaded', applyFocusAndScroll);
                } else {
                  applyFocusAndScroll();
                }
                setTimeout(applyFocusAndScroll, 180);
              })();
            </script>
        """.trimIndent()
        mobileDoc.replace("</body>", "$a4ScaleAndFocusHook</body>")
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
            .background(stageBgColor)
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
                    val detector = GestureDetector(ctx, object : GestureDetector.SimpleOnGestureListener() {
                        override fun onSingleTapConfirmed(e: MotionEvent): Boolean {
                            currentOnStageTap?.invoke()
                            return true
                        }
                    })
                    setOnTouchListener { _, ev ->
                        detector.onTouchEvent(ev)
                        false
                    }
                    webViewClient = object : WebViewClient() {
                        override fun onReceivedError(view: WebView?, request: WebResourceRequest?, error: WebResourceError?) {
                            if (request?.isForMainFrame == true) {
                                AppDebugLog.e("BookStageWeb", "Page ${pageRow.pageNumber} error: ${error?.description}")
                            }
                        }
                    }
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
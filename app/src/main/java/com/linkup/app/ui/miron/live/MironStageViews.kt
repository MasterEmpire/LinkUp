package com.linkup.app.ui.miron.live

import android.annotation.SuppressLint
import android.view.ViewGroup
import android.webkit.WebView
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

    val htmlDoc = remember(asset.id, asset.contentPayload, colors.isDark) {
        val bg = if (colors.isDark) "#0B0D12" else "#F8FAFC"
        val fg = if (colors.isDark) "#F3F4F6" else "#0F172A"
        """
<!DOCTYPE html>
<html>
<head>
<meta charset="utf-8" />
<meta name="viewport" content="width=device-width, initial-scale=1.0, maximum-scale=2.5, user-scalable=yes" />
<style>
  * { box-sizing: border-box; }
  html, body {
    margin: 0; padding: 8px;
    width: 100%; height: 100%;
    background: $bg;
    color: $fg;
    display: flex; align-items: center; justify-content: center;
    overflow: hidden;
  }
  .vis-card { width: 100%; height: 100%; display: flex; align-items: center; justify-content: center; }
  svg { width: 100% !important; height: auto !important; max-height: 100%; display: block; }
  svg.vis-desktop { display: none; }
  svg.vis-mobile { display: block; }
  @media (min-width: 768px) {
    svg.vis-desktop { display: block; }
    svg.vis-mobile { display: none; }
  }
  .vis-card[data-active-node] .vis-node { opacity: 0.28; transition: opacity 0.35s ease, filter 0.35s ease; }
  .vis-card[data-active-node] .vis-node.is-focused { opacity: 1 !important; filter: drop-shadow(0 0 8px rgba(62,228,192,0.55)); }
</style>
</head>
<body>
${asset.contentPayload.orEmpty()}
<script>
  var camAnim = null;
  function animateBox(svg, targetStr) {
    if (!svg || !targetStr) return;
    var t = targetStr.trim().split(/\s+/).map(Number);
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
  window.focusDiagramNode = function(slug) {
    var card = document.querySelector('.vis-card') || document.body;
    var svg = document.querySelector('svg.vis-mobile') || document.querySelector('svg');
    if (svg && !svg.getAttribute('data-default-view')) {
      svg.setAttribute('data-default-view', svg.getAttribute('viewBox') || '0 0 360 520');
    }
    var defView = svg ? svg.getAttribute('data-default-view') : null;
    if (!slug || slug === 'overview' || slug === 'reset') {
      card.removeAttribute('data-active-node');
      card.querySelectorAll('.vis-node').forEach(function(n){ n.classList.remove('is-focused'); });
      if (svg && defView) animateBox(svg, defView);
      return;
    }
    var norm = String(slug).trim().toLowerCase();
    var targetEl = null;
    card.setAttribute('data-active-node', slug);
    card.querySelectorAll('.vis-node').forEach(function(n) {
      var a = (n.getAttribute('data-node') || '').trim().toLowerCase();
      var m = (a === norm || a === 'node-' + norm || 'node-' + a === norm);
      n.classList.toggle('is-focused', m);
      if (m && svg && svg.contains(n)) targetEl = n;
    });
    if (targetEl && svg) {
      var boxStr = targetEl.getAttribute('data-focus-box');
      if (!boxStr && typeof targetEl.getBBox === 'function') {
        try {
          var b = targetEl.getBBox();
          if (b && b.width > 0) {
            boxStr = [b.x - 14, b.y - 14, b.width + 28, b.height + 28].map(function(v){ return v.toFixed(2); }).join(' ');
          }
        } catch(e){}
      }
      if (boxStr) animateBox(svg, boxStr);
    }
  };
</script>
</body>
</html>
        """.trimIndent()
    }

    LaunchedEffect(focusedNodeSlug, webViewRef) {
        val arg = if (focusedNodeSlug.isNullOrBlank()) "null" else JSONObject.quote(focusedNodeSlug)
        webViewRef?.evaluateJavascript("window.focusDiagramNode($arg);", null)
    }

    DisposableEffect(Unit) {
        onDispose { webViewRef?.destroy() }
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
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
                    settings.javaScriptEnabled = true
                    settings.domStorageEnabled = false
                    loadDataWithBaseURL("https://linkup.local/", htmlDoc, "text/html", "UTF-8", null)
                    webViewRef = this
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

    val highlightedContent = remember(pageRow.contentJson, blockCue.blockIndex, blockCue.sentencePhrase, blockCue.sentenceIndex, singleBlockOnly) {
        val fullHighlighted = applyLiveHighlightToBlocks(
            blocksJson = pageRow.contentJson,
            blockIndex = blockCue.blockIndex,
            phrase = blockCue.sentencePhrase,
            sentenceIndex = blockCue.sentenceIndex
        )
        if (!singleBlockOnly || blockCue.blockIndex < 0) {
            fullHighlighted
        } else {
            try {
                val arrStr = fullHighlighted?.toString().orEmpty()
                val arr = org.json.JSONArray(arrStr)
                val single = org.json.JSONArray()
                if (blockCue.blockIndex in 0 until arr.length()) {
                    single.put(arr.get(blockCue.blockIndex))
                }
                if (single.length() > 0) {
                    kotlinx.serialization.json.Json.parseToJsonElement(single.toString())
                } else fullHighlighted
            } catch (_: Exception) {
                fullHighlighted
            }
        }
    }

    val htmlDoc = remember(pageRow.pageNumber, highlightedContent, colors.isDark, customCss) {
        val extraCss = """
            ${customCss.orEmpty()}
            #book-layer { width: 100% !important; padding: 12px 0 40px 0 !important; gap: 0 !important; }
            .page-canvas { width: 100% !important; min-height: auto !important; padding: 20px 18px !important; box-shadow: none !important; }
            .miron-active-sentence {
                background: rgba(62, 228, 192, 0.34) !important;
                color: inherit !important;
                border-radius: 5px;
                padding: 1px 4px;
                box-shadow: 0 0 10px rgba(62, 228, 192, 0.25);
            }
        """.trimIndent()

        val doc = BookHtmlBuilder.buildDocumentHtml(
            pages = listOf(
                BookPage(
                    id = "live-${pageRow.pageNumber}",
                    pageNumber = pageRow.pageNumber,
                    pageKey = "page-${pageRow.pageNumber}",
                    contentJson = highlightedContent,
                    isCover = true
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
        val scrollHook = """
            <script>
              setTimeout(function(){
                var m = document.querySelector('.miron-active-sentence');
                if (m && m.scrollIntoView) m.scrollIntoView({ behavior: 'smooth', block: 'center' });
              }, 150);
            </script>
        """.trimIndent()
        doc.replace("</body>", "$scrollHook</body>")
    }

    LaunchedEffect(htmlDoc, webViewRef) {
        webViewRef?.loadDataWithBaseURL(LinkUpConfig.GATEWAY_BASE, htmlDoc, "text/html", "UTF-8", null)
    }

    DisposableEffect(Unit) {
        onDispose { webViewRef?.destroy() }
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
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
                    settings.javaScriptEnabled = true
                    settings.domStorageEnabled = false
                    loadDataWithBaseURL(LinkUpConfig.GATEWAY_BASE, htmlDoc, "text/html", "UTF-8", null)
                    webViewRef = this
                }
            }
        )
    }
}
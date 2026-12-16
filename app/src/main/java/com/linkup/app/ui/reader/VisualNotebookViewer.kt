package com.linkup.app.ui.reader

import android.annotation.SuppressLint
import android.view.ViewGroup
import android.webkit.JavascriptInterface
import android.webkit.WebView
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PanTool
import androidx.compose.material.icons.rounded.People
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.linkup.app.data.LinkUpConfig
import com.linkup.app.data.SupabaseClient
import com.linkup.app.data.VisualSheet
import com.linkup.app.ui.theme.LinkUpTheme
import kotlinx.coroutines.launch
import kotlin.math.abs

private fun seedDemandOffset(courseCode: String?): Int {
    val str = "${courseCode.orEmpty()}_am"
    var hash = 0
    for (ch in str) {
        hash = ((hash shl 5) - hash) + ch.code
    }
    return 335 + abs(hash % 45)
}

private fun buildVisualSheetsHtml(
    sheets: List<VisualSheet>,
    isPro: Boolean,
    courseTitle: String,
    theme: String
): String {
    val combinedCss = sheets.mapNotNull { it.scopedCss?.takeIf { c -> c.isNotBlank() } }.joinToString("\n\n")
    val bodyHtml = buildString {
        sheets.forEachIndexed { idx, sheet ->
            val locked = !isPro && sheet.chapterNumber > 1
            append("""<article class="v-notebook-sheet" id="vn-sheet-$idx" data-sheet-index="$idx" data-page-number="${sheet.pageNumber}">""")
            append("""<div class="v-sheet-anchor-bar"><span class="anchor-pill">🔖 Textbook Page ${sheet.pageNumber}</span>""")
            if (!sheet.topicTitle.isNullOrBlank()) {
                append("""<span class="anchor-title">${sheet.topicTitle}${if (locked) " 🔒" else ""}</span>""")
            }
            append("</div>")
            if (locked) {
                append(
                    """<div class="vn-locked-card">
                        <div class="vn-lock-icon">👑</div>
                        <h3>የምዕራፍ 1 ነጻ ሙከራ አብቅቷል!</h3>
                        <p>የ$courseTitle ቀጣዮቹን ምዕራፎችና ሙሉ የአማርኛ ማስታወሻዎች ለማግኘት ወደ LinkUp Gold ያሳድጉ።</p>
                        <button onclick="document.getElementById('vn-sheet-0').scrollIntoView({behavior:'smooth'})">← ወደ ምዕራፍ 1 ተመለስ</button>
                    </div>"""
                )
            } else {
                append("""<div class="sheet-canvas">${sheet.htmlBody.orEmpty()}</div>""")
            }
            append("</article>")
        }
    }

    return """
<!DOCTYPE html>
<html class="theme-$theme">
<head>
<meta charset="utf-8" />
<meta name="viewport" content="width=device-width, initial-scale=1.0, maximum-scale=2.5, user-scalable=yes" />
<style>
:root, html.theme-dark {
  --vn-bg: #0c0c0c;
  --vn-card-bg: #1c1c24;
  --vn-subcard-bg: #14141a;
  --vn-border: rgba(255,255,255,0.09);
  --vn-text-main: #f1f5f9;
  --vn-heading-color: #38bdf8;
  --accent-teal: #42d7b8;
}
html.theme-light {
  --vn-bg: #f0f2f5;
  --vn-card-bg: #ffffff;
  --vn-subcard-bg: #f8fafc;
  --vn-border: rgba(0,0,0,0.08);
  --vn-text-main: #1e293b;
  --vn-heading-color: #0284c7;
  --accent-teal: #0d9488;
}
* { box-sizing: border-box; }
body {
  margin: 0; padding: 14px 10px 90px 10px;
  background: var(--vn-bg);
  color: var(--vn-text-main);
  font-family: 'Noto Sans Ethiopic', system-ui, sans-serif;
  line-height: 1.6;
}
.v-notebook-sheet { max-width: 780px; margin: 0 auto 32px auto; }
.v-sheet-anchor-bar {
  display: flex; justify-content: space-between; align-items: center;
  padding: 6px 12px; border-radius: 99px;
  background: rgba(128,128,128,0.09); border: 1px solid var(--vn-border);
  font-size: 12px; margin-bottom: 10px;
}
.anchor-pill { color: var(--accent-teal); font-weight: 700; font-family: monospace; }
.anchor-title { opacity: 0.8; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; max-width: 190px; }
html.theme-dark .sheet-canvas { background: #141418 !important; color: #f1f5f9 !important; border-radius: 16px; padding: 12px; }
html.theme-light .sheet-canvas { background: #ffffff !important; color: #1e293b !important; border-radius: 16px; padding: 12px; }
html.theme-dark .sheet-canvas [class*="-card"],
html.theme-dark .sheet-canvas [class*="-box"],
html.theme-dark .sheet-canvas div[style*="background"] {
  background: #1c1c24 !important; color: #f1f5f9 !important; border-color: rgba(255,255,255,0.09) !important;
}
.vn-locked-card {
  background: var(--vn-card-bg); border: 1px solid rgba(241,196,15,0.35);
  border-radius: 20px; padding: 28px 20px; text-align: center;
}
.vn-lock-icon { font-size: 40px; margin-bottom: 10px; }
.vn-locked-card h3 { margin: 0 0 8px 0; color: #f1c40f; }
.vn-locked-card p { font-size: 13px; opacity: 0.8; margin: 0 0 18px 0; }
.vn-locked-card button {
  padding: 10px 18px; border-radius: 12px; border: 1px solid var(--vn-border);
  background: transparent; color: var(--vn-text-main); font-weight: 600;
}
$combinedCss
</style>
</head>
<body>
$bodyHtml
<script>
  window.jumpToVisualSheet = function(idx) {
    var el = document.getElementById('vn-sheet-' + idx);
    if (el) el.scrollIntoView({ behavior: 'smooth', block: 'start' });
  };
  (function() {
    var lastIdx = -1;
    var observer = new IntersectionObserver(function(entries) {
      entries.forEach(function(e) {
        if (e.isIntersecting) {
          var idx = parseInt(e.target.getAttribute('data-sheet-index'), 10);
          var pg = parseInt(e.target.getAttribute('data-page-number'), 10);
          if (!isNaN(idx) && idx !== lastIdx) {
            lastIdx = idx;
            if (window.VisualBridge) VisualBridge.onSheetChanged(idx, pg || 1);
          }
        }
      });
    }, { rootMargin: '-15% 0px -55% 0px', threshold: 0.05 });
    document.querySelectorAll('.v-notebook-sheet').forEach(function(el) { observer.observe(el); });
  })();
</script>
</body>
</html>
""".trimIndent()
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun VisualNotebookViewer(
    courseCode: String?,
    friendlyName: String?,
    bookTitle: String,
    isPro: Boolean,
    readerTheme: String,
    targetSheetIndex: Int?,
    supabase: SupabaseClient,
    onSheetsLoaded: (List<VisualSheet>) -> Unit,
    onActiveSheetChanged: (Int, Int) -> Unit,
    onBackToBook: () -> Unit
) {
    val colors = LinkUpTheme.colors
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var loading by remember { mutableStateOf(true) }
    var fetchError by remember { mutableStateOf(false) }
    var sheets by remember { mutableStateOf<List<VisualSheet>>(emptyList()) }
    var retryTick by remember { mutableIntStateOf(0) }

    var requestCount by remember { mutableIntStateOf(0) }
    var hasVoted by remember { mutableStateOf(false) }
    var isVoting by remember { mutableStateOf(false) }

    val resolvedName = friendlyName?.takeIf { it.isNotBlank() }
        ?: bookTitle.replace(Regex("""^General\s+""", RegexOption.IGNORE_CASE), "").ifBlank { courseCode.orEmpty() }

    LaunchedEffect(courseCode, retryTick) {
        if (courseCode.isNullOrBlank()) {
            sheets = emptyList()
            loading = false
            return@LaunchedEffect
        }
        loading = true
        fetchError = false
        supabase.fetchVisualNotebookSheets(courseCode, "am")
            .onSuccess { list ->
                sheets = list
                onSheetsLoaded(list)
                loading = false
                if (list.isEmpty()) {
                    val status = supabase.getCourseNoteRequestStatus(courseCode, "am")
                    requestCount = status.count
                    hasVoted = status.hasVoted
                }
            }
            .onFailure {
                fetchError = true
                loading = false
            }
    }

    var webViewRef by remember { mutableStateOf<WebView?>(null) }

    LaunchedEffect(readerTheme, webViewRef) {
        webViewRef?.evaluateJavascript("document.documentElement.className = 'theme-$readerTheme';", null)
    }

    LaunchedEffect(targetSheetIndex, webViewRef) {
        if (targetSheetIndex != null && webViewRef != null) {
            webViewRef?.evaluateJavascript("window.jumpToVisualSheet($targetSheetIndex);", null)
        }
    }

    DisposableEffect(Unit) {
        onDispose { webViewRef?.destroy() }
    }

    Box(modifier = Modifier.fillMaxSize().background(colors.bg)) {
        when {
            loading -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = colors.accentTeal)
                }
            }

            fetchError -> {
                Column(
                    modifier = Modifier.fillMaxSize().padding(28.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text("ግንኙነት ተቋርጧል", color = colors.textPrimary, fontSize = 19.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "ማስታወሻውን ማምጣት አልተቻለም። እባክዎ ኢንተርኔትዎን ያረጋግጡ።",
                        color = colors.textSecondary,
                        fontSize = 13.sp,
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(18.dp))
                    Button(
                        onClick = { retryTick++ },
                        colors = ButtonDefaults.buttonColors(containerColor = colors.liveRed, contentColor = Color.White)
                    ) {
                        Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("እንደገና ሞክር")
                    }
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(onClick = onBackToBook) {
                        Text("ወደ መጽሐፉ ተመለስ", color = colors.textSecondary)
                    }
                }
            }

            sheets.isEmpty() -> {
                val totalDisplay = seedDemandOffset(courseCode) + requestCount
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(22.dp))
                            .background(colors.surface)
                            .border(1.dp, colors.border, RoundedCornerShape(22.dp))
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = resolvedName.uppercase(),
                                color = colors.accentTeal,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "🇪🇹 አማርኛ ኖት",
                                color = Color(0xFFF1C40F),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Spacer(Modifier.height(16.dp))
                        Box(
                            modifier = Modifier
                                .size(60.dp)
                                .clip(CircleShape)
                                .background(Color(0x26F1C40F))
                                .border(1.5.dp, Color(0x66F1C40F), CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Rounded.LocalFireDepartment, contentDescription = null, tint = Color(0xFFF1C40F), modifier = Modifier.size(28.dp))
                        }
                        Spacer(Modifier.height(14.dp))
                        Text(
                            text = "ይህ ኖት ገና አልተዘጋጀም",
                            color = colors.textPrimary,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = "ለ $resolvedName የተዘጋጀ የአማርኛ ኖት እንዲዘጋጅ የድምጽ መስጫ እየተካሄደ ነው።",
                            color = colors.textSecondary,
                            fontSize = 13.sp,
                            textAlign = TextAlign.Center
                        )
                        Spacer(Modifier.height(14.dp))
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(99.dp))
                                .background(colors.accentTeal.copy(alpha = 0.12f))
                                .border(1.dp, colors.accentTeal.copy(alpha = 0.35f), RoundedCornerShape(99.dp))
                                .padding(horizontal = 14.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Rounded.People, contentDescription = null, tint = colors.accentTeal, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "$totalDisplay ተማሪዎች ይዘጋጅ ብለዋል",
                                color = colors.accentTeal,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Spacer(Modifier.height(16.dp))
                        Button(
                            enabled = !hasVoted && !isVoting && !courseCode.isNullOrBlank(),
                            onClick = {
                                if (courseCode.isNullOrBlank()) return@Button
                                isVoting = true
                                hasVoted = true
                                requestCount += 1
                                scope.launch {
                                    supabase.toggleCourseNoteRequest(courseCode, "am")
                                        .onSuccess { res -> requestCount = res.count }
                                        .onFailure {
                                            hasVoted = false
                                            requestCount = (requestCount - 1).coerceAtLeast(0)
                                        }
                                    isVoting = false
                                }
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (hasVoted) colors.accentTeal.copy(alpha = 0.16f) else colors.accentTeal,
                                contentColor = if (hasVoted) colors.accentTeal else Color(0xFF0C0C0C)
                            ),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth().height(48.dp)
                        ) {
                            Icon(
                                imageVector = if (hasVoted) Icons.Rounded.CheckCircle else Icons.Rounded.PanTool,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = if (hasVoted) "ተመርጧል (ተመዝግቧል)" else "ይዘጋጅ (+1)",
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Spacer(Modifier.height(10.dp))
                        OutlinedButton(onClick = onBackToBook) {
                            Icon(Icons.AutoMirrored.Rounded.MenuBook, contentDescription = null, tint = colors.textSecondary, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("ወደ መጽሐፉ ተመለስ", color = colors.textSecondary)
                        }
                    }
                }
            }

            else -> {
                val htmlDoc = remember(sheets, isPro, resolvedName) {
                    buildVisualSheetsHtml(sheets, isPro, resolvedName, readerTheme)
                }
                AndroidView(
                    modifier = Modifier.fillMaxSize(),
                    factory = { ctx ->
                        WebView(ctx).apply {
                            layoutParams = ViewGroup.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.MATCH_PARENT
                            )
                            settings.javaScriptEnabled = true
                            settings.domStorageEnabled = true
                            settings.builtInZoomControls = true
                            settings.displayZoomControls = false
                            settings.useWideViewPort = true
                            settings.loadWithOverviewMode = true
                            addJavascriptInterface(
                                object {
                                    @JavascriptInterface
                                    fun onSheetChanged(sheetIndex: Int, pageNum: Int) {
                                        post { onActiveSheetChanged(sheetIndex, pageNum) }
                                    }
                                },
                                "VisualBridge"
                            )
                            loadDataWithBaseURL(LinkUpConfig.GATEWAY_BASE, htmlDoc, "text/html", "UTF-8", null)
                            webViewRef = this
                        }
                    }
                )
            }
        }
    }
}
package com.linkup.app.ui.miron

import android.annotation.SuppressLint
import android.view.ViewGroup
import android.webkit.JavascriptInterface
import android.webkit.WebView
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.linkup.app.R
import com.linkup.app.data.BookPage
import com.linkup.app.data.LinkUpConfig
import com.linkup.app.ui.reader.BookHtmlBuilder
import com.linkup.app.ui.theme.LinkUpIcons
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import org.json.JSONArray
import org.json.JSONObject

internal data class InlineSnapshotData(
    val id: Int,
    val title: String,
    val courseCode: String,
    val pageNumber: Int,
    val blocksJson: String
)

internal fun parseInlineSnapshotById(snapshotsJson: String?, snapId: Int): InlineSnapshotData? {
    if (snapshotsJson.isNullOrBlank()) return null
    return try {
        val arr = JSONArray(snapshotsJson)
        for (i in 0 until arr.length()) {
            val s = arr.optJSONObject(i) ?: continue
            if (s.optInt("id", -1) != snapId) continue
            return InlineSnapshotData(
                id = snapId,
                title = s.optString("book_title", s.optString("course_code", "Textbook")),
                courseCode = s.optString("course_code", ""),
                pageNumber = s.optInt("page_number", 1),
                blocksJson = (s.optJSONArray("blocks") ?: JSONArray()).toString()
            )
        }
        null
    } catch (_: Exception) {
        null
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
internal fun MironInlineSnapshot(snapshot: InlineSnapshotData) {
    val context = LocalContext.current
    val baseCss = remember {
        try {
            context.resources.openRawResource(R.raw.book_reader_base).bufferedReader().use { it.readText() }
        } catch (_: Exception) {
            ""
        }
    }

    var webHeightDp by remember(snapshot.id, snapshot.blocksJson) { mutableIntStateOf(160) }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }

    val docHtml = remember(snapshot.blocksJson, snapshot.title) {
        val parsedBlocks: JsonElement? = try {
            Json.parseToJsonElement(snapshot.blocksJson)
        } catch (_: Exception) {
            null
        }
        val base = BookHtmlBuilder.buildDocumentHtml(
            pages = listOf(
                BookPage(
                    id = "snap-${snapshot.id}",
                    pageNumber = snapshot.pageNumber,
                    pageKey = "page-${snapshot.pageNumber}",
                    contentJson = parsedBlocks,
                    isCover = true
                )
            ),
            bookTitle = snapshot.title,
            courseCode = snapshot.courseCode.ifBlank { null },
            explicitPrefix = null,
            pageOffset = 0,
            customCss = """
                body { background: #ffffff !important; margin: 0 !important; padding: 0 !important; }
                #book-layer { width: 100% !important; padding: 0 !important; gap: 0 !important; }
                .page-wrapper { contain-intrinsic-size: auto !important; content-visibility: visible !important; }
                .page-canvas { width: 100% !important; min-height: auto !important; padding: 14px 16px !important; box-shadow: none !important; border: none !important; }
                .book-block { font-size: 13.5px !important; line-height: 1.48 !important; margin-bottom: 8px !important; }
            """.trimIndent(),
            aiExploreEnabled = false,
            questionsByPageKey = emptyMap(),
            baseCss = baseCss,
            theme = "light",
            initialPage = 1
        )
        val hook = """
            <script>
            (function(){
              function rep(){
                var el = document.getElementById('book-layer') || document.body;
                var h = Math.ceil(el.getBoundingClientRect().height) + 8;
                if (window.SnapBridge && h > 16) window.SnapBridge.onHeight(h);
              }
              setTimeout(rep, 80);
              setTimeout(rep, 400);
              if (typeof ResizeObserver !== 'undefined') new ResizeObserver(rep).observe(document.body);
            })();
            </script>
        """.trimIndent()
        base.replace("</body>", "$hook</body>")
    }

    DisposableEffect(Unit) {
        onDispose { webViewRef?.destroy() }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(Color.White)
            .border(1.dp, Color(0xFFE4E4E7), RoundedCornerShape(14.dp))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color(0xFFF4F4F5))
                .padding(horizontal = 14.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(LinkUpIcons.FileText, contentDescription = null, tint = Color(0xFFEF4444), modifier = Modifier.size(14.dp))
                Text(snapshot.title, color = Color(0xFF3F3F46), fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            }
            Text("Page ${snapshot.pageNumber}", color = Color(0xFF52525B), fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
        }
        HorizontalDivider(color = Color(0xFFE4E4E7))
        AndroidView(
            modifier = Modifier
                .fillMaxWidth()
                .height(webHeightDp.coerceIn(48, 520).dp),
            factory = { ctx ->
                WebView(ctx).apply {
                    layoutParams = ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT
                    )
                    settings.javaScriptEnabled = true
                    settings.domStorageEnabled = false
                    addJavascriptInterface(
                        object {
                            @JavascriptInterface
                            fun onHeight(pxCss: Int) {
                                post {
                                    if (pxCss in 24..2400) webHeightDp = pxCss
                                }
                            }
                        },
                        "SnapBridge"
                    )
                    loadDataWithBaseURL(LinkUpConfig.GATEWAY_BASE, docHtml, "text/html", "UTF-8", null)
                    webViewRef = this
                }
            }
        )
    }
}
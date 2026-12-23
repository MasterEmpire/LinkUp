package com.linkup.app.ui.miron

import android.annotation.SuppressLint
import android.view.ViewGroup
import android.webkit.JavascriptInterface
import android.webkit.WebView
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.linkup.app.ui.theme.LinkUpTheme
import org.json.JSONObject

internal fun hasLatexMath(text: String): Boolean {
    if (text.isBlank()) return false
    return text.contains("$$") ||
        text.contains("\\[") ||
        text.contains("\\(") ||
        Regex("""(?<!\\)\$[^$\n]+\$""").containsMatchIn(text)
}

internal fun cleanMironForCopy(raw: String): String =
    raw.replace(Regex("""\[SNAPSHOT_\d+]""", RegexOption.IGNORE_CASE), "")
        .replace(Regex("""\[QUIZ_\d+]""", RegexOption.IGNORE_CASE), "")
        .replace(Regex("""\[BOARD_[a-zA-Z0-9_\-]+]""", RegexOption.IGNORE_CASE), "")
        .replace(Regex("""\[FLASHCARD_\d+]""", RegexOption.IGNORE_CASE), "")
        .trim()

private fun beautifyInlineLatex(raw: String): String =
    raw.replace("$$", "")
        .replace("\\[", "")
        .replace("\\]", "")
        .replace("\\(", "")
        .replace("\\)", "")
        .replace("\\times", "×")
        .replace("\\cdot", "·")
        .replace("\\pm", "±")
        .replace("\\approx", "≈")
        .replace("\\leq", "≤")
        .replace("\\geq", "≥")
        .replace("\\neq", "≠")
        .replace("\\infty", "∞")
        .replace("\\rightarrow", "→")
        .replace("\\to", "→")
        .replace("\\Rightarrow", "⇒")
        .replace("\\alpha", "α")
        .replace("\\beta", "β")
        .replace("\\gamma", "γ")
        .replace("\\delta", "δ")
        .replace("\\Delta", "Δ")
        .replace("\\theta", "θ")
        .replace("\\lambda", "λ")
        .replace("\\mu", "μ")
        .replace("\\pi", "π")
        .replace("\\rho", "ρ")
        .replace("\\sigma", "σ")
        .replace("\\omega", "ω")
        .replace("\\Omega", "Ω")
        .replace("\\sum", "∑")
        .replace("\\int", "∫")
        .replace("\\partial", "∂")
        .replace(Regex("""\\frac\{([^{}]+)\}\{([^{}]+)\}"""), "($1 / $2)")
        .replace(Regex("""\\sqrt\{([^{}]+)\}"""), "√($1)")
        .replace(Regex("""\\text\{([^{}]+)\}"""), "$1")
        .replace(Regex("""\\vec\{([^{}]+)\}"""), "$1⃗")

internal fun parseMironNativeMarkdown(
    raw: String,
    accentColor: Color,
    codeBgColor: Color,
    textColor: Color
): AnnotatedString {
    val lines = raw.replace("\r\n", "\n").split("\n")
    return buildAnnotatedString {
        var inCodeBlock = false
        lines.forEachIndexed { idx, line ->
            val trimmed = line.trim()
            if (trimmed.startsWith("```")) {
                inCodeBlock = !inCodeBlock
                if (idx < lines.lastIndex) append("\n")
                return@forEachIndexed
            }

            if (inCodeBlock) {
                withStyle(
                    SpanStyle(
                        fontFamily = FontFamily.Monospace,
                        fontSize = 12.5.sp,
                        background = codeBgColor,
                        color = textColor
                    )
                ) {
                    append(line)
                }
                if (idx < lines.lastIndex) append("\n")
                return@forEachIndexed
            }

            when {
                trimmed.startsWith("### ") -> {
                    withStyle(SpanStyle(fontWeight = FontWeight.Bold, fontSize = 15.5.sp, color = textColor)) {
                        appendInlineFormatted(beautifyInlineLatex(trimmed.removePrefix("### ")), accentColor, codeBgColor)
                    }
                }
                trimmed.startsWith("## ") -> {
                    withStyle(SpanStyle(fontWeight = FontWeight.Bold, fontSize = 16.5.sp, color = accentColor)) {
                        appendInlineFormatted(beautifyInlineLatex(trimmed.removePrefix("## ")), accentColor, codeBgColor)
                    }
                }
                trimmed.startsWith("# ") -> {
                    withStyle(SpanStyle(fontWeight = FontWeight.ExtraBold, fontSize = 18.sp, color = accentColor)) {
                        appendInlineFormatted(beautifyInlineLatex(trimmed.removePrefix("# ")), accentColor, codeBgColor)
                    }
                }
                trimmed.startsWith("- ") || trimmed.startsWith("* ") -> {
                    withStyle(SpanStyle(color = accentColor, fontWeight = FontWeight.Bold)) { append("•  ") }
                    appendInlineFormatted(beautifyInlineLatex(trimmed.drop(2)), accentColor, codeBgColor)
                }
                trimmed.startsWith("> ") -> {
                    withStyle(SpanStyle(color = textColor.copy(alpha = 0.72f), fontStyle = FontStyle.Italic)) {
                        append("▎ ")
                        appendInlineFormatted(beautifyInlineLatex(trimmed.removePrefix("> ")), accentColor, codeBgColor)
                    }
                }
                else -> {
                    appendInlineFormatted(beautifyInlineLatex(line), accentColor, codeBgColor)
                }
            }

            if (idx < lines.lastIndex) append("\n")
        }
    }
}

private fun AnnotatedString.Builder.appendInlineFormatted(
    text: String,
    accentColor: Color,
    codeBgColor: Color
) {
    val pattern = Regex("""(\*\*[^*]+\*\*|`[^`]+`|\*[^*\n]+\*)""")
    var last = 0
    for (m in pattern.findAll(text)) {
        if (m.range.first > last) {
            append(text.substring(last, m.range.first))
        }
        val token = m.value
        when {
            token.startsWith("**") && token.endsWith("**") && token.length > 4 -> {
                withStyle(SpanStyle(fontWeight = FontWeight.SemiBold, color = accentColor)) {
                    append(token.substring(2, token.length - 2))
                }
            }
            token.startsWith("`") && token.endsWith("`") && token.length > 2 -> {
                withStyle(
                    SpanStyle(
                        fontFamily = FontFamily.Monospace,
                        fontSize = 12.5.sp,
                        background = codeBgColor
                    )
                ) {
                    append(" ${token.substring(1, token.length - 1)} ")
                }
            }
            token.startsWith("*") && token.endsWith("*") && token.length > 2 -> {
                withStyle(SpanStyle(fontStyle = FontStyle.Italic)) {
                    append(token.substring(1, token.length - 1))
                }
            }
            else -> append(token)
        }
        last = m.range.last + 1
    }
    if (last < text.length) {
        append(text.substring(last))
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun MironRichChunk(
    markdown: String,
    isStreaming: Boolean,
    modifier: Modifier = Modifier
) {
    val colors = LinkUpTheme.colors
    val useKatexWeb = !isStreaming && hasLatexMath(markdown)

    if (!useKatexWeb) {
        val codeBg = if (colors.isDark) Color.White.copy(alpha = 0.09f) else Color.Black.copy(alpha = 0.06f)
        val styled = remember(markdown, colors.accentTeal, colors.textPrimary, colors.isDark) {
            parseMironNativeMarkdown(markdown, colors.accentTeal, codeBg, colors.textPrimary)
        }
        SelectionContainer {
            Text(
                text = styled,
                color = colors.textPrimary,
                fontSize = 14.5.sp,
                lineHeight = 23.sp,
                modifier = modifier
            )
        }
    } else {
        var webHeightDp by remember(markdown, colors.isDark) { mutableIntStateOf(64) }
        var webViewRef by remember { mutableStateOf<WebView?>(null) }

        val textHex = if (colors.isDark) "#F3F4F6" else "#0F172A"
        val accentHex = if (colors.isDark) "#3EE4C0" else "#0D9488"
        val codeBgCss = if (colors.isDark) "rgba(255,255,255,0.1)" else "rgba(0,0,0,0.06)"
        val escapedRaw = JSONObject.quote(markdown)

        val html = remember(markdown, colors.isDark) {
            """
<!DOCTYPE html>
<html>
<head>
<meta charset="utf-8" />
<meta name="viewport" content="width=device-width, initial-scale=1.0, maximum-scale=1.0, user-scalable=no" />
<link rel="stylesheet" href="https://cdn.jsdelivr.net/npm/katex@0.16.11/dist/katex.min.css" crossorigin="anonymous">
<style>
  * { box-sizing: border-box; }
  html, body {
    margin: 0; padding: 0;
    background: transparent;
    color: $textHex;
    font-family: -apple-system, BlinkMacSystemFont, 'Noto Sans Ethiopic', 'Segoe UI', Roboto, sans-serif;
    font-size: 14.5px;
    line-height: 1.62;
    overflow: hidden;
  }
  p { margin: 0 0 10px 0; }
  p:last-child { margin-bottom: 0; }
  strong { color: $accentHex; font-weight: 600; }
  ul, ol { margin: 8px 0 8px 20px; padding: 0; }
  li { margin-bottom: 5px; }
  code { background: $codeBgCss; padding: 2px 5px; border-radius: 4px; font-family: monospace; font-size: 0.88em; }
  pre { background: #0a0b0f; color: #f3f4f6; padding: 10px; border-radius: 8px; overflow-x: auto; }
  blockquote { border-left: 3px solid $accentHex; margin: 8px 0; padding-left: 12px; opacity: 0.8; font-style: italic; }
  .katex-display { overflow-x: auto; overflow-y: hidden; padding: 8px 0; margin: 8px 0; }
  .katex { font-size: 1.06em; color: inherit; }
</style>
</head>
<body>
<div id="out"></div>
<script src="https://cdn.jsdelivr.net/npm/marked@12.0.2/marked.min.js" crossorigin="anonymous"></script>
<script src="https://cdn.jsdelivr.net/npm/katex@0.16.11/dist/katex.min.js" crossorigin="anonymous"></script>
<script>
  function reportHeight() {
    var h = Math.ceil(document.getElementById('out').getBoundingClientRect().height) + 6;
    if (window.MironMathBridge && h > 10) window.MironMathBridge.onHeight(h);
  }
  function renderNow() {
    var content = $escapedRaw;
    var mathMap = {};
    var idx = 0;
    function swap(expr, display) {
      var key = '@@@KM_' + (idx++) + '@@@';
      try {
        if (window.katex) {
          mathMap[key] = window.katex.renderToString(expr.trim(), { displayMode: display, throwOnError: false, strict: false });
          return key;
        }
      } catch (e) {}
      return expr;
    }
    var processed = content.replace(/\$\$([\s\S]+?)\$\$|\\\[([\s\S]+?)\\\]/g, function(_, a, b) { return swap(a || b, true); });
    processed = processed.replace(/(^|[^\\])\$([^\$\n]+?)\$|\\\(([\s\S]+?)\\\)/g, function(_, lead, a, b) {
      return (b ? swap(b, false) : (lead + swap(a, false)));
    });
    var html = window.marked ? window.marked.parse(processed) : processed.replace(/\n/g, '<br/>');
    Object.keys(mathMap).forEach(function(k) { html = html.split(k).join(mathMap[k]); });
    document.getElementById('out').innerHTML = html;
    reportHeight();
    setTimeout(reportHeight, 120);
    setTimeout(reportHeight, 450);
  }
  renderNow();
  if (typeof ResizeObserver !== 'undefined') {
    new ResizeObserver(reportHeight).observe(document.getElementById('out'));
  }
</script>
</body>
</html>
            """.trimIndent()
        }

        DisposableEffect(Unit) {
            onDispose { webViewRef?.destroy() }
        }

        AndroidView(
            modifier = modifier
                .fillMaxWidth()
                .height(webHeightDp.dp),
            factory = { ctx ->
                WebView(ctx).apply {
                    layoutParams = ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT
                    )
                    setBackgroundColor(android.graphics.Color.TRANSPARENT)
                    settings.javaScriptEnabled = true
                    settings.domStorageEnabled = false
                    isVerticalScrollBarEnabled = false
                    isHorizontalScrollBarEnabled = false
                    addJavascriptInterface(
                        object {
                            @JavascriptInterface
                            fun onHeight(pxCss: Int) {
                                post {
                                    if (pxCss in 16..6000) webHeightDp = pxCss
                                }
                            }
                        },
                        "MironMathBridge"
                    )
                    loadDataWithBaseURL("https://linkup.local/", html, "text/html", "UTF-8", null)
                    webViewRef = this
                }
            }
        )
    }
}
package com.linkup.app.ui.reader

import com.linkup.app.data.BookPage
import com.linkup.app.data.LinkUpConfig
import com.linkup.app.data.MappedQuestion
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder

object BookHtmlBuilder {

    fun resolveBookPrefix(courseCode: String?, bookTitle: String?, explicitPrefix: String? = null): String {
        if (!explicitPrefix.isNullOrBlank()) return explicitPrefix
        val title = (bookTitle ?: "").lowercase()
        val code = (courseCode ?: "").lowercase()
        return when {
            title.contains("anthro") || code.contains("anth") -> "anthro"
            title.contains("biol") || code.contains("biol") -> "biol"
            title.contains("chem") || code.contains("chem") -> "chem"
            title.contains("econ") || code.contains("econ") -> "econ"
            title.contains("emerging") || title.contains("emte") || code.contains("emte") -> "emte"
            title.contains("geog") || code.contains("gees") -> "geog"
            title.contains("global") || title.contains("glaf") || code.contains("glaf") || code.contains("gltr") -> "glaf"
            title.contains("hist") || code.contains("hist") -> "history"
            title.contains("inclus") || title.contains("snie") || code.contains("snie") || code.contains("incl") -> "snie"
            title.contains("logic") || title.contains("loct") || title.contains("phil") || code.contains("loct") -> "logic"
            title.contains("math") || code.contains("math") -> "math"
            title.contains("civic") || title.contains("moral") || title.contains("mced") || code.contains("mced") -> "mced"
            title.contains("entre") || title.contains("mgmt") || code.contains("mgmt") -> "entre"
            title.contains("phys") || code.contains("phys") -> "phys"
            title.contains("psyc") || code.contains("psyc") -> "psych"
            title.contains("english") && (title.contains("ii") || code.contains("1012") || title.contains("flen2")) -> "flen2"
            title.contains("english") || code.contains("flen") -> "flen"
            else -> ""
        }
    }

    fun normalizeBookCss(rawCss: String?): String {
        if (rawCss.isNullOrBlank()) return ""
        return rawCss
            .replace(Regex("""(border(?:-[a-z]+)?\s*:\s*[^;}]*?)(#000000|#000|black)\b""", RegexOption.IGNORE_CASE), "$1var(--book-border, #000)")
            .replace(Regex("""\b(background(?:-color)?\s*:\s*)(#ffffff|#fff|white)\s*;""", RegexOption.IGNORE_CASE), "$1var(--page-bg);")
            .replace(Regex("""\b(color\s*:\s*)(#000000|#000|#111111|#111|#222222|#222|black)\s*;""", RegexOption.IGNORE_CASE), "$1var(--text-color);")
    }

    private fun resolveAssetUrl(url: String?, bookTitle: String): String {
        if (url.isNullOrBlank()) return ""
        var clean = url.trim()
        if (clean.contains("supabase.co")) {
            clean = clean.replace(Regex("""https://[^/]+\.supabase\.co""", RegexOption.IGNORE_CASE), LinkUpConfig.GATEWAY_BASE)
            clean = clean.replace(Regex(""".*?book-(https://)""", RegexOption.IGNORE_CASE), "$1")
            return clean
        }
        if (clean.startsWith(LinkUpConfig.GATEWAY_BASE) || clean.startsWith("http://") || clean.startsWith("https://")) {
            return clean
        }
        val cleanTitle = bookTitle.replace(Regex("""\.pdf$""", RegexOption.IGNORE_CASE), "").trim()
        val isAnthro = cleanTitle.lowercase().contains("anthro") || cleanTitle.uppercase().contains("ANTH")
        if (isAnthro) {
            val bare = clean.replace(Regex("""^(\./|/)?assets/""", RegexOption.IGNORE_CASE), "").replace(Regex("""^(\./|/)"""), "").lowercase()
            val bareNoExt = bare.replace(Regex("""\.[^/.]+$"""), "")
            val map = mapOf(
                "question" to "icon-question-man.png",
                "icon-question-man" to "icon-question-man.png",
                "reading" to "icon-books.png",
                "icon-books" to "icon-books.png",
                "bullet-swirl" to "bullet-swirl.png",
                "swirl" to "bullet-swirl.png",
                "arrow" to "bullet-swirl.png",
                "bullet-spark" to "bullet-spark.png",
                "spark" to "bullet-spark.png",
                "diamond" to "bullet-spark.png",
                "bullet-check" to "bullet-check.png",
                "check" to "bullet-check.png"
            )
            val resolved = map[bareNoExt] ?: bare.takeIf { it.endsWith(".png") }
            if (resolved != null) {
                return "${LinkUpConfig.GATEWAY_BASE}/storage/v1/object/public/book-assets/Anthropology.pdf/$resolved"
            }
        }
        val genericIcons = setOf("question", "reading", "activity", "idea", "summary", "note", "objective", "attention", "warning", "info", "insight")
        val bareName = clean.replace(Regex("""\.[^/.]+$"""), "").lowercase()
        if (bareName in genericIcons) {
            return "${LinkUpConfig.GATEWAY_BASE}/storage/v1/object/public/book-assets/icons/$bareName.png"
        }
        val filename = clean.replace(Regex("""^(\./|/)?assets/""", RegexOption.IGNORE_CASE), "").replace(Regex("""^(\./|/)"""), "")
        val folderPart = if (cleanTitle.isNotBlank()) "${URLEncoder.encode(cleanTitle, "UTF-8").replace("+", "%20")}.pdf/" else ""
        return "${LinkUpConfig.GATEWAY_BASE}/storage/v1/object/public/book-assets/$folderPart$filename"
    }

    fun formatInlineText(text: String?): String {
        if (text.isNullOrEmpty()) return ""
        var cleaned = text
            .replace("", "➢")
            .replace("", "✓")
            .replace("", "▪")
            .replace("", "❖")
            .replace("", "•")
            .replace("", "☞")
            .replace("", "✍")
            .replace("", "➔")
            .replace("", "★")
            .replace("", "☑")
            .replace("\\Delta", "Δ")
            .replace("\\alpha", "α")
            .replace("\\beta", "β")
            .replace("\\theta", "θ")
            .replace("\\phi", "ϕ")
            .replace("\\omega", "ω")
            .replace("\\Omega", "Ω")
            .replace("\\nu", "ν")
            .replace("\\lambda", "λ")
            .replace("\\mu", "µ")
            .replace("\\rho", "ρ")
            .replace("\\sigma", "σ")
            .replace("\\tau", "τ")
            .replace(Regex("""\\epsilon_0|\\varepsilon_0"""), "ε₀")
            .replace(Regex("""\\epsilon|\\varepsilon"""), "ε")
            .replace("\\pi", "π")
            .replace("\\sum", "∑")
            .replace("\\times", "×")
            .replace("\\cdot", "·")
            .replace("\\pm", "±")
            .replace("\\approx", "≈")
            .replace("\\propto", "∝")
            .replace(Regex("""\\leq?"""), "≤")
            .replace(Regex("""\\geq?"""), "≥")
            .replace("\\neq", "≠")
            .replace("\\infty", "∞")
            .replace(Regex("""\\deg(?:ree)?"""), "°")
            .replace("\\partial", "∂")
            .replace("\\to", "→")
            .replace("\\leftrightarrow", "↔")
            .replace("\\Rightarrow", "⇒")
            .replace("\\Pi", "∏")
            .replace(Regex("""\[iso:\s*([^:]+)\s*:\s*([^:]+)\s*:\s*([^\]]+)\s*]"""), """<span class="chem-isotope"><span class="iso-sub">$2</span><span class="iso-super">$1</span></span>$3""")
            .replace(Regex("""\[vec:\s*([^\]]+)\s*]"""), """<span class="math-vec"><span class="vec-arrow">→</span><span class="vec-base">$1</span></span>""")
            .replace(Regex("""\\vec\{([^{}]+)\}"""), """<span class="math-vec"><span class="vec-arrow">→</span><span class="vec-base">$1</span></span>""")
            .replace(Regex("""\[hat:\s*([^\]]+)\s*]"""), """<span class="math-hat"><span class="hat-accent">^</span><span class="hat-base">$1</span></span>""")
            .replace(Regex("""\[sqrt:\s*([^\]]+)\s*]"""), """<span class="math-sqrt"><span class="sqrt-radical">√</span><span class="sqrt-stem">$1</span></span>""")
            .replace(Regex("""\\sqrt\{([^{}]+)\}"""), """<span class="math-sqrt"><span class="sqrt-radical">√</span><span class="sqrt-stem">$1</span></span>""")
            .replace(Regex("""\[frac:\s*([^|\]]+)\s*\|\s*([^\]]+)\s*]"""), """<span class="math-fraction"><span class="numerator">$1</span><span class="denominator">$2</span></span>""")
            .replace(Regex("""\[cancel:\s*([^\]]+)\s*]"""), """<span class="chem-cancel">$1</span>""")
            .replace(Regex("""\[arrow:\s*([^\]]+)\s*]"""), """<span class="chem-arrow-wrap"><span class="chem-arrow-cond">$1</span><span class="chem-arrow-symbol">⟶</span></span>""")
            .replace("[arrow]", """<span class="chem-arrow-symbol">⟶</span>""")
            .replace(Regex("""\[rev-arrow:\s*([^\]]+)\s*]"""), """<span class="chem-arrow-wrap"><span class="chem-arrow-cond">$1</span><span class="chem-arrow-symbol">⇌</span></span>""")
            .replace("[rev-arrow]", """<span class="chem-arrow-symbol">⇌</span>""")
            .replace(Regex("""\^\{(.*?)\}"""), "<sup>$1</sup>")
            .replace(Regex("""_\{(.*?)\}"""), "<sub>$1</sub>")

        var prev: String
        do {
            prev = cleaned
            cleaned = cleaned.replace(
                Regex("""\\frac\{([^{}]+)\}\{([^{}]+)\}"""),
                """<span class="math-fraction"><span class="numerator">$1</span><span class="denominator">$2</span></span>"""
            )
        } while (cleaned != prev)
        return cleaned
    }

    fun extractPlainTextFromPage(page: BookPage): String {
        val blocks = parseBlockArray(page.contentJson?.toString())
        val sb = StringBuilder()
        for (i in 0 until blocks.length()) {
            val b = blocks.optJSONObject(i) ?: continue
            listOf("main", "sub", "title", "body", "text", "question").forEach { k ->
                val v = b.optString(k, "")
                if (v.isNotBlank()) sb.append(v).append(' ')
            }
            b.optJSONArray("items")?.let { arr ->
                for (j in 0 until arr.length()) {
                    val it = arr.opt(j)
                    val s = if (it is JSONObject) it.optString("text", "") else it?.toString().orEmpty()
                    if (s.isNotBlank()) sb.append(s).append(' ')
                }
            }
        }
        return sb.toString().replace(Regex("<[^>]+>"), "").trim()
    }

    private fun parseBlockArray(raw: String?): JSONArray {
        if (raw.isNullOrBlank()) return JSONArray()
        val trimmed = raw.trim()
        return try {
            when {
                trimmed.startsWith("[") -> JSONArray(trimmed)
                trimmed.startsWith("{") -> {
                    val obj = JSONObject(trimmed)
                    obj.optJSONArray("content")
                        ?: obj.optJSONArray("blocks")
                        ?: JSONArray().put(obj)
                }
                else -> JSONArray().put(JSONObject().put("type", "paragraph").put("body", trimmed))
            }
        } catch (_: Exception) {
            JSONArray().put(JSONObject().put("type", "paragraph").put("body", trimmed))
        }
    }

    private fun escAttr(s: String): String =
        s.replace("&", "&amp;").replace("\"", "&quot;").replace("<", "&lt;").replace(">", "&gt;")

    private fun buildStyleAttr(b: JSONObject): String {
        val st = b.optJSONObject("style") ?: return ""
        val parts = mutableListOf<String>()
        val color = st.optString("color", "").lowercase().trim()
        if (color.isNotBlank() && color !in setOf("#000", "#000000", "black", "#111", "#111111", "#222", "#222222", "#333", "#333333")) {
            parts.add("color:${st.optString("color")}")
        }
        st.optString("align", "").takeIf { it.isNotBlank() }?.let { parts.add("text-align:$it") }
        if (st.optBoolean("bold", false)) parts.add("font-weight:bold")
        if (st.optBoolean("italic", false)) parts.add("font-style:italic")
        if (st.optBoolean("underline", false)) parts.add("text-decoration:underline")
        st.optString("size", "").takeIf { it.isNotBlank() }?.let { parts.add("font-size:$it") }
        return if (parts.isEmpty()) "" else """ style="${escAttr(parts.joinToString(";"))}" """
    }

    private fun renderBlockHtml(
        b: JSONObject,
        prefix: String,
        bookTitle: String,
        pageNumber: Int,
        blockIndex: Int,
        aiExploreEnabled: Boolean
    ): String {
        val bType = b.optString("type", "paragraph").ifBlank { "paragraph" }
        val customCls = b.optString("className", "")
        val styleAttr = buildStyleAttr(b)
        val aiBtn = if (aiExploreEnabled && b.optBoolean("ai_ready", false)) {
            """<button class="ai-btn-inline" onclick="LinkUpBridge.onAiExplore($pageNumber, $blockIndex)">✨ AI Explore</button>"""
        } else ""

        // 1. Spacers & Dividers
        if (bType == "spacer") {
            val h = b.optString("height", "20px")
            return """<div class="book-block type-spacer $customCls" style="height:$h;"></div>"""
        }
        if (bType == "divider" || bType == "hr" || bType.contains("line")) {
            return """<hr class="book-divider type-$bType $customCls" />"""
        }

        // 2. Graphics & SVGs
        val imgUrl = b.optString("url", "")
            .ifBlank { b.optString("src", "") }
            .ifBlank { b.optString("imageUrl", "") }
            .ifBlank { b.optString("img", "") }
        val svgCode = b.optString("svgCode", "")
        if (imgUrl.isNotBlank() || svgCode.isNotBlank() || bType == "graphic" || bType == "figure" || bType.contains("image")) {
            val caption = b.optString("caption", b.optString("title", ""))
            val mediaHtml = if (svgCode.isNotBlank()) {
                """<div class="book-graphic-svg-wrap">$svgCode</div>"""
            } else if (imgUrl.isNotBlank()) {
                """<img class="book-graphic-img" loading="lazy" src="${escAttr(resolveAssetUrl(imgUrl, bookTitle))}" alt="${escAttr(caption)}" />"""
            } else ""
            val capHtml = if (caption.isNotBlank()) """<div class="book-graphic-caption ${if (prefix.isNotBlank()) "$prefix-figure-caption" else ""}">${formatInlineText(caption)}</div>""" else ""
            val srcLine = b.optString("source", "").takeIf { it.isNotBlank() }?.let { """<div class="book-graphic-source">${formatInlineText(it)}</div>""" } ?: ""
            return """<div class="book-graphic-container type-$bType ${if (prefix.isNotBlank()) "$prefix-figure $prefix-$bType" else ""} $customCls"$styleAttr>$mediaHtml$capHtml$srcLine$aiBtn</div>"""
        }

        // 3. Tables
        b.optJSONArray("rows")?.let { rows ->
            val sb = StringBuilder()
            sb.append("""<div class="book-table-wrapper type-$bType $customCls"$styleAttr>""")
            b.optString("title", "").takeIf { it.isNotBlank() }?.let {
                sb.append("""<div class="book-table-title">${formatInlineText(it)}</div>""")
            }
            sb.append("""<table class="book-table univ-table ${if (prefix.isNotBlank()) "$prefix-table $prefix-$bType" else ""}"><tbody>""")
            val headerStyle = b.optBoolean("headerStyle", true)
            for (r in 0 until rows.length()) {
                val row = rows.optJSONArray(r) ?: continue
                sb.append("<tr>")
                for (c in 0 until row.length()) {
                    val cellObj = row.optJSONObject(c)
                    val tag = if (r == 0 && headerStyle) "th" else "td"
                    val content = cellObj?.optString("text", "") ?: row.opt(c)?.toString().orEmpty()
                    val colspan = cellObj?.optInt("colSpan", 0)?.takeIf { it > 1 }?.let { """ colspan="$it"""" } ?: ""
                    val rowspan = cellObj?.optInt("rowSpan", 0)?.takeIf { it > 1 }?.let { """ rowspan="$it"""" } ?: ""
                    sb.append("<$tag$colspan$rowspan>${formatInlineText(content)}</$tag>")
                }
                sb.append("</tr>")
            }
            sb.append("</tbody></table>$aiBtn</div>")
            return sb.toString()
        }

        // 4. Unit & Chapter Headers
        val bodyStr = b.optString("body", "")
        val isUnitOrChapter = (bType.contains("unit") && !bType.contains("outcomes") && !bType.contains("summary")) ||
            (bType.contains("chapter") && !bType.contains("outcomes") && !bType.contains("summary")) ||
            bType == "title-page" ||
            bType == "cover" || bType.endsWith("-cover")
        if (isUnitOrChapter) {
            val rawNum = b.optString("number", b.optString("label", "")).trim()
            val titleTxt = b.optString("title", b.optString("main", bodyStr))
            val subTxt = b.optString("sub", b.optString("subtitle", ""))
            val hoursTxt = b.optString("hours", "")
            val cls = if (bType.contains("cover") || bType == "title-page") "book-cover-container" else "book-block type-unit-header type-chapter-header chapter-header"
            return buildString {
                append("""<div class="$cls ${if (prefix.isNotBlank()) "$prefix-$bType" else ""} $customCls"$styleAttr>""")
                if (rawNum.isNotBlank()) append("""<div class="book-block-label">${formatInlineText(rawNum)}</div>""")
                if (titleTxt.isNotBlank()) append("""<h1 class="book-block-title">${formatInlineText(titleTxt)}</h1>""")
                if (subTxt.isNotBlank()) append("""<div class="book-block-sub">${formatInlineText(subTxt)}</div>""")
                if (hoursTxt.isNotBlank()) append("""<div class="book-block-hours">${formatInlineText(hoursTxt)}</div>""")
                append(aiBtn)
                append("</div>")
            }
        }

        // 5. Lists & Callout / Box Containers
        b.optJSONArray("items")?.let { items ->
            val bulletMap = mapOf("arrow" to "➢", "diamond" to "❖", "check" to "✓", "dot" to "•", "star" to "★", "square" to "▪", "dash" to "–")
            val bChar = bulletMap[b.optString("bullet", "dot")] ?: "•"
            val isOrdered = bType.contains("numbered") || bType.contains("ordered")
            val isBox = bType.contains("box") || bType.contains("outcomes") || bType.contains("objective") || bType.contains("review") || bType.contains("callout") || bType.contains("prompt") || bType.contains("summary") || bType.contains("reflection") || bType.contains("activity")
            val boxCls = if (isBox) "book-box-container ${if (prefix.isNotBlank()) "$prefix-$bType" else ""}" else ""
            return buildString {
                append("""<div class="book-list-container univ-list-block type-$bType $boxCls $customCls"$styleAttr>""")
                b.optString("title", b.optString("label", "")).takeIf { it.isNotBlank() }?.let {
                    append("""<div class="${if (isBox) "book-box-title" else "book-list-title"}">${formatInlineText(it)}</div>""")
                }
                if (bodyStr.isNotBlank()) append("""<div style="margin-bottom:6px;">${formatInlineText(bodyStr)}</div>""")
                for (i in 0 until items.length()) {
                    val item = items.opt(i)
                    val txt = if (item is JSONObject) item.optString("text", item.optString("question", "")) else item?.toString().orEmpty()
                    val marker = if (isOrdered) "${i + 1}." else bChar
                    append("""<div class="book-list-item"><div class="book-bullet-char">$marker</div><div class="book-list-text">${formatInlineText(txt)}</div></div>""")
                }
                append("$aiBtn</div>")
            }
        }

        // 6. Arguments (Premises + Line + Conclusion)
        b.optJSONArray("premises")?.let { premises ->
            return buildString {
                append("""<div class="book-argument-block type-$bType $customCls"$styleAttr>""")
                for (i in 0 until premises.length()) {
                    append("""<div class="book-argument-premise">${formatInlineText(premises.optString(i, ""))}</div>""")
                }
                append("""<hr class="book-argument-line" />""")
                b.optString("conclusion", "").takeIf { it.isNotBlank() }?.let {
                    append("""<div class="book-argument-conclusion">${formatInlineText(it)}</div>""")
                }
                append("$aiBtn</div>")
            }
        }

        // 7. Footers
        if (bType.contains("footer") || b.has("val")) {
            val pageVal = b.optString("val", b.optString("page", pageNumber.toString()))
            return """<div class="book-footer univ-footer $customCls"><span>${formatInlineText(b.optString("authors", b.optString("title", "")))}</span><span class="footer-page">${formatInlineText(pageVal)}</span></div>"""
        }

        // 8. Generic Paragraph / Heading / Callout / Example / Equation
        val mainText = b.optString("body", "")
            .ifBlank { b.optString("text", "") }
            .ifBlank { b.optString("main", "") }
            .ifBlank { b.optString("question", "") }
        val isHeading = bType == "header" || bType == "sub-header" || bType == "term-header" || bType.contains("head")
        val isBox = bType.contains("box") || bType.contains("callout") || bType.contains("example") || bType.contains("note") || bType.contains("reflection") || bType.contains("summary") || bType.contains("brainstorm") || bType.contains("activity")
        val titleTxt = b.optString("title", b.optString("label", ""))
        val subTxt = b.optString("sub", b.optString("subtitle", ""))
        val solutionTxt = b.optString("solution", "")

        return buildString {
            append("""<div class="book-block type-$bType ${if (isBox) "book-box-container" else ""} ${if (prefix.isNotBlank()) "$prefix-$bType" else ""} $customCls"$styleAttr>""")
            if (titleTxt.isNotBlank()) append("""<h3 class="book-block-title">${formatInlineText(titleTxt)}</h3>""")
            if (subTxt.isNotBlank()) append("""<div class="book-block-sub">${formatInlineText(subTxt)}</div>""")
            if (mainText.isNotBlank()) {
                val bodyCls = if (isHeading) "book-block-title" else "book-block-body"
                append("""<div class="$bodyCls">${formatInlineText(mainText)}</div>""")
            }
            if (solutionTxt.isNotBlank()) {
                append("""<div style="margin-top:8px;"><b>Solution:</b> ${formatInlineText(solutionTxt)}</div>""")
            }
            append(aiBtn)
            append("</div>")
        }
    }

    fun buildDocumentHtml(
        pages: List<BookPage>,
        bookTitle: String,
        courseCode: String?,
        explicitPrefix: String?,
        pageOffset: Int,
        customCss: String?,
        aiExploreEnabled: Boolean,
        questionsByPageKey: Map<String, List<MappedQuestion>>,
        theme: String,
        initialPage: Int
    ): String {
        val prefix = resolveBookPrefix(courseCode, bookTitle, explicitPrefix)
        val engineClass = if (prefix.isNotBlank()) (if (prefix == "emte") "engine-emte engine-emerging" else "engine-$prefix") else ""
        val normalizedCustomCss = normalizeBookCss(customCss)

        val pagesHtml = StringBuilder()
        for (page in pages) {
            val pNum = page.pageNumber
            val blocks = parseBlockArray(page.contentJson?.toString())
            val hasFooter = (0 until blocks.length()).any { i ->
                val obj = blocks.optJSONObject(i)
                obj?.optString("type", "")?.contains("footer") == true || obj?.has("val") == true
            }
            val displayPage = if (pageOffset > 0 && pNum - pageOffset > 0) pNum - pageOffset else pNum

            pagesHtml.append("""<div class="page-wrapper" id="page-wrap-$pNum" data-page-number="$pNum">""")
            pagesHtml.append("""<div class="page-canvas $engineClass">""")
            if (!page.manualFlag.isNullOrBlank()) {
                pagesHtml.append("""<div class="manual-flag">${escAttr(page.manualFlag)}</div>""")
            }
            for (bIdx in 0 until blocks.length()) {
                val blockObj = blocks.optJSONObject(bIdx) ?: continue
                pagesHtml.append(renderBlockHtml(blockObj, prefix, bookTitle, pNum, bIdx, aiExploreEnabled))
            }
            if (!hasFooter && !page.isCover) {
                pagesHtml.append("""<div class="book-footer univ-footer"><span></span><span class="footer-page">$displayPage</span></div>""")
            }
            pagesHtml.append("</div>")

            val qs = questionsByPageKey[page.pageKey].orEmpty()
            if (qs.isNotEmpty()) {
                pagesHtml.append(
                    """<div class="page-q-banner" onclick="LinkUpBridge.openPageQuestions('$pNum')">
                        <span>🏛️ ${qs.size} University Exam Question${if (qs.size > 1) "s" else ""} on Page $pNum</span>
                        <span class="pq-cta">Practice →</span>
                    </div>"""
                )
            }
            pagesHtml.append("</div>")
        }

        return """
<!DOCTYPE html>
<html class="reader-root theme-$theme">
<head>
<meta charset="utf-8" />
<meta name="viewport" content="width=794, initial-scale=0.48, minimum-scale=0.35, maximum-scale=3.0, user-scalable=yes" />
<style>
:root, html.theme-light {
  --bg-color: #e2e4e8;
  --page-bg: #ffffff;
  --text-color: #111111;
  --accent: #0d9488;
  --border: #cccccc;
  --book-border: #222222;
}
html.theme-dark {
  --bg-color: #0c0c0c;
  --page-bg: #141416;
  --text-color: #f3f4f6;
  --accent: #42d7b8;
  --border: rgba(255,255,255,0.14);
  --book-border: rgba(255,255,255,0.28);
}
* { box-sizing: border-box; -webkit-tap-highlight-color: transparent; }
html, body {
  margin: 0; padding: 0;
  background: var(--bg-color);
  color: var(--text-color);
  font-family: 'Times New Roman', Times, 'Noto Sans Ethiopic', serif;
  transition: background-color 0.25s ease, color 0.25s ease;
}
#book-layer {
  width: 794px;
  margin: 0 auto;
  padding: 28px 0 110px 0;
  display: flex;
  flex-direction: column;
  gap: 28px;
}
.page-wrapper {
  width: 794px;
  display: flex;
  flex-direction: column;
  gap: 12px;
  content-visibility: auto;
  contain-intrinsic-size: 794px 1123px;
}
.page-canvas {
  width: 794px;
  min-height: 1123px;
  padding: 58px 66px 40px 66px;
  background: var(--page-bg) !important;
  color: var(--text-color) !important;
  box-shadow: 0 10px 35px rgba(0,0,0,0.35);
  border: 1px solid var(--border);
  display: flex;
  flex-direction: column;
  position: relative;
}
.page-canvas *::selection { background: rgba(66, 215, 184, 0.35); }
.manual-flag {
  position: absolute; top: 0; right: 0;
  background: #ff4757; color: #fff; padding: 5px 12px;
  font-size: 12px; font-weight: bold; font-family: sans-serif;
}
.book-block { width: 100%; margin-bottom: 14px; line-height: 1.56; text-align: justify; font-size: 16px; }
.book-block.type-paragraph .book-block-body { text-indent: 1.5em; }
.book-block-title { font-size: 1.15rem; font-weight: 700; margin: 16px 0 8px 0; font-family: sans-serif; color: var(--text-color); }
.book-block-label { font-weight: 700; color: var(--accent); margin-bottom: 4px; text-transform: uppercase; letter-spacing: 1px; font-family: sans-serif; }
.type-unit-header, .type-chapter-header, .book-cover-container { text-align: center; margin: 24px 0; padding-bottom: 14px; border-bottom: 1.5px solid var(--border); }
.book-cover-container .book-block-title { font-size: 2rem; margin: 16px 0; }
.book-box-container { border: 1px solid var(--border); background: rgba(128,128,128,0.06); border-radius: 12px; padding: 14px 18px; margin: 16px 0; }
.book-box-title { font-weight: 700; color: var(--accent); margin-bottom: 6px; font-family: sans-serif; }
.book-list-container { display: flex; flex-direction: column; gap: 7px; margin: 12px 0; padding-left: 8px; }
.book-list-item { display: flex; gap: 10px; align-items: flex-start; line-height: 1.5; font-size: 15.5px; }
.book-bullet-char { color: var(--accent); font-weight: 700; flex-shrink: 0; }
.book-graphic-container { width: 100%; text-align: center; margin: 14px 0; }
.book-graphic-img { max-width: 100%; height: auto; border-radius: 4px; }
.book-graphic-caption { font-size: 13px; font-style: italic; opacity: 0.8; margin-top: 6px; }
.book-table-wrapper { width: 100%; margin: 14px 0; overflow-x: auto; }
.book-table { width: 100%; border-collapse: collapse; font-size: 14px; }
.book-table th, .book-table td { border: 1px solid var(--border); padding: 8px 10px; text-align: left; }
.book-table th { background: rgba(128,128,128,0.1); font-weight: 700; }
.book-argument-block { margin: 16px auto; min-width: 240px; width: fit-content; }
.book-argument-line { border: none; border-top: 1.5px solid var(--text-color); margin: 6px 0; }
.book-argument-conclusion { font-weight: 600; }
.book-footer { margin-top: auto; padding-top: 18px; display: flex; justify-content: space-between; font-size: 14px; opacity: 0.7; }
.math-fraction { display: inline-flex; flex-direction: column; align-items: center; vertical-align: middle; font-size: 0.85em; margin: 0 2px; }
.math-fraction .numerator { border-bottom: 1px solid currentColor; padding: 0 3px; }
.math-fraction .denominator { padding: 0 3px; }
.ai-btn-inline {
  display: inline-block; margin-left: 8px; padding: 2px 8px; border-radius: 12px;
  background: rgba(66,215,184,0.12); border: 1px solid rgba(66,215,184,0.4);
  color: var(--accent); font-size: 12px; font-weight: 600; font-family: sans-serif;
}
.page-q-banner {
  width: 794px; padding: 14px 20px; border-radius: 14px;
  background: rgba(66, 215, 184, 0.12); border: 1px solid var(--accent);
  color: var(--text-color); font-family: sans-serif; font-size: 15px; font-weight: 600;
  display: flex; justify-content: space-between; align-items: center; cursor: pointer;
}
.page-q-banner .pq-cta { color: var(--accent); font-weight: 700; }
$normalizedCustomCss
</style>
</head>
<body>
<div id="book-layer">$pagesHtml</div>
<script>
  window.jumpToPage = function(p) {
    var el = document.getElementById('page-wrap-' + p);
    if (el) el.scrollIntoView({ behavior: 'auto', block: 'start' });
  };
  (function() {
    var lastPage = -1;
    var observer = new IntersectionObserver(function(entries) {
      entries.forEach(function(e) {
        if (e.isIntersecting) {
          var p = parseInt(e.target.getAttribute('data-page-number'), 10);
          if (p && p !== lastPage) {
            lastPage = p;
            if (window.LinkUpBridge) LinkUpBridge.onPageChanged(p);
          }
        }
      });
    }, { rootMargin: '-15% 0px -55% 0px', threshold: 0.05 });
    document.querySelectorAll('.page-wrapper').forEach(function(el) { observer.observe(el); });

    var selTimer = null;
    document.addEventListener('selectionchange', function() {
      clearTimeout(selTimer);
      selTimer = setTimeout(function() {
        var txt = (window.getSelection() || '').toString().trim();
        if (window.LinkUpBridge) LinkUpBridge.onTextSelected(txt);
      }, 180);
    });

    var initP = $initialPage;
    if (initP > 1) {
      setTimeout(function() { window.jumpToPage(initP); }, 120);
    }
  })();
</script>
</body>
</html>
""".trimIndent()
    }
}
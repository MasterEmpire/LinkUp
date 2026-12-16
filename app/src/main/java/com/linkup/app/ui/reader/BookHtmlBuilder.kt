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

    fun resolveAssetUrl(url: String?, bookTitle: String): String {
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
            .replace(Regex("""\^\{([^{}]+)\}_\{([^{}]+)\}([A-Za-z0-9()]+)"""), """<span class="chem-isotope"><span class="iso-sub">$2</span><span class="iso-super">$1</span></span>$3""")
            .replace(Regex("""\[vec:\s*([^\]]+)\s*]"""), """<span class="math-vec"><span class="vec-arrow">→</span><span class="vec-base">$1</span></span>""")
            .replace(Regex("""\\vec\{([^{}]+)\}"""), """<span class="math-vec"><span class="vec-arrow">→</span><span class="vec-base">$1</span></span>""")
            .replace(Regex("""\[hat:\s*([^\]]+)\s*]"""), """<span class="math-hat"><span class="hat-accent">^</span><span class="hat-base">$1</span></span>""")
            .replace(Regex("""\\hat\{([^{}]+)\}"""), """<span class="math-hat"><span class="hat-accent">^</span><span class="hat-base">$1</span></span>""")
            .replace(Regex("""\[sqrt:\s*([^\]]+)\s*]"""), """<span class="math-sqrt"><span class="sqrt-radical">√</span><span class="sqrt-stem">$1</span></span>""")
            .replace(Regex("""\\sqrt\{([^{}]+)\}"""), """<span class="math-sqrt"><span class="sqrt-radical">√</span><span class="sqrt-stem">$1</span></span>""")
            .replace(Regex("""\[frac:\s*([^|\]]+)\s*\|\s*([^\]]+)\s*]"""), """<span class="math-fraction"><span class="numerator">$1</span><span class="denominator">$2</span></span>""")
            .replace(Regex("""\[cancel:\s*([^\]]+)\s*]"""), """<span class="chem-cancel">$1</span>""")
            .replace(Regex("""\[arrow:\s*([^\]]+)\s*]"""), """<span class="chem-arrow-wrap"><span class="chem-arrow-cond">$1</span><span class="chem-arrow-symbol">⟶</span></span>""")
            .replace("[arrow]", """<span class="chem-arrow-symbol">⟶</span>""")
            .replace(Regex("""\[rev-arrow:\s*([^\]]+)\s*]"""), """<span class="chem-arrow-wrap"><span class="chem-arrow-cond">$1</span><span class="chem-arrow-symbol">⇌</span></span>""")
            .replace("[rev-arrow]", """<span class="chem-arrow-symbol">⇌</span>""")
            .replace(Regex("""\[eval:\s*([^|\]]+)\s*\|\s*([^|\]]+)\s*\|\s*([^\]]+)\s*]"""), """<span class="math-eval-bracket"><span class="eval-body">$1</span><span class="eval-limits"><span class="eval-upper">$3</span><span class="eval-lower">$2</span></span></span>""")
            .replace(Regex("""\[eval-bracket:\s*([^|\]]+)\s*\|\s*([^|\]]+)\s*\|\s*([^\]]+)\s*]"""), """<span class="math-eval-bracket"><span class="eval-body">$1</span><span class="eval-limits"><span class="eval-upper">$2</span><span class="eval-lower">$3</span></span></span>""")
            .replace(Regex("""\[eval-bar:\s*([^|\]]+)\s*\|\s*([^|\]]+)\s*\|\s*([^\]]+)\s*]"""), """<span class="math-eval-bar"><span class="eval-body">$1</span><span class="eval-limits"><span class="eval-upper">$2</span><span class="eval-lower">$3</span></span></span>""")
            .replace(Regex("""\[cases:\s*([^\]]+)\s*]""")) { m ->
                val rows = m.groupValues[1].split("|").joinToString("") { "<span>${it.trim()}</span>" }
                """<span class="math-piecewise-cases"><span class="case-brace">{</span><span class="case-rows">$rows</span></span>"""
            }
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

    fun escAttr(s: String): String =
        s.replace("&", "&amp;").replace("\"", "&quot;").replace("<", "&lt;").replace(">", "&gt;")

    private fun fmt(s: String?): String = formatInlineText(s)

    private fun buildStyleAttr(b: JSONObject): String {
        val st = b.optJSONObject("style") ?: return ""
        val parts = mutableListOf<String>()
        val color = st.optString("color", "").lowercase().trim()
        val darkSet = setOf("#000", "#000000", "black", "#1a1a1a", "#111", "#111111", "#222", "#222222", "#333", "#333333", "rgb(0,0,0)", "rgb(0, 0, 0)")
        if (color.isNotBlank() && color !in darkSet) {
            parts.add("color:${st.optString("color")}")
        }
        val align = st.optString("align", "")
        if (align.isNotBlank()) {
            parts.add("text-align:$align")
            if (align == "center") { parts.add("margin-left:auto"); parts.add("margin-right:auto") }
            else if (align == "right") { parts.add("margin-left:auto"); parts.add("margin-right:0") }
        }
        if (st.optBoolean("bold", false)) parts.add("font-weight:bold")
        if (st.optBoolean("italic", false)) parts.add("font-style:italic")
        if (st.optBoolean("underline", false)) parts.add("text-decoration:underline")
        st.optString("transform", "").takeIf { it.isNotBlank() }?.let { parts.add("text-transform:$it") }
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
        val effBookTitle = bookTitle.ifBlank { if (prefix == "anthro") "Anthropology" else "" }
        val aiBtn = if (aiExploreEnabled && b.optBoolean("ai_ready", false)) {
            """<button class="ai-btn-inline" onclick="LinkUpBridge.onAiExplore($pageNumber, $blockIndex)">✨ AI Explore</button>"""
        } else ""

        val subjectSpecific = SubjectBlockRenderer.renderSubjectSpecificBlock(
            b = b,
            bType = bType,
            prefix = prefix,
            styleAttr = styleAttr,
            customCls = customCls,
            bookTitle = effBookTitle,
            aiBtn = aiBtn,
            renderChildBlock = { child -> renderBlockHtml(child, prefix, bookTitle, pageNumber, blockIndex, aiExploreEnabled) }
        )
        if (subjectSpecific != null) return subjectSpecific

        // Universal Fallbacks (Registry.jsx Sections 0 - 8)
        val isUnitOrChapter = (bType.contains("unit") && !bType.contains("outcomes") && !bType.contains("summary")) ||
            (bType.contains("chapter") && !bType.contains("outcomes") && !bType.contains("summary")) ||
            bType == "title-page" ||
            (b.optString("number", "").isNotBlank() && (b.has("title") || bType == "header" || bType.contains("head")))

        if (isUnitOrChapter) {
            val rawNum = b.optString("number", b.optString("label", "")).trim()
            val isSub = Regex("""^\d+(\.\d+)+$""").matches(rawNum)
            var formattedLabel = rawNum
            if (!isSub && rawNum.isNotBlank() && !Regex("""^(unit|chapter|part|module)\b""", RegexOption.IGNORE_CASE).containsMatchIn(rawNum)) {
                val usesUnit = prefix in setOf("anthro", "history", "snie", "mced") || bType.contains("unit")
                formattedLabel = "${if (usesUnit) "Unit" else "Chapter"} $rawNum"
            }
            val titleTxt = b.optString("title", if (isSub) "" else b.optString("body", "")).ifBlank { b.optString("main", "") }
            val isChap = bType.contains("chapter")
            return buildString {
                append("""<div class="book-block type-unit-header type-chapter-header chapter-header ${if (prefix.isNotBlank()) (if (isChap) "$prefix-chapter-header" else "$prefix-unit-header") else ""} $customCls"$styleAttr>""")
                if (formattedLabel.isNotBlank()) append("""<div class="book-block-label chapter-number ${if (prefix.isNotBlank()) "$prefix-unit-label $prefix-chapter-num" else ""}">${fmt(formattedLabel)}</div>""")
                if (titleTxt.isNotBlank()) append("""<h1 class="book-block-title chapter-title ${if (prefix.isNotBlank()) "$prefix-unit-title $prefix-chapter-title" else ""}">${fmt(titleTxt)}</h1>""")
                b.optString("hours", "").takeIf { it.isNotBlank() }?.let {
                    append("""<div class="book-block-hours ${if (prefix.isNotBlank()) "$prefix-unit-hours" else ""}">${fmt(it)}</div>""")
                }
                b.optString("sub", "").takeIf { it.isNotBlank() }?.let {
                    val lvl = b.optString("level", "").takeIf { l -> l.isNotBlank() }?.let { l -> "level-$l" }.orEmpty()
                    append("""<div class="book-block-sub ${if (prefix.isNotBlank()) "$prefix-unit-sub $prefix-sub-header" else ""} $lvl">${fmt(it)}</div>""")
                }
                append("$aiBtn</div>")
            }
        }

        if (bType == "cover" || bType.contains("-cover")) {
            val titleTxt = b.optString("title", "")
            val subTxt = b.optString("subtitle", "")
            val codeTxt = b.optString("code", "")
            val instTxt = b.optString("institution", "")
            return buildString {
                append("""<div class="book-cover-container ${if (prefix.isNotBlank()) "$prefix-cover-container" else ""} $customCls"$styleAttr>""")
                b.optString("topTitle", "").takeIf { it.isNotBlank() }?.let { append("""<div class="$prefix-cover-top">${fmt(it)}</div>""") }
                if (titleTxt.isNotBlank()) append("""<h1 class="$prefix-cover-title">${fmt(titleTxt)}</h1>""")
                if (subTxt.isNotBlank()) append("""<h2 class="$prefix-cover-subtitle">${fmt(subTxt)}</h2>""")
                if (codeTxt.isNotBlank()) append("""<div class="$prefix-cover-code">${fmt(codeTxt)}</div>""")
                if (instTxt.isNotBlank()) append("""<div class="$prefix-cover-institution">${fmt(instTxt)}</div>""")
                val authorsArr = b.optJSONArray("authors")
                if (authorsArr != null) {
                    append("""<div class="$prefix-cover-authors $prefix-cover-authors-box"><ul class="$prefix-cover-authors-list">""")
                    for (i in 0 until authorsArr.length()) append("<li>${fmt(authorsArr.optString(i, ""))}</li>")
                    append("</ul></div>")
                } else {
                    val authStr = b.optString("authors", "")
                    if (authStr.isNotBlank()) {
                        append("""<div class="$prefix-cover-authors">${fmt(authStr)}</div>""")
                    }
                }
                b.optString("location", "").takeIf { it.isNotBlank() }?.let { append("""<div class="$prefix-cover-location">${fmt(it)}</div>""") }
                b.optString("date", "").takeIf { it.isNotBlank() }?.let { append("""<div class="$prefix-cover-date">${fmt(it)}</div>""") }
                append("$aiBtn</div>")
            }
        }

        if (bType == "spacer") {
            val h = b.optString("height", "20px")
            return """<div class="book-block type-spacer $customCls" style="height:$h;"></div>"""
        }
        if (bType == "divider" || bType == "hr" || bType.contains("line")) {
            return """<hr class="book-divider type-$bType $customCls" />"""
        }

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
                """<img class="book-graphic-img" loading="lazy" src="${escAttr(resolveAssetUrl(imgUrl, effBookTitle))}" alt="${escAttr(caption)}" />"""
            } else ""
            val capHtml = if (caption.isNotBlank()) """<div class="book-graphic-caption univ-graphic-caption ${if (prefix.isNotBlank()) "$prefix-figure-caption" else ""}">${formatInlineText(caption)}</div>""" else ""
            val srcLine = b.optString("source", "").takeIf { it.isNotBlank() }?.let { """<div class="book-graphic-source ${if (prefix.isNotBlank()) "$prefix-source-line" else ""}">${formatInlineText(it)}</div>""" } ?: ""
            return """<div class="book-graphic-container univ-graphic-container type-$bType ${if (prefix.isNotBlank()) "$prefix-figure $prefix-$bType" else ""} $customCls"$styleAttr>$mediaHtml$capHtml$srcLine$aiBtn</div>"""
        }

        b.optJSONArray("rows")?.let { rows ->
            val sb = StringBuilder()
            sb.append("""<div class="book-table-wrapper type-$bType $customCls"$styleAttr>""")
            b.optString("title", "").takeIf { it.isNotBlank() }?.let {
                sb.append("""<div class="book-table-title ${if (prefix.isNotBlank()) "$prefix-table-caption" else ""}">${formatInlineText(it)}</div>""")
            }
            sb.append("""<table class="book-table univ-table ${if (prefix.isNotBlank()) "$prefix-table $prefix-$bType" else ""} $customCls"><tbody>""")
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

        b.optJSONArray("items")?.let { items ->
            val bulletMap = mapOf("arrow" to "➢", "diamond" to "❖", "check" to "✓", "dot" to "•", "star" to "★", "square" to "▪", "dash" to "–")
            val bChar = bulletMap[b.optString("bullet", "dot")] ?: "•"
            val isOrdered = bType.contains("numbered") || bType.contains("ordered")
            val isBox = bType.contains("box") || bType.contains("outcomes") || bType.contains("objective") || bType.contains("review") || bType.contains("callout") || bType.contains("prompt") || bType.contains("summary") || bType.contains("reflection") || bType.contains("activity")
            val boxCls = if (isBox) "book-box-container ${if (prefix.isNotBlank()) "$prefix-$bType" else ""}" else ""
            val bodyStr = b.optString("body", "")
            return buildString {
                append("""<div class="book-list-container univ-list-block type-$bType $boxCls $customCls"$styleAttr>""")
                b.optString("title", b.optString("label", "")).takeIf { it.isNotBlank() }?.let {
                    append("""<div class="${if (isBox) "book-box-title" else "book-list-title"}">${formatInlineText(it)}</div>""")
                }
                if (bodyStr.isNotBlank()) append("""<div style="margin-bottom:6px;">${formatInlineText(bodyStr)}</div>""")
                for (i in 0 until items.length()) {
                    val item = items.opt(i)
                    val itemObj = item as? JSONObject
                    val txt = itemObj?.optString("text", itemObj.optString("question", "")) ?: item?.toString().orEmpty()
                    val marker = if (isOrdered) "${i + 1}." else bChar
                    append("""<div class="book-list-item"><div class="book-bullet-char">$marker</div><div class="book-list-text">${formatInlineText(txt)}""")
                    itemObj?.optJSONArray("subquestions")?.let { sqs ->
                        append("""<ol class="review-subquestions">""")
                        for (sqIdx in 0 until sqs.length()) {
                            val sq = sqs.opt(sqIdx)
                            val sqTxt = if (sq is JSONObject) sq.optString("text", "") else sq?.toString().orEmpty()
                            append("<li>${formatInlineText(sqTxt)}</li>")
                        }
                        append("</ol>")
                    }
                    append("</div></div>")
                }
                append("$aiBtn</div>")
            }
        }

        if (bType == "kv-list" || bType.contains("toc") || b.has("entries")) {
            val listItems = b.optJSONArray("entries") ?: b.optJSONArray("items") ?: JSONArray()
            val isToc = bType.contains("toc")
            val containerCls = if (isToc) "book-toc-container ${if (prefix.isNotBlank()) "$prefix-toc-container toc-container" else "toc-container"}" else "book-kv-container"
            return buildString {
                append("""<div class="$containerCls type-$bType $customCls"$styleAttr>""")
                for (i in 0 until listItems.length()) {
                    val row = listItems.optJSONObject(i) ?: continue
                    if (isToc || row.has("page")) {
                        val lvl = row.optInt("level", 0)
                        append("""<div class="book-toc-item toc-entry level-$lvl"><span class="book-toc-text toc-text">${formatInlineText(row.optString("text", row.optString("label", row.optString("title", ""))))}</span><span class="book-toc-dots toc-dots"></span><span class="book-toc-page toc-page">${escAttr(row.optString("page", ""))}</span></div>""")
                    } else {
                        append("""<div class="book-kv-row"><div class="book-kv-label">${formatInlineText(row.optString("label", ""))}</div><div class="book-kv-separator">:</div><div class="book-kv-value">${formatInlineText(row.optString("value", ""))}</div></div>""")
                    }
                }
                append("$aiBtn</div>")
            }
        }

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

        if (bType.contains("footer") || b.has("val")) {
            val pageVal = b.optString("val", b.optString("page", pageNumber.toString()))
            return """<div class="book-footer univ-footer type-$bType ${if (prefix.isNotBlank()) "$prefix-footer" else ""} $customCls"><span>${formatInlineText(b.optString("authors", b.optString("title", "")))}</span><span class="footer-page">${formatInlineText(pageVal)}</span></div>"""
        }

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
                val bodyCls = if (isHeading) "book-block-title" else "book-block-body univ-p-block"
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
        baseCss: String,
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
                val bt = blockObj.optString("type", "")
                val wrapCls = when {
                    bt == "spacer" -> "block-target-wrapper is-spacer-wrapper"
                    bt.contains("footer") -> "block-target-wrapper is-footer-wrapper"
                    else -> "block-target-wrapper"
                }
                pagesHtml.append("""<div class="$wrapCls">""")
                pagesHtml.append(renderBlockHtml(blockObj, prefix, bookTitle, pNum, bIdx, aiExploreEnabled))
                pagesHtml.append("</div>")
            }
            if (!hasFooter && !page.isCover) {
                pagesHtml.append("""<div class="block-target-wrapper is-footer-wrapper"><div class="book-footer univ-footer"><span></span><span class="footer-page">$displayPage</span></div></div>""")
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
$baseCss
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
package com.linkup.app.ui.reader

import org.json.JSONArray
import org.json.JSONObject

internal object SubjectBlockRenderer {

    fun renderSubjectSpecificBlock(
        b: JSONObject,
        bType: String,
        prefix: String,
        styleAttr: String,
        customCls: String,
        bookTitle: String,
        aiBtn: String,
        renderChildBlock: (JSONObject) -> String
    ): String? {
        return when (prefix) {
            "logic" -> renderLogic(b, bType, styleAttr, customCls, aiBtn)
            "glaf" -> renderGlaf(b, bType, styleAttr, customCls, bookTitle, aiBtn)
            "psych" -> renderPsych(b, bType, styleAttr, customCls, bookTitle, aiBtn)
            "anthro" -> renderAnthro(b, bType, styleAttr, customCls, bookTitle, aiBtn)
            "entre" -> renderEntre(b, bType, styleAttr, customCls, bookTitle, aiBtn)
            "history" -> renderHistory(b, bType, styleAttr, customCls, aiBtn)
            "emte", "emerging" -> renderEmte(b, bType, styleAttr, customCls, bookTitle, aiBtn)
            "mced" -> renderMced(b, bType, styleAttr, customCls, bookTitle, aiBtn)
            "geog" -> renderGeog(b, bType, styleAttr, customCls, bookTitle, aiBtn)
            "snie" -> renderSnie(b, bType, styleAttr, customCls, bookTitle, aiBtn)
            "econ" -> renderEcon(b, bType, styleAttr, customCls, bookTitle, aiBtn)
            "biol" -> renderBiol(b, bType, styleAttr, customCls, bookTitle, aiBtn)
            "chem" -> renderChem(b, bType, styleAttr, customCls, bookTitle, aiBtn)
            "phys" -> renderPhys(b, bType, styleAttr, customCls, bookTitle, aiBtn, renderChildBlock)
            "math" -> renderMath(b, bType, styleAttr, customCls, bookTitle, aiBtn)
            "flen2" -> renderFlen2(b, bType, styleAttr, customCls, bookTitle, aiBtn)
            "flen" -> renderFlen(b, bType, styleAttr, customCls, bookTitle, aiBtn)
            else -> null
        }
    }

    private fun fmt(s: String?): String = BookHtmlBuilder.formatInlineText(s)
    private fun esc(s: String): String = BookHtmlBuilder.escAttr(s)

    private fun itemText(el: Any?): String = when (el) {
        is JSONObject -> el.optString("text", el.optString("question", el.optString("body", "")))
        else -> el?.toString().orEmpty()
    }

    private fun strList(arr: JSONArray?): List<Any?> {
        if (arr == null) return emptyList()
        return (0 until arr.length()).map { arr.opt(it) }
    }

    private fun renderDynamicImg(
        src: String?,
        svgCode: String?,
        alt: String,
        cls: String,
        bookTitle: String,
        extraStyle: String = "",
        fallbackText: String? = null,
        fallbackHtml: String? = null
    ): String {
        if (!svgCode.isNullOrBlank()) {
            var norm = svgCode
            var rawW = 600.0
            val vbM = Regex("""viewBox\s*=\s*["']?\s*[-0-9.]+\s+[-0-9.]+\s+([0-9.]+)\s+([0-9.]+)""", RegexOption.IGNORE_CASE).find(norm)
            if (vbM != null) {
                rawW = vbM.groupValues[1].toDoubleOrNull() ?: 600.0
            } else {
                val wM = Regex("""\bwidth\s*=\s*["']?([0-9.]+)""", RegexOption.IGNORE_CASE).find(norm)
                val hM = Regex("""\bheight\s*=\s*["']?([0-9.]+)""", RegexOption.IGNORE_CASE).find(norm)
                if (wM != null && hM != null) {
                    rawW = wM.groupValues[1].toDoubleOrNull() ?: 600.0
                    norm = Regex("""<svg\b""", RegexOption.IGNORE_CASE).replaceFirst(norm, """<svg viewBox="0 0 ${wM.groupValues[1]} ${hM.groupValues[1]}" """)
                }
            }
            val maxW = when {
                rawW <= 260 -> 250
                rawW <= 380 -> 420
                rawW <= 480 -> 540
                else -> 645
            }
            val svgOpenMatch = Regex("""<svg\b([^>]*)>""", RegexOption.IGNORE_CASE).find(norm)
            if (svgOpenMatch != null) {
                val cleanedAttrs = svgOpenMatch.groupValues[1]
                    .replace(Regex("""\bwidth\s*=\s*["'][^"']*["']""", RegexOption.IGNORE_CASE), "")
                    .replace(Regex("""\bheight\s*=\s*["'][^"']*["']""", RegexOption.IGNORE_CASE), "")
                norm = norm.replaceRange(svgOpenMatch.range, """<svg width="100%" $cleanedAttrs>""")
            }
            return """<div class="book-graphic-svg-wrap $cls" style="width:100%;max-width:${maxW}px;margin:0 auto;display:flex;justify-content:center;align-items:center;$extraStyle">$norm</div>"""
        }
        if (src.isNullOrBlank()) {
            if (!fallbackHtml.isNullOrBlank()) return fallbackHtml
            if (!fallbackText.isNullOrBlank()) return """<div class="glaf-img-fallback">${esc(fallbackText)}</div>"""
            return ""
        }
        val url = BookHtmlBuilder.resolveAssetUrl(src, bookTitle)
        if (url.isBlank()) return fallbackHtml ?: ""
        val fallbackEsc = if (!fallbackText.isNullOrBlank()) """ onerror="this.outerHTML='<div class=glaf-img-fallback>${esc(fallbackText)}</div>'" """ else ""
        return """<img src="${esc(url)}" alt="${esc(alt)}" class="$cls" loading="lazy" decoding="async" style="width:auto;max-width:100%;height:auto;display:block;margin:0 auto;$extraStyle"$fallbackEsc />"""
    }

    private fun renderSubjectTable(
        b: JSONObject,
        tableClass: String,
        styleAttr: String,
        customCls: String,
        aiBtn: String,
        defaultHeaderStyle: Boolean = true,
        captionClass: String = "",
        sourceClass: String = ""
    ): String {
        val rows = b.optJSONArray("rows") ?: return ""
        val headerStyle = if (b.has("headerStyle")) b.optBoolean("headerStyle", defaultHeaderStyle) else defaultHeaderStyle
        return buildString {
            append("""<div class="$customCls"$styleAttr>""")
            b.optString("title", "").takeIf { it.isNotBlank() }?.let {
                append("""<div class="$captionClass" style="font-weight:bold;margin-bottom:6px;">${fmt(it)}</div>""")
            }
            append("""<table class="$tableClass ${b.optString("tableClass", "")}"><tbody>""")
            for (r in 0 until rows.length()) {
                val row = rows.optJSONArray(r) ?: continue
                append("<tr>")
                for (c in 0 until row.length()) {
                    val cellObj = row.optJSONObject(c)
                    val isHeader = (r == 0 && headerStyle)
                    val tag = if (isHeader) "th" else "td"
                    val content = cellObj?.optString("text", "") ?: row.opt(c)?.toString().orEmpty()
                    val st = buildString {
                        if (isHeader) {
                            b.optString("headerBg", "").takeIf { it.isNotBlank() }?.let { append("background-color:$it;") }
                            b.optString("headerColor", "").takeIf { it.isNotBlank() }?.let { append("color:$it;") }
                        }
                        if (cellObj != null) {
                            cellObj.optString("bg", "").takeIf { it.isNotBlank() }?.let { append("background-color:$it;") }
                            cellObj.optString("color", "").takeIf { it.isNotBlank() }?.let { append("color:$it;") }
                            cellObj.optString("align", "").takeIf { it.isNotBlank() }?.let { append("text-align:$it;") }
                            if (cellObj.optBoolean("bold", false)) append("font-weight:bold;")
                            if (cellObj.optBoolean("italic", false)) append("font-style:italic;")
                        }
                    }
                    val cs = cellObj?.optInt("colSpan", 0)?.takeIf { it > 1 }?.let { """ colspan="$it"""" } ?: ""
                    val rs = cellObj?.optInt("rowSpan", 0)?.takeIf { it > 1 }?.let { """ rowspan="$it"""" } ?: ""
                    val stAttr = if (st.isNotBlank()) """ style="${esc(st)}"""" else ""
                    append("<$tag$cs$rs$stAttr>${fmt(content)}</$tag>")
                }
                append("</tr>")
            }
            append("</tbody></table>")
            b.optString("caption", "").takeIf { it.isNotBlank() && captionClass.isNotBlank() }?.let {
                append("""<div class="$captionClass">${fmt(it)}</div>""")
            }
            b.optString("source", "").takeIf { it.isNotBlank() && sourceClass.isNotBlank() }?.let {
                append("""<div class="$sourceClass">${fmt(it)}</div>""")
            }
            append("$aiBtn</div>")
        }
    }

    private fun renderSubjectToc(
        b: JSONObject,
        prefix: String,
        styleAttr: String,
        customCls: String,
        aiBtn: String
    ): String {
        val entries = b.optJSONArray("entries") ?: b.optJSONArray("items") ?: JSONArray()
        return buildString {
            append("""<div class="$prefix-toc-container $customCls"$styleAttr>""")
            for (i in 0 until entries.length()) {
                val entry = entries.opt(i)
                val obj = entry as? JSONObject
                val text = obj?.optString("text", obj.optString("label", obj.optString("title", ""))) ?: entry?.toString().orEmpty()
                val lvl = obj?.optInt("level", 0) ?: 0
                val pg = obj?.optString("page", "").orEmpty()
                append("""<div class="$prefix-toc-item $prefix-toc-level-$lvl">""")
                append("""<span class="$prefix-toc-text">${fmt(text)}</span>""")
                append("""<span class="$prefix-toc-dots"></span>""")
                append("""<span class="$prefix-toc-page">${esc(pg)}</span>""")
                append("</div>")
            }
            append("$aiBtn</div>")
        }
    }

    private fun renderSubjectBullets(
        b: JSONObject,
        prefix: String,
        bChar: String,
        styleAttr: String,
        customCls: String,
        aiBtn: String,
        noBullet: Boolean = false
    ): String {
        val items = b.optJSONArray("items") ?: JSONArray()
        return buildString {
            append("""<div class="$customCls"$styleAttr>""")
            for (i in 0 until items.length()) {
                val txt = itemText(items.opt(i))
                append("""<div class="$prefix-bullet-item ${if (noBullet) "no-bullet" else ""}">""")
                if (!noBullet) append("""<div class="$prefix-bullet-char">$bChar</div>""")
                append("""<div>${fmt(txt)}</div></div>""")
            }
            append("$aiBtn</div>")
        }
    }

    private fun renderNumberedList(b: JSONObject, styleAttr: String, customCls: String, aiBtn: String): String {
        val items = b.optJSONArray("items") ?: b.optJSONArray("points") ?: JSONArray()
        return buildString {
            append("""<div class="univ-list-block $customCls"$styleAttr><ol style="padding-left:25px;margin:10px 0;">""")
            for (i in 0 until items.length()) {
                append("""<li style="margin-bottom:6px;text-align:justify;font-size:15px;line-height:1.55;">${fmt(itemText(items.opt(i)))}</li>""")
            }
            append("</ol>$aiBtn</div>")
        }
    }

    private fun renderSubjectFigure(
        b: JSONObject,
        containerCls: String,
        capCls: String,
        styleAttr: String,
        customCls: String,
        bookTitle: String,
        aiBtn: String,
        sourceCls: String = "",
        darkCapCls: String? = null
    ): String {
        val imgUrl = b.optString("url", "").ifBlank { b.optString("src", "") }.ifBlank { b.optString("imageUrl", "") }.ifBlank { b.optString("img", "") }
        val svgCode = b.optString("svgCode", "")
        val caption = b.optString("caption", b.optString("title", ""))
        val finalCapCls = if (darkCapCls != null && b.optBoolean("darkCaption", false)) darkCapCls else capCls
        return buildString {
            append("""<div class="$containerCls $customCls"$styleAttr>""")
            append(renderDynamicImg(imgUrl, svgCode, caption, "", bookTitle))
            if (caption.isNotBlank()) append("""<div class="$finalCapCls">${fmt(caption)}</div>""")
            b.optString("source", "").takeIf { it.isNotBlank() && sourceCls.isNotBlank() }?.let {
                append("""<div class="$sourceCls">${fmt(it)}</div>""")
            }
            append("$aiBtn</div>")
        }
    }

    // -------------------------------------------------------------------------
    // 1. LOGIC (LOCT 1011 / PHIL 1011)
    // -------------------------------------------------------------------------
    private fun renderLogic(b: JSONObject, bType: String, styleAttr: String, customCls: String, aiBtn: String): String? {
        if (bType == "logic-header") return """<div class="logic-running-header logic-header $customCls"$styleAttr></div>"""
        if (bType == "header" || bType == "logic-section-header") {
            val txt = b.optString("body", b.optString("text", b.optString("title", "")))
            return """<div class="book-block type-header univ-h-block logic-sub-header level-1 $customCls"$styleAttr><div class="book-block-body univ-h-block" style="font-weight:bold;">${fmt(txt)}</div>$aiBtn</div>"""
        }
        if (bType == "sub-header" || bType == "logic-sub-header") {
            val lvl = if (b.has("level")) b.optInt("level", 1) else 1
            val txt = b.optString("body", b.optString("title", b.optString("text", "")))
            return """<div class="logic-sub-header level-$lvl $customCls"$styleAttr>${fmt(txt)}$aiBtn</div>"""
        }
        if (bType == "logic-examples-pair" || bType == "examples-pair") {
            val cols = b.optJSONArray("columns") ?: b.optJSONArray("examples") ?: JSONArray()
            return buildString {
                append("""<div class="logic-examples-pair $customCls"$styleAttr>""")
                for (i in 0 until cols.length()) {
                    val col = cols.optJSONObject(i) ?: continue
                    append("""<div class="logic-examples-col">""")
                    col.optString("label", "").takeIf { it.isNotBlank() }?.let { append("""<span class="logic-example-label">${fmt(it)}</span>""") }
                    col.optJSONArray("premises")?.let { pre ->
                        append("""<div class="book-argument-block logic-argument-block">""")
                        for (p in 0 until pre.length()) append("""<div class="book-argument-premise logic-argument-premise">${fmt(pre.optString(p, ""))}</div>""")
                        append("""<hr class="book-argument-line logic-argument-line" />""")
                        col.optString("conclusion", "").takeIf { it.isNotBlank() }?.let { append("""<div class="book-argument-conclusion logic-argument-conclusion">${fmt(it)}</div>""") }
                        append("</div>")
                    }
                    col.optJSONArray("lines")?.let { ls ->
                        append("""<div class="logic-example-body">""")
                        for (l in 0 until ls.length()) append("<div>${fmt(ls.optString(l, ""))}</div>")
                        append("</div>")
                    }
                    col.optString("body", "").takeIf { it.isNotBlank() }?.let { append("""<div class="logic-example-body">${fmt(it)}</div>""") }
                    append("</div>")
                }
                append("$aiBtn</div>")
            }
        }
        if (bType == "logic-footer") {
            val rawVal = b.optString("val", b.optString("page", ""))
            val num = Regex("""\d+""").find(rawVal)?.value?.toIntOrNull()
            val pageLabel = b.optString("pageLabel", "").ifBlank {
                if (num != null) (if (num <= 65) "Page $num" else "$num") else rawVal
            }
            val authors = b.optString("authors", "")
            return """<div class="book-footer univ-footer type-logic-footer logic-footer $customCls"$styleAttr>${if (authors.isNotBlank()) """<span class="footer-authors logic-footer-authors">${fmt(authors)}</span>""" else ""}<span class="footer-page logic-footer-page">${fmt(pageLabel)}</span></div>"""
        }
        if (bType == "title-page" || bType == "logic-title-page") {
            return buildString {
                append("""<div class="logic-title-container $customCls"$styleAttr>""")
                b.optString("main", "").takeIf { it.isNotBlank() }?.let { append("""<div class="logic-title-main">${fmt(it)}</div>""") }
                b.optString("sub", "").takeIf { it.isNotBlank() }?.let { append("""<div class="logic-title-sub">${fmt(it)}</div>""") }
                val contribArr = b.optJSONArray("contributors")
                if (contribArr != null) {
                    append("""<div class="logic-contributors">""")
                    for (i in 0 until contribArr.length()) append("<div>${fmt(contribArr.optString(i, ""))}</div>")
                    append("</div>")
                } else b.optString("contributors", "").takeIf { it.isNotBlank() }?.let {
                    append("""<div class="logic-contributors">${fmt(it)}</div>""")
                }
                val dt = b.optString("date", "")
                val loc = b.optString("location", "")
                if (dt.isNotBlank() || loc.isNotBlank()) {
                    append("""<div class="logic-title-date-block">""")
                    if (dt.isNotBlank()) append("<div>${fmt(dt)}</div>")
                    if (loc.isNotBlank()) append("<div>${fmt(loc)}</div>")
                    append("</div>")
                }
                append("$aiBtn</div>")
            }
        }
        if (bType == "logic-activity") {
            val lbl = b.optString("label", b.optString("title", ""))
            val body = b.optString("body", "")
            return """<div class="logic-activity-box $customCls"$styleAttr>${if (lbl.isNotBlank()) """<span class="logic-activity-label">${fmt(lbl)}</span>""" else ""}${if (body.isNotBlank()) "<span>${fmt(body)}</span>" else ""}$aiBtn</div>"""
        }
        if (bType == "logic-note") {
            val lbl = b.optString("label", "Note:")
            val lines = b.optJSONArray("lines")
            return buildString {
                append("""<div class="logic-note-box $customCls"$styleAttr><span class="logic-note-label">${fmt(lbl)}</span><div class="logic-note-body">""")
                if (lines != null) {
                    for (i in 0 until lines.length()) append("<div>${fmt(lines.optString(i, ""))}</div>")
                } else append(fmt(b.optString("body", b.optString("text", ""))))
                append("</div>$aiBtn</div>")
            }
        }
        if (bType == "logic-formula") {
            val rawBody = b.optString("body", b.optString("text", ""))
            return if (Regex("""-{4,}""").containsMatchIn(rawBody)) {
                val parts = rawBody.split(Regex("""-{4,}"""), limit = 2)
                val preLines = parts[0].trim().split(Regex("""\n|(?<=\.)\s+""")).map { it.trim() }.filter { it.isNotBlank() }
                val conLines = parts.getOrElse(1) { "" }.trim().split(Regex("""\n|(?<=\.)\s+""")).map { it.trim() }.filter { it.isNotBlank() }
                buildString {
                    append("""<div class="logic-formula-box $customCls"$styleAttr><div style="text-align:left;display:inline-block;">""")
                    preLines.forEach { append("<div>${fmt(it)}</div>") }
                    append("""<hr class="logic-argument-line" />""")
                    conLines.forEach { append("<div>${fmt(it)}</div>") }
                    append("</div>$aiBtn</div>")
                }
            } else """<div class="logic-formula-box $customCls"$styleAttr>${fmt(rawBody)}$aiBtn</div>"""
        }
        if (bType == "logic-quote") {
            val cit = b.optString("author", b.optString("citation", ""))
            return """<div class="logic-quote-block $customCls"$styleAttr>${fmt(b.optString("body", b.optString("text", "")))}${if (cit.isNotBlank()) """<div style="text-align:right;font-style:normal;margin-top:4px;">${fmt(cit)}</div>""" else ""}$aiBtn</div>"""
        }
        if (bType == "logic-example") {
            val lbl = b.optString("label", b.optString("title", "Example:"))
            val lines = b.optJSONArray("lines")
            return buildString {
                append("""<div class="book-block type-logic-example $customCls"$styleAttr><div><span class="logic-example-label">${fmt(lbl)}</span></div>""")
                if (lines != null) {
                    append("""<div class="logic-example-body">""")
                    for (i in 0 until lines.length()) append("<div>${fmt(lines.optString(i, ""))}</div>")
                    append("</div>")
                } else b.optString("body", "").takeIf { it.isNotBlank() }?.let {
                    append("""<div class="logic-example-body">${fmt(it)}</div>""")
                }
                append("$aiBtn</div>")
            }
        }
        if (bType == "logic-self-check") {
            val lineCount = b.optInt("lines", 2)
            val num = b.optString("number", "")
            val q = b.optString("question", b.optString("body", ""))
            return buildString {
                append("""<div class="book-block type-logic-self-check $customCls"$styleAttr><div class="logic-exercise-question">${if (num.isNotBlank()) "<b>${fmt(num)}. </b>" else ""}${fmt(q)}</div>""")
                repeat(lineCount) { append("""<div class="logic-exercise-line"></div>""") }
                append("$aiBtn</div>")
            }
        }
        if (bType == "logic-reference" || bType == "reference") {
            return """<div class="logic-reference-item $customCls"$styleAttr>${fmt(b.optString("body", b.optString("text", "")))}$aiBtn</div>"""
        }
        if (bType == "logic-footnote" || bType == "footnote") {
            val num = b.optString("number", "")
            return """<div class="logic-footnote $customCls"$styleAttr>${if (num.isNotBlank()) "<sup>${fmt(num)} </sup>" else ""}${fmt(b.optString("body", b.optString("text", "")))}</div>"""
        }
        if (bType == "bullet-list") {
            val items = b.optJSONArray("items")
            if (items != null && items.length() >= 10 && strList(items).all { itemText(it).trim().length <= 24 }) {
                return buildString {
                    append("""<div class="logic-indicators-grid $customCls"$styleAttr>""")
                    for (i in 0 until items.length()) append("<div>${fmt(itemText(items.opt(i)))}</div>")
                    append("$aiBtn</div>")
                }
            }
        }
        return null
    }

    // -------------------------------------------------------------------------
    // 2. GLOBAL AFFAIRS (GLAF)
    // -------------------------------------------------------------------------
    private fun renderGlaf(b: JSONObject, bType: String, styleAttr: String, customCls: String, bookTitle: String, aiBtn: String): String? {
        val bulletMap = mapOf("hand" to "☞", "arrow" to "➢", "arrow-alt" to "➢", "check" to "✓", "check-alt" to "✓", "diamond" to "❖", "diamond-alt" to "❖", "dot" to "•", "dot-alt" to "•", "star" to "✦")
        if (bType == "glaf-header" || bType == "glaf-running-header") {
            return """<div class="glaf-running-header $customCls"$styleAttr>${fmt(b.optString("title", b.optString("body", "Global Affairs Module")))}</div>"""
        }
        if (bType == "glaf-cover" || bType == "cover") {
            val authorsArr = b.optJSONArray("authors")
            val authorsHtml = if (authorsArr != null && authorsArr.length() > 0) {
                val first = authorsArr.optString(0, "")
                val firstLine = if (first.trim().lowercase().startsWith("prepared by")) first else "Prepared by: $first"
                buildString {
                    append("""<div class="glaf-cover-authors"><div>${fmt(firstLine)}</div>""")
                    for (i in 1 until authorsArr.length()) append("<div>${fmt(authorsArr.optString(i, ""))}</div>")
                    append("</div>")
                }
            } else b.optString("authors", "").takeIf { it.isNotBlank() }?.let { """<div class="glaf-cover-authors">${fmt(it)}</div>""" } ?: ""
            return """<div class="glaf-cover-container $customCls"$styleAttr><div class="glaf-cover-top"><div>${fmt(b.optString("institution", "Ministry of Science and Higher Education (MoSHE)"))}</div><div class="glaf-cover-sub">${fmt(b.optString("subtitle", "Common Course Teaching Module"))}</div><div class="glaf-cover-title">${fmt(b.optString("title", "Course Title: Global Affairs"))}</div><div class="glaf-cover-code">${fmt(b.optString("code", "Course Code: GLAF----"))}</div></div>$authorsHtml<div class="glaf-cover-location"><div>${fmt(b.optString("location", "Addis Ababa, Ethiopia"))}</div><div>${fmt(b.optString("date", "September 2019"))}</div></div>$aiBtn</div>"""
        }
        if (bType == "glaf-chapter-header" || bType == "chapter-header") {
            val rawTitle = b.optString("title", b.optString("body", ""))
            val num = b.optString("number", "")
            val prefixTxt = if (num.isNotBlank() && !rawTitle.trim().lowercase().startsWith("chapter")) "Chapter $num: " else ""
            return """<div class="glaf-chapter-title $customCls"$styleAttr>${fmt(prefixTxt + rawTitle)}$aiBtn</div>"""
        }
        if (bType == "glaf-sub-header" || bType == "sub-header" || bType == "header") {
            val raw = b.optString("body", b.optString("title", b.optString("text", ""))).trim()
            val isNum = Regex("""^\d+(?:\s*\.\s*\d+)*\.?\s*""").containsMatchIn(raw) || raw.lowercase().startsWith("chapter")
            val isKey = Regex("""^(module\s+introduction|introduction|course\s+objectives|objectives:?|summary|self[-\s]?check\s+(?:exercise|questions)|references)$""", RegexOption.IGNORE_CASE).matches(raw)
            var level = b.optInt("level", 1)
            if (b.optBoolean("italic", false) || level == 3) level = 3
            else if (!isNum && !isKey) level = 4
            return """<div class="glaf-sub-header level-$level $customCls"$styleAttr>${fmt(raw)}$aiBtn</div>"""
        }
        if (bType == "paragraph") return """<div class="book-block type-paragraph univ-p-block $customCls"$styleAttr>${fmt(b.optString("body", b.optString("text", "")))}$aiBtn</div>"""
        if (bType == "glaf-brainstorm" || bType == "brainstorming-box" || bType == "glaf-activity" || bType == "activity-box" || bType == "activity") {
            val isBrain = bType.contains("brainstorm")
            val bChar = bulletMap[b.optString("bullet", "")] ?: "☞"
            val cls = if (isBrain) "glaf-brainstorm-box" else "glaf-activity-box"
            val tCls = if (isBrain) "glaf-brainstorm-title" else "glaf-activity-tag"
            val titleTxt = if (isBrain) b.optString("title", b.optString("label", "Brainstorming Question:")) else b.optString("label", b.optString("title", "Activity:"))
            return buildString {
                append("""<div class="$cls $customCls"$styleAttr><span class="$tCls">${fmt(titleTxt)}</span>""")
                b.optString("body", "").takeIf { it.isNotBlank() }?.let { append("<div>${fmt(it)}</div>") }
                b.optJSONArray("items")?.let { arr ->
                    for (i in 0 until arr.length()) append("""<div class="glaf-bullet-item"><div class="glaf-bullet-char">$bChar</div><div>${fmt(itemText(arr.opt(i)))}</div></div>""")
                }
                append("$aiBtn</div>")
            }
        }
        if (bType == "glaf-box" || bType == "glaf-key-concepts" || bType == "key-concepts") {
            val title = b.optString("title", "")
            val th = b.optString("theme", "")
            val themeCls = when {
                th == "peach" -> "peach-theme"
                th == "wto" || title.contains("WTO") -> "wto-box"
                th == "wb" || title.contains("WB") -> "wb-box"
                th == "imf" || title.contains("IMF") -> "imf-box"
                else -> ""
            }
            val defChar = if (bType != "glaf-box") "☞" else "•"
            val bChar = bulletMap[b.optString("bullet", "")] ?: defChar
            return buildString {
                append("""<div class="glaf-box $themeCls $customCls"$styleAttr>""")
                if (title.isNotBlank()) append("""<span class="glaf-box-title">${fmt(title)}</span>""")
                b.optString("body", "").takeIf { it.isNotBlank() }?.let { append("<div>${fmt(it)}</div>") }
                b.optJSONArray("items")?.let { arr ->
                    for (i in 0 until arr.length()) append("""<div class="glaf-bullet-item"><div class="glaf-bullet-char">$bChar</div><div>${fmt(itemText(arr.opt(i)))}</div></div>""")
                }
                append("$aiBtn</div>")
            }
        }
        if (bType == "glaf-trio" || bType == "trio-portraits") {
            val list = b.optJSONArray("portraits") ?: b.optJSONArray("images") ?: JSONArray()
            return buildString {
                append("""<div class="glaf-trio-portraits $customCls"$styleAttr>""")
                for (i in 0 until list.length()) {
                    val p = list.optJSONObject(i) ?: continue
                    val lbl = p.optString("name", p.optString("label", p.optString("caption", "")))
                    append("""<div class="glaf-trio-item">""")
                    append(renderDynamicImg(p.optString("url", p.optString("src", "")), null, lbl, "", bookTitle, fallbackText = "[Portrait: ${lbl.ifBlank { "Image" }}]"))
                    if ((p.optBoolean("showLabel", false) || (bType == "trio-portraits" && p.optString("caption", "").isNotBlank())) && lbl.isNotBlank()) {
                        append("""<div class="glaf-trio-label">${fmt(lbl)}</div>""")
                    }
                    append("</div>")
                }
                append("$aiBtn</div>")
            }
        }
        if (bType == "glaf-bullet-list" || bType == "bullet-list") return renderSubjectBullets(b, "glaf", bulletMap[b.optString("bullet", "")] ?: "•", styleAttr, customCls, aiBtn)
        if (bType == "numbered-list" || bType == "ordered-list") return renderNumberedList(b, styleAttr, customCls, aiBtn)
        if (bType == "glaf-figure" || bType == "figure" || bType == "graphic" || bType.contains("image") || b.has("url") || b.has("src") || b.has("imageUrl") || b.has("img") || b.has("svgCode")) {
            return renderSubjectFigure(b, "glaf-figure", "glaf-figure-caption", styleAttr, customCls, bookTitle, aiBtn, "glaf-table-source")
        }
        if (bType == "glaf-table" || bType == "table" || b.has("rows")) {
            val shaded = if (b.optBoolean("shaded", false)) "shaded" else ""
            return renderSubjectTable(b, "glaf-table $shaded", styleAttr, customCls, aiBtn, defaultHeaderStyle = false, captionClass = "glaf-table-caption", sourceClass = "glaf-table-source")
        }
        if (bType == "glaf-toc" || bType == "toc" || b.has("entries")) return renderSubjectToc(b, "glaf", styleAttr, customCls, aiBtn)
        if (bType == "glaf-exercise" || bType == "glaf-mcq" || bType == "self-check") {
            val qs = b.optJSONArray("questions") ?: JSONArray()
            var qNum = 0
            return buildString {
                append("""<div class="glaf-exercise-box $customCls"$styleAttr>""")
                if (b.opt("title") != false) append("""<div class="glaf-exercise-header">${fmt(b.optString("title", "Self-Check Exercise"))}</div>""")
                b.optString("subHeader", "").takeIf { it.isNotBlank() }?.let { append("""<div class="glaf-exercise-sub">${fmt(it)}</div>""") }
                for (i in 0 until qs.length()) {
                    val qObj = qs.optJSONObject(i)
                    val qTxt = qObj?.optString("text", qObj.optString("question", "")) ?: qs.optString(i, "")
                    val trimmed = qTxt.trim()
                    if (Regex("""^HEADER\s*:""", RegexOption.IGNORE_CASE).containsMatchIn(trimmed)) {
                        append("""<div class="glaf-exercise-sub">${fmt(Regex("""^HEADER\s*:\s*""", RegexOption.IGNORE_CASE).replaceFirst(trimmed, ""))}</div>""")
                        continue
                    }
                    qNum++
                    val hasManual = Regex("""^\d+[.)]""").containsMatchIn(trimmed)
                    val numChar = if (b.optBoolean("parenNum", false)) ")" else "."
                    val pref = if (b.optBoolean("numbered", true) && !hasManual) "$qNum$numChar " else ""
                    append("""<div class="glaf-mcq-item">$pref${fmt(qTxt)}""")
                    qObj?.optJSONArray("options")?.let { opts ->
                        append("""<div class="glaf-mcq-options">""")
                        for (o in 0 until opts.length()) append("<div>${fmt(opts.optString(o, ""))}</div>")
                        append("</div>")
                    }
                    qObj?.optJSONArray("subItems")?.let { subs ->
                        append("""<div style="margin-top:4px;">""")
                        for (s in 0 until subs.length()) append("""<div class="glaf-bullet-item"><div class="glaf-bullet-char">☞</div><div>${fmt(subs.optString(s, ""))}</div></div>""")
                        append("</div>")
                    }
                    append("</div>")
                }
                append("$aiBtn</div>")
            }
        }
        if (bType == "glaf-reference" || bType == "reference-item" || bType == "reference") return """<div class="glaf-reference-item $customCls"$styleAttr>${fmt(b.optString("body", b.optString("text", "")))}$aiBtn</div>"""
        if (bType == "glaf-footer" || bType == "footer") return """<div class="book-footer univ-footer glaf-footer $customCls"$styleAttr><span class="footer-page">${fmt(b.optString("val", b.optString("page", "")))}</span></div>"""
        return null
    }

    // -------------------------------------------------------------------------
    // 3. PSYCHOLOGY (PSYC 1011)
    // -------------------------------------------------------------------------
    private fun renderPsych(b: JSONObject, bType: String, styleAttr: String, customCls: String, bookTitle: String, aiBtn: String): String? {
        if (bType == "chapter-header" || bType == "psych-chapter-header") {
            val num = b.optString("number", "")
            return """<div class="chapter-header $customCls"$styleAttr>${if (num.isNotBlank()) """<span class="chapter-number">CHAPTER ${fmt(num)}</span>""" else ""}<span class="chapter-title">${fmt(b.optString("title", b.optString("body", "")))}</span>$aiBtn</div>"""
        }
        if (bType == "psych-sub-header" || bType == "sub-header") {
            return """<div class="psych-sub-header level-${b.optInt("level", 1)} $customCls"$styleAttr>${fmt(b.optString("body", b.optString("title", "")))}$aiBtn</div>"""
        }
        if (bType == "appetizer") return """<div class="appetizer-block $customCls"$styleAttr><span class="appetizer-label">${fmt(b.optString("label", "Learning Appetizer"))}</span>${fmt(b.optString("body", ""))}$aiBtn</div>"""
        if (bType == "reference" || bType == "reference-item") return """<div class="reference-block $customCls"$styleAttr>${fmt(b.optString("body", b.optString("text", "")))}$aiBtn</div>"""
        if (bType == "psych-cover" || bType == "cover") {
            val contribs = b.optJSONArray("contributors") ?: b.optJSONArray("contributorsList")
            val contribsHtml = if (contribs != null) buildString {
                append("""<div class="psych-cover-contributors"><b>Contributors:</b>""")
                for (i in 0 until contribs.length()) {
                    val obj = contribs.optJSONObject(i)
                    val nm = obj?.optString("name", "") ?: contribs.optString(i, "")
                    val det = obj?.optString("detail", "").orEmpty()
                    append("""<div style="margin-top:10px;"><b>${fmt(nm)}</b>""")
                    if (det.isNotBlank()) append("<br /><i>${fmt(det)}</i>")
                    append("</div>")
                }
                append("</div>")
            } else ""
            return """<div class="psych-cover-container $customCls"$styleAttr><div style="font-size:16px;font-weight:bold;text-align:center;"><div>${fmt(b.optString("institution", "Federal Democratic Republic of Ethiopia"))}</div><div>${fmt(b.optString("ministry", "Ministry of Science and Higher Education"))}</div></div><div><div class="psych-cover-title">${fmt(b.optString("title", "General Psychology"))}</div><div class="psych-cover-code">${fmt(b.optString("code", "(Psyc 1011)"))}</div></div>$contribsHtml<div style="text-align:center;font-size:15px;margin-top:auto;"><div><b>Revised and Edited by:</b><br />${fmt(b.optString("editor", "Belay Tefera, Addis Ababa University"))}</div><div style="margin-top:15px;font-weight:bold;">${fmt(b.optString("date", "September, 2019"))}</div></div>$aiBtn</div>"""
        }
        if (bType == "title-page") {
            val sub = b.optString("sub", "")
            return """<div class="title-page $customCls"$styleAttr><div class="title-main">${fmt(b.optString("main", b.optString("title", "")))}</div>${if (sub.isNotBlank()) """<div class="title-sub">${fmt(sub)}</div>""" else ""}$aiBtn</div>"""
        }
        if (bType == "contributor") {
            val det = b.optString("detail", "")
            return """<div class="contributor-item $customCls"$styleAttr><span class="contributor-name">${fmt(b.optString("name", ""))}</span>${if (det.isNotBlank()) """<span class="contributor-detail">${fmt(det)}</span>""" else ""}$aiBtn</div>"""
        }
        if (bType == "section-header") return """<div class="section-header $customCls"$styleAttr>${fmt(b.optString("body", b.optString("title", "")))}$aiBtn</div>"""
        if (bType == "overview") return """<div class="overview-block $customCls"$styleAttr><span class="overview-label">${fmt(b.optString("title", "Chapter Overview"))}</span><div class="univ-p-block">${fmt(b.optString("body", ""))}</div>$aiBtn</div>"""
        if (bType == "summary") {
            val list = b.optJSONArray("items") ?: b.optJSONArray("points")
            return buildString {
                append("""<div class="summary-block $customCls"$styleAttr><span class="summary-label">${fmt(b.optString("title", "Summary"))}</span>""")
                b.optString("body", "").takeIf { it.isNotBlank() }?.let { append("""<div class="univ-p-block">${fmt(it)}</div>""") }
                if (list != null) {
                    append("<ul>")
                    for (i in 0 until list.length()) append("<li>${fmt(itemText(list.opt(i)))}</li>")
                    append("</ul>")
                }
                append("$aiBtn</div>")
            }
        }
        if (bType == "definition-box") {
            return buildString {
                append("""<div class="definition-highlight $customCls"$styleAttr>""")
                b.optString("title", "").takeIf { it.isNotBlank() }?.let { append("""<div style="font-weight:bold;font-style:normal;margin-bottom:4px;">${fmt(it)}</div>""") }
                b.optString("body", "").takeIf { it.isNotBlank() }?.let { append("<div>${fmt(it)}</div>") }
                b.optJSONArray("items")?.let { arr ->
                    append("<ul>")
                    for (i in 0 until arr.length()) append("<li>${fmt(itemText(arr.opt(i)))}</li>")
                    append("</ul>")
                }
                append("$aiBtn</div>")
            }
        }
        if (bType == "psych-box" || bType == "reflection" || bType == "brainstorming-questions" || bType == "academic-container") {
            val lbl = b.optString("title", b.optString("label", if (bType == "reflection") "Reflection" else "Brainstorming Questions"))
            val list = b.optJSONArray("questions") ?: b.optJSONArray("items") ?: b.optJSONArray("points")
            return buildString {
                append("""<div class="academic-container $customCls"$styleAttr><span class="academic-label">${fmt(lbl)}</span><div class="academic-box">""")
                b.optString("body", "").takeIf { it.isNotBlank() }?.let { append("<div>${fmt(it)}</div>") }
                if (list != null) {
                    append("""<ul style="margin-top:6px;">""")
                    for (i in 0 until list.length()) append("<li>${fmt(itemText(list.opt(i)))}</li>")
                    append("</ul>")
                }
                append("</div>$aiBtn</div>")
            }
        }
        if (bType == "discussion-questions" || bType == "review-questions") {
            val list = b.optJSONArray("questions") ?: b.optJSONArray("items") ?: JSONArray()
            return buildString {
                append("""<div class="psych-discussion-box $customCls"$styleAttr><div class="psych-discussion-header">${fmt(b.optString("title", "Discussion Questions"))}</div><ol style="padding-left:22px;margin:0;">""")
                for (i in 0 until list.length()) append("""<li style="margin-bottom:8px;text-align:justify;font-size:14.5px;">${fmt(itemText(list.opt(i)))}</li>""")
                append("</ol>$aiBtn</div>")
            }
        }
        if (bType == "psych-figure" || bType == "figure" || bType == "graphic" || b.has("url") || b.has("src") || b.has("imageUrl") || b.has("img") || b.has("svgCode")) {
            return renderSubjectFigure(b, "psych-figure", "psych-figure-caption", styleAttr, customCls, bookTitle, aiBtn)
        }
        if (bType == "list" || bType == "bullet-list") {
            val list = b.optJSONArray("items") ?: b.optJSONArray("points") ?: JSONArray()
            return buildString {
                append("""<div class="univ-list-block $customCls"$styleAttr><ul>""")
                for (i in 0 until list.length()) append("<li>${fmt(itemText(list.opt(i)))}</li>")
                append("</ul>$aiBtn</div>")
            }
        }
        if (bType == "numbered-list" || bType == "ordered-list") return renderNumberedList(b, styleAttr, customCls, aiBtn)
        if (bType == "nested-list") {
            val list = b.optJSONArray("items") ?: JSONArray()
            return buildString {
                append("""<div class="univ-list-block type-${b.optString("listType", "disc")} $customCls"$styleAttr>""")
                for (i in 0 until list.length()) append("<li>${fmt(itemText(list.opt(i)))}</li>")
                append("$aiBtn</div>")
            }
        }
        if (bType == "toc" || bType == "psych-toc") {
            val entries = b.optJSONArray("entries") ?: b.optJSONArray("items") ?: JSONArray()
            return buildString {
                append("""<div class="toc-container $customCls"$styleAttr>""")
                for (i in 0 until entries.length()) {
                    val obj = entries.optJSONObject(i)
                    val text = obj?.optString("text", obj.optString("label", obj.optString("title", ""))) ?: entries.optString(i, "")
                    val lvl = obj?.optInt("level", 0) ?: 0
                    val pg = obj?.optString("page", "").orEmpty()
                    append("""<div class="toc-entry level-$lvl"><span class="toc-text">${fmt(text)}</span><span class="toc-dots"></span><span class="toc-page">${esc(pg)}</span></div>""")
                }
                append("$aiBtn</div>")
            }
        }
        if (bType == "paragraph") return """<div class="univ-p-block $customCls"$styleAttr>${fmt(b.optString("body", b.optString("text", "")))}$aiBtn</div>"""
        if (bType == "header") return """<div class="univ-h-block $customCls"$styleAttr>${fmt(b.optString("body", b.optString("title", "")))}$aiBtn</div>"""
        return null
    }

    // -------------------------------------------------------------------------
    // 4. ANTHROPOLOGY (ANTH 1012)
    // -------------------------------------------------------------------------
    private fun renderAnthro(b: JSONObject, bType: String, styleAttr: String, customCls: String, bookTitle: String, aiBtn: String): String? {
        fun anthroIconHtml(iconKind: String, customUrl: String?): String {
            val isBooks = iconKind == "books" || iconKind == "reading"
            val src = customUrl?.takeIf { it.isNotBlank() } ?: if (isBooks) "icon-books.png" else "icon-question-man.png"
            return """<div class="anthro-callout-icon">${renderDynamicImg(src, null, "", "", bookTitle)}</div>"""
        }
        if (bType == "unit-header" || bType == "anthro-unit-header") {
            return """<div class="anthro-unit-header $customCls"$styleAttr><span class="anthro-unit-label">Unit ${esc(b.optString("number", ""))}</span><span class="anthro-unit-title">${fmt(b.optString("title", b.optString("body", "")))}</span><span class="anthro-unit-hours">Study Hours: ${esc(b.optString("hours", ""))}</span>$aiBtn</div>"""
        }
        if (bType == "callout-box" || bType == "reflection-box" || bType == "reflection" || bType == "prompt-box" || bType == "reading-box" || bType == "reading" || bType == "case-box") {
            val isReading = bType.startsWith("reading") || bType == "case-box"
            val isRef = bType.startsWith("reflection") || bType == "prompt-box"
            val boxCls = when {
                isReading -> "anthro-reading-box"
                isRef -> "anthro-reflection-box"
                else -> "anthro-callout"
            }
            val tCls = when {
                isReading -> "anthro-reading-title"
                isRef -> "anthro-reflection-title"
                else -> "anthro-callout-title"
            }
            val defTitle = when {
                isReading -> "Reading & Discussion"
                isRef -> "Reflect your views on the following questions."
                else -> ""
            }
            val iconKind = if (isReading) "reading" else b.optString("icon", "question")
            val list = b.optJSONArray("items") ?: b.optJSONArray("questions")
            return buildString {
                append("""<div class="$boxCls $customCls"$styleAttr>""")
                if (!b.optBoolean("hideIcon", false)) append(anthroIconHtml(iconKind, b.optString("iconUrl", "")))
                append("""<div class="anthro-callout-content"><span class="$tCls">${fmt(b.optString("label", b.optString("title", defTitle)))}</span>""")
                b.optString("body", "").takeIf { it.isNotBlank() }?.let { append(fmt(it)) }
                if (list != null) {
                    append("""<div class="anthro-list">""")
                    for (i in 0 until list.length()) append("""<div class="anthro-list-item"><div class="anthro-bullet-char">➢</div><div>${fmt(itemText(list.opt(i)))}</div></div>""")
                    append("</div>")
                }
                append("</div>$aiBtn</div>")
            }
        }
        if (bType == "unit-outcomes" || bType == "outcomes") {
            val borderless = if (b.optBoolean("borderless", false)) "borderless" else ""
            return buildString {
                append("""<div class="anthro-outcomes-box $borderless $customCls"$styleAttr><span class="anthro-outcomes-title">${fmt(b.optString("title", "Module Learning Competencies / Outcomes:"))}</span>""")
                b.optString("subtitle", "").takeIf { it.isNotBlank() }?.let { append("""<span class="anthro-outcomes-sub">${fmt(it)}</span>""") }
                b.optString("body", "").takeIf { it.isNotBlank() }?.let { append(fmt(it)) }
                b.optJSONArray("items")?.let { arr ->
                    append("""<div class="anthro-list">""")
                    for (i in 0 until arr.length()) append("""<div class="anthro-list-item"><div class="anthro-bullet-char">✓</div><div>${fmt(itemText(arr.opt(i)))}</div></div>""")
                    append("</div>")
                }
                append("$aiBtn</div>")
            }
        }
        if (bType == "bullet-list" || bType == "anthro-bullet-list") {
            val charMap = mapOf("arrow" to "➢", "check" to "✓", "dot" to "•", "star" to "❖")
            val bStr = b.optString("bullet", "")
            val isChar = bStr in setOf("char", "arrow", "dot", "star") || b.has("char")
            val bImg = when (bStr) {
                "spark" -> "bullet-spark.png"
                "checkmark", "check" -> "bullet-check.png"
                else -> "bullet-swirl.png"
            }
            val bChar = b.optString("char", "").ifBlank { charMap[bStr] ?: "•" }
            val items = b.optJSONArray("items") ?: JSONArray()
            return buildString {
                append("""<div class="anthro-list $customCls"$styleAttr>""")
                for (i in 0 until items.length()) {
                    append("""<div class="anthro-list-item">""")
                    if (isChar) append("""<div class="anthro-bullet-char">$bChar</div>""")
                    else append(renderDynamicImg(b.optString("bulletImg", bImg), null, "•", "anthro-bullet-img", bookTitle))
                    append("""<div>${fmt(itemText(items.opt(i)))}</div></div>""")
                }
                append("$aiBtn</div>")
            }
        }
        if (bType == "anthro-toc" || bType == "toc") return renderSubjectToc(b, "anthro", styleAttr, customCls, aiBtn)
        if (bType == "title-block") {
            return buildString {
                append("""<div class="anthro-title-block $customCls"$styleAttr>""")
                b.optString("top", "").takeIf { it.isNotBlank() }?.let { append("""<div class="anthro-title-sub">${fmt(it)}</div>""") }
                append("""<div class="anthro-title-main">${fmt(b.optString("main", b.optString("title", "")))}</div>""")
                b.optString("bottom", "").takeIf { it.isNotBlank() }?.let { append("""<div class="anthro-title-sub">${fmt(it)}</div>""") }
                append("$aiBtn</div>")
            }
        }
        if (bType == "reference-item" || bType == "reference") return """<div class="anthro-reference $customCls"$styleAttr>${fmt(b.optString("body", b.optString("text", "")))}$aiBtn</div>"""
        if (bType == "term-header") return """<div class="anthro-term $customCls"$styleAttr>${fmt(b.optString("body", b.optString("title", "")))}$aiBtn</div>"""
        if (bType == "kv-list") {
            val items = b.optJSONArray("items") ?: JSONArray()
            return buildString {
                append("""<div class="anthro-kv-container $customCls"$styleAttr>""")
                for (i in 0 until items.length()) {
                    val row = items.optJSONObject(i) ?: continue
                    append("""<div class="anthro-kv-row"><div class="anthro-kv-label">${fmt(row.optString("label", ""))}</div><div class="anthro-kv-separator">:</div><div class="anthro-kv-value">${fmt(row.optString("value", ""))}</div></div>""")
                }
                append("$aiBtn</div>")
            }
        }
        if (bType == "anthro-table" || bType == "table" || b.has("rows")) {
            val grey = if (b.optBoolean("greyTheme", false)) "grey-theme" else ""
            return renderSubjectTable(b, "anthro-table $grey", styleAttr, customCls, aiBtn)
        }
        if (bType == "footnote") {
            val num = b.optString("number", "")
            return """<div class="anthro-footnote $customCls"$styleAttr>${if (num.isNotBlank()) "<sup>${fmt(num)} </sup>" else ""}${fmt(b.optString("body", b.optString("text", "")))}</div>"""
        }
        if (bType == "paragraph") return """<div class="univ-p-block $customCls"$styleAttr>${fmt(b.optString("body", b.optString("text", "")))}$aiBtn</div>"""
        if (bType == "header" || bType == "sub-header") return """<div class="univ-h-block $customCls"$styleAttr>${fmt(b.optString("body", b.optString("title", "")))}$aiBtn</div>"""
        return null
    }

    // -------------------------------------------------------------------------
    // 5. ENTREPRENEURSHIP (MGMT 1012)
    // -------------------------------------------------------------------------
    private fun renderEntre(b: JSONObject, bType: String, styleAttr: String, customCls: String, bookTitle: String, aiBtn: String): String? {
        if (bType == "chapter-header" || bType == "entre-chapter-header") {
            val num = b.optString("number", "")
            val prefixTxt = if (num.isNotBlank()) "CHAPTER $num: " else ""
            return """<div class="entre-chapter-title $customCls"$styleAttr>$prefixTxt${fmt(b.optString("title", b.optString("body", "")))}$aiBtn</div>"""
        }
        if (bType == "entre-sub-header" || bType == "sub-header" || bType == "header") {
            return """<div class="entre-sub-header level-${b.optInt("level", 1)} $customCls"$styleAttr>${fmt(b.optString("body", b.optString("title", "")))}$aiBtn</div>"""
        }
        if (bType == "entre-cover" || bType == "cover") {
            val art = renderDynamicImg(b.optString("url", b.optString("src", "")), b.optString("svgCode", ""), "Cover Diagram", "", bookTitle, "max-height:260px;")
            val authors = b.optJSONArray("authors")
            val authHtml = if (authors != null) buildString {
                append("""<div class="entre-cover-authors"><b>Prepared by:</b>""")
                for (i in 0 until authors.length()) append("<div>${fmt(authors.optString(i, ""))}</div>")
                append("</div>")
            } else ""
            return """<div class="entre-cover-container $customCls"$styleAttr><div class="entre-cover-title">${fmt(b.optString("title", "Entrepreneurship"))}</div>$art<div class="entre-cover-institution">${fmt(b.optString("institution", "Ministry of Science and Higher Education (MoSHE)"))}</div>$authHtml<div style="font-weight:bold;font-size:15px;margin-top:auto;"><div>${fmt(b.optString("location", "Addis Ababa, Ethiopia"))}</div><div style="margin-top:4px;">${fmt(b.optString("date", "September 2019"))}</div></div>$aiBtn</div>"""
        }
        if (bType == "entre-case" || bType == "case-box") {
            return buildString {
                append("""<div class="entre-case-box $customCls"$styleAttr><span class="entre-case-label">${fmt(b.optString("label", b.optString("title", "Case Study")))}</span>""")
                b.optString("body", "").takeIf { it.isNotBlank() }?.let { append("<div>${fmt(it)}</div>") }
                b.optJSONArray("items")?.let { arr -> for (i in 0 until arr.length()) append("""<div style="margin-top:6px;">${fmt(itemText(arr.opt(i)))}</div>""") }
                append("$aiBtn</div>")
            }
        }
        if (bType == "entre-activity" || bType == "activity-box" || bType == "activity") {
            val num = b.optString("number", "").takeIf { it.isNotBlank() }?.let { " $it" }.orEmpty()
            return buildString {
                append("""<div class="entre-activity-box $customCls"$styleAttr><div class="entre-activity-tag">Activity$num</div>""")
                b.optString("title", "").takeIf { it.isNotBlank() }?.let { append("""<div style="font-weight:bold;margin-bottom:6px;">${fmt(it)}</div>""") }
                b.optString("objective", "").takeIf { it.isNotBlank() }?.let { append("""<div><b>Objective of activity:</b> ${fmt(it)}</div>""") }
                b.optString("instructions", "").takeIf { it.isNotBlank() }?.let { append("""<div style="margin-top:4px;"><b>Instructions:</b> ${fmt(it)}</div>""") }
                b.optString("body", "").takeIf { it.isNotBlank() }?.let { append("""<div style="margin-top:8px;">${fmt(it)}</div>""") }
                b.optJSONArray("items")?.let { arr -> for (i in 0 until arr.length()) append("""<div style="margin-top:6px;">${fmt(itemText(arr.opt(i)))}</div>""") }
                append("$aiBtn</div>")
            }
        }
        if (bType == "entre-reflection" || bType == "reflection-box" || bType == "reflection") {
            return buildString {
                append("""<div class="entre-reflection-box $customCls"$styleAttr><span class="entre-reflection-label">${fmt(b.optString("label", b.optString("title", "Reflection Question")))}:</span><div style="font-style:italic;">${fmt(b.optString("body", ""))}</div>""")
                b.optJSONArray("items")?.let { arr ->
                    append("""<ul style="margin-top:6px;padding-left:20px;">""")
                    for (i in 0 until arr.length()) append("<li>${fmt(itemText(arr.opt(i)))}</li>")
                    append("</ul>")
                }
                append("$aiBtn</div>")
            }
        }
        if (bType == "entre-bullet-list" || bType == "bullet-list") {
            val charMap = mapOf("hand" to "☞", "pen" to "✍", "arrow" to "➢", "check" to "✓", "square" to "■", "chevron" to "➤", "circle" to "○", "diamond" to "❖", "dot" to "●")
            val bChar = charMap[b.optString("bullet", "")] ?: "•"
            return renderSubjectBullets(b, "entre", bChar, styleAttr, customCls, aiBtn)
        }
        if (bType == "entre-likert-grid" || bType == "self-assessment") {
            val rows = b.optJSONArray("rows") ?: JSONArray()
            return buildString {
                append("""<div class="$customCls"$styleAttr><table class="entre-likert-table"><tbody><tr><th style="width:45px;">S. No</th><th>Characteristic</th><th style="width:30px;">1</th><th style="width:30px;">2</th><th style="width:30px;">3</th><th style="width:30px;">4</th><th style="width:30px;">5</th></tr>""")
                for (i in 0 until rows.length()) {
                    val r = rows.optJSONObject(i) ?: continue
                    append("""<tr><td style="text-align:center;">${esc(r.optString("no", r.optString("sno", "")))}</td><td>${fmt(r.optString("text", r.optString("characteristic", "")))}</td><td></td><td></td><td></td><td></td><td></td></tr>""")
                }
                append("</tbody></table>$aiBtn</div>")
            }
        }
        if (bType == "entre-form" || bType == "form-fields" || bType == "form-row") {
            val lines = b.optJSONArray("lines") ?: b.optJSONArray("items") ?: JSONArray().apply { if (b.has("label")) put(b) }
            return buildString {
                append("""<div class="$customCls"$styleAttr>""")
                for (i in 0 until lines.length()) {
                    val obj = lines.optJSONObject(i)
                    val lbl = obj?.optString("label", "") ?: lines.optString(i, "")
                    val w = obj?.optString("width", "auto") ?: "auto"
                    append("""<div class="entre-form-row"><span class="entre-form-label">${fmt(lbl)}</span><span class="entre-form-line" style="width:${esc(w)};"></span></div>""")
                }
                append("$aiBtn</div>")
            }
        }
        if (bType == "entre-figure" || bType == "figure" || bType == "graphic" || b.has("url") || b.has("src") || b.has("imageUrl") || b.has("img") || b.has("svgCode")) {
            return renderSubjectFigure(b, "entre-figure", "entre-figure-caption", styleAttr, customCls, bookTitle, aiBtn)
        }
        if (bType == "entre-ansoff-matrix" || bType == "ansoff-matrix") {
            return """<div class="$customCls"$styleAttr><table class="entre-ansoff-matrix"><tbody><tr><td></td><td class="entre-label-axis">Existing Products</td><td class="entre-label-axis">New Products</td></tr><tr><td class="entre-label-axis" style="writing-mode:vertical-lr;transform:rotate(180deg);">Existing Markets</td><td class="entre-ansoff-quadrant">Market Penetration</td><td class="entre-ansoff-quadrant" style="background:#e8f0fe;">Product Development</td></tr><tr><td class="entre-label-axis" style="writing-mode:vertical-lr;transform:rotate(180deg);">New Markets</td><td class="entre-ansoff-quadrant" style="background:#e8f0fe;">Market Development</td><td class="entre-ansoff-quadrant" style="background:#fce8e6;">Diversification</td></tr></tbody></table>$aiBtn</div>"""
        }
        if (bType == "entre-toc" || bType == "toc") return renderSubjectToc(b, "entre", styleAttr, customCls, aiBtn)
        if (bType == "entre-review" || bType == "review-questions") {
            val qs = b.optJSONArray("questions") ?: b.optJSONArray("items") ?: JSONArray()
            return buildString {
                append("""<div class="entre-review-box $customCls"$styleAttr><div class="entre-review-header">${fmt(b.optString("title", "Review Questions"))}</div><ol style="padding-left:22px;margin:0;">""")
                for (i in 0 until qs.length()) append("""<li style="margin-bottom:10px;text-align:justify;font-size:14.5px;">${fmt(itemText(qs.opt(i)))}</li>""")
                append("</ol>$aiBtn</div>")
            }
        }
        if (bType == "paragraph") return """<div class="univ-p-block $customCls"$styleAttr>${fmt(b.optString("body", b.optString("text", "")))}$aiBtn</div>"""
        return null
    }

    // -------------------------------------------------------------------------
    // 6. HISTORY (HIST 1012)
    // -------------------------------------------------------------------------
    private fun renderHistory(b: JSONObject, bType: String, styleAttr: String, customCls: String, aiBtn: String): String? {
        if (bType == "history-header") return """<div class="history-header-text $customCls" style="position:relative;z-index:2;">${fmt(b.optString("title", b.optString("body", "History of Ethiopia and the Horn Module (Hist.1102)")))}</div>"""
        if (bType == "history-unit-header" || bType == "unit-header" || bType == "chapter-header") {
            val hrs = b.optString("hours", "").takeIf { it.isNotBlank() }?.let { " ($it hours)" }.orEmpty()
            return """<div class="history-unit-title $customCls" style="position:relative;z-index:2;">UNIT ${esc(b.optString("number", ""))}<br />${fmt(b.optString("title", b.optString("body", "")))}$hrs$aiBtn</div>"""
        }
        if (bType == "history-arrow-list" || bType == "bullet-list") {
            val arr = b.optJSONArray("items") ?: JSONArray()
            return buildString {
                append("""<ul class="history-arrow-list $customCls" style="position:relative;z-index:2;">""")
                for (i in 0 until arr.length()) append("<li>${fmt(itemText(arr.opt(i)))}</li>")
                append("$aiBtn</ul>")
            }
        }
        if (bType == "history-source-line" || bType == "source-line") return """<div class="history-source-line $customCls" style="position:relative;z-index:2;">${fmt(b.optString("body", b.optString("text", "")))}</div>"""
        if (bType == "paragraph") return """<div class="univ-p-block $customCls" style="position:relative;z-index:2;">${fmt(b.optString("body", b.optString("text", "")))}$aiBtn</div>"""
        if (bType == "header" || bType == "sub-header") return """<div class="univ-h-block $customCls" style="position:relative;z-index:2;">${fmt(b.optString("body", b.optString("title", "")))}$aiBtn</div>"""
        return null
    }

    // -------------------------------------------------------------------------
    // 7. EMERGING TECH (EMTE 1012)
    // -------------------------------------------------------------------------
    private fun renderEmte(b: JSONObject, bType: String, styleAttr: String, customCls: String, bookTitle: String, aiBtn: String): String? {
        if (bType == "emte-top-header" || bType == "top-header") return """<div class="emte-top-header $customCls"$styleAttr>${fmt(b.optString("title", b.optString("body", "")))}</div>"""
        if (bType == "emte-chapter-header" || bType == "chapter-header") return """<div class="emte-chapter-title $customCls"$styleAttr>${fmt(b.optString("title", b.optString("body", "")))}$aiBtn</div>"""
        if (bType == "emte-sub-header" || bType == "sub-header" || bType == "header") return """<div class="emte-sub-header level-${b.optInt("level", 1)} $customCls"$styleAttr>${fmt(b.optString("body", b.optString("title", "")))}$aiBtn</div>"""
        if (bType == "emte-activity" || bType == "activity-box" || bType == "activity") {
            val isGrid = b.optBoolean("grid", false)
            return buildString {
                append("""<div class="emte-activity-box $customCls"$styleAttr><span class="emte-activity-tag">${fmt(b.optString("label", b.optString("title", "Activity")))}</span>""")
                b.optString("body", "").takeIf { it.isNotBlank() }?.let { append("<div>${fmt(it)}</div>") }
                b.optJSONArray("items")?.let { arr ->
                    append("""<div class="${if (isGrid) "emte-activity-grid" else ""}">""")
                    for (i in 0 until arr.length()) append("""<div class="emte-bullet-item"><div class="emte-bullet-char">➢</div><div>${fmt(itemText(arr.opt(i)))}</div></div>""")
                    append("</div>")
                }
                append("$aiBtn</div>")
            }
        }
        if (bType == "emte-outcomes" || bType == "outcomes") {
            return buildString {
                append("""<div class="emte-outcomes-box $customCls"$styleAttr><span class="emte-outcomes-title">${fmt(b.optString("title", "After completing this chapter, the students will be able to:"))}</span>""")
                b.optJSONArray("items")?.let { arr ->
                    for (i in 0 until arr.length()) append("""<div class="emte-bullet-item"><div class="emte-bullet-char">➢</div><div>${fmt(itemText(arr.opt(i)))}</div></div>""")
                }
                append("$aiBtn</div>")
            }
        }
        if (bType == "emte-bullet-list" || bType == "bullet-list") {
            val charMap = mapOf("arrow" to "➢", "dot" to "•", "check" to "✓", "dash" to "-")
            return renderSubjectBullets(b, "emte", charMap[b.optString("bullet", "")] ?: "•", styleAttr, customCls, aiBtn)
        }
        if (bType == "emte-figure" || bType == "figure" || bType == "graphic" || b.has("url") || b.has("src") || b.has("imageUrl") || b.has("img") || b.has("svgCode")) {
            return renderSubjectFigure(b, "univ-graphic-container", "emte-figure-caption", styleAttr, customCls, bookTitle, aiBtn)
        }
        if (bType == "emte-footer" || bType == "footer") return """<div class="book-footer univ-footer emte-footer $customCls"$styleAttr><span class="footer-page">{ ${esc(b.optString("val", b.optString("page", "")))} }</span></div>"""
        if (bType == "emte-formula" || bType == "formula-box") return """<div class="emte-formula-box $customCls"$styleAttr>${fmt(b.optString("body", b.optString("text", "")))}$aiBtn</div>"""
        if (bType == "emte-review-questions" || bType == "review-questions") {
            val qs = b.optJSONArray("questions") ?: b.optJSONArray("items") ?: JSONArray()
            return buildString {
                append("""<div class="emte-review-questions $customCls"$styleAttr><div class="emte-review-header">${fmt(b.optString("title", "Chapter Review Questions"))}</div><ol>""")
                for (i in 0 until qs.length()) append("<li>${fmt(itemText(qs.opt(i)))}</li>")
                append("</ol>$aiBtn</div>")
            }
        }
        if (bType == "emte-toc" || bType == "emte-tof" || bType == "toc") return renderSubjectToc(b, "emte", styleAttr, customCls, aiBtn)
        if (bType == "emte-bib-item" || bType == "reference-item" || bType == "reference") return """<div class="emte-bib-item $customCls"$styleAttr>${fmt(b.optString("body", b.optString("text", "")))}$aiBtn</div>"""
        if (bType == "emte-cover" || bType == "cover") {
            return buildString {
                append("""<div class="emte-cover-container $customCls"$styleAttr><div class="emte-cover-top">${fmt(b.optString("topHeader", b.optString("topTitle", "")))}</div>""")
                b.optJSONArray("logos")?.let { logos ->
                    append("""<div class="emte-cover-logos">""")
                    for (i in 0 until logos.length()) {
                        val obj = logos.optJSONObject(i)
                        val src = obj?.optString("src", "") ?: logos.optString(i, "")
                        append(renderDynamicImg(src, null, "Logo", "", bookTitle))
                    }
                    append("</div>")
                }
                append("""<div class="emte-cover-title">${fmt(b.optString("title", ""))}</div><div class="emte-cover-code">${fmt(b.optString("code", ""))}</div>""")
                b.optJSONArray("credits")?.let { creds ->
                    append("""<div class="emte-cover-credits">""")
                    for (i in 0 until creds.length()) append("<div>${fmt(creds.optString(i, ""))}</div>")
                    append("</div>")
                }
                append("""<div class="emte-cover-date">${fmt(b.optString("date", ""))}</div>$aiBtn</div>""")
            }
        }
        if (bType == "paragraph") return """<div class="univ-p-block $customCls"$styleAttr>${fmt(b.optString("body", b.optString("text", "")))}$aiBtn</div>"""
        return null
    }

    // -------------------------------------------------------------------------
    // 8. MORAL & CITIZENSHIP EDUCATION (MCED 1011)
    // -------------------------------------------------------------------------
    private fun renderMced(b: JSONObject, bType: String, styleAttr: String, customCls: String, bookTitle: String, aiBtn: String): String? {
        if (bType == "mced-top-banner") return """<div class="mced-top-banner $customCls"$styleAttr>${fmt(b.optString("title", b.optString("body", "MORAL AND CITIZENSHIP EDUCATION (MCED 1011)")))}</div>"""
        if (bType == "mced-chapter-header" || bType == "chapter-header") return """<div class="mced-chapter-title $customCls"$styleAttr>${fmt(b.optString("title", b.optString("body", "")))}$aiBtn</div>"""
        if (bType == "mced-epigraph" || bType == "epigraph") {
            val auth = b.optString("author", "")
            return """<div class="mced-epigraph $customCls"$styleAttr>${fmt(b.optString("quote", b.optString("body", "")))}${if (auth.isNotBlank()) "<b>- ${fmt(auth)}</b>" else ""}$aiBtn</div>"""
        }
        if (bType == "mced-sub-header" || bType == "sub-header" || bType == "header") return """<div class="mced-sub-header level-${b.optInt("level", 1)} $customCls"$styleAttr>${fmt(b.optString("body", b.optString("title", "")))}$aiBtn</div>"""
        if (bType == "mced-activity" || bType == "activity-box" || bType == "activity") {
            return buildString {
                append("""<div class="mced-activity-box $customCls"$styleAttr><span class="mced-activity-tag">${fmt(b.optString("label", b.optString("title", "Class Activity:")))}</span>""")
                b.optString("body", "").takeIf { it.isNotBlank() }?.let { append("<div>${fmt(it)}</div>") }
                b.optJSONArray("items")?.let { arr -> for (i in 0 until arr.length()) append("""<div class="mced-bullet-item"><div class="mced-bullet-char">•</div><div>${fmt(itemText(arr.opt(i)))}</div></div>""") }
                append("$aiBtn</div>")
            }
        }
        if (bType == "mced-bullet-list" || bType == "bullet-list") {
            val charMap = mapOf("circle" to "•", "opencircle" to "o", "check" to "✓", "arrow" to "➢", "diamond" to "❖", "squarecheck" to "☑")
            return renderSubjectBullets(b, "mced", charMap[b.optString("bullet", "")] ?: "•", styleAttr, customCls, aiBtn)
        }
        if (bType == "numbered-list" || bType == "ordered-list") return renderNumberedList(b, styleAttr, customCls, aiBtn)
        if (bType == "mced-figure" || bType == "figure" || bType == "graphic" || b.has("url") || b.has("src") || b.has("imageUrl") || b.has("img") || b.has("svgCode")) {
            return renderSubjectFigure(b, "univ-graphic-container", "mced-figure-caption", styleAttr, customCls, bookTitle, aiBtn)
        }
        if (bType == "mced-footnote" || bType == "footnote") {
            val num = b.optString("number", "")
            return """<div class="mced-footnote $customCls"$styleAttr>${if (num.isNotBlank()) "<sup>${fmt(num)} </sup>" else ""}${fmt(b.optString("body", b.optString("text", "")))}</div>"""
        }
        if (bType == "mced-table" || bType == "table" || b.has("rows")) {
            val isOrange = b.optString("theme", "") == "orange" || b.optBoolean("orangeTheme", false)
            val tCls = if (isOrange) (if (b.optBoolean("solidOrange", false)) "orange-theme solid-orange" else "orange-theme") else (if (b.optBoolean("solidBlue", false)) "solid-blue" else "")
            return renderSubjectTable(b, "mced-table $tCls", styleAttr, customCls, aiBtn)
        }
        if (bType == "mced-footer" || bType == "footer") {
            return """<div class="book-footer univ-footer mced-footer $customCls"$styleAttr><span>${fmt(b.optString("label", b.optString("left", "MoSHE")))}</span><span class="footer-page">${fmt(b.optString("val", b.optString("page", "")))}</span></div>"""
        }
        if (bType == "mced-toc" || bType == "toc") return renderSubjectToc(b, "mced", styleAttr, customCls, aiBtn)
        if (bType == "mced-bib-item" || bType == "bib-item" || bType == "reference-item" || bType == "reference") return """<div class="mced-bib-item $customCls"$styleAttr>${fmt(b.optString("body", b.optString("text", "")))}$aiBtn</div>"""
        if (bType == "mced-cover" || bType == "cover") {
            val authorGrid = b.optJSONArray("authorGrid") ?: b.optJSONArray("authors")?.takeIf { it.length() > 0 && it.optJSONObject(0) != null }
            val authorsHtml = if (authorGrid != null) buildString {
                append("""<table class="mced-cover-author-grid"><tbody>""")
                for (i in 0 until authorGrid.length()) {
                    val a = authorGrid.optJSONObject(i) ?: continue
                    append("""<tr><td class="author-name">${fmt(a.optString("name", a.optString("author", "")))}</td><td class="author-title">${fmt(a.optString("title", a.optString("rank", a.optString("role", ""))))}</td><td class="author-inst">${fmt(a.optString("institution", a.optString("university", a.optString("inst", ""))))}</td></tr>""")
                }
                append("</tbody></table>")
            } else b.optJSONArray("authors")?.let { arr ->
                buildString {
                    append("""<div class="mced-cover-authors">""")
                    for (i in 0 until arr.length()) append("<div>${fmt(arr.optString(i, ""))}</div>")
                    append("</div>")
                }
            } ?: ""
            val art = renderDynamicImg(b.optString("url", b.optString("src", "")), b.optString("svgCode", ""), "Cover Art", "", bookTitle, "max-height:280px;")
            val artCap = b.optString("artCaption", "").takeIf { it.isNotBlank() }?.let { """<div class="mced-cover-art-caption">${fmt(it)}</div>""" } ?: ""
            return """<div class="mced-cover-container $customCls"$styleAttr><div class="mced-cover-title">${fmt(b.optString("title", "MORAL AND CITIZENSHIP EDUCATION (MCED 1011)"))}</div><div class="mced-cover-subtitle">${fmt(b.optString("subtitle", "Teaching Module"))}</div>$authorsHtml<div>$art$artCap</div>$aiBtn</div>"""
        }
        if (bType == "paragraph") return """<div class="univ-p-block $customCls"$styleAttr>${fmt(b.optString("body", b.optString("text", "")))}$aiBtn</div>"""
        return null
    }

    // -------------------------------------------------------------------------
    // 9. GEOGRAPHY (GEES 1011)
    // -------------------------------------------------------------------------
    private fun renderGeog(b: JSONObject, bType: String, styleAttr: String, customCls: String, bookTitle: String, aiBtn: String): String? {
        if (bType == "geog-chapter-header" || bType == "chapter-header") return """<div class="geog-chapter-title $customCls"$styleAttr>${fmt(b.optString("title", b.optString("body", "")))}$aiBtn</div>"""
        if (bType == "geog-sub-header" || bType == "sub-header" || bType == "header") return """<div class="geog-sub-header level-${b.optInt("level", 1)} $customCls"$styleAttr>${fmt(b.optString("body", b.optString("title", "")))}$aiBtn</div>"""
        if (bType == "geog-activity" || bType == "activity-box" || bType == "activity") {
            return buildString {
                append("""<div class="geog-activity-box $customCls"$styleAttr><span class="geog-activity-tag">${fmt(b.optString("label", b.optString("title", "Activity")))}</span>""")
                b.optString("body", "").takeIf { it.isNotBlank() }?.let { append("<div>${fmt(it)}</div>") }
                b.optJSONArray("items")?.let { arr -> for (i in 0 until arr.length()) append("""<div style="margin-top:4px;"><b>${i + 1}.</b> ${fmt(itemText(arr.opt(i)))}</div>""") }
                append("$aiBtn</div>")
            }
        }
        if (bType == "geog-objectives" || bType == "objectives-box" || bType == "objectives") {
            return buildString {
                append("""<div class="geog-objectives-box $customCls"$styleAttr><span class="geog-objectives-title">${fmt(b.optString("title", "Objectives"))}</span>""")
                b.optString("subtitle", "").takeIf { it.isNotBlank() }?.let { append("""<div style="margin-bottom:8px;font-weight:bold;">${fmt(it)}</div>""") }
                b.optJSONArray("items")?.let { arr -> for (i in 0 until arr.length()) append("""<div class="geog-bullet-item"><div class="geog-bullet-char">➢</div><div>${fmt(itemText(arr.opt(i)))}</div></div>""") }
                append("$aiBtn</div>")
            }
        }
        if (bType == "geog-bullet-list" || bType == "bullet-list") {
            val charMap = mapOf("double-arrow" to "➔", "arrow" to "➢", "dot" to "•", "check" to "✓", "diamond" to "❖", "star" to "★")
            return renderSubjectBullets(b, "geog", charMap[b.optString("bullet", "")] ?: "•", styleAttr, customCls, aiBtn)
        }
        if (bType == "numbered-list" || bType == "ordered-list") return renderNumberedList(b, styleAttr, customCls, aiBtn)
        if (bType == "geog-figure" || bType == "figure" || bType == "graphic" || b.has("url") || b.has("src") || b.has("imageUrl") || b.has("img") || b.has("svgCode")) {
            return renderSubjectFigure(b, "geog-figure", "geog-figure-caption", styleAttr, customCls, bookTitle, aiBtn, "geog-source-line")
        }
        if (bType == "geog-table" || bType == "table" || b.has("rows")) {
            return renderSubjectTable(b, "geog-table", styleAttr, customCls, aiBtn, captionClass = "geog-table-caption", sourceClass = "geog-source-line")
        }
        if (bType == "geog-review-box" || bType == "geog-review-questions" || bType == "review-questions" || bType == "review-box") {
            val qs = b.optJSONArray("items") ?: b.optJSONArray("questions") ?: JSONArray()
            return buildString {
                append("""<div class="geog-review-box $customCls"$styleAttr><div class="geog-review-header">${fmt(b.optString("title", "Review Questions"))}</div>""")
                b.optString("subtitle", "").takeIf { it.isNotBlank() }?.let { append("""<div style="font-style:italic;margin-bottom:8px;">${fmt(it)}</div>""") }
                if (qs.length() > 0) {
                    append("""<div class="geog-review-questions"><ol>""")
                    for (i in 0 until qs.length()) append("<li>${fmt(itemText(qs.opt(i)))}</li>")
                    append("</ol></div>")
                }
                append("$aiBtn</div>")
            }
        }
        if (bType == "geog-footer" || bType == "footer") return """<div class="book-footer univ-footer geog-footer $customCls"$styleAttr><span class="footer-page">${fmt(b.optString("val", b.optString("page", "")))}</span></div>"""
        if (bType == "geog-toc" || bType == "toc") return renderSubjectToc(b, "geog", styleAttr, customCls, aiBtn)
        if (bType == "geog-bib-item" || bType == "bib-item" || bType == "reference-item" || bType == "reference") return """<div class="geog-bib-item $customCls"$styleAttr>${fmt(b.optString("body", b.optString("text", "")))}$aiBtn</div>"""
        if (bType == "geog-cover" || bType == "cover") {
            val art = renderDynamicImg(b.optString("url", b.optString("src", "")), b.optString("svgCode", ""), "Ethiopia Map", "", bookTitle)
            val authors = b.optJSONArray("authors")
            val authHtml = if (authors != null) buildString {
                append("""<div class="geog-cover-authors"><b>Compiled By:</b><ol>""")
                for (i in 0 until authors.length()) append("<li>${fmt(authors.optString(i, ""))}</li>")
                append("</ol></div>")
            } else ""
            return """<div class="geog-cover-container $customCls"$styleAttr>$art<div class="geog-cover-title">${fmt(b.optString("title", "Geography of Ethiopia and The Horn"))}</div>$authHtml<div class="geog-cover-date">${fmt(b.optString("date", "September, 2019"))}</div>$aiBtn</div>"""
        }
        if (bType == "paragraph") return """<div class="univ-p-block $customCls"$styleAttr>${fmt(b.optString("body", b.optString("text", "")))}$aiBtn</div>"""
        return null
    }

    // -------------------------------------------------------------------------
    // 10. INCLUSIVENESS (SNIE 1012 / INCL 1012)
    // -------------------------------------------------------------------------
    private fun renderSnie(b: JSONObject, bType: String, styleAttr: String, customCls: String, bookTitle: String, aiBtn: String): String? {
        if (bType == "snie-top-header" || bType == "top-header") return """<div class="snie-top-header $customCls"$styleAttr>${fmt(b.optString("title", b.optString("body", "")))}</div>"""
        if (bType == "snie-chapter-header" || bType == "chapter-header") return """<div class="snie-chapter-title $customCls"$styleAttr>${fmt(b.optString("title", b.optString("body", "")))}$aiBtn</div>"""
        if (bType == "snie-sub-header" || bType == "sub-header" || bType == "header") return """<div class="snie-sub-header level-${b.optInt("level", 1)} $customCls"$styleAttr>${fmt(b.optString("body", b.optString("title", "")))}$aiBtn</div>"""
        if (bType == "snie-brainstorm" || bType == "brainstorming-box") {
            return buildString {
                append("""<div class="snie-brainstorm-box $customCls"$styleAttr><span class="snie-brainstorm-title">${fmt(b.optString("title", "Brainstorming Questions"))}</span>""")
                b.optString("body", "").takeIf { it.isNotBlank() }?.let { append("<div>${fmt(it)}</div>") }
                b.optJSONArray("items")?.let { arr ->
                    for (i in 0 until arr.length()) {
                        val prefixNum = if (b.optBoolean("numbered", false)) "<b>${i + 1}. </b>" else "▪ "
                        append("""<div style="margin-top:4px;">$prefixNum${fmt(itemText(arr.opt(i)))}</div>""")
                    }
                }
                append("$aiBtn</div>")
            }
        }
        if (bType == "snie-activity" || bType == "activity-box" || bType == "activity") {
            return buildString {
                append("""<div class="snie-activity-box $customCls"$styleAttr><span class="snie-activity-tag">${fmt(b.optString("label", b.optString("title", "Activities")))}</span>""")
                b.optString("body", "").takeIf { it.isNotBlank() }?.let { append("""<div style="margin-bottom:6px;">${fmt(it)}</div>""") }
                b.optJSONArray("items")?.let { arr -> for (i in 0 until arr.length()) append("""<div style="margin-top:4px;"><b>${i + 1}.</b> ${fmt(itemText(arr.opt(i)))}</div>""") }
                append("$aiBtn</div>")
            }
        }
        if (bType == "snie-reflection" || bType == "reflection-box" || bType == "reflection") {
            val bul = b.optString("bullet", "")
            return buildString {
                append("""<div class="snie-reflection-box $customCls"$styleAttr><span class="snie-reflection-title">${fmt(b.optString("title", "Reflection activities:"))}</span>""")
                b.optString("body", "").takeIf { it.isNotBlank() }?.let { append("<div>${fmt(it)}</div>") }
                b.optJSONArray("items")?.let { arr ->
                    for (i in 0 until arr.length()) append("""<div style="margin-top:4px;">${if (bul.isNotBlank()) "${fmt(bul)} " else "• "}${fmt(itemText(arr.opt(i)))}</div>""")
                }
                append("$aiBtn</div>")
            }
        }
        if (bType == "snie-bullet-list" || bType == "bullet-list") {
            val charMap = mapOf("check" to "✓", "check-alt" to "✓", "dot" to "•", "dot-alt" to "•", "square" to "▪", "square-alt" to "▪", "dash" to "-", "diamond" to "❖")
            val bul = b.optString("bullet", "")
            val noBul = b.optBoolean("noBullet", false) || bul == "none"
            return renderSubjectBullets(b, "snie", charMap[bul] ?: "•", styleAttr, customCls, aiBtn, noBul)
        }
        if (bType == "numbered-list" || bType == "ordered-list") return renderNumberedList(b, styleAttr, customCls, aiBtn)
        if (bType == "snie-figure" || bType == "figure" || bType == "graphic" || b.has("url") || b.has("src") || b.has("imageUrl") || b.has("img") || b.has("svgCode")) {
            return renderSubjectFigure(b, "snie-figure", "snie-figure-caption", styleAttr, customCls, bookTitle, aiBtn)
        }
        if (bType == "snie-table" || bType == "table" || b.has("rows")) return renderSubjectTable(b, "snie-table", styleAttr, customCls, aiBtn)
        if (bType == "snie-footer" || bType == "footer") return """<div class="book-footer univ-footer snie-footer $customCls"$styleAttr><span class="footer-page">${fmt(b.optString("val", b.optString("page", "")))}</span></div>"""
        if (bType == "snie-toc" || bType == "toc") return renderSubjectToc(b, "snie", styleAttr, customCls, aiBtn)
        if (bType == "snie-summary" || bType == "chapter-summary" || bType == "summary") {
            return buildString {
                append("""<div class="snie-summary-box $customCls"$styleAttr><div class="snie-summary-header">${fmt(b.optString("title", "Chapter Summary"))}</div>""")
                b.optString("body", "").takeIf { it.isNotBlank() }?.let { append("<div>${fmt(it)}</div>") }
                b.optJSONArray("items")?.let { arr -> for (i in 0 until arr.length()) append("""<div class="snie-bullet-item"><div class="snie-bullet-char">•</div><div>${fmt(itemText(arr.opt(i)))}</div></div>""") }
                append("$aiBtn</div>")
            }
        }
        if (bType == "snie-cover" || bType == "cover") {
            val authors = b.optJSONArray("authors")
            val authHtml = if (authors != null) buildString {
                append("""<div class="snie-cover-authors-box"><div class="snie-cover-authors-title">Developed By:</div><ol class="snie-cover-authors-list">""")
                for (i in 0 until authors.length()) append("<li>${fmt(authors.optString(i, ""))}</li>")
                append("</ol></div>")
            } else ""
            return """<div class="snie-cover-container $customCls"$styleAttr><div><div class="snie-cover-title">${fmt(b.optString("title", "Inclusiveness"))}</div><div class="snie-cover-subtitle">${fmt(b.optString("subtitle", "A Course for Higher Education of all Disciplines"))}</div></div>$authHtml<div style="margin-top:auto;width:100%;"><div style="font-weight:bold;font-size:15px;margin-bottom:40px;">${fmt(b.optString("editor", "Editor: Alemayehu Teklemariam (PhD) Associate Professor, AAU"))}</div><div style="font-weight:bold;font-size:15px;">${fmt(b.optString("date", "January 2020"))}</div></div>$aiBtn</div>"""
        }
        if (bType == "paragraph") return """<div class="univ-p-block $customCls"$styleAttr>${fmt(b.optString("body", b.optString("text", "")))}$aiBtn</div>"""
        return null
    }

    // -------------------------------------------------------------------------
    // 11. ECONOMICS (ECON 1011)
    // -------------------------------------------------------------------------
    private fun renderEcon(b: JSONObject, bType: String, styleAttr: String, customCls: String, bookTitle: String, aiBtn: String): String? {
        if (bType == "econ-chapter-header" || bType == "chapter-header") {
            val num = b.optString("number", "")
            return """<div class="econ-chapter-title $customCls"$styleAttr>${if (num.isNotBlank()) """<span class="econ-chapter-num">Chapter ${esc(num)}</span>""" else ""}${fmt(b.optString("title", b.optString("body", "")))}$aiBtn</div>"""
        }
        if (bType == "econ-sub-header" || bType == "sub-header" || bType == "header") return """<div class="econ-sub-header level-${b.optInt("level", 1)} $customCls"$styleAttr>${fmt(b.optString("body", b.optString("title", "")))}$aiBtn</div>"""
        if (bType == "econ-prompt" || bType == "econ-prompt-box" || bType == "activity-box" || bType == "prompt-box" || bType == "activity") {
            return buildString {
                append("""<div class="econ-prompt-box $customCls"$styleAttr>""")
                b.optString("title", "").takeIf { it.isNotBlank() }?.let { append("""<span class="econ-prompt-title">${fmt(it)}</span>""") }
                b.optString("body", "").takeIf { it.isNotBlank() }?.let { append("""<div class="econ-prompt-item">${fmt(it)}</div>""") }
                b.optJSONArray("items")?.let { arr ->
                    val showNum = b.optBoolean("numbered", true) && arr.length() > 1
                    for (i in 0 until arr.length()) append("""<div class="econ-prompt-item">${if (showNum) "<b>${i + 1}. </b>" else ""}${fmt(itemText(arr.opt(i)))}</div>""")
                }
                append("$aiBtn</div>")
            }
        }
        if (bType == "econ-objectives" || bType == "objectives-box" || bType == "objectives") {
            val sub = b.optString("subtitle", b.optString("prompt", ""))
            return buildString {
                append("""<div class="econ-objectives-box $customCls"$styleAttr><span class="econ-objectives-title">${fmt(b.optString("title", "Chapter objectives"))}</span>""")
                if (sub.isNotBlank()) append("""<span class="econ-objectives-sub">${fmt(sub)}</span>""")
                b.optJSONArray("items")?.let { arr ->
                    for (i in 0 until arr.length()) append("""<div class="econ-bullet-item"><div class="econ-bullet-char">➢</div><div>${fmt(itemText(arr.opt(i)))}</div></div>""")
                }
                append("$aiBtn</div>")
            }
        }
        if (bType == "econ-compare-box" || bType == "compare-grid") {
            val c1 = b.optJSONArray("col1Items") ?: JSONArray()
            val c2 = b.optJSONArray("col2Items") ?: JSONArray()
            return buildString {
                append("""<div class="$customCls"$styleAttr><table class="econ-compare-grid"><tbody><tr><th>${fmt(b.optString("col1Header", "Microeconomics"))}</th><th>${fmt(b.optString("col2Header", "Macroeconomics"))}</th></tr><tr><td>""")
                for (i in 0 until c1.length()) append("""<div class="econ-bullet-item"><div class="econ-bullet-char">❖</div><div>${fmt(itemText(c1.opt(i)))}</div></div>""")
                append("</td><td>")
                for (i in 0 until c2.length()) append("""<div class="econ-bullet-item"><div class="econ-bullet-char">❖</div><div>${fmt(itemText(c2.opt(i)))}</div></div>""")
                append("</td></tr></tbody></table>")
                b.optString("note", "").takeIf { it.isNotBlank() }?.let { append("""<div style="font-style:italic;margin-top:8px;font-size:14.5px;"><b>Note:</b> ${fmt(it)}</div>""") }
                append("$aiBtn</div>")
            }
        }
        if (bType == "econ-identity" || bType == "econ-identity-box" || bType == "identity-box") return """<div class="econ-identity-box $customCls"$styleAttr>${fmt(b.optString("body", b.optString("text", "")))}$aiBtn</div>"""
        if (bType == "econ-proof" || bType == "proof-block") {
            return buildString {
                append("""<div class="econ-proof-block $customCls"$styleAttr><span class="econ-proof-header">${fmt(b.optString("title", "Proof"))}</span>""")
                b.optString("body", "").takeIf { it.isNotBlank() }?.let { append("<div>${fmt(it)}</div>") }
                b.optJSONArray("steps")?.let { arr -> for (i in 0 until arr.length()) append("""<div style="margin-top:4px;">${fmt(arr.optString(i, ""))}</div>""") }
                append("$aiBtn</div>")
            }
        }
        if (bType == "econ-equation" || bType == "equation") return """<div class="econ-equation-box $customCls"$styleAttr>${fmt(b.optString("body", b.optString("equation", "")))}$aiBtn</div>"""
        if (bType == "econ-bullet-list" || bType == "bullet-list") {
            val charMap = mapOf("hand" to "✍", "write" to "✍", "diamond" to "❖", "diamond-alt" to "❖", "arrow" to "➢", "arrow-alt" to "➢", "check" to "✓", "check-alt" to "✓", "dot" to "•", "dot-alt" to "•", "pointer" to "➔", "circle" to "○")
            return renderSubjectBullets(b, "econ", charMap[b.optString("bullet", "")] ?: "•", styleAttr, customCls, aiBtn)
        }
        if (bType == "numbered-list" || bType == "ordered-list") return renderNumberedList(b, styleAttr, customCls, aiBtn)
        if (bType == "econ-figure" || bType == "figure" || bType == "graphic" || b.has("url") || b.has("src") || b.has("imageUrl") || b.has("img") || b.has("svgCode")) {
            return renderSubjectFigure(b, "econ-figure", "econ-figure-caption", styleAttr, customCls, bookTitle, aiBtn)
        }
        if (bType == "econ-table" || bType == "table" || b.has("rows")) {
            val shaded = if (b.optBoolean("shaded", false)) "shaded-header" else ""
            return renderSubjectTable(b, "econ-table $shaded", styleAttr, customCls, aiBtn)
        }
        if (bType == "econ-footer" || bType == "footer") return """<div class="book-footer univ-footer econ-footer $customCls"$styleAttr><span class="footer-page">${fmt(b.optString("val", b.optString("page", "")))}</span></div>"""
        if (bType == "econ-toc" || bType == "toc") return renderSubjectToc(b, "econ", styleAttr, customCls, aiBtn)
        if (bType == "econ-summary" || bType == "chapter-summary" || bType == "summary") {
            return buildString {
                append("""<div class="econ-summary-box $customCls"$styleAttr><div class="econ-summary-header">${fmt(b.optString("title", "Chapter summary"))}</div>""")
                b.optString("body", "").takeIf { it.isNotBlank() }?.let { append("<div>${fmt(it)}</div>") }
                b.optJSONArray("items")?.let { arr -> for (i in 0 until arr.length()) append("""<div class="econ-bullet-item"><div class="econ-bullet-char">•</div><div>${fmt(itemText(arr.opt(i)))}</div></div>""") }
                append("$aiBtn</div>")
            }
        }
        if (bType == "econ-review" || bType == "review-questions") {
            fun renderOl(qs: JSONArray): String = buildString {
                append("<ol>")
                for (i in 0 until qs.length()) {
                    val qObj = qs.optJSONObject(i)
                    if (qObj != null) {
                        append("<li>${fmt(qObj.optString("text", qObj.optString("question", "")))}")
                        qObj.optJSONArray("subItems")?.let { subs ->
                            append("""<ol class="econ-review-subquestions">""")
                            for (s in 0 until subs.length()) append("<li>${fmt(subs.optString(s, ""))}</li>")
                            append("</ol>")
                        }
                        append("</li>")
                    } else append("<li>${fmt(qs.optString(i, ""))}</li>")
                }
                append("</ol>")
            }
            return buildString {
                append("""<div class="econ-review-box $customCls"$styleAttr><div class="econ-review-header">${fmt(b.optString("title", "Review questions"))}</div><div class="econ-review-questions">""")
                val secs = b.optJSONArray("sections")
                if (secs != null) {
                    for (i in 0 until secs.length()) {
                        val s = secs.optJSONObject(i) ?: continue
                        s.optString("title", "").takeIf { it.isNotBlank() }?.let { append("""<div class="econ-review-section-title">${fmt(it)}</div>""") }
                        s.optJSONArray("questions")?.let { append(renderOl(it)) }
                    }
                } else {
                    (b.optJSONArray("questions") ?: b.optJSONArray("items"))?.let { append(renderOl(it)) }
                }
                append("</div>$aiBtn</div>")
            }
        }
        if (bType == "econ-bib-item" || bType == "suggested-reading" || bType == "reference-item" || bType == "reference") return """<div class="econ-bib-item $customCls"$styleAttr>• ${fmt(b.optString("body", b.optString("text", "")))}$aiBtn</div>"""
        if (bType == "econ-cover" || bType == "cover") return """<div class="econ-cover-container $customCls"$styleAttr><div></div><div class="econ-cover-title">${fmt(b.optString("title", "Introduction to Economics"))}</div><div class="econ-cover-date">${fmt(b.optString("date", "September 2019"))}</div>$aiBtn</div>"""
        if (bType == "paragraph") return """<div class="univ-p-block $customCls"$styleAttr>${fmt(b.optString("body", b.optString("text", "")))}$aiBtn</div>"""
        return null
    }

    // -------------------------------------------------------------------------
    // 12. GENERAL BIOLOGY (BIOL 1012)
    // -------------------------------------------------------------------------
    private fun renderBiol(b: JSONObject, bType: String, styleAttr: String, customCls: String, bookTitle: String, aiBtn: String): String? {
        if (bType == "biol-chapter-header" || bType == "chapter-header") {
            val num = b.optString("number", "")
            return """<div class="biol-chapter-title $customCls"$styleAttr>${if (num.isNotBlank()) "Chapter $num<br />" else ""}${fmt(b.optString("title", b.optString("body", "")))}$aiBtn</div>"""
        }
        if (bType == "biol-sub-header" || bType == "sub-header" || bType == "header") return """<div class="biol-sub-header level-${b.optInt("level", 1)} $customCls"$styleAttr>${fmt(b.optString("body", b.optString("title", "")))}$aiBtn</div>"""
        if (bType == "biol-prompt-bar" || bType == "prompt-bar" || bType == "inline-prompt") return """<div class="biol-prompt-bar $customCls"$styleAttr>${fmt(b.optString("title", b.optString("body", b.optString("text", ""))))}$aiBtn</div>"""
        if (bType == "biol-arrow-box" || bType == "arrow-box" || bType == "arrow-callout") {
            val blue = if (b.optString("theme", "") == "blue") "blue-theme" else ""
            return buildString {
                append("""<div class="biol-arrow-box $blue $customCls"$styleAttr>""")
                b.optString("title", "").takeIf { it.isNotBlank() }?.let { append("""<span class="biol-arrow-title">${fmt(it)}</span>""") }
                b.optString("body", "").takeIf { it.isNotBlank() }?.let { append("<div>${fmt(it)}</div>") }
                b.optJSONArray("items")?.let { arr -> for (i in 0 until arr.length()) append("""<div class="biol-bullet-item"><div class="biol-bullet-char">➢</div><div>${fmt(itemText(arr.opt(i)))}</div></div>""") }
                append("$aiBtn</div>")
            }
        }
        if (bType == "biol-pill-box" || bType == "pill-box" || bType == "oval-box") {
            return buildString {
                append("""<div class="biol-pill-box $customCls"$styleAttr>""")
                b.optString("title", "").takeIf { it.isNotBlank() }?.let { append("""<span class="biol-pill-title">${fmt(it)}</span>""") }
                b.optString("body", "").takeIf { it.isNotBlank() }?.let { append("<div>${fmt(it)}</div>") }
                b.optJSONArray("items")?.let { arr -> for (i in 0 until arr.length()) append("""<div style="margin-top:4px;"><b>${i + 1}.</b> ${fmt(itemText(arr.opt(i)))}</div>""") }
                append("$aiBtn</div>")
            }
        }
        if (bType == "biol-banner-box" || bType == "banner-box") {
            val clr = b.optString("color", b.optString("theme", "blue"))
            return buildString {
                append("""<div class="biol-banner-box $customCls"$styleAttr><div class="biol-banner-header $clr">${fmt(b.optString("title", b.optString("label", "")))}</div><div class="biol-banner-body">""")
                b.optString("body", "").takeIf { it.isNotBlank() }?.let { append("<div>${fmt(it)}</div>") }
                b.optJSONArray("items")?.let { arr -> for (i in 0 until arr.length()) append("""<div class="biol-bullet-item"><div class="biol-bullet-char">➢</div><div>${fmt(itemText(arr.opt(i)))}</div></div>""") }
                append("</div>$aiBtn</div>")
            }
        }
        if (bType == "biol-remember" || bType == "biol-remember-box" || bType == "remember-box") {
            return buildString {
                append("""<div class="biol-remember-box $customCls"$styleAttr>""")
                b.optString("title", "").takeIf { it.isNotBlank() }?.let { append("""<span class="biol-remember-title">${fmt(it)}</span>""") }
                b.optString("body", "").takeIf { it.isNotBlank() }?.let { append("<div>${fmt(it)}</div>") }
                b.optJSONArray("items")?.let { arr -> for (i in 0 until arr.length()) append("""<div style="margin-top:4px;">${fmt(itemText(arr.opt(i)))}</div>""") }
                append("$aiBtn</div>")
            }
        }
        if (bType == "biol-author-box" || bType == "author-box" || bType == "prepared-by") {
            return buildString {
                append("""<div class="biol-author-box $customCls"$styleAttr><span class="biol-author-title">${fmt(b.optString("title", "Prepared By:"))}</span>""")
                b.optJSONArray("authors")?.let { arr ->
                    append("""<ul style="margin:6px 0;padding-left:20px;">""")
                    for (i in 0 until arr.length()) append("""<li style="margin-bottom:4px;">${fmt(arr.optString(i, ""))}</li>""")
                    append("</ul>")
                } ?: b.optString("body", "").takeIf { it.isNotBlank() }?.let { append("<div>${fmt(it)}</div>") }
                append("$aiBtn</div>")
            }
        }
        if (bType == "biol-selftest" || bType == "biol-selftest-box" || bType == "biol-activity" || bType == "biol-activity-box" || bType == "activity-box" || bType == "activity") {
            val isAct = bType.contains("activity")
            val cls = if (isAct) "biol-activity-box" else "biol-selftest-box"
            val tCls = if (isAct) "biol-activity-tag" else "biol-selftest-title"
            val defT = if (isAct) "Activity" else "Self test:-"
            return buildString {
                append("""<div class="$cls $customCls"$styleAttr><span class="$tCls">${fmt(b.optString("label", b.optString("title", defT)))}</span>""")
                b.optString("body", "").takeIf { it.isNotBlank() }?.let { append("<div>${fmt(it)}</div>") }
                b.optJSONArray("items")?.let { arr -> for (i in 0 until arr.length()) append("""<div style="margin-top:4px;"><b>${i + 1}.</b> ${fmt(itemText(arr.opt(i)))}</div>""") }
                append("$aiBtn</div>")
            }
        }
        if (bType == "biol-summary" || bType == "biol-summary-box" || bType == "summary") {
            return buildString {
                append("""<div class="biol-summary-box $customCls"$styleAttr><span class="biol-summary-title">${fmt(b.optString("title", "Summary"))}</span>""")
                b.optString("body", "").takeIf { it.isNotBlank() }?.let { append("<div>${fmt(it)}</div>") }
                b.optJSONArray("items")?.let { arr -> for (i in 0 until arr.length()) append("""<div class="biol-bullet-item"><div class="biol-bullet-char">✓</div><div>${fmt(itemText(arr.opt(i)))}</div></div>""") }
                append("$aiBtn</div>")
            }
        }
        if (bType == "biol-tips" || bType == "biol-tips-box") {
            return buildString {
                append("""<div class="biol-tips-box $customCls"$styleAttr><span class="biol-tips-title">${fmt(b.optString("title", "Scientific Tips!!"))}</span>""")
                b.optString("body", "").takeIf { it.isNotBlank() }?.let { append("<div>${fmt(it)}</div>") }
                b.optJSONArray("items")?.let { arr -> for (i in 0 until arr.length()) append("""<div style="margin-bottom:8px;line-height:1.5;">${fmt(itemText(arr.opt(i)))}</div>""") }
                append("$aiBtn</div>")
            }
        }
        if (bType == "biol-note" || bType == "biol-note-box" || bType == "note-box") return """<div class="biol-note-box $customCls"$styleAttr><span class="biol-note-title">${fmt(b.optString("title", "Note that:"))}</span>${fmt(b.optString("body", ""))}$aiBtn</div>"""
        if (bType == "biol-equation" || bType == "equation") return """<div class="biol-equation-box $customCls"$styleAttr>${fmt(b.optString("body", b.optString("equation", b.optString("text", ""))))}$aiBtn</div>"""
        if (bType == "biol-bullet-list" || bType == "bullet-list") {
            val charMap = mapOf("check" to "✓", "check2" to "✓", "arrow" to "➢", "arrow2" to "➢", "right-arrow" to "➔", "dot" to "•", "dot2" to "•", "square" to "▪", "square2" to "▪", "diamond" to "❖", "diamond2" to "❖", "pointer" to "☞", "write" to "✍")
            return renderSubjectBullets(b, "biol", charMap[b.optString("bullet", "")] ?: "•", styleAttr, customCls, aiBtn)
        }
        if (bType == "numbered-list" || bType == "ordered-list") return renderNumberedList(b, styleAttr, customCls, aiBtn)
        if (bType == "biol-figure" || bType == "figure" || bType == "graphic" || b.has("url") || b.has("src") || b.has("imageUrl") || b.has("img") || b.has("svgCode")) {
            return renderSubjectFigure(b, "biol-figure", "biol-figure-caption", styleAttr, customCls, bookTitle, aiBtn)
        }
        if (bType == "biol-table" || bType == "table" || b.has("rows")) return renderSubjectTable(b, "biol-table", styleAttr, customCls, aiBtn)
        if (bType == "biol-footer" || bType == "footer") return """<div class="book-footer univ-footer biol-footer $customCls"$styleAttr><span class="footer-page">${fmt(b.optString("val", b.optString("page", "")))}</span></div>"""
        if (bType == "biol-toc" || bType == "toc") return renderSubjectToc(b, "biol", styleAttr, customCls, aiBtn)
        if (bType == "biol-review" || bType == "biol-review-box" || bType == "review-questions") {
            val qs = b.optJSONArray("questions") ?: b.optJSONArray("items") ?: JSONArray()
            return buildString {
                append("""<div class="biol-review-box $customCls"$styleAttr><div class="biol-review-header">${fmt(b.optString("title", "Chapter Review Questions"))}</div><div class="biol-review-questions"><ol>""")
                for (i in 0 until qs.length()) append("<li>${fmt(itemText(qs.opt(i)))}</li>")
                append("</ol></div>$aiBtn</div>")
            }
        }
        if (bType == "biol-cover" || bType == "cover") {
            val authors = b.optJSONArray("authors")
            val authHtml = if (authors != null) buildString {
                append("""<div class="biol-cover-authors-box"><div class="biol-cover-authors-title">Prepared By:</div><ul class="biol-cover-authors-list">""")
                for (i in 0 until authors.length()) append("<li>${fmt(authors.optString(i, ""))}</li>")
                append("</ul></div>")
            } else ""
            val ov = b.optString("overview", "").takeIf { it.isNotBlank() }?.let {
                """<div class="biol-cover-overview"><div style="font-weight:bold;font-size:16px;margin-bottom:8px;text-transform:uppercase;color:#000;">MODULE OVERVIEW</div><div>${fmt(it)}</div></div>"""
            } ?: ""
            return """<div class="biol-cover-container $customCls"$styleAttr><div><div class="biol-cover-title">${fmt(b.optString("title", "Module for General Biology (Biol. 1012)"))}</div><div class="biol-cover-institution">${fmt(b.optString("institution", "Ministry of Science and Higher Education"))}</div><div style="font-style:italic;">${fmt(b.optString("date", "November, 2019 - Addis Ababa Ethiopia"))}</div></div>$authHtml$ov$aiBtn</div>"""
        }
        if (bType == "paragraph") return """<div class="univ-p-block $customCls"$styleAttr>${fmt(b.optString("body", b.optString("text", "")))}$aiBtn</div>"""
        return null
    }

    // -------------------------------------------------------------------------
    // 13. GENERAL CHEMISTRY (CHEM 1012)
    // -------------------------------------------------------------------------
    private fun renderChem(b: JSONObject, bType: String, styleAttr: String, customCls: String, bookTitle: String, aiBtn: String): String? {
        if (bType == "chem-chapter-header" || bType == "chapter-header") {
            val num = b.optString("number", "")
            return """<div class="chem-chapter-title $customCls"$styleAttr>${if (num.isNotBlank()) "CHAPTER $num<br />" else ""}${fmt(b.optString("title", b.optString("body", "")))}$aiBtn</div>"""
        }
        if (bType == "chem-sub-header" || bType == "sub-header" || bType == "header") return """<div class="chem-sub-header level-${b.optInt("level", 1)} $customCls"$styleAttr>${fmt(b.optString("body", b.optString("title", "")))}$aiBtn</div>"""
        if (bType == "chem-check-learning" || bType == "check-learning") {
            return buildString {
                append("""<div class="chem-check-learning-box $customCls"$styleAttr><span class="chem-check-learning-title">✍ Check Your Learning</span>""")
                b.optString("prompt", b.optString("body", "")).takeIf { it.isNotBlank() }?.let { append("""<div style="margin-bottom:6px;text-align:justify;">${fmt(it)}</div>""") }
                b.optJSONArray("items")?.let { arr ->
                    val hideLbl = b.optBoolean("itemLabels", false)
                    val letters = b.optBoolean("letters", false)
                    for (i in 0 until arr.length()) {
                        val lbl = if (hideLbl) "" else if (letters) "(${'a' + i}) " else "<b>${i + 1}. </b>"
                        append("""<div style="margin-top:6px;text-align:justify;line-height:1.45;">$lbl${fmt(itemText(arr.opt(i)))}</div>""")
                    }
                }
                append("$aiBtn</div>")
            }
        }
        if (bType == "chem-example" || bType == "example") {
            val stepsHtml = b.optJSONArray("steps")?.let { arr ->
                buildString { for (i in 0 until arr.length()) append("""<div style="margin-top:6px;"><b>Step ${i + 1}:</b> ${fmt(arr.optString(i, ""))}</div>""") }
            } ?: ""
            val solHtml = b.optString("solution", "").takeIf { it.isNotBlank() }?.let {
                """<div class="chem-example-solution"><span class="chem-example-solution-title">Solution</span>${fmt(it)}</div>"""
            } ?: ""
            if (b.optBoolean("continuation", false)) {
                return """<div class="chem-example-box continuation $customCls"$styleAttr><div class="chem-example-content">${b.optString("body", "").takeIf { it.isNotBlank() }?.let { """<div class="chem-example-body">${fmt(it)}</div>""" } ?: ""}$stepsHtml$solHtml</div>$aiBtn</div>"""
            }
            if (b.optBoolean("headerBar", false)) {
                val sub = b.optString("subtitle", "")
                return """<div class="chem-example-box $customCls"$styleAttr><div class="chem-example-header-bar"><div class="chem-example-title">${fmt(b.optString("title", "Example"))}</div>${if (sub.isNotBlank()) """<div class="chem-example-subtitle">${fmt(sub)}</div>""" else ""}</div><div class="chem-example-content">${b.optString("body", "").takeIf { it.isNotBlank() }?.let { """<div class="chem-example-body">${fmt(it)}</div>""" } ?: ""}$stepsHtml$solHtml</div>$aiBtn</div>"""
            }
            val sub = b.optString("subtitle", "")
            return """<div class="chem-example-box $customCls"$styleAttr><div class="chem-example-header">${fmt(b.optString("title", "Example"))}</div>${if (sub.isNotBlank()) """<div style="font-weight:bold;padding:8px 18px 0 18px;">${fmt(sub)}</div>""" else ""}${b.optString("body", "").takeIf { it.isNotBlank() }?.let { """<div class="chem-example-body" style="padding:12px 18px 6px 18px;">${fmt(it)}</div>""" } ?: ""}${if (stepsHtml.isNotBlank()) """<div class="chem-example-body" style="padding:0 18px 10px 18px;">$stepsHtml</div>""" else ""}${solHtml.replace("""class="chem-example-solution"""", """class="chem-example-solution" style="padding:10px 18px 14px 18px;"""")}$aiBtn</div>"""
        }
        if (bType == "chem-everyday" || bType == "everyday") {
            return buildString {
                append("""<div class="chem-everyday-box $customCls"$styleAttr><span class="chem-everyday-title">${fmt(b.optString("title", "CHEMISTRY IN EVERYDAY LIFE"))}</span>""")
                b.optString("subtitle", "").takeIf { it.isNotBlank() }?.let { append("""<span class="chem-everyday-subtitle">${fmt(it)}</span>""") }
                b.optString("body", "").takeIf { it.isNotBlank() }?.let { append("<div>${fmt(it)}</div>") }
                b.optJSONArray("items")?.let { arr -> for (i in 0 until arr.length()) append("""<div class="chem-bullet-item"><div class="chem-bullet-char">▪</div><div>${fmt(itemText(arr.opt(i)))}</div></div>""") }
                append("$aiBtn</div>")
            }
        }
        if (bType == "chem-brainstorm" || bType == "brainstorming-box") {
            return buildString {
                append("""<div class="chem-brainstorm-box $customCls"$styleAttr><span class="chem-brainstorm-title">✍ Brain storming</span>""")
                b.optString("body", "").takeIf { it.isNotBlank() }?.let { append("<div>${fmt(it)}</div>") }
                b.optJSONArray("items")?.let { arr -> for (i in 0 until arr.length()) append("""<div class="chem-bullet-item"><div class="chem-bullet-char">➢</div><div>${fmt(itemText(arr.opt(i)))}</div></div>""") }
                append("$aiBtn</div>")
            }
        }
        if (bType == "chem-note-box" || bType == "note-box") {
            val t = b.optString("title", "")
            return """<div class="chem-note-box $customCls"$styleAttr>${if (t.isNotBlank()) "<b>${fmt(t)} </b>" else ""}${fmt(b.optString("body", b.optString("text", "")))}$aiBtn</div>"""
        }
        if (bType == "chem-callout-box" || bType == "callout-box") {
            val t = b.optString("title", "")
            return """<div class="chem-callout-box $customCls"$styleAttr>${if (t.isNotBlank()) """<div style="font-weight:bold;margin-bottom:4px;">${fmt(t)}</div>""" else ""}${fmt(b.optString("body", b.optString("text", "")))}$aiBtn</div>"""
        }
        if (bType == "chem-equation" || bType == "equation") {
            val boxed = if (b.optBoolean("boxed", false)) "boxed" else ""
            return """<div class="chem-equation-box $boxed $customCls"$styleAttr>${fmt(b.optString("body", b.optString("equation", "")))}$aiBtn</div>"""
        }
        if (bType == "chem-factor-chain" || bType == "factor-chain" || bType == "dimensional-analysis") {
            val chain = b.optJSONArray("chain")
            if (chain != null) {
                return buildString {
                    append("""<div class="chem-factor-chain $customCls"$styleAttr>""")
                    for (i in 0 until chain.length()) {
                        val obj = chain.optJSONObject(i)
                        val isOp = obj?.optBoolean("op", false) == true
                        val txt = obj?.optString("text", "") ?: chain.optString(i, "")
                        append("""<span class="${if (isOp) "chem-factor-op" else "chem-factor-term"}">${fmt(txt)}</span>""")
                    }
                    append("$aiBtn</div>")
                }
            }
            return buildString {
                append("""<div class="chem-factor-chain $customCls"$styleAttr>""")
                b.optString("initial", "").takeIf { it.isNotBlank() }?.let { append("""<div class="chem-factor-term">${fmt(it)}</div>""") }
                b.optJSONArray("factors")?.let { fs ->
                    for (i in 0 until fs.length()) {
                        val f = fs.optJSONObject(i) ?: continue
                        append("""<span class="chem-factor-op">${esc(f.optString("op", "×"))}</span><span class="chem-fraction"><span class="numerator">${fmt(f.optString("top", f.optString("numerator", "")))}</span><span class="denominator">${fmt(f.optString("bot", f.optString("denominator", "")))}</span></span>""")
                    }
                }
                b.optString("result", "").takeIf { it.isNotBlank() }?.let {
                    append("""<span class="chem-factor-op">=</span><div class="chem-factor-term"><b>${fmt(it)}</b></div>""")
                }
                append("$aiBtn</div>")
            }
        }
        if (bType == "chem-orbital-diagram" || bType == "orbital-diagram") {
            val symMap = mapOf("up" to "↑", "down" to "↓", "up-down" to "↑↓", "ud" to "↑↓", "u" to "↑", "d" to "↓", "empty" to "&nbsp;", "" to "&nbsp;")
            val groups = b.optJSONArray("subshells") ?: b.optJSONArray("groups") ?: JSONArray()
            return buildString {
                append("""<div class="chem-orbital-diagram $customCls"$styleAttr>""")
                b.optString("symbol", "").takeIf { it.isNotBlank() }?.let { append("""<div class="chem-orbital-symbol">${fmt(it)}</div>""") }
                for (i in 0 until groups.length()) {
                    val g = groups.optJSONObject(i) ?: continue
                    val boxes = g.optJSONArray("electrons") ?: g.optJSONArray("boxes") ?: JSONArray().put("empty")
                    append("""<div class="chem-orbital-group"><div class="chem-orbital-boxes">""")
                    for (bi in 0 until boxes.length()) {
                        val raw = boxes.optString(bi, "empty")
                        append("""<div class="chem-orbital-box">${symMap[raw] ?: fmt(raw)}</div>""")
                    }
                    append("</div>")
                    g.optString("label", "").takeIf { it.isNotBlank() }?.let { append("""<span class="chem-orbital-label">${fmt(it)}</span>""") }
                    append("</div>")
                }
                append("$aiBtn</div>")
            }
        }
        if (bType == "chem-bullet-list" || bType == "bullet-list") {
            val charMap = mapOf("arrow" to "➢", "check" to "✓", "dot" to "•", "square" to "▪", "diamond" to "❖")
            return renderSubjectBullets(b, "chem", charMap[b.optString("bullet", "")] ?: "•", styleAttr, customCls, aiBtn)
        }
        if (bType == "numbered-list" || bType == "ordered-list") return renderNumberedList(b, styleAttr, customCls, aiBtn)
        if (bType == "chem-figure" || bType == "figure" || bType == "graphic" || b.has("url") || b.has("src") || b.has("imageUrl") || b.has("img") || b.has("svgCode")) {
            return renderSubjectFigure(b, "chem-figure", "chem-figure-caption", styleAttr, customCls, bookTitle, aiBtn)
        }
        if (bType == "chem-table" || bType == "chem-ice-table" || bType == "table" || b.has("rows")) {
            val ice = if (bType == "chem-ice-table" || b.optBoolean("ice", false) || b.optBoolean("isIceTable", false)) "chem-ice-table" else ""
            return renderSubjectTable(b, "chem-table $ice", styleAttr, customCls, aiBtn)
        }
        if (bType == "chem-footer" || bType == "footer") return """<div class="book-footer univ-footer chem-footer $customCls"$styleAttr><span class="footer-page">${fmt(b.optString("val", b.optString("page", "")))}</span></div>"""
        if (bType == "chem-toc" || bType == "toc") return renderSubjectToc(b, "chem", styleAttr, customCls, aiBtn)
        if (bType == "chem-review" || bType == "review-questions") {
            val qs = b.optJSONArray("questions") ?: b.optJSONArray("items") ?: JSONArray()
            return buildString {
                append("""<div class="chem-review-box $customCls"$styleAttr><div class="chem-review-header">${fmt(b.optString("title", "Review Exercise"))}</div>""")
                if (qs.length() > 0) {
                    append("""<div class="chem-review-questions"><ol>""")
                    for (i in 0 until qs.length()) append("<li>${fmt(itemText(qs.opt(i)))}</li>")
                    append("</ol></div>")
                }
                append("$aiBtn</div>")
            }
        }
        if (bType == "chem-cover" || bType == "cover") {
            val art = renderDynamicImg(b.optString("url", b.optString("src", "")), b.optString("svgCode", ""), "Cover Art", "", bookTitle, "max-width:100%;max-height:280px;object-fit:contain;")
            val authors = b.optJSONArray("authors")
            val authHtml = if (authors != null) buildString {
                append("""<div class="chem-cover-authors-box"><div class="chem-cover-authors-title">Prepared By:</div><ul class="chem-cover-authors-list">""")
                for (i in 0 until authors.length()) append("<li>${fmt(authors.optString(i, ""))}</li>")
                append("</ul></div>")
            } else ""
            return """<div class="chem-cover-container $customCls"$styleAttr><div><div class="chem-cover-title">${fmt(b.optString("title", "MODULE FOR GENERAL CHEMISTRY<br>(CHEM.1012)"))}</div><div class="chem-cover-institution">${fmt(b.optString("institution", "Ministry of Science and Higher Education"))}</div></div>$art$authHtml<div class="chem-cover-location"><div>${fmt(b.optString("date", "November, 2019"))}</div><div>${fmt(b.optString("location", "Bishoftu"))}</div></div>$aiBtn</div>"""
        }
        if (bType == "paragraph") return """<div class="univ-p-block $customCls"$styleAttr>${fmt(b.optString("body", b.optString("text", "")))}$aiBtn</div>"""
        return null
    }

    // -------------------------------------------------------------------------
    // 14. GENERAL PHYSICS (PHYS 1011)
    // -------------------------------------------------------------------------
    private fun renderPhys(b: JSONObject, bType: String, styleAttr: String, customCls: String, bookTitle: String, aiBtn: String, renderChildBlock: (JSONObject) -> String): String? {
        if (bType == "phys-chapter-header" || bType == "chapter-header") {
            val num = b.optString("number", "")
            return """<div class="phys-chapter-title $customCls"$styleAttr>${if (num.isNotBlank()) "CHAPTER $num<br />" else ""}${fmt(b.optString("title", b.optString("body", "")))}$aiBtn</div>"""
        }
        if (bType == "phys-sub-header" || bType == "sub-header" || bType == "header") return """<div class="phys-sub-header level-${b.optInt("level", 1)} $customCls"$styleAttr>${fmt(b.optString("body", b.optString("title", "")))}$aiBtn</div>"""
        if (bType == "phys-diagnostic" || bType == "diagnostic-box") {
            return buildString {
                append("""<div class="phys-diagnostic-box $customCls"$styleAttr><span class="phys-diagnostic-title">${fmt(b.optString("title", "Self Diagnostic Test:"))}</span>""")
                b.optString("body", "").takeIf { it.isNotBlank() }?.let { append("<div>${fmt(it)}</div>") }
                b.optJSONArray("items")?.let { arr -> for (i in 0 until arr.length()) append("""<div class="phys-bullet-item"><div class="phys-bullet-char">•</div><div>${fmt(itemText(arr.opt(i)))}</div></div>""") }
                append("$aiBtn</div>")
            }
        }
        if (bType == "phys-activity" || bType == "activity-box" || bType == "activity") {
            val hasBul = b.has("bullet") && b.opt("bullet") != false && b.optString("bullet", "").isNotBlank()
            return buildString {
                append("""<div class="phys-activity-box $customCls"$styleAttr><span class="phys-activity-tag">${fmt(b.optString("label", b.optString("title", "Activities:")))}</span>""")
                b.optString("body", "").takeIf { it.isNotBlank() }?.let { append("<div>${fmt(it)}</div>") }
                b.optJSONArray("items")?.let { arr ->
                    for (i in 0 until arr.length()) {
                        append("""<div class="phys-bullet-item"><div class="phys-bullet-char">${if (hasBul) "•" else ""}</div><div>${if (!hasBul) "<b>${i + 1}. </b>" else ""}${fmt(itemText(arr.opt(i)))}</div></div>""")
                    }
                }
                append("$aiBtn</div>")
            }
        }
        if (bType == "phys-objectives" || bType == "objectives-box" || bType == "objectives") {
            return buildString {
                append("""<div class="phys-objectives-box $customCls"$styleAttr><span class="phys-objectives-title">${fmt(b.optString("title", "Learning Objectives: At the end of this chapter, you will be able to:"))}</span>""")
                b.optString("body", "").takeIf { it.isNotBlank() }?.let { append("<div>${fmt(it)}</div>") }
                b.optJSONArray("items")?.let { arr -> for (i in 0 until arr.length()) append("""<div class="phys-bullet-item"><div class="phys-bullet-char">▪</div><div>${fmt(itemText(arr.opt(i)))}</div></div>""") }
                append("$aiBtn</div>")
            }
        }
        if (bType == "phys-example" || bType == "example") {
            return buildString {
                append("""<div class="phys-example-box $customCls"$styleAttr><span class="phys-example-title">${fmt(b.optString("title", b.optString("label", "Example")))}</span>""")
                b.optString("body", "").takeIf { it.isNotBlank() }?.let { append("<div>${fmt(it)}</div>") }
                b.optString("solution", "").takeIf { it.isNotBlank() }?.let { append("""<span class="phys-solution-title">Solution:</span><div>${fmt(it)}</div>""") }
                b.optJSONArray("steps")?.let { arr -> for (i in 0 until arr.length()) append("""<div style="margin-top:4px;">${fmt(arr.optString(i, ""))}</div>""") }
                append("$aiBtn</div>")
            }
        }
        if (bType == "phys-equation" || bType == "equation" || bType == "equation-row" || b.optBoolean("equationRow", false)) {
            val eqNum = b.optString("eqNum", b.optString("number", b.optString("num", "")))
            val eqBody = b.optString("body", b.optString("equation", b.optString("text", "")))
            return if (eqNum.isNotBlank()) {
                """<div class="phys-equation-box $customCls"$styleAttr><div class="phys-equation-row"><div class="phys-eq-body">${fmt(eqBody)}</div><div class="phys-eq-num">(${fmt(eqNum)})</div></div>$aiBtn</div>"""
            } else """<div class="phys-equation-box $customCls"$styleAttr>${fmt(eqBody)}$aiBtn</div>"""
        }
        if (bType == "phys-bullet-list" || bType == "bullet-list") {
            val charMap = mapOf("square" to "▪", "arrow" to "➢", "arrow2" to "➢", "dot" to "•", "dot2" to "•", "check" to "✓", "diamond" to "❖")
            return renderSubjectBullets(b, "phys", charMap[b.optString("bullet", "")] ?: "▪", styleAttr, customCls, aiBtn)
        }
        if (bType == "numbered-list" || bType == "ordered-list") return renderNumberedList(b, styleAttr, customCls, aiBtn)
        if (bType == "phys-figure" || bType == "figure" || bType == "graphic" || b.has("url") || b.has("src") || b.has("imageUrl") || b.has("img") || b.has("svgCode")) {
            return renderSubjectFigure(b, "phys-figure", "phys-figure-caption", styleAttr, customCls, bookTitle, aiBtn)
        }
        if (bType == "phys-table" || bType == "table" || b.has("rows")) {
            val grid = if (b.optBoolean("gridTheme", false)) "grid-theme" else ""
            return renderSubjectTable(b, "phys-table $grid", styleAttr, customCls, aiBtn)
        }
        if (bType == "phys-footer" || bType == "footer") return """<div class="book-footer univ-footer phys-footer $customCls"$styleAttr><span class="footer-page">${fmt(b.optString("val", b.optString("page", "")))}</span></div>"""
        if (bType == "phys-toc" || bType == "toc") return renderSubjectToc(b, "phys", styleAttr, customCls, aiBtn)
        if (bType == "phys-summary" || bType == "chapter-summary" || bType == "summary") {
            return buildString {
                append("""<div class="phys-summary-box $customCls"$styleAttr><div class="phys-summary-header">${fmt(b.optString("title", "Chapter Summary"))}</div>""")
                b.optString("body", "").takeIf { it.isNotBlank() }?.let { append("<div>${fmt(it)}</div>") }
                b.optJSONArray("items")?.let { arr -> for (i in 0 until arr.length()) append("""<div class="phys-bullet-item"><div class="phys-bullet-char">▪</div><div>${fmt(itemText(arr.opt(i)))}</div></div>""") }
                append("$aiBtn</div>")
            }
        }
        if (bType == "phys-review" || bType == "review-questions") {
            val qs = b.optJSONArray("questions") ?: b.optJSONArray("items") ?: JSONArray()
            return buildString {
                append("""<div class="phys-review-box $customCls"$styleAttr><div class="phys-review-header">${fmt(b.optString("title", "Chapter Review Questions and Problems"))}</div><div class="phys-review-questions"><ol>""")
                for (i in 0 until qs.length()) {
                    val qObj = qs.optJSONObject(i)
                    if (qObj != null) {
                        append("<li>${fmt(qObj.optString("text", qObj.optString("question", "")))}")
                        qObj.optJSONArray("subItems")?.let { subs ->
                            append("""<ol class="phys-review-subquestions">""")
                            for (s in 0 until subs.length()) append("<li>${fmt(subs.optString(s, ""))}</li>")
                            append("</ol>")
                        }
                        append("</li>")
                    } else append("<li>${fmt(qs.optString(i, ""))}</li>")
                }
                append("</ol></div>$aiBtn</div>")
            }
        }
        if (bType == "phys-row-container" || bType == "row-container") {
            val items = b.optJSONArray("items") ?: JSONArray()
            return buildString {
                append("""<div class="phys-row-container $customCls"$styleAttr>""")
                for (i in 0 until items.length()) {
                    items.optJSONObject(i)?.let { append(renderChildBlock(it)) }
                }
                append("</div>")
            }
        }
        if (bType == "phys-cover" || bType == "cover") {
            val art = renderDynamicImg(b.optString("url", b.optString("src", "")), b.optString("svgCode", ""), "Cover Art", "", bookTitle, "max-width:100%;max-height:260px;object-fit:contain;")
            val authors = b.optJSONArray("authors")
            val authHtml = if (authors != null) buildString {
                append("""<div class="phys-cover-authors-box"><div class="phys-cover-authors-title">Prepared By:</div><ul class="phys-cover-authors-list">""")
                for (i in 0 until authors.length()) append("<li>${fmt(authors.optString(i, ""))}</li>")
                append("</ul></div>")
            } else ""
            return """<div class="phys-cover-container $customCls"$styleAttr><div><div class="phys-cover-title">${fmt(b.optString("title", "MODULE<br>FOR<br>GENERAL PHYSICS<br>(Phys 1011)"))}</div></div>$art<div><div class="phys-cover-institution">${fmt(b.optString("institution", "Ministry of Science and Higher Education"))}</div>$authHtml</div><div class="phys-cover-location"><div>${fmt(b.optString("date", "October – 2019"))}</div><div>${fmt(b.optString("location", "Addis Ababa – Ethiopia"))}</div></div>$aiBtn</div>"""
        }
        if (bType == "paragraph") return """<div class="univ-p-block $customCls"$styleAttr>${fmt(b.optString("body", b.optString("text", "")))}$aiBtn</div>"""
        return null
    }

    // -------------------------------------------------------------------------
    // 15. MATHEMATICS (MATH 1011 & MATH 1012)
    // -------------------------------------------------------------------------
    private fun renderMath(b: JSONObject, bType: String, styleAttr: String, customCls: String, bookTitle: String, aiBtn: String): String? {
        val t = Regex("""^(math1011|math1012|maths|math)-""").replaceFirst(bType, "")
        if (t == "chapter-header" || t == "unit-header") {
            val num = b.optString("number", "")
            return """<div class="math-chapter-title $customCls"$styleAttr>${if (num.isNotBlank()) "CHAPTER $num<br />" else ""}${fmt(b.optString("title", b.optString("body", "")))}$aiBtn</div>"""
        }
        if (t == "sub-header" || t == "header") return """<div class="math-sub-header level-${b.optInt("level", 1)} $customCls"$styleAttr>${fmt(b.optString("body", b.optString("title", "")))}$aiBtn</div>"""
        if (t in setOf("def-box", "definition", "theorem", "prop", "proposition", "lemma", "corollary", "property", "axiom")) {
            val accentCls = when (t) {
                "theorem" -> "theorem"
                "prop", "proposition" -> "proposition"
                "lemma" -> "lemma"
                "corollary" -> "corollary"
                else -> ""
            }
            return buildString {
                append("""<div class="math-def-box $accentCls $customCls"$styleAttr>""")
                b.optString("title", "").takeIf { it.isNotBlank() }?.let { append("""<span class="math-def-title">${fmt(it)}</span>""") }
                b.optString("body", "").takeIf { it.isNotBlank() }?.let { append("<div>${fmt(it)}</div>") }
                b.optJSONArray("items")?.let { arr -> for (i in 0 until arr.length()) append("""<div class="math-bullet-item"><div class="math-bullet-char">•</div><div>${fmt(itemText(arr.opt(i)))}</div></div>""") }
                append("$aiBtn</div>")
            }
        }
        if (t == "proof" || t == "proof-box") {
            return buildString {
                append("""<div class="math-proof-box $customCls"$styleAttr><span class="math-proof-header">${fmt(b.optString("title", "Proof:"))}</span>""")
                b.optString("body", "").takeIf { it.isNotBlank() }?.let { append("<div>${fmt(it)}</div>") }
                b.optJSONArray("steps")?.let { arr -> for (i in 0 until arr.length()) append("""<div style="margin-top:4px;">${fmt(arr.optString(i, ""))}</div>""") }
                append("""<span class="math-proof-tombstone">∎</span>$aiBtn</div>""")
            }
        }
        if (t == "matrix" || t == "augmented-matrix" || t == "determinant" || t == "det") {
            val isDet = t == "determinant" || t == "det" || b.optBoolean("det", false)
            val rows = b.optJSONArray("rows") ?: JSONArray()
            val isAug = t == "augmented-matrix" || b.optBoolean("augmented", false) || b.has("partitionCol")
            val firstRowLen = rows.optJSONArray(0)?.length() ?: 0
            val partCol = b.optInt("partitionCol", if (isAug && firstRowLen > 0) firstRowLen - 1 else 0)
            val lbl = b.optString("label", b.optString("name", ""))
            return buildString {
                append("""<div class="math-matrix-container $customCls"$styleAttr>""")
                if (lbl.isNotBlank()) append("""<span style="font-weight:bold;margin-right:8px;font-style:italic;">${fmt(lbl)} = </span>""")
                append("""<div class="math-matrix-wrap ${if (isDet) "det" else ""}"><table class="math-matrix-table"><tbody>""")
                for (r in 0 until rows.length()) {
                    val row = rows.optJSONArray(r) ?: continue
                    append("<tr>")
                    for (c in 0 until row.length()) {
                        val cls = if (partCol > 0 && c + 1 == partCol) "partition-border" else ""
                        val cellObj = row.optJSONObject(c)
                        val txt = cellObj?.optString("text", "") ?: row.opt(c)?.toString().orEmpty()
                        append("""<td class="$cls">${fmt(txt)}</td>""")
                    }
                    append("</tr>")
                }
                append("</tbody></table></div>")
                b.optString("note", "").takeIf { it.isNotBlank() }?.let { append("""<span style="margin-left:8px;font-size:14px;font-style:italic;">${fmt(it)}</span>""") }
                append("$aiBtn</div>")
            }
        }
        if (t == "row-ops" || t == "row-operations" || t == "step-flow" || t == "gauss-jordan") {
            val steps = b.optJSONArray("steps") ?: b.optJSONArray("items") ?: JSONArray()
            return buildString {
                append("""<div class="math-row-ops-flow $customCls"$styleAttr>""")
                for (s in 0 until steps.length()) {
                    val stObj = steps.optJSONObject(s)
                    val opTxt = stObj?.optString("op", stObj.optString("label", "")).orEmpty()
                    val showArrow = s > 0 && stObj != null && (opTxt.isNotBlank() || stObj.optBoolean("arrow", false))
                    if (showArrow) append("""<div class="math-row-op-arrow"><span class="op-label">${fmt(opTxt)}</span><span class="op-symbol">⟶</span></div>""")
                    val mRows = stObj?.optJSONArray("rows") ?: stObj?.optJSONArray("matrix")
                    if (mRows != null) {
                        val isAug = stObj.optBoolean("augmented", b.optBoolean("augmented", false))
                        val firstLen = mRows.optJSONArray(0)?.length() ?: 0
                        val partCol = stObj.optInt("partitionCol", b.optInt("partitionCol", if (isAug && firstLen > 0) firstLen - 1 else 0))
                        append("""<div class="math-matrix-wrap"><table class="math-matrix-table"><tbody>""")
                        for (r in 0 until mRows.length()) {
                            val row = mRows.optJSONArray(r) ?: continue
                            append("<tr>")
                            for (c in 0 until row.length()) {
                                val cls = if (partCol > 0 && c + 1 == partCol) "partition-border" else ""
                                val cellObj = row.optJSONObject(c)
                                append("""<td class="$cls">${fmt(cellObj?.optString("text", "") ?: row.opt(c)?.toString().orEmpty())}</td>""")
                            }
                            append("</tr>")
                        }
                        append("</tbody></table></div>")
                    } else {
                        val rawTxt = stObj?.optString("text", "") ?: steps.optString(s, "")
                        if (rawTxt.isNotBlank()) append("<div>${fmt(rawTxt)}</div>")
                    }
                }
                append("$aiBtn</div>")
            }
        }
        if (t == "system" || t == "linear-system") {
            val eqs = b.optJSONArray("equations") ?: b.optJSONArray("items") ?: JSONArray()
            return buildString {
                append("""<div class="math-system-container $customCls"$styleAttr>""")
                if (b.optBoolean("brace", true)) append("""<div class="math-system-brace">{</div>""")
                append("""<div class="math-system-eqs">""")
                for (i in 0 until eqs.length()) append("<div>${fmt(itemText(eqs.opt(i)))}</div>")
                append("</div>$aiBtn</div>")
            }
        }
        if (t == "sign-chart" || t == "sign-analysis") {
            val rows = b.optJSONArray("rows") ?: JSONArray()
            return buildString {
                append("""<div class="math-sign-chart $customCls"$styleAttr>""")
                b.optString("title", "").takeIf { it.isNotBlank() }?.let { append("""<div style="font-weight:bold;margin-bottom:6px;text-align:center;">${fmt(it)}</div>""") }
                append("""<table style="margin:0 auto;"><tbody>""")
                for (i in 0 until rows.length()) {
                    val r = rows.optJSONObject(i) ?: continue
                    val isAxis = r.optBoolean("axis", r.optBoolean("isAxis", false))
                    append("""<tr class="${if (isAxis) "chart-axis" else ""}">""")
                    r.optString("label", "").takeIf { it.isNotBlank() }?.let { append("""<td class="chart-label">${fmt(it)}</td>""") }
                    val vals = r.optJSONArray("values") ?: r.optJSONArray("signs") ?: JSONArray()
                    for (v in 0 until vals.length()) append("<td>${fmt(vals.optString(v, ""))}</td>")
                    append("</tr>")
                }
                append("</tbody></table>$aiBtn</div>")
            }
        }
        if (t == "exercise-box" || t == "exercise-header" || t == "exercise") return """<div class="math-exercise-box $customCls"$styleAttr>${fmt(b.optString("title", b.optString("body", "Exercise")))}$aiBtn</div>"""
        if (t == "example" || t == "example-box") {
            val solObj = b.optJSONObject("solution")
            val solRows = solObj?.optJSONArray("rows")
            return buildString {
                append("""<div class="math-example-box $customCls"$styleAttr><span class="math-example-title">${fmt(b.optString("title", b.optString("label", "Example")))}</span>""")
                b.optString("body", "").takeIf { it.isNotBlank() }?.let { append("<div>${fmt(it)}</div>") }
                if (solRows != null) {
                    append("""<div style="margin-top:8px;"><b>Solution:</b></div><table class="math-table" style="margin-top:6px;"><tbody>""")
                    for (r in 0 until solRows.length()) {
                        val row = solRows.optJSONArray(r) ?: continue
                        append("<tr>")
                        for (c in 0 until row.length()) append("<td>${fmt(row.optJSONObject(c)?.optString("text", "") ?: row.optString(c, ""))}</td>")
                        append("</tr>")
                    }
                    append("</tbody></table>")
                } else b.optString("solution", "").takeIf { it.isNotBlank() }?.let {
                    append("""<div style="margin-top:8px;"><b>Solution:</b><br />${fmt(it)}</div>""")
                }
                b.optJSONArray("steps")?.let { arr ->
                    append("""<div style="margin-top:6px;">""")
                    for (i in 0 until arr.length()) append("<div><b>Step ${i + 1}:</b> ${fmt(arr.optString(i, ""))}</div>")
                    append("</div>")
                }
                append("$aiBtn</div>")
            }
        }
        if (t == "equation" || t == "formula" || t == "formula-box") return """<div class="math-equation-box $customCls"$styleAttr>${fmt(b.optString("body", b.optString("equation", b.optString("text", ""))))}$aiBtn</div>"""
        if (t == "bullet-list") {
            val charMap = mapOf("star" to "❖", "check" to "✓", "arrow" to "➢", "arrow-alt" to "➢", "dot" to "•", "square" to "▪")
            return renderSubjectBullets(b, "math", charMap[b.optString("bullet", "")] ?: "•", styleAttr, customCls, aiBtn)
        }
        if (t == "numbered-list" || t == "ordered-list") return renderNumberedList(b, styleAttr, customCls, aiBtn)
        if (t == "table" || t == "truth-table" || b.has("rows")) return renderSubjectTable(b, "math-table", styleAttr, customCls, aiBtn)
        if (t == "figure" || t == "diagram" || t == "graph" || t == "graphic" || b.has("url") || b.has("src") || b.has("imageUrl") || b.has("img") || b.has("svgCode")) {
            return renderSubjectFigure(b, "math-figure", "math-figure-caption", styleAttr, customCls, bookTitle, aiBtn)
        }
        if (t == "toc") return renderSubjectToc(b, "math", styleAttr, customCls, aiBtn)
        if (t == "review" || t == "review-questions" || t == "self-check") {
            val qs = b.optJSONArray("questions") ?: b.optJSONArray("items") ?: JSONArray()
            return buildString {
                append("""<div class="math-review-box $customCls"$styleAttr><div class="math-review-header">${fmt(b.optString("title", "Review Exercises"))}</div><div class="math-review-questions"><ol>""")
                for (i in 0 until qs.length()) {
                    val qObj = qs.optJSONObject(i)
                    if (qObj != null) {
                        append("<li>${fmt(qObj.optString("text", qObj.optString("question", "")))}")
                        qObj.optJSONArray("subItems")?.let { subs ->
                            append("""<ol class="math-review-subquestions">""")
                            for (s in 0 until subs.length()) append("<li>${fmt(subs.optString(s, ""))}</li>")
                            append("</ol>")
                        }
                        append("</li>")
                    } else append("<li>${fmt(qs.optString(i, ""))}</li>")
                }
                append("</ol></div>$aiBtn</div>")
            }
        }
        if (t == "footer") return """<div class="book-footer univ-footer math-footer $customCls"$styleAttr><span class="footer-page">${fmt(b.optString("val", b.optString("page", "")))}</span></div>"""
        if (t == "cover") {
            val titleRaw = b.optString("title", "")
            val codeRaw = b.optString("code", "")
            val isSocial = b.optString("theme", "") == "social" || b.optBoolean("socialTheme", false) || titleRaw.lowercase().contains("social") || codeRaw.contains("1011")
            val defTitle = if (isSocial) "Mathematics for Social<br>Sciences" else "Mathematics for Natural<br>Sciences"
            val authorsArr = b.optJSONArray("authors")
            val authHtml = if (authorsArr != null) buildString {
                for (i in 0 until authorsArr.length()) append("<div>${i + 1}. ${fmt(authorsArr.optString(i, ""))}</div>")
            } else fmt(b.optString("authors", ""))
            return """<div class="math-cover-container ${if (isSocial) "social-theme" else ""} $customCls"$styleAttr><div class="math-cover-top">${fmt(b.optString("institution", "MINISTRY OF SCIENCE AND HIGHER EDUCATION"))}</div><div class="math-cover-main"><div class="math-cover-title">${fmt(titleRaw.ifBlank { defTitle })}</div><div class="math-cover-prepared">Prepared by:</div><div class="math-cover-authors">$authHtml</div><div class="math-cover-moshe">MOSHE</div></div><div class="math-cover-grid"><div class="math-cover-maroon"></div><div class="math-cover-teal"></div></div><div class="math-cover-bottom">${fmt(b.optString("date", "SEPTEMBER, 2019"))}</div>$aiBtn</div>"""
        }
        if (t == "paragraph") return """<div class="univ-p-block $customCls"$styleAttr>${fmt(b.optString("body", b.optString("text", "")))}$aiBtn</div>"""
        return null
    }

    // -------------------------------------------------------------------------
    // 16. ENGLISH II (FLEN 1012)
    // -------------------------------------------------------------------------
    private fun renderFlen2(b: JSONObject, bType: String, styleAttr: String, customCls: String, bookTitle: String, aiBtn: String): String? {
        val skipRegex = Regex("""^(?:[0-9]+[.)]|[a-zA-Z][.)]|[•➢✓▪❖\-*]|_{2,}|-{3,})""")
        if (bType == "flen2-unit-header" || bType == "unit-header") return """<div class="flen2-unit-header $customCls"$styleAttr>${fmt(b.optString("title", b.optString("body", "Unit ${b.optString("number", "I")}")))}$aiBtn</div>"""
        if (bType == "flen2-unit-title") return """<div class="flen2-unit-title $customCls"$styleAttr>${fmt(b.optString("title", b.optString("body", "")))}$aiBtn</div>"""
        if (bType == "flen2-chapter-header" || bType == "chapter-header") {
            val num = b.optString("number", "")
            return """<div class="flen2-chapter-title $customCls"$styleAttr>${if (num.isNotBlank()) "Unit $num<br />" else ""}${fmt(b.optString("title", b.optString("body", "")))}$aiBtn</div>"""
        }
        if (bType == "flen2-part-header" || bType == "part-header") {
            val part = b.optString("part", "")
            val title = b.optString("title", b.optString("body", ""))
            val m = if (part.isBlank()) Regex("""^(Part\s+[IVX]+)\s+(.+)$""", RegexOption.IGNORE_CASE).find(title) else null
            return """<div class="flen2-part-header $customCls"$styleAttr>${
                when {
                    part.isNotBlank() && title.isNotBlank() -> "<span>${fmt(part)}</span><span>${fmt(title)}</span>"
                    m != null -> "<span>${fmt(m.groupValues[1])}</span><span>${fmt(m.groupValues[2])}</span>"
                    else -> fmt(title)
                }
            }$aiBtn</div>"""
        }
        if (bType == "flen2-sub-header" || bType == "sub-header" || bType == "header") return """<div class="flen2-sub-header level-${b.optInt("level", 1)} $customCls"$styleAttr>${fmt(b.optString("body", b.optString("title", "")))}$aiBtn</div>"""
        if (bType == "flen2-reading-header" || bType == "reading-title") {
            val auth = b.optString("author", "")
            return """<div class="$customCls"$styleAttr><div class="flen2-reading-header">${fmt(b.optString("title", b.optString("body", "")))}</div>${if (auth.isNotBlank()) """<span class="flen2-reading-author">${fmt(auth)}</span>""" else ""}$aiBtn</div>"""
        }
        if (bType == "flen2-activity" || bType == "flen2-activity-box" || bType == "activity-box" || bType == "activity") {
            val isBoxed = b.optBoolean("boxed", bType == "flen2-activity-box")
            val lineCls = if (b.optBoolean("solid", false)) "flen2-solid-line" else "flen2-dashed-line"
            val numbered = b.optBoolean("numbered", true)
            var qNum = 0
            var iNum = 0
            return buildString {
                append("""<div class="${if (isBoxed) "flen2-activity-box" else "flen2-activity-container"} $customCls"$styleAttr>""")
                b.optString("title", b.optString("label", "")).takeIf { it.isNotBlank() }?.let { append("""<div class="flen2-activity-title">${fmt(it)}</div>""") }
                b.optString("instruction", "").takeIf { it.isNotBlank() }?.let { append("""<div class="flen2-instruction">${fmt(it)}</div>""") }
                b.optString("context", "").takeIf { it.isNotBlank() }?.let { append("""<div style="font-weight:bold;margin-bottom:6px;">${fmt(it)}</div>""") }
                b.optString("body", "").takeIf { it.isNotBlank() }?.let { append("<div>${fmt(it)}</div>") }
                val qs = b.optJSONArray("questions")
                val items = b.optJSONArray("items")
                if (qs != null) {
                    for (i in 0 until qs.length()) {
                        val qObj = qs.optJSONObject(i)
                        val qTxt = qObj?.optString("text", qObj.optString("question", "")) ?: qs.optString(i, "")
                        val skip = !numbered || skipRegex.containsMatchIn(qTxt.trim())
                        if (!skip) qNum++
                        append("""<div class="flen2-activity-item">${if (!skip) "<b>$qNum. </b>" else ""}${fmt(qTxt)}""")
                        qObj?.optJSONArray("options")?.let { opts ->
                            append("""<div style="padding-left:18px;margin-top:4px;">""")
                            for (o in 0 until opts.length()) append("<div>${fmt(opts.optString(o, ""))}</div>")
                            append("</div>")
                        }
                        qObj?.optJSONArray("subItems")?.let { subs ->
                            append("""<div style="padding-left:18px;margin-top:4px;">""")
                            for (s in 0 until subs.length()) append("<div>${fmt(subs.optString(s, ""))}</div>")
                            append("</div>")
                        }
                        append("</div>")
                        val ql = qObj?.optInt("lines", 0) ?: 0
                        val qLCls = if (qObj?.optBoolean("solid", false) == true) "flen2-solid-line" else "flen2-dashed-line"
                        repeat(ql) { append("""<span class="$qLCls"></span>""") }
                    }
                } else if (items != null) {
                    for (i in 0 until items.length()) {
                        val iTxt = itemText(items.opt(i))
                        val skip = !numbered || skipRegex.containsMatchIn(iTxt.trim())
                        if (!skip) iNum++
                        append("""<div class="flen2-activity-item">${if (!skip) "<b>$iNum. </b>" else ""}${fmt(iTxt)}</div>""")
                    }
                }
                repeat(b.optInt("lines", 0)) { append("""<span class="$lineCls"></span>""") }
                append("$aiBtn</div>")
            }
        }
        if (bType == "flen2-note" || bType == "flen2-note-box" || bType == "note-box" || bType == "grammar-note") {
            return buildString {
                append("""<div class="flen2-note-box $customCls"$styleAttr>""")
                if (b.opt("title") != false) append("""<span class="flen2-note-title">${fmt(b.optString("title", "Note"))}</span>""")
                b.optString("body", "").takeIf { it.isNotBlank() }?.let { append("<div>${fmt(it)}</div>") }
                b.optJSONArray("sections")?.let { secs ->
                    for (i in 0 until secs.length()) {
                        val sec = secs.optJSONObject(i) ?: continue
                        sec.optString("title", "").takeIf { it.isNotBlank() }?.let { append("""<span class="flen2-note-subtitle">${fmt(it)}</span>""") }
                        sec.optString("body", "").takeIf { it.isNotBlank() }?.let { append("<div>${fmt(it)}</div>") }
                        sec.optJSONArray("examples")?.let { exs ->
                            append("""<div style="font-weight:bold;font-style:italic;margin-top:6px;">Example:</div>""")
                            for (e in 0 until exs.length()) append("""<div class="flen2-note-example">${fmt(exs.optString(e, ""))}</div>""")
                        }
                    }
                }
                b.optJSONArray("items")?.let { arr -> for (i in 0 until arr.length()) append("""<div class="flen2-bullet-item"><div class="flen2-bullet-char">•</div><div>${fmt(itemText(arr.opt(i)))}</div></div>""") }
                append("$aiBtn</div>")
            }
        }
        if (bType == "flen2-wordbank" || bType == "wordbank-box" || bType == "word-bank") {
            val boxed = b.optBoolean("boxed", true)
            val cols = b.optInt("columns", b.optInt("cols", 3))
            val gw = if (boxed) "bold" else "normal"
            val gs = if (b.optBoolean("italic", false)) "font-weight:$gw;font-style:italic;" else "font-weight:$gw;"
            val words = b.optJSONArray("words")
            return buildString {
                append("""<div class="${if (boxed) "flen2-wordbank-box" else "flen2-wordbank-unboxed"} $customCls"$styleAttr>""")
                b.optString("title", "").takeIf { it.isNotBlank() }?.let { append("""<div class="flen2-wordbank-title">${fmt(it)}</div>""") }
                if (words != null) {
                    if (b.optString("layout", "") == "slash") {
                        append("<div>${(0 until words.length()).joinToString(" / ") { fmt(words.optString(it, "")) }}</div>")
                    } else {
                        append("""<div class="flen2-wordbank-grid" style="grid-template-columns:repeat($cols, 1fr);$gs">""")
                        for (i in 0 until words.length()) append("<span>${fmt(words.optString(i, ""))}</span>")
                        append("</div>")
                    }
                } else b.optString("body", "").takeIf { it.isNotBlank() }?.let { append("<div>${fmt(it)}</div>") }
                append("$aiBtn</div>")
            }
        }
        if (bType == "flen2-answers" || bType == "answer-grid" || bType == "answers-grid") {
            val cols = b.optInt("columns", 2).coerceAtLeast(1)
            val items = b.optJSONArray("items") ?: b.optJSONArray("slots") ?: JSONArray()
            val perCol = kotlin.math.ceil(items.length().toDouble() / cols).toInt().coerceAtLeast(1)
            return buildString {
                append("""<div class="flen2-answers-container $customCls"$styleAttr>""")
                if (b.opt("title") != false) append("""<span class="flen2-answers-title">${fmt(b.optString("title", "Answers"))}</span>""")
                append("""<div class="flen2-answers-grid">""")
                for (c in 0 until cols) {
                    append("""<div class="flen2-answers-col">""")
                    val start = c * perCol
                    val end = minOf(items.length(), (c + 1) * perCol)
                    for (idx in start until end) {
                        val slot = items.opt(idx)
                        val obj = slot as? JSONObject
                        val num = obj?.optString("no", "") ?: if (Regex("""^[0-9]+""").containsMatchIn(slot?.toString().orEmpty())) "" else "${idx + 1}."
                        val txt = obj?.optString("text", "") ?: slot?.toString().orEmpty()
                        append("""<div class="flen2-answer-row"><span class="flen2-answer-num">${esc(num)}</span><span class="flen2-answer-line">${fmt(txt)}</span></div>""")
                    }
                    append("</div>")
                }
                append("</div>$aiBtn</div>")
            }
        }
        if (bType == "flen2-ref-box" || bType == "references-box" || bType == "references") {
            return buildString {
                append("""<div class="flen2-ref-box $customCls"$styleAttr><span class="flen2-ref-title">${fmt(b.optString("title", "References"))}</span>""")
                b.optJSONArray("items")?.let { arr -> for (i in 0 until arr.length()) append("""<div class="flen2-ref-item">${fmt(arr.optString(i, ""))}</div>""") }
                    ?: b.optString("body", "").takeIf { it.isNotBlank() }?.let { append("<div>${fmt(it)}</div>") }
                append("$aiBtn</div>")
            }
        }
        if (bType == "flen2-dialogue" || bType == "dialogue-block") {
            return buildString {
                append("""<div class="flen2-dialogue-block $customCls"$styleAttr>""")
                b.optJSONArray("exchanges")?.let { exs ->
                    for (i in 0 until exs.length()) {
                        val ex = exs.optJSONObject(i) ?: continue
                        append("""<div class="flen2-dialogue-row"><span class="flen2-dialogue-speaker">${fmt(ex.optString("speaker", ""))}:</span> ${fmt(ex.optString("text", ""))}</div>""")
                    }
                } ?: b.optJSONArray("lines")?.let { ls ->
                    for (i in 0 until ls.length()) append("""<div class="flen2-dialogue-row">${fmt(ls.optString(i, ""))}</div>""")
                } ?: b.optString("body", "").takeIf { it.isNotBlank() }?.let { append(fmt(it)) }
                append("$aiBtn</div>")
            }
        }
        if (bType == "flen2-dotted-lines" || bType == "flen2-dashed-lines" || bType == "blank-lines") {
            val count = b.optInt("count", b.optInt("lines", 3))
            val lCls = if (b.optBoolean("solid", false)) "flen2-solid-line" else "flen2-dashed-line"
            return buildString {
                append("""<div class="$customCls"$styleAttr>""")
                repeat(count) { append("""<span class="$lCls"></span>""") }
                append("</div>")
            }
        }
        if (bType == "flen2-bullet-list" || bType == "bullet-list") {
            val charMap = mapOf("bullet" to "•", "dot" to "•", "check" to "✓", "arrow" to "➢", "square" to "▪", "dash" to "-")
            return renderSubjectBullets(b, "flen2", charMap[b.optString("bullet", "")] ?: "•", styleAttr, customCls, aiBtn)
        }
        if (bType == "numbered-list" || bType == "ordered-list") return renderNumberedList(b, styleAttr, customCls, aiBtn)
        if (bType == "flen2-table" || bType == "table" || b.has("rows")) {
            val shaded = if (b.optBoolean("shaded", false)) "shaded" else ""
            return renderSubjectTable(b, "flen2-table $shaded", styleAttr, customCls, aiBtn, captionClass = "flen2-table-caption")
        }
        if (bType == "flen2-figure" || bType == "figure" || bType == "graphic" || b.has("url") || b.has("src") || b.has("imageUrl") || b.has("img") || b.has("svgCode")) {
            return renderSubjectFigure(b, "flen2-figure", "flen2-figure-caption", styleAttr, customCls, bookTitle, aiBtn)
        }
        if (bType == "flen2-toc" || bType == "toc") return renderSubjectToc(b, "flen2", styleAttr, customCls, aiBtn)
        if (bType == "flen2-divider" || bType == "divider-page") return """<div class="flen2-divider-container $customCls"$styleAttr><div class="flen2-divider-title">${fmt(b.optString("title", b.optString("body", "")))}</div>$aiBtn</div>"""
        if (bType == "flen2-footer" || bType == "footer") return """<div class="book-footer univ-footer flen2-footer $customCls"$styleAttr><span class="footer-page">${fmt(b.optString("val", b.optString("page", "")))}</span></div>"""
        if (bType == "flen2-cover" || bType == "cover") {
            val cornerSvg = """<svg viewBox="0 0 40 40" width="38" height="38" xmlns="http://www.w3.org/2000/svg"><rect x="2" y="2" width="36" height="36" fill="#007a78" stroke="#111" stroke-width="1.2" /><path d="M6,36 C6,16 16,6 36,6 L36,36 Z" fill="#5bc0de" stroke="#111" stroke-width="1.2" /><path d="M12,36 C12,20 20,12 36,12 L36,36 Z" fill="#3c1e70" stroke="#111" stroke-width="1" /><path d="M18,36 C18,24 24,18 36,18" fill="none" stroke="#9b59b6" stroke-width="2" /></svg>"""
            val pg = if (b.opt("page") != false) """<div class="flen2-cover-page-num">${fmt(b.optString("page", "i"))}</div>""" else ""
            return """<div class="flen2-cover-frame $customCls"$styleAttr><div class="flen2-cover-corner tl">$cornerSvg</div><div class="flen2-cover-corner tr">$cornerSvg</div><div class="flen2-cover-corner bl">$cornerSvg</div><div class="flen2-cover-corner br">$cornerSvg</div><div class="flen2-cover-top-label">${fmt(b.optString("topLabel", "Module for"))}</div><div class="flen2-cover-title">${fmt(b.optString("title", "Communicative English<br>Language Skills II"))}</div><div class="flen2-cover-author"><div>by</div><b>${fmt(b.optString("author", "Abiy Yigzaw"))}</b></div><div class="flen2-cover-date">${fmt(b.optString("date", "Jan. 2020"))}</div>$pg$aiBtn</div>"""
        }
        if (bType == "paragraph") return """<div class="univ-p-block $customCls"$styleAttr>${fmt(b.optString("body", b.optString("text", "")))}$aiBtn</div>"""
        return null
    }

    // -------------------------------------------------------------------------
    // 17. ENGLISH I (FLEn 1011)
    // -------------------------------------------------------------------------
    private fun renderFlen(b: JSONObject, bType: String, styleAttr: String, customCls: String, bookTitle: String, aiBtn: String): String? {
        val skipRegex = Regex("""^(?:[0-9]+[.)]|[a-zA-Z][.)]|[•➢✓▪❖\-*]|_{2,}|-{3,})""")
        if (bType == "flen-chapter-header" || bType == "unit-header" || bType == "chapter-header") return """<div class="flen-chapter-title $customCls"$styleAttr>${fmt(b.optString("title", b.optString("body", "")))}$aiBtn</div>"""
        if (bType == "flen-sub-header" || bType == "sub-header" || bType == "header") return """<div class="flen-sub-header level-${b.optInt("level", 1)} $customCls"$styleAttr>${fmt(b.optString("body", b.optString("title", "")))}$aiBtn</div>"""
        if (bType == "flen-activity" || bType == "activity-box" || bType == "activity") {
            val titleStr = b.optString("title", b.optString("label", "")).trim()
            val items = b.optJSONArray("items")
            val isAnswers = titleStr.equals("answers", ignoreCase = true) && items != null && items.length() >= 6 &&
                strList(items).all { Regex("""^[\d.\s\-_]+$""").matches(itemText(it).trim()) }
            var iNum = 0
            val rowsHtml = if (items != null) buildString {
                for (i in 0 until items.length()) {
                    val it = items.opt(i)
                    val itObj = it as? JSONObject
                    val txt = itemText(it)
                    val skip = !b.optBoolean("numbered", true) || skipRegex.containsMatchIn(txt.trim())
                    if (!skip) iNum++
                    append("""<div style="font-weight:normal;margin-top:6px;padding-left:${if (isAnswers) "0" else "18px"};text-align:justify;">${if (!skip) "<b>$iNum. </b>" else ""}${fmt(txt)}""")
                    itObj?.optJSONArray("options")?.let { opts ->
                        append("""<div style="padding-left:20px;margin-top:4px;">""")
                        for (o in 0 until opts.length()) append("<div>${fmt(opts.optString(o, ""))}</div>")
                        append("</div>")
                    }
                    itObj?.optJSONArray("subItems")?.let { subs ->
                        append("""<div style="padding-left:20px;margin-top:4px;">""")
                        for (s in 0 until subs.length()) append("<div>${fmt(subs.optString(s, ""))}</div>")
                        append("</div>")
                    }
                    append("</div>")
                    repeat(itObj?.optInt("lines", 0) ?: 0) { append("""<span class="flen-blank-line"></span>""") }
                }
            } else ""
            return buildString {
                append("""<div class="flen-activity-title $customCls"$styleAttr>""")
                if (titleStr.isNotBlank()) append("<div>${fmt(titleStr)}</div>")
                b.optString("instruction", "").takeIf { it.isNotBlank() }?.let { append("""<div class="flen-instruction">${fmt(it)}</div>""") }
                b.optString("body", "").takeIf { it.isNotBlank() }?.let { append("""<div style="font-weight:normal;margin-top:6px;">${fmt(it)}</div>""") }
                if (rowsHtml.isNotBlank()) append(if (isAnswers) """<div class="flen-answers-grid">$rowsHtml</div>""" else rowsHtml)
                repeat(b.optInt("lines", 0)) { append("""<span class="flen-blank-line"></span>""") }
                append("$aiBtn</div>")
            }
        }
        if (bType == "flen-note-box" || bType == "note-box") {
            val bChar = if (b.optString("bullet", "") == "check") "✓" else "➢"
            val cols = b.optInt("columns", 3)
            return buildString {
                append("""<div class="flen-note-box $customCls"$styleAttr>""")
                b.optString("title", "").takeIf { it.isNotBlank() }?.let { append("""<span class="flen-note-title">${fmt(it)}</span>""") }
                b.optString("body", "").takeIf { it.isNotBlank() }?.let { append("<div>${fmt(it)}</div>") }
                b.optJSONArray("items")?.let { arr ->
                    for (i in 0 until arr.length()) {
                        if (b.optBoolean("numbered", false)) append("""<div style="margin-top:6px;padding-left:16px;"><b>${i + 1}.</b> ${fmt(itemText(arr.opt(i)))}</div>""")
                        else append("""<div class="flen-bullet-item"><div class="flen-bullet-char">$bChar</div><div>${fmt(itemText(arr.opt(i)))}</div></div>""")
                    }
                }
                b.optJSONArray("grid")?.let { grid ->
                    append("""<div class="flen-word-grid" style="grid-template-columns:repeat($cols, 1fr);">""")
                    for (i in 0 until grid.length()) append("<div>${fmt(grid.optString(i, ""))}</div>")
                    append("</div>")
                }
                append("$aiBtn</div>")
            }
        }
        if (bType == "flen-dialogue" || bType == "dialogue-block") {
            return buildString {
                append("""<div class="flen-dialogue-block $customCls"$styleAttr>""")
                b.optJSONArray("exchanges")?.let { exs ->
                    for (i in 0 until exs.length()) {
                        val ex = exs.optJSONObject(i) ?: continue
                        append("""<div><span class="flen-dialogue-speaker">${fmt(ex.optString("speaker", ""))}:</span> ${fmt(ex.optString("text", ""))}</div>""")
                    }
                } ?: append("""<div><span class="flen-dialogue-speaker">${fmt(b.optString("speaker", ""))}:</span> ${fmt(b.optString("text", b.optString("body", "")))}</div>""")
                append("$aiBtn</div>")
            }
        }
        if (bType == "flen-bullet-list" || bType == "bullet-list") {
            val charMap = mapOf("arrow" to "➢", "arrow-alt" to "➢", "check" to "✓", "dot" to "•", "dash" to "-")
            return renderSubjectBullets(b, "flen", charMap[b.optString("bullet", "")] ?: "•", styleAttr, customCls, aiBtn)
        }
        if (bType == "numbered-list" || bType == "ordered-list") return renderNumberedList(b, styleAttr, customCls, aiBtn)
        if (bType == "flen-checkbox-list" || bType == "checkbox-list") {
            val items = b.optJSONArray("items") ?: JSONArray()
            return buildString {
                append("""<div class="$customCls"$styleAttr>""")
                for (i in 0 until items.length()) append("""<div class="flen-checkbox-item"><div class="flen-checkbox-box">□</div><div>${fmt(itemText(items.opt(i)))}</div></div>""")
                append("$aiBtn</div>")
            }
        }
        if (bType == "flen-word-grid" || bType == "word-grid") {
            val cols = b.optInt("columns", b.optInt("cols", 5))
            val words = b.optJSONArray("words") ?: b.optJSONArray("items") ?: JSONArray()
            return buildString {
                append("""<div class="flen-word-grid $customCls" style="grid-template-columns:repeat($cols, 1fr);">""")
                for (i in 0 until words.length()) append("<div>${fmt(itemText(words.opt(i)))}</div>")
                append("$aiBtn</div>")
            }
        }
        if (bType == "flen-gap-tag" || bType == "gap-tag") return """<div class="flen-gap-tag $customCls"$styleAttr>${fmt(b.optString("label", b.optString("number", b.optString("body", ""))))}</div>"""
        if (bType == "flen-blank-lines" || bType == "blank-lines") {
            return buildString {
                append("""<div class="$customCls"$styleAttr>""")
                repeat(b.optInt("count", b.optInt("lines", 3))) { append("""<span class="flen-blank-line"></span>""") }
                append("</div>")
            }
        }
        if (bType == "flen-table" || bType == "table" || b.has("rows")) {
            val shaded = if (b.optBoolean("shaded", false)) "shaded" else ""
            return renderSubjectTable(b, "flen-table $shaded", styleAttr, customCls, aiBtn)
        }
        if (bType == "flen-figure" || bType == "figure" || bType == "graphic" || b.has("url") || b.has("src") || b.has("imageUrl") || b.has("img") || b.has("svgCode")) {
            return renderSubjectFigure(b, "flen-figure", "flen-figure-caption", styleAttr, customCls, bookTitle, aiBtn, darkCapCls = "flen-figure-caption dark-bar")
        }
        if (bType == "flen-toc" || bType == "toc") return renderSubjectToc(b, "flen", styleAttr, customCls, aiBtn)
        if (bType == "flen-reference" || bType == "reference-item" || bType == "reference") return """<div class="flen-reference-item $customCls"$styleAttr>${fmt(b.optString("body", b.optString("text", "")))}$aiBtn</div>"""
        if (bType == "flen-footer" || bType == "footer") return """<div class="book-footer univ-footer flen-footer $customCls"$styleAttr><span class="footer-page">${fmt(b.optString("val", b.optString("page", "")))}</span></div>"""
        if (bType == "flen-cover" || bType == "cover") {
            val authors = b.optJSONArray("authors")
            val authHtml = if (authors != null) buildString {
                append("""<div class="flen-cover-authors"><b>${fmt(b.optString("authorsTitle", "Members of the Module Writing Team"))}</b><ol style="padding-left:36px;margin:8px 0;">""")
                for (i in 0 until authors.length()) append("<li>${fmt(authors.optString(i, ""))}</li>")
                append("</ol></div>")
            } else ""
            return """<div class="flen-cover-container $customCls"$styleAttr><div class="flen-cover-top"><div>${fmt(b.optString("country", "Federal Democratic Republic of Ethiopia"))}</div><div>${fmt(b.optString("institution", "Ministry of Science and Higher Education"))}</div></div><div class="flen-cover-title">${fmt(b.optString("title", "Module for <i>Communicative English Language Skills I (FLEn 1011)</i>"))}</div>$authHtml<div class="flen-cover-date">${fmt(b.optString("date", "September 2019"))}</div>$aiBtn</div>"""
        }
        if (bType == "paragraph") return """<div class="univ-p-block $customCls"$styleAttr>${fmt(b.optString("body", b.optString("text", "")))}$aiBtn</div>"""
        return null
    }
}
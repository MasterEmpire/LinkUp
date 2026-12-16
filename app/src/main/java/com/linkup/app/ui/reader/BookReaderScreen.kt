package com.linkup.app.ui.reader

import android.annotation.SuppressLint
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.view.ViewGroup
import android.webkit.JavascriptInterface
import android.webkit.WebView
import com.linkup.app.R
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.List
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Quiz
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.linkup.app.data.BookCache
import com.linkup.app.data.BookItem
import com.linkup.app.data.BookPage
import com.linkup.app.data.BookReaderPayload
import com.linkup.app.data.ForwardPayload
import com.linkup.app.data.LinkUpConfig
import com.linkup.app.data.MappedQuestion
import com.linkup.app.data.MappedQuestionsResponse
import com.linkup.app.data.MiniMironContext
import com.linkup.app.data.NoteAttachment
import com.linkup.app.data.SupabaseClient
import com.linkup.app.data.TocNode
import com.linkup.app.data.VisualSheet
import com.linkup.app.ui.theme.LinkUpTheme
import kotlinx.coroutines.delay

private fun resolveSectionInfo(toc: List<TocNode>, pageNum: Int): Pair<String?, String?> {
    var chapter: String? = null
    var section: String? = null
    fun walk(nodes: List<TocNode>, parentChapter: String?) {
        for (node in nodes) {
            if ((node.page ?: 0) <= pageNum) {
                if (parentChapter == null) {
                    chapter = node.title
                    section = null
                } else {
                    section = node.title
                }
                if (node.children.isNotEmpty()) walk(node.children, chapter ?: node.title)
            }
        }
    }
    walk(toc, null)
    return chapter to section
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun BookReaderScreen(
    book: BookItem,
    initialPage: Int,
    isPro: Boolean,
    supabase: SupabaseClient,
    t: (String, String) -> String,
    onProgressDwell: (book: BookItem, page: Int, chapterTitle: String?, sectionTitle: String?, totalPages: Int) -> Unit,
    onPageUpdated: (book: BookItem, page: Int) -> Unit,
    onShareToConnect: (ForwardPayload) -> Unit,
    onClose: () -> Unit
) {
    val colors = LinkUpTheme.colors
    val context = LocalContext.current
    val bookCache = remember { BookCache(context) }
    val baseCss = remember {
        try {
            context.resources.openRawResource(R.raw.book_reader_base).bufferedReader().use { it.readText() }
        } catch (_: Exception) {
            ""
        }
    }

    var loading by remember { mutableStateOf(true) }
    var readerTheme by remember { mutableStateOf("light") }
    var userToggledTheme by remember { mutableStateOf(false) }
    var viewMode by remember { mutableStateOf("text") } // "text" | "visual_am"

    var payload by remember { mutableStateOf<BookReaderPayload?>(null) }
    var pages by remember { mutableStateOf<List<BookPage>>(emptyList()) }
    var questionsByPageKey by remember { mutableStateOf<Map<String, List<MappedQuestion>>>(emptyMap()) }

    var currentPage by remember { mutableIntStateOf(initialPage.coerceAtLeast(1)) }
    var sliderVal by remember { mutableFloatStateOf(initialPage.coerceAtLeast(1).toFloat()) }
    var isScrubbing by remember { mutableStateOf(false) }

    var isTocOpen by remember { mutableStateOf(false) }
    var isJumpDialogOpen by remember { mutableStateOf(false) }
    var jumpText by remember { mutableStateOf("") }

    var selectedText by remember { mutableStateOf("") }
    var miniMironCtx by remember { mutableStateOf<MiniMironContext?>(null) }
    var shareMenuText by remember { mutableStateOf<String?>(null) }
    var activeQuestionsPage by remember { mutableStateOf<Pair<Int, String>?>(null) }

    var visualSheets by remember { mutableStateOf<List<VisualSheet>>(emptyList()) }
    var activeVisualSheetIndex by remember { mutableIntStateOf(0) }
    var targetVisualSheetIndex by remember { mutableStateOf<Int?>(null) }

    var webViewRef by remember { mutableStateOf<WebView?>(null) }

    LaunchedEffect(viewMode) {
        if (!userToggledTheme) {
            readerTheme = if (viewMode == "text") "light" else "dark"
        }
    }

    // Load Book Pages + Mapped Questions (24h Cache-First)
    LaunchedEffect(book.id) {
        loading = true
        var bookJsonRaw: String? = null
        var qJsonRaw: String? = null

        val cached = bookCache.load(book.id)
        if (cached != null) {
            bookJsonRaw = cached.first
            qJsonRaw = cached.second
        } else {
            val bookRes = supabase.fetchBookPagesRaw(book.id)
            bookJsonRaw = bookRes.getOrNull()
            qJsonRaw = supabase.fetchBookMappedQuestionsRaw(book.id).getOrNull() ?: "{}"
            if (!bookJsonRaw.isNullOrBlank() && !bookJsonRaw.contains("\"error\"")) {
                bookCache.save(book.id, bookJsonRaw, qJsonRaw)
            }
        }

        val decodedBook = try {
            if (!bookJsonRaw.isNullOrBlank()) supabase.json.decodeFromString<BookReaderPayload>(bookJsonRaw)
            else null
        } catch (_: Exception) {
            null
        }

        val loadedPages = if (decodedBook?.pages?.isNotEmpty() == true) {
            decodedBook.pages
        } else {
            listOf(
                BookPage(
                    id = "empty-1",
                    pageNumber = 1,
                    pageKey = "page-1"
                )
            )
        }

        val groupedQs = try {
            if (!qJsonRaw.isNullOrBlank()) {
                supabase.json.decodeFromString<MappedQuestionsResponse>(qJsonRaw).questions.groupBy { it.pageKey }
            } else emptyMap()
        } catch (_: Exception) {
            emptyMap()
        }

        payload = decodedBook
        pages = loadedPages
        questionsByPageKey = groupedQs
        val clampedInit = initialPage.coerceIn(1, loadedPages.size.coerceAtLeast(1))
        currentPage = clampedInit
        sliderVal = clampedInit.toFloat()
        loading = false
    }

    // 15-second dwell telemetry sync + last-read update
    LaunchedEffect(currentPage, pages.size) {
        if (pages.isEmpty()) return@LaunchedEffect
        onPageUpdated(book, currentPage)
        delay(15_000L)
        val (ch, sec) = resolveSectionInfo(payload?.toc.orEmpty(), currentPage)
        onProgressDwell(book, currentPage, ch, sec, pages.size)
    }

    // Sync theme live into WebView without losing scroll position
    LaunchedEffect(readerTheme, webViewRef) {
        webViewRef?.evaluateJavascript("document.documentElement.className = 'reader-root theme-$readerTheme';", null)
    }

    DisposableEffect(Unit) {
        onDispose { webViewRef?.destroy() }
    }

    BackHandler {
        when {
            miniMironCtx != null -> miniMironCtx = null
            activeQuestionsPage != null -> activeQuestionsPage = null
            isTocOpen -> isTocOpen = false
            viewMode != "text" -> viewMode = "text"
            else -> onClose()
        }
    }

    fun openMironForText(queryText: String, pageNum: Int) {
        val pageObj = pages.firstOrNull { it.pageNumber == pageNum }
        val surrounding = pageObj?.let { BookHtmlBuilder.extractPlainTextFromPage(it) }.orEmpty().take(1800)
        val (ch, sec) = resolveSectionInfo(payload?.toc.orEmpty(), pageNum)
        val sectionInfo = listOfNotNull(ch, sec).joinToString(" > ")
        val title = payload?.title?.ifBlank { book.title } ?: book.title
        val code = payload?.courseCode ?: book.courseCode.orEmpty()
        val prompt = buildString {
            append("[Textbook Inquiry: $title")
            if (code.isNotBlank()) append(" ($code)")
            append(" | Page $pageNum")
            if (sectionInfo.isNotBlank()) append(" | Section: $sectionInfo")
            append("]\n\nHighlighted Passage:\n\"$queryText\"\n\n")
            if (surrounding.isNotBlank()) {
                append("Surrounding Page Context:\n\"\"\"\n$surrounding\n\"\"\"\n\n")
            }
            append("Could you explain this concept in detail? Please break down the formulas, definitions, and reasoning clearly in your conversational tone.")
        }
        miniMironCtx = MiniMironContext(
            selectedText = queryText,
            bookTitle = title,
            courseCode = code,
            pageNumber = pageNum,
            sectionInfo = sectionInfo,
            surroundingText = surrounding,
            fullPrompt = prompt
        )
        selectedText = ""
        webViewRef?.evaluateJavascript("window.getSelection()?.removeAllRanges();", null)
    }

    val currentPageObj = pages.firstOrNull { it.pageNumber == currentPage }
    val currentPageQuestions = currentPageObj?.let { questionsByPageKey[it.pageKey].orEmpty() }.orEmpty()

    Box(modifier = Modifier.fillMaxSize().background(colors.bg)) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Top Reader Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(colors.surface)
                    .border(0.5.dp, colors.border)
                    .statusBarsPadding()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onClose, modifier = Modifier.size(36.dp)) {
                    Icon(Icons.Rounded.ChevronLeft, contentDescription = "Back", tint = colors.textPrimary)
                }

                Text(
                    text = payload?.title?.ifBlank { book.title } ?: book.title,
                    color = colors.textPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f).padding(end = 6.dp)
                )

                // Theme Toggle
                IconButton(
                    onClick = {
                        userToggledTheme = true
                        readerTheme = if (readerTheme == "dark") "light" else "dark"
                    },
                    modifier = Modifier.size(34.dp)
                ) {
                    Icon(
                        imageVector = if (readerTheme == "light") Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
                        contentDescription = "Theme",
                        tint = colors.accentTeal,
                        modifier = Modifier.size(18.dp)
                    )
                }

                // 3-Way Switcher: Book | Amharic Note | Audio
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(99.dp))
                        .background(colors.bg)
                        .border(1.dp, colors.border, RoundedCornerShape(99.dp))
                        .padding(2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(99.dp))
                            .background(if (viewMode == "text") colors.accentTeal else Color.Transparent)
                            .clickable { viewMode = "text" }
                            .padding(horizontal = 9.dp, vertical = 5.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.MenuBook,
                            contentDescription = "Book",
                            tint = if (viewMode == "text") Color(0xFF0C0C0C) else colors.textSecondary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(99.dp))
                            .background(if (viewMode == "visual_am") Color(0xFFF1C40F) else Color.Transparent)
                            .clickable { viewMode = "visual_am" }
                            .padding(horizontal = 9.dp, vertical = 4.dp)
                    ) {
                        Text("🇪🇹", fontSize = 13.sp)
                    }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(99.dp))
                            .clickable {
                                Toast.makeText(context, "Miron Audio Studio arrives in Phase 5", Toast.LENGTH_SHORT).show()
                            }
                            .padding(horizontal = 8.dp, vertical = 5.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Mic,
                            contentDescription = "Audio",
                            tint = colors.accentTeal,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }

            // Main Viewport
            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                if (loading) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            CircularProgressIndicator(color = colors.accentTeal)
                            Spacer(Modifier.height(12.dp))
                            Text(
                                text = t("ac_loading_doc", "Loading Document"),
                                color = colors.textSecondary,
                                fontSize = 13.sp
                            )
                        }
                    }
                } else {
                    if (viewMode == "text") {
                        val htmlDoc = remember(pages, payload?.customCss, readerTheme) {
                            BookHtmlBuilder.buildDocumentHtml(
                                pages = pages,
                                bookTitle = payload?.title?.ifBlank { book.title } ?: book.title,
                                courseCode = payload?.courseCode ?: book.courseCode,
                                explicitPrefix = payload?.prefix,
                                pageOffset = payload?.pageOffset ?: 0,
                                customCss = payload?.customCss,
                                aiExploreEnabled = payload?.aiExploreEnabled ?: false,
                                questionsByPageKey = questionsByPageKey,
                                baseCss = baseCss,
                                theme = readerTheme,
                                initialPage = initialPage.coerceIn(1, pages.size.coerceAtLeast(1))
                            )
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
                                            fun onPageChanged(p: Int) {
                                                post {
                                                    currentPage = p
                                                    if (!isScrubbing) sliderVal = p.toFloat()
                                                }
                                            }

                                            @JavascriptInterface
                                            fun onTextSelected(text: String) {
                                                post { selectedText = text }
                                            }

                                            @JavascriptInterface
                                            fun onAiExplore(pageNum: Int, blockIndex: Int) {
                                                post {
                                                    val pObj = pages.firstOrNull { it.pageNumber == pageNum }
                                                    val text = pObj?.let { BookHtmlBuilder.extractPlainTextFromPage(it) }.orEmpty()
                                                    if (text.isNotBlank()) {
                                                        openMironForText(text.take(400), pageNum)
                                                    }
                                                }
                                            }

                                            @JavascriptInterface
                                            fun openPageQuestions(pageStr: String) {
                                                post {
                                                    val pNum = pageStr.toIntOrNull() ?: currentPage
                                                    val pObj = pages.firstOrNull { it.pageNumber == pNum }
                                                    if (pObj != null && !questionsByPageKey[pObj.pageKey].isNullOrEmpty()) {
                                                        activeQuestionsPage = pNum to pObj.pageKey
                                                    }
                                                }
                                            }
                                        },
                                        "LinkUpBridge"
                                    )
                                    loadDataWithBaseURL(LinkUpConfig.GATEWAY_BASE, htmlDoc, "text/html", "UTF-8", null)
                                    webViewRef = this
                                }
                            }
                        )
                    } else {
                        VisualNotebookViewer(
                            courseCode = payload?.courseCode ?: book.courseCode,
                            friendlyName = book.friendlyName,
                            bookTitle = payload?.title?.ifBlank { book.title } ?: book.title,
                            isPro = isPro,
                            readerTheme = readerTheme,
                            targetSheetIndex = targetVisualSheetIndex,
                            supabase = supabase,
                            onSheetsLoaded = { visualSheets = it },
                            onActiveSheetChanged = { sheetIdx, pageNum ->
                                activeVisualSheetIndex = sheetIdx
                                currentPage = pageNum
                                targetVisualSheetIndex = null
                            },
                            onBackToBook = { viewMode = "text" }
                        )
                    }
                }

                // Floating Exam Questions Pill (when current page has mapped questions in Book mode)
                androidx.compose.animation.AnimatedVisibility(
                    visible = viewMode == "text" && currentPageQuestions.isNotEmpty() && selectedText.isBlank(),
                    enter = fadeIn(),
                    exit = fadeOut(),
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(end = 16.dp, bottom = 14.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(99.dp))
                            .background(colors.accentTeal)
                            .clickable {
                                currentPageObj?.let { activeQuestionsPage = it.pageNumber to it.pageKey }
                            }
                            .padding(horizontal = 14.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.Quiz, contentDescription = null, tint = Color(0xFF0C0C0C), modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "${currentPageQuestions.size} Exam Qs",
                            color = Color(0xFF0C0C0C),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                // Floating Text Selection Menu (Ask Miron | Copy | Share)
                androidx.compose.animation.AnimatedVisibility(
                    visible = viewMode == "text" && selectedText.isNotBlank(),
                    enter = fadeIn(),
                    exit = fadeOut(),
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(horizontal = 16.dp, vertical = 14.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(20.dp))
                            .background(Color(0xF2161618))
                            .border(1.dp, colors.accentTeal.copy(alpha = 0.5f), RoundedCornerShape(20.dp))
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(14.dp))
                                .background(colors.accentTeal)
                                .clickable { openMironForText(selectedText, currentPage) }
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = Color(0xFF0C0C0C), modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(t("ask_miron", "Ask Miron"), color = Color(0xFF0C0C0C), fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        }

                        IconButton(
                            onClick = {
                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                cm.setPrimaryClip(ClipData.newPlainText("LinkUp Excerpt", selectedText))
                                Toast.makeText(context, t("common_copied", "Copied"), Toast.LENGTH_SHORT).show()
                                selectedText = ""
                                webViewRef?.evaluateJavascript("window.getSelection()?.removeAllRanges();", null)
                            },
                            modifier = Modifier.size(36.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.08f))
                        ) {
                            Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy", tint = Color.White, modifier = Modifier.size(16.dp))
                        }

                        IconButton(
                            onClick = {
                                shareMenuText = selectedText
                                selectedText = ""
                                webViewRef?.evaluateJavascript("window.getSelection()?.removeAllRanges();", null)
                            },
                            modifier = Modifier.size(36.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.08f))
                        ) {
                            Icon(Icons.Rounded.Share, contentDescription = "Share", tint = Color.White, modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }

            // Bottom Footer Scrubber
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(colors.surface)
                    .border(0.5.dp, colors.border)
                    .navigationBarsPadding()
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = { isTocOpen = true }, modifier = Modifier.size(36.dp)) {
                    Icon(Icons.AutoMirrored.Rounded.List, contentDescription = "Contents", tint = colors.textPrimary)
                }

                if (viewMode == "text") {
                    val total = pages.size.coerceAtLeast(1)
                    Slider(
                        value = sliderVal.coerceIn(1f, total.toFloat()),
                        onValueChange = { v ->
                            isScrubbing = true
                            sliderVal = v
                        },
                        onValueChangeFinished = {
                            isScrubbing = false
                            val target = sliderVal.toInt().coerceIn(1, total)
                            currentPage = target
                            webViewRef?.evaluateJavascript("window.jumpToPage($target);", null)
                        },
                        valueRange = 1f..total.toFloat(),
                        colors = SliderDefaults.colors(
                            thumbColor = colors.accentTeal,
                            activeTrackColor = colors.accentTeal,
                            inactiveTrackColor = colors.border
                        ),
                        modifier = Modifier.weight(1f).padding(horizontal = 8.dp)
                    )

                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(colors.bg)
                            .border(1.dp, colors.border, RoundedCornerShape(10.dp))
                            .clickable {
                                jumpText = currentPage.toString()
                                isJumpDialogOpen = true
                            }
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        val shown = if (isScrubbing) sliderVal.toInt() else currentPage
                        Text(
                            text = "$shown / $total",
                            color = colors.textPrimary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace
                        )
                    }
                } else {
                    val totalSheets = visualSheets.size.coerceAtLeast(1)
                    Slider(
                        value = activeVisualSheetIndex.coerceIn(0, (totalSheets - 1).coerceAtLeast(0)).toFloat(),
                        onValueChange = { v ->
                            val idx = v.toInt().coerceIn(0, (totalSheets - 1).coerceAtLeast(0))
                            activeVisualSheetIndex = idx
                            targetVisualSheetIndex = idx
                        },
                        valueRange = 0f..(totalSheets - 1).coerceAtLeast(0).toFloat(),
                        colors = SliderDefaults.colors(
                            thumbColor = Color(0xFFF1C40F),
                            activeTrackColor = Color(0xFFF1C40F),
                            inactiveTrackColor = colors.border
                        ),
                        modifier = Modifier.weight(1f).padding(horizontal = 8.dp)
                    )
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(colors.bg)
                            .border(1.dp, colors.accentTeal.copy(alpha = 0.4f), RoundedCornerShape(10.dp))
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = "${activeVisualSheetIndex + 1} / ${visualSheets.size}",
                            color = colors.accentTeal,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace
                        )
                    }
                }
            }
        }
    }

    if (isTocOpen) {
        TableOfContentsSheet(
            tocData = payload?.toc.orEmpty(),
            isSheetMode = viewMode != "text",
            visualSheets = visualSheets,
            activeSheetIndex = activeVisualSheetIndex,
            t = t,
            onNavigatePage = { tocPage ->
                val target = (tocPage + (payload?.pageOffset ?: 0)).coerceIn(1, pages.size.coerceAtLeast(1))
                currentPage = target
                sliderVal = target.toFloat()
                webViewRef?.evaluateJavascript("window.jumpToPage($target);", null)
            },
            onJumpToSheet = { idx ->
                activeVisualSheetIndex = idx
                targetVisualSheetIndex = idx
            },
            onDismiss = { isTocOpen = false }
        )
    }

    if (isJumpDialogOpen) {
        val total = pages.size.coerceAtLeast(1)
        AlertDialog(
            onDismissRequest = { isJumpDialogOpen = false },
            containerColor = colors.surface,
            title = { Text(t("reader_jump_page", "Jump to page"), color = colors.textPrimary, fontWeight = FontWeight.Bold) },
            text = {
                OutlinedTextField(
                    value = jumpText,
                    onValueChange = { v -> jumpText = v.filter { it.isDigit() } },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Go),
                    keyboardActions = KeyboardActions(onGo = {
                        val target = (jumpText.toIntOrNull() ?: currentPage).coerceIn(1, total)
                        currentPage = target
                        sliderVal = target.toFloat()
                        webViewRef?.evaluateJavascript("window.jumpToPage($target);", null)
                        isJumpDialogOpen = false
                    }),
                    label = { Text("1 - $total") },
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val target = (jumpText.toIntOrNull() ?: currentPage).coerceIn(1, total)
                        currentPage = target
                        sliderVal = target.toFloat()
                        webViewRef?.evaluateJavascript("window.jumpToPage($target);", null)
                        isJumpDialogOpen = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = colors.accentTeal, contentColor = Color(0xFF0C0C0C))
                ) {
                    Text(t("common_ok", "Okay"), fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                OutlinedButton(onClick = { isJumpDialogOpen = false }) {
                    Text(t("common_cancel", "Cancel"), color = colors.textSecondary)
                }
            }
        )
    }

    activeQuestionsPage?.let { (pNum, pKey) ->
        val qs = questionsByPageKey[pKey].orEmpty()
        PageQuestionsSheet(
            questions = qs,
            pageNumber = pNum,
            pageKey = pKey,
            supabase = supabase,
            t = t,
            onDismiss = { activeQuestionsPage = null }
        )
    }

    miniMironCtx?.let { ctx ->
        MiniMironSheet(
            context = ctx,
            supabase = supabase,
            t = t,
            onDismiss = { miniMironCtx = null }
        )
    }

    shareMenuText?.let { qText ->
        AlertDialog(
            onDismissRequest = { shareMenuText = null },
            containerColor = colors.surface,
            title = { Text(t("share", "Share Excerpt"), color = colors.textPrimary, fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    text = "\"${qText.take(140)}${if (qText.length > 140) "..." else ""}\"",
                    color = colors.textSecondary,
                    fontSize = 13.sp,
                    fontFamily = FontFamily.Serif
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        shareMenuText = null
                        val resolvedTitle = payload?.title?.ifBlank { book.title } ?: book.title
                        val resolvedCode = payload?.courseCode ?: book.courseCode
                        onShareToConnect(
                            ForwardPayload(
                                isQuote = true,
                                quoteAttachment = NoteAttachment(
                                    type = "book_quote",
                                    bookId = book.id,
                                    bookTitle = resolvedTitle,
                                    courseCode = resolvedCode,
                                    pageNumber = currentPage,
                                    text = qText
                                )
                            )
                        )
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = colors.accentTeal, contentColor = Color.Black),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(t("share_to_linkup", "Share to LinkUp Chat / Notes"), fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                OutlinedButton(
                    onClick = {
                        shareMenuText = null
                        val quote = "\"$qText\"\n— ${book.title} (p. $currentPage)"
                        val shareIntent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_TEXT, quote)
                        }
                        context.startActivity(Intent.createChooser(shareIntent, t("share", "Share")))
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(t("share_external", "Share to Other Apps"), color = colors.textPrimary)
                }
            }
        )
    }
}
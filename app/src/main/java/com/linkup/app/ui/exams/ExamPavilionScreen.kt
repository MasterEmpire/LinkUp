package com.linkup.app.ui.exams

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.linkup.app.data.BookItem
import com.linkup.app.data.ExamItem
import com.linkup.app.data.SessionStorage
import com.linkup.app.data.SupabaseClient
import com.linkup.app.data.UniversityItem
import com.linkup.app.ui.theme.LinkUpTheme

private data class SubjectHub(
    val code: String,
    val name: String,
    val coverUrl: String?,
    val matchedBook: BookItem?,
    val exams: List<ExamItem>,
    val myCampusCount: Int,
    val otherCampusCount: Int
)

private data class CampusFolderGroup(
    val universityId: String,
    val universityName: String,
    val isHome: Boolean,
    val exams: List<ExamItem>
)

@Composable
fun ExamPavilionScreen(
    books: List<BookItem>,
    universities: List<UniversityItem>,
    homeUniversityId: String?,
    isProUser: Boolean,
    supabase: SupabaseClient,
    storage: SessionStorage,
    t: (String, String) -> String,
    onOpenBookAtPage: (BookItem, Int) -> Unit,
    onClose: () -> Unit
) {
    val colors = LinkUpTheme.colors
    val context = LocalContext.current

    var allExams by remember { mutableStateOf<List<ExamItem>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var searchQuery by remember { mutableStateOf("") }
    var selectedSubjectCode by remember { mutableStateOf<String?>(null) }
    var campusScope by remember { mutableStateOf("my_campus") } // my_campus | other_campuses | all
    var termFilter by remember { mutableStateOf("all") } // all | midterm | final
    var activeSessionExam by remember { mutableStateOf<ExamItem?>(null) }
    val expandedUnis = remember { mutableStateMapOf<String, Boolean>() }

    val homeUniversity = remember(homeUniversityId, universities) {
        homeUniversityId?.let { id -> universities.firstOrNull { it.id == id } }
    }

    LaunchedEffect(Unit) {
        val (cached, fresh) = storage.loadExamsCatalog()
        if (cached.isNotEmpty()) {
            allExams = cached
            loading = false
            if (fresh) return@LaunchedEffect
        }
        supabase.fetchExamsCatalog()
            .onSuccess { list ->
                if (list.isNotEmpty()) {
                    storage.saveExamsCatalog(list)
                }
                allExams = list
                loading = false
            }
            .onFailure { loading = false }
    }

    val subjectHubs = remember(allExams, books, homeUniversityId) {
        val map = linkedMapOf<String, MutableList<ExamItem>>()
        allExams.forEach { e ->
            val code = (e.courseCode ?: e.courses?.code ?: "EXAM").uppercase().trim()
            map.getOrPut(code) { mutableListOf() }.add(e)
        }
        map.entries.map { (code, list) ->
            val first = list.first()
            val rawName = first.courseName?.takeIf { it != "General Assessment" }
                ?: first.courses?.name
                ?: "General Assessment"
            val matchedBook = books.firstOrNull {
                !it.isExamTrigger && !it.isFlashcardTrigger && (
                    it.courseCode?.equals(code, ignoreCase = true) == true ||
                        it.title.equals(rawName, ignoreCase = true)
                    )
            }
            val myCnt = if (homeUniversityId != null) list.count { it.universityId == homeUniversityId } else 0
            SubjectHub(
                code = code,
                name = matchedBook?.friendlyName?.takeIf { it.isNotBlank() } ?: rawName,
                coverUrl = matchedBook?.coverUrl,
                matchedBook = matchedBook,
                exams = list,
                myCampusCount = myCnt,
                otherCampusCount = list.size - myCnt
            )
        }.sortedByDescending { it.exams.size }
    }

    val filteredHubs = remember(subjectHubs, searchQuery) {
        if (searchQuery.isBlank()) subjectHubs
        else {
            val q = searchQuery.trim().lowercase()
            subjectHubs.filter { it.name.lowercase().contains(q) || it.code.lowercase().contains(q) }
        }
    }

    val selectedSubject = remember(selectedSubjectCode, subjectHubs) {
        selectedSubjectCode?.let { code -> subjectHubs.firstOrNull { it.code == code } }
    }

    BackHandler {
        when {
            activeSessionExam != null -> activeSessionExam = null
            selectedSubject != null -> selectedSubjectCode = null
            else -> onClose()
        }
    }

    Box(modifier = Modifier.fillMaxSize().background(colors.bg)) {
        if (selectedSubject == null) {
            // VIEW 1: SUBJECT HUB LOBBY
            Column(modifier = Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(colors.surface)
                        .border(0.5.dp, colors.border)
                        .statusBarsPadding()
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(modifier = Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = onClose, modifier = Modifier.size(36.dp)) {
                            Icon(Icons.Rounded.ChevronLeft, contentDescription = "Back", tint = colors.textPrimary)
                        }
                        Spacer(Modifier.width(4.dp))
                        Column {
                            Text(
                                text = t("exam_pavilion", "Exam Pavilion"),
                                color = colors.textPrimary,
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = if (homeUniversity != null) {
                                    "⭐ ${t("exam_campus_archive", "{uni} Campus Archive").replace("{uni}", homeUniversity.name.split(" ").first())}"
                                } else {
                                    t("exam_verified_archives", "Verified University Archives")
                                },
                                color = colors.accentTeal,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }

                    if (homeUniversity != null) {
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(99.dp))
                                .background(Color(0x1FF1C40F))
                                .border(1.dp, Color(0x59F1C40F), RoundedCornerShape(99.dp))
                                .padding(horizontal = 10.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Rounded.Star, contentDescription = null, tint = Color(0xFFF1C40F), modifier = Modifier.size(13.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = homeUniversity.name.split(" ").first(),
                                color = Color(0xFFF1C40F),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                // Search Bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(colors.surface)
                        .border(1.dp, colors.border, RoundedCornerShape(14.dp))
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Rounded.Search, contentDescription = null, tint = colors.textSecondary, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(10.dp))
                    Box(modifier = Modifier.weight(1f)) {
                        if (searchQuery.isEmpty()) {
                            Text(
                                text = t("exam_search_placeholder", "Search course by name or code..."),
                                color = colors.textSecondary,
                                fontSize = 13.sp
                            )
                        }
                        BasicTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            singleLine = true,
                            textStyle = TextStyle(color = colors.textPrimary, fontSize = 14.sp),
                            cursorBrush = SolidColor(colors.accentTeal),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    if (searchQuery.isNotEmpty()) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Clear",
                            tint = colors.textSecondary,
                            modifier = Modifier.size(18.dp).clickable { searchQuery = "" }
                        )
                    }
                }

                when {
                    loading -> {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(color = colors.accentTeal)
                        }
                    }

                    filteredHubs.isEmpty() -> {
                        Column(
                            modifier = Modifier.fillMaxSize().padding(32.dp),
                            verticalArrangement = Arrangement.Center,
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.MenuBook, contentDescription = null, tint = colors.accentTeal, modifier = Modifier.size(40.dp))
                            Spacer(Modifier.height(10.dp))
                            Text(t("exam_no_courses_found", "No Courses Found"), color = colors.textPrimary, fontWeight = FontWeight.Bold)
                            Text(
                                text = t("exam_no_match_desc", "No examination papers matched \"{query}\".").replace("{query}", searchQuery),
                                color = colors.textSecondary,
                                fontSize = 13.sp
                            )
                        }
                    }

                    else -> {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            items(filteredHubs, key = { it.code }) { hub ->
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(140.dp)
                                        .clip(RoundedCornerShape(20.dp))
                                        .background(colors.surface)
                                        .border(1.dp, colors.border, RoundedCornerShape(20.dp))
                                        .clickable {
                                            selectedSubjectCode = hub.code
                                            termFilter = "all"
                                            campusScope = if (homeUniversityId != null && hub.myCampusCount > 0) "my_campus" else "all"
                                        }
                                ) {
                                    if (!hub.coverUrl.isNullOrBlank()) {
                                        AsyncImage(
                                            model = hub.coverUrl,
                                            contentDescription = null,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                        Box(
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .background(
                                                    Brush.linearGradient(
                                                        listOf(Color(0xB30E0E12), Color(0xDC0A0A0E))
                                                    )
                                                )
                                        )
                                    }

                                    Column(
                                        modifier = Modifier.fillMaxSize().padding(16.dp),
                                        verticalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(38.dp)
                                                    .clip(RoundedCornerShape(10.dp))
                                                    .background(colors.accentTeal.copy(alpha = 0.16f)),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Icon(Icons.AutoMirrored.Rounded.MenuBook, contentDescription = null, tint = colors.accentTeal, modifier = Modifier.size(20.dp))
                                            }
                                            Text(
                                                text = hub.code,
                                                color = Color(0xFFD1D5DB),
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold,
                                                fontFamily = FontFamily.Monospace,
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(6.dp))
                                                    .background(Color.White.copy(alpha = 0.1f))
                                                    .padding(horizontal = 8.dp, vertical = 3.dp)
                                            )
                                        }

                                        Text(
                                            text = hub.name,
                                            color = if (!hub.coverUrl.isNullOrBlank()) Color.White else colors.textPrimary,
                                            fontSize = 16.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )

                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            val papersLabel = if (hub.exams.size == 1) {
                                                t("exam_paper_single", "1 Paper")
                                            } else {
                                                t("exam_paper_plural", "{count} Papers").replace("{count}", "${hub.exams.size}")
                                            }
                                            Text(papersLabel, color = Color(0xFF9CA3AF), fontSize = 12.sp)

                                            if (hub.myCampusCount > 0) {
                                                Text(
                                                    text = "⭐ ${t("exam_from_your_campus", "{count} from your campus").replace("{count}", "${hub.myCampusCount}")}",
                                                    color = Color(0xFFF1C40F),
                                                    fontSize = 11.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    modifier = Modifier
                                                        .clip(RoundedCornerShape(6.dp))
                                                        .background(Color(0x1FF1C40F))
                                                        .padding(horizontal = 8.dp, vertical = 2.dp)
                                                )
                                            } else {
                                                Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = null, tint = colors.accentTeal, modifier = Modifier.size(16.dp))
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        } else {
            // VIEW 2: COURSE VAULT
            val scopeFiltered = remember(selectedSubject, campusScope, homeUniversityId) {
                selectedSubject.exams.filter { e ->
                    when (campusScope) {
                        "my_campus" -> homeUniversityId != null && e.universityId == homeUniversityId
                        "other_campuses" -> homeUniversityId == null || e.universityId != homeUniversityId
                        else -> true
                    }
                }
            }
            val midtermsCount = scopeFiltered.count { (it.examType ?: it.type ?: "").lowercase().contains("mid") }
            val finalsCount = scopeFiltered.count { (it.examType ?: it.type ?: "").lowercase().contains("final") }

            val vaultExams = remember(scopeFiltered, termFilter) {
                scopeFiltered.filter { e ->
                    val tp = (e.examType ?: e.type ?: "").lowercase()
                    when (termFilter) {
                        "midterm" -> tp.contains("mid")
                        "final" -> tp.contains("final")
                        else -> true
                    }
                }
            }

            val groupedCampuses = remember(vaultExams, homeUniversityId) {
                val map = linkedMapOf<String, MutableList<ExamItem>>()
                vaultExams.forEach { e ->
                    val uid = e.universityId ?: "unknown"
                    map.getOrPut(uid) { mutableListOf() }.add(e)
                }
                map.entries.map { (uid, list) ->
                    val sorted = list.sortedWith(
                        compareByDescending<ExamItem> { it.date.orEmpty() }
                            .thenBy { it.examType.orEmpty() }
                            .thenBy { it.id }
                    )
                    val first = sorted.first()
                    CampusFolderGroup(
                        universityId = uid,
                        universityName = first.universityName ?: first.universities?.name ?: "University Assessment",
                        isHome = homeUniversityId != null && uid == homeUniversityId,
                        exams = sorted
                    )
                }.sortedWith(
                    compareByDescending<CampusFolderGroup> { it.isHome }
                        .thenByDescending { it.exams.size }
                        .thenBy { it.universityName }
                )
            }

            Column(modifier = Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(colors.surface)
                        .border(0.5.dp, colors.border)
                        .statusBarsPadding()
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = { selectedSubjectCode = null }, modifier = Modifier.size(36.dp)) {
                        Icon(Icons.Rounded.ChevronLeft, contentDescription = "Back", tint = colors.textPrimary)
                    }
                    Text(
                        text = selectedSubject.name,
                        color = colors.textPrimary,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f).padding(horizontal = 6.dp)
                    )
                    Text(
                        text = selectedSubject.code,
                        color = colors.accentTeal,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace,
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(colors.accentTeal.copy(alpha = 0.14f))
                            .padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                    selectedSubject.matchedBook?.let { book ->
                        Spacer(Modifier.width(8.dp))
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(colors.accentTeal.copy(alpha = 0.12f))
                                .border(1.dp, colors.accentTeal, RoundedCornerShape(8.dp))
                                .clickable { onOpenBookAtPage(book, 1) }
                                .padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.MenuBook, contentDescription = null, tint = colors.accentTeal, modifier = Modifier.size(14.dp))
                            Spacer(Modifier.width(5.dp))
                            Text(t("reader_book", "Book"), color = colors.accentTeal, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }

                // Scope & Term Toolbar
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(colors.bg)
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (homeUniversity != null && selectedSubject.myCampusCount > 0) {
                            item {
                                ScopeChip(
                                    label = t("exam_scope_my_campus", "My Campus ({count})").replace("{count}", "${selectedSubject.myCampusCount}"),
                                    selected = campusScope == "my_campus",
                                    isStar = true,
                                    onClick = { campusScope = "my_campus" }
                                )
                            }
                        }
                        item {
                            ScopeChip(
                                label = t("exam_scope_other_campuses", "Other Campuses ({count})").replace("{count}", "${selectedSubject.otherCampusCount}"),
                                selected = campusScope == "other_campuses",
                                onClick = { campusScope = "other_campuses" }
                            )
                        }
                        item {
                            ScopeChip(
                                label = t("exam_scope_all", "All ({count})").replace("{count}", "${selectedSubject.exams.size}"),
                                selected = campusScope == "all",
                                onClick = { campusScope = "all" }
                            )
                        }
                    }

                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .background(colors.surface)
                            .border(1.dp, colors.border, RoundedCornerShape(12.dp))
                            .padding(3.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        TermPill(t("exam_term_all", "All ({count})").replace("{count}", "${scopeFiltered.size}"), termFilter == "all") { termFilter = "all" }
                        TermPill(t("exam_term_midterms", "Midterms ({count})").replace("{count}", "$midtermsCount"), termFilter == "midterm") { termFilter = "midterm" }
                        TermPill(t("exam_term_finals", "Finals ({count})").replace("{count}", "$finalsCount"), termFilter == "final") { termFilter = "final" }
                    }
                }

                HorizontalDivider(color = colors.border)

                if (groupedCampuses.isEmpty()) {
                    Column(
                        modifier = Modifier.fillMaxSize().padding(32.dp),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(t("exam_no_courses_found", "No Exams in this Category"), color = colors.textPrimary, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = if (campusScope == "my_campus") {
                                t("exam_empty_scope", "No papers available from {uni}. Try exploring other universities!").replace("{uni}", homeUniversity?.name.orEmpty())
                            } else {
                                "Try switching the term or campus filter."
                            },
                            color = colors.textSecondary,
                            fontSize = 13.sp
                        )
                        if (campusScope == "my_campus") {
                            Spacer(Modifier.height(14.dp))
                            OutlinedButton(onClick = { campusScope = "other_campuses" }) {
                                Icon(Icons.Rounded.Public, contentDescription = null, tint = colors.accentTeal, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(t("exam_switch_scope", "View Other Campuses"), color = colors.accentTeal)
                            }
                        }
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(14.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(groupedCampuses, key = { it.universityId }) { group ->
                            val isExpanded = expandedUnis[group.universityId] ?: (group.isHome || groupedCampuses.size <= 2)
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(18.dp))
                                    .background(colors.surface)
                                    .border(
                                        1.dp,
                                        if (group.isHome) Color(0x66F1C40F) else colors.border,
                                        RoundedCornerShape(18.dp)
                                    )
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { expandedUnis[group.universityId] = !isExpanded }
                                        .padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(40.dp)
                                            .clip(RoundedCornerShape(11.dp))
                                            .background(if (group.isHome) Color(0x26F1C40F) else colors.accentTeal.copy(alpha = 0.12f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = if (group.isHome) Icons.Rounded.Star else Icons.Rounded.AccountBalance,
                                            contentDescription = null,
                                            tint = if (group.isHome) Color(0xFFF1C40F) else colors.accentTeal,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                    Spacer(Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Text(
                                                text = group.universityName,
                                                color = colors.textPrimary,
                                                fontSize = 14.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f, fill = false)
                                            )
                                            if (group.isHome) {
                                                Spacer(Modifier.width(6.dp))
                                                Text(
                                                    text = t("ac_your_campus", "Your Campus"),
                                                    color = Color(0xFFF1C40F),
                                                    fontSize = 10.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    modifier = Modifier
                                                        .clip(RoundedCornerShape(5.dp))
                                                        .background(Color(0x26F1C40F))
                                                        .padding(horizontal = 6.dp, vertical = 2.dp)
                                                )
                                            }
                                        }
                                        val pCnt = if (group.exams.size == 1) {
                                            t("exam_paper_single", "1 Paper")
                                        } else {
                                            t("exam_paper_plural", "{count} Papers").replace("{count}", "${group.exams.size}")
                                        }
                                        Text(pCnt, color = colors.textSecondary, fontSize = 11.sp, fontFamily = FontFamily.Monospace)
                                    }
                                    Icon(
                                        imageVector = if (isExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                        contentDescription = null,
                                        tint = colors.textSecondary
                                    )
                                }

                                if (isExpanded) {
                                    HorizontalDivider(color = colors.border)
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .background(colors.bg.copy(alpha = 0.55f))
                                            .padding(10.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        group.exams.forEach { exam ->
                                            val isFinal = (exam.examType ?: exam.type ?: "").lowercase().contains("final")
                                            val typeLabel = if (isFinal) t("exam_term_final", "Final") else t("exam_term_midterm", "Midterm")
                                            val isLocked = exam.isProGated && !isProUser
                                            val accent = when {
                                                isLocked -> Color(0xFFF1C40F)
                                                isFinal -> Color(0xFFF1C40F)
                                                else -> colors.accentTeal
                                            }

                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .clip(RoundedCornerShape(14.dp))
                                                    .background(colors.surface)
                                                    .border(1.dp, colors.border, RoundedCornerShape(14.dp))
                                                    .clickable {
                                                        if (isLocked) {
                                                            Toast.makeText(context, "LinkUp Gold unlocks all Pro Exam Archives!", Toast.LENGTH_SHORT).show()
                                                        } else {
                                                            activeSessionExam = exam
                                                        }
                                                    }
                                                    .padding(12.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(34.dp)
                                                        .clip(RoundedCornerShape(9.dp))
                                                        .background(accent.copy(alpha = 0.14f)),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Icon(
                                                        imageVector = if (isLocked) Icons.Rounded.WorkspacePremium else Icons.Rounded.Description,
                                                        contentDescription = null,
                                                        tint = accent,
                                                        modifier = Modifier.size(18.dp)
                                                    )
                                                }
                                                Spacer(Modifier.width(10.dp))
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(
                                                        text = t("ac_exam_paper_title", "{type} Examination").replace("{type}", typeLabel),
                                                        color = colors.textPrimary,
                                                        fontSize = 13.5.sp,
                                                        fontWeight = FontWeight.SemiBold,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                                        if (!exam.date.isNullOrBlank()) {
                                                            Text(exam.date, color = colors.textSecondary, fontSize = 11.sp)
                                                            Spacer(Modifier.width(8.dp))
                                                        }
                                                        Icon(Icons.Rounded.Schedule, contentDescription = null, tint = colors.textSecondary, modifier = Modifier.size(11.dp))
                                                        Spacer(Modifier.width(3.dp))
                                                        Text("${exam.timeAllowedMinutes ?: 60}m", color = colors.textSecondary, fontSize = 11.sp, fontFamily = FontFamily.Monospace)
                                                    }
                                                }
                                                Spacer(Modifier.width(8.dp))
                                                Row(
                                                    modifier = Modifier
                                                        .clip(RoundedCornerShape(8.dp))
                                                        .background(if (isLocked) accent.copy(alpha = 0.16f) else colors.accentTeal)
                                                        .padding(horizontal = 10.dp, vertical = 6.dp),
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Icon(
                                                        imageVector = if (isLocked) Icons.Rounded.WorkspacePremium else Icons.Rounded.Bolt,
                                                        contentDescription = null,
                                                        tint = if (isLocked) accent else Color(0xFF0C0C0C),
                                                        modifier = Modifier.size(13.dp)
                                                    )
                                                    Spacer(Modifier.width(4.dp))
                                                    Text(
                                                        text = if (isLocked) t("exam_unlock_pro", "Unlock") else t("exam_practice", "Practice"),
                                                        color = if (isLocked) accent else Color(0xFF0C0C0C),
                                                        fontSize = 11.sp,
                                                        fontWeight = FontWeight.Bold
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Exam Session Overlay
        activeSessionExam?.let { exam ->
            ExamSessionScreen(
                exam = exam,
                supabase = supabase,
                storage = storage,
                t = t,
                onOpenBookAtPage = onOpenBookAtPage,
                onClose = { activeSessionExam = null }
            )
        }
    }
}

@Composable
private fun ScopeChip(
    label: String,
    selected: Boolean,
    isStar: Boolean = false,
    onClick: () -> Unit
) {
    val colors = LinkUpTheme.colors
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(99.dp))
            .background(if (selected) colors.accentTeal.copy(alpha = 0.16f) else colors.surface)
            .border(1.dp, if (selected) colors.accentTeal else colors.border, RoundedCornerShape(99.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (isStar) {
            Icon(Icons.Rounded.Star, contentDescription = null, tint = Color(0xFFF1C40F), modifier = Modifier.size(13.dp))
            Spacer(Modifier.width(5.dp))
        }
        Text(
            text = label,
            color = if (selected) colors.accentTeal else colors.textSecondary,
            fontSize = 12.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
        )
    }
}

@Composable
private fun TermPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val colors = LinkUpTheme.colors
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(9.dp))
            .background(if (selected) colors.accentTeal else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp)
    ) {
        Text(
            text = label,
            color = if (selected) Color(0xFF0C0C0C) else colors.textSecondary,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold
        )
    }
}
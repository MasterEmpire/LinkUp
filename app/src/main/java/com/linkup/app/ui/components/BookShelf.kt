package com.linkup.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.linkup.app.data.BookItem
import com.linkup.app.ui.theme.LinkUpTheme
import kotlin.math.abs

@Composable
fun BookShelfPreview(
    items: List<BookItem>,
    isLoading: Boolean,
    t: (String, String) -> String,
    onExpandLibrary: () -> Unit,
    onBookClick: (BookItem) -> Unit,
    onExamTrigger: () -> Unit,
    onFlashcardTrigger: () -> Unit
) {
    val previewItems = remember(items) { items.take(3) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xFF3E2723), Color(0xFF2B1B17))
                )
            )
            .clickable(onClick = onExpandLibrary)
            .padding(top = 18.dp)
    ) {
        if (previewItems.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(145.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = if (isLoading) t("common_loading", "Loading...") else t("study_no_items", "No items discovered yet"),
                    color = Color.White.copy(alpha = 0.55f),
                    fontSize = 13.sp
                )
            }
        } else {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.Bottom
            ) {
                previewItems.forEach { item ->
                    Box(modifier = Modifier.weight(1f)) {
                        BookCardView(
                            item = item,
                            previewMode = true,
                            t = t,
                            onClick = {
                                when {
                                    item.isExamTrigger -> onExamTrigger()
                                    item.isFlashcardTrigger -> onFlashcardTrigger()
                                    else -> onBookClick(item)
                                }
                            }
                        )
                    }
                }
                repeat((3 - previewItems.size).coerceAtLeast(0)) {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        }

        // Wooden Shelf Ledge matching .shelf-wood
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp)
                .height(14.dp)
                .shadow(8.dp, RoundedCornerShape(3.dp))
                .clip(RoundedCornerShape(3.dp))
                .background(
                    Brush.verticalGradient(
                        listOf(Color(0xFF6D4C41), Color(0xFF4E342E))
                    )
                )
        )
    }
}

@Composable
fun FullBookShelfGrid(
    items: List<BookItem>,
    t: (String, String) -> String,
    onBookClick: (BookItem) -> Unit,
    onExamTrigger: () -> Unit,
    onFlashcardTrigger: () -> Unit
) {
    val rows = remember(items) { items.chunked(3) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xFF3E2723), Color(0xFF281814))
                )
            ),
        contentPadding = PaddingValues(top = 20.dp, bottom = 36.dp),
        verticalArrangement = Arrangement.spacedBy(26.dp)
    ) {
        items(rows) { rowItems ->
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.Bottom
                ) {
                    rowItems.forEach { item ->
                        Column(
                            modifier = Modifier.weight(1f),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            BookCardView(
                                item = item,
                                previewMode = false,
                                t = t,
                                onClick = {
                                    when {
                                        item.isExamTrigger -> onExamTrigger()
                                        item.isFlashcardTrigger -> onFlashcardTrigger()
                                        else -> onBookClick(item)
                                    }
                                }
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = item.title,
                                color = Color(0xFFF0F0F0),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                textAlign = TextAlign.Center,
                                lineHeight = 14.sp
                            )
                            if (!item.courseCode.isNullOrBlank()) {
                                Text(
                                    text = item.courseCode,
                                    color = LinkUpTheme.colors.accentTeal,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = FontFamily.Monospace
                                )
                            }
                        }
                    }
                    repeat((3 - rowItems.size).coerceAtLeast(0)) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }

                Spacer(Modifier.height(6.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 6.dp)
                        .height(14.dp)
                        .shadow(8.dp, RoundedCornerShape(3.dp))
                        .clip(RoundedCornerShape(3.dp))
                        .background(
                            Brush.verticalGradient(
                                listOf(Color(0xFF6D4C41), Color(0xFF4E342E))
                            )
                        )
                )
            }
        }
    }
}

@Composable
private fun BookCardView(
    item: BookItem,
    previewMode: Boolean,
    t: (String, String) -> String,
    onClick: () -> Unit
) {
    val colors = LinkUpTheme.colors
    val hasCover = !item.coverUrl.isNullOrBlank()
    val fallbackBrush = remember(item.title) {
        val hash = item.title.fold(0) { acc, c -> c.code + ((acc shl 5) - acc) }
        val hue1 = (abs(hash) % 360).toFloat()
        val hue2 = ((abs(hash) + 40) % 360).toFloat()
        Brush.linearGradient(
            listOf(
                Color.hsl(hue1, 0.50f, 0.28f),
                Color.hsl(hue2, 0.60f, 0.14f)
            )
        )
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(3f / 4.2f)
            .shadow(10.dp, RoundedCornerShape(4.dp))
            .clip(RoundedCornerShape(4.dp))
            .background(
                when {
                    item.isExamTrigger && !hasCover -> Brush.linearGradient(listOf(Color(0xFF3D2B1F), Color(0xFF1A1410)))
                    item.isFlashcardTrigger && !hasCover -> Brush.linearGradient(listOf(Color(0xFF0E241F), Color(0xFF061310)))
                    else -> fallbackBrush
                }
            )
            .then(
                when {
                    item.isExamTrigger -> Modifier.border(1.dp, colors.linkoinGold.copy(alpha = 0.45f), RoundedCornerShape(4.dp))
                    item.isFlashcardTrigger -> Modifier.border(1.5.dp, colors.accentTeal.copy(alpha = 0.55f), RoundedCornerShape(4.dp))
                    else -> Modifier
                }
            )
            .clickable(onClick = onClick)
    ) {
        if (hasCover) {
            AsyncImage(
                model = item.coverUrl,
                contentDescription = item.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            if (previewMode && !item.isExamTrigger && !item.isFlashcardTrigger) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .background(
                            Brush.verticalGradient(listOf(Color.Transparent, Color(0xE6000000)))
                        )
                        .padding(horizontal = 6.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = item.title,
                        color = Color.White,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        lineHeight = 12.sp
                    )
                }
            }
        } else if (item.isExamTrigger) {
            Column(
                modifier = Modifier.fillMaxSize().padding(8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Icon(Icons.Rounded.AccountBalance, contentDescription = null, tint = colors.linkoinGold, modifier = Modifier.size(22.dp))
                Spacer(Modifier.height(4.dp))
                Text(
                    text = t("exams", "EXAMS").uppercase(),
                    color = colors.linkoinGold,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Serif
                )
            }
        } else if (item.isFlashcardTrigger) {
            Column(
                modifier = Modifier.fillMaxSize().padding(8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Icon(Icons.Rounded.Bolt, contentDescription = null, tint = colors.accentTeal, modifier = Modifier.size(24.dp))
                Spacer(Modifier.height(4.dp))
                Text(
                    text = t("ac_cards_word", "CARDS").uppercase(),
                    color = Color.White,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Serif
                )
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(6.dp)
                    .border(1.dp, Color(0x66C5A059), RoundedCornerShape(3.dp))
                    .padding(6.dp),
                verticalArrangement = Arrangement.SpaceBetween,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                if (!item.courseCode.isNullOrBlank()) {
                    Text(
                        text = item.courseCode,
                        color = Color(0xFFC5A059),
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace
                    )
                } else {
                    Spacer(Modifier.height(4.dp))
                }
                Text(
                    text = item.title,
                    color = Color.White,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                    lineHeight = 13.sp
                )
                Icon(
                    imageVector = Icons.Rounded.Bookmark,
                    contentDescription = null,
                    tint = Color(0xFFC5A059),
                    modifier = Modifier.size(14.dp)
                )
            }
        }
    }
}
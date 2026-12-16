package com.linkup.app.ui.reader

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.List
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.linkup.app.data.TocNode
import com.linkup.app.data.VisualSheet
import com.linkup.app.ui.theme.LinkUpTheme

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TableOfContentsSheet(
    tocData: List<TocNode>,
    isSheetMode: Boolean,
    visualSheets: List<VisualSheet>,
    activeSheetIndex: Int,
    t: (String, String) -> String,
    onNavigatePage: (Int) -> Unit,
    onJumpToSheet: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = LinkUpTheme.colors
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val expandedState = remember { mutableStateMapOf<String, Boolean>() }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colors.surface,
        contentColor = colors.textPrimary
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.75f)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = if (isSheetMode) Icons.Rounded.Layers else Icons.AutoMirrored.Rounded.List,
                        contentDescription = null,
                        tint = colors.accentTeal,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = if (isSheetMode) t("reader_note_outline", "Note Outline") else t("reader_contents", "Contents"),
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = colors.textPrimary
                    )
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(colors.bg)
                ) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close", tint = colors.textSecondary, modifier = Modifier.size(16.dp))
                }
            }
            HorizontalDivider(color = colors.border)

            if (isSheetMode) {
                if (visualSheets.isEmpty()) {
                    Box(modifier = Modifier.fillMaxWidth().padding(40.dp), contentAlignment = Alignment.Center) {
                        Text(
                            text = t("reader_no_sheets", "No note sheets staged for this course."),
                            color = colors.textSecondary,
                            fontSize = 14.sp
                        )
                    }
                } else {
                    LazyColumn(modifier = Modifier.fillMaxWidth()) {
                        itemsIndexed(visualSheets) { idx, sheet ->
                            val isCurrent = idx == activeSheetIndex
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(if (isCurrent) colors.accentTeal.copy(alpha = 0.1f) else colors.surface)
                                    .clickable {
                                        onJumpToSheet(idx)
                                        onDismiss()
                                    }
                                    .padding(horizontal = 20.dp, vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (isCurrent) {
                                    Icon(Icons.Rounded.Bookmark, contentDescription = null, tint = colors.accentTeal, modifier = Modifier.size(15.dp))
                                    Spacer(Modifier.width(8.dp))
                                }
                                Text(
                                    text = sheet.topicTitle ?: t("ac_sheet_n", "Sheet {n}").replace("{n}", "${idx + 1}"),
                                    color = if (isCurrent) colors.accentTeal else colors.textPrimary,
                                    fontSize = 14.sp,
                                    fontWeight = if (isCurrent) FontWeight.SemiBold else FontWeight.Normal,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Spacer(Modifier.width(8.dp))
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(colors.bg)
                                        .padding(horizontal = 8.dp, vertical = 4.dp)
                                ) {
                                    Text(
                                        text = "p. ${sheet.pageNumber}",
                                        color = colors.accentTeal,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        fontFamily = FontFamily.Monospace
                                    )
                                }
                            }
                            HorizontalDivider(color = colors.border.copy(alpha = 0.5f))
                        }
                    }
                }
            } else {
                if (tocData.isEmpty()) {
                    Box(modifier = Modifier.fillMaxWidth().padding(40.dp), contentAlignment = Alignment.Center) {
                        Text(
                            text = t("reader_no_toc", "No Table of Contents available."),
                            color = colors.textSecondary,
                            fontSize = 14.sp
                        )
                    }
                } else {
                    LazyColumn(modifier = Modifier.fillMaxWidth()) {
                        itemsIndexed(tocData) { idx, node ->
                            TocNodeRow(
                                node = node,
                                depth = 0,
                                keyPath = "$idx",
                                expandedState = expandedState,
                                onNavigatePage = { pg ->
                                    onNavigatePage(pg)
                                    onDismiss()
                                }
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
private fun TocNodeRow(
    node: TocNode,
    depth: Int,
    keyPath: String,
    expandedState: MutableMap<String, Boolean>,
    onNavigatePage: (Int) -> Unit
) {
    val colors = LinkUpTheme.colors
    val hasChildren = node.children.isNotEmpty()
    val expanded = expandedState[keyPath] ?: false

    Column {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable {
                    if (hasChildren) {
                        expandedState[keyPath] = !expanded
                    } else if (node.page != null) {
                        onNavigatePage(node.page)
                    }
                }
                .padding(start = (20 + depth * 16).dp, end = 16.dp, top = 13.dp, bottom = 13.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = node.title,
                color = colors.textPrimary,
                fontSize = if (depth == 0) 14.sp else 13.sp,
                fontWeight = if (depth == 0) FontWeight.SemiBold else FontWeight.Normal,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f).padding(end = 10.dp)
            )
            node.page?.let { pg ->
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(colors.bg)
                        .border(1.dp, colors.border, RoundedCornerShape(8.dp))
                        .clickable { onNavigatePage(pg) }
                        .padding(horizontal = 8.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = "$pg",
                        color = colors.accentTeal,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace
                    )
                }
            }
            if (hasChildren) {
                Spacer(Modifier.width(6.dp))
                Icon(
                    imageVector = if (expanded) Icons.Rounded.ExpandMore else Icons.Rounded.ChevronRight,
                    contentDescription = null,
                    tint = colors.textSecondary,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
        HorizontalDivider(color = colors.border.copy(alpha = 0.4f))
        if (hasChildren && expanded) {
            node.children.forEachIndexed { cIdx, child ->
                TocNodeRow(
                    node = child,
                    depth = depth + 1,
                    keyPath = "$keyPath-$cIdx",
                    expandedState = expandedState,
                    onNavigatePage = onNavigatePage
                )
            }
        }
    }
}
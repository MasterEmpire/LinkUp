package com.linkup.app.ui.miron

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.linkup.app.data.SupabaseClient
import com.linkup.app.ui.components.bounceClick
import com.linkup.app.ui.theme.LinkUpIcons
import com.linkup.app.ui.theme.LinkUpTheme
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sin

internal data class BoardNode(
    val id: String,
    val type: String,
    val title: String,
    val text: String,
    val imageUrl: String?,
    val side: String?,
    val x: Float,
    val y: Float
)

internal data class BoardEdge(
    val from: String,
    val to: String,
    val label: String?,
    val dashed: Boolean
)

internal fun computeNativeBoardLayout(payload: JSONObject): Pair<List<BoardNode>, List<BoardEdge>> {
    val layout = payload.optString("layout", "vertical-tree")
    val rawNodes = payload.optJSONArray("nodes") ?: payload.optJSONArray("elements") ?: JSONArray()
    val rawEdges = payload.optJSONArray("edges") ?: JSONArray()

    data class RawNode(
        val id: String,
        val type: String,
        val title: String,
        val text: String,
        val imageUrl: String?,
        val side: String?,
        val explicitX: Float?,
        val explicitY: Float?
    )

    val parsedNodes = (0 until rawNodes.length()).mapNotNull { i ->
        val o = rawNodes.optJSONObject(i) ?: return@mapNotNull null
        val id = o.optString("id", "n_$i")
        RawNode(
            id = id,
            type = o.optString("type", "rectangle"),
            title = o.optString("title", ""),
            text = o.optString("text", ""),
            imageUrl = o.optString("imageUrl", "").ifBlank { null },
            side = o.optString("side", "").ifBlank { null },
            explicitX = if (o.has("x") && !o.isNull("x")) o.optDouble("x").toFloat() else null,
            explicitY = if (o.has("y") && !o.isNull("y")) o.optDouble("y").toFloat() else null
        )
    }

    val edges = (0 until rawEdges.length()).mapNotNull { i ->
        val o = rawEdges.optJSONObject(i) ?: return@mapNotNull null
        BoardEdge(
            from = o.optString("from", ""),
            to = o.optString("to", ""),
            label = o.optString("label", "").ifBlank { null },
            dashed = o.optString("style", "") == "dashed"
        )
    }

    val useFlow = payload.optString("action", "") == "draw_flow" || payload.optString("action", "") == "draw" || edges.isNotEmpty()
    val pos = mutableMapOf<String, Pair<Float, Float>>()

    if (useFlow && parsedNodes.isNotEmpty()) {
        val adj = mutableMapOf<String, MutableList<String>>()
        val inDeg = mutableMapOf<String, Int>()
        parsedNodes.forEach { adj[it.id] = mutableListOf(); inDeg[it.id] = 0 }
        edges.forEach { e ->
            adj[e.from]?.add(e.to)
            inDeg[e.to] = (inDeg[e.to] ?: 0) + 1
        }
        val roots = parsedNodes.filter { (inDeg[it.id] ?: 0) == 0 }.ifEmpty { listOf(parsedNodes.first()) }
        val visited = mutableSetOf<String>()
        val xGap = 310f
        val yGap = 240f

        fun placeSubtree(nodeId: String, px: Float, py: Float) {
            if (!visited.add(nodeId)) return
            pos[nodeId] = px to py
            val kids = (adj[nodeId] ?: emptyList()).filter { it !in visited }
            if (kids.isEmpty()) return
            if (layout == "horizontal-process") {
                val startY = py - ((kids.size - 1) * yGap) / 2f
                kids.forEachIndexed { idx, cid -> placeSubtree(cid, px + xGap, startY + idx * yGap) }
            } else {
                val startX = px - ((kids.size - 1) * xGap) / 2f
                kids.forEachIndexed { idx, cid -> placeSubtree(cid, startX + idx * xGap, py + yGap) }
            }
        }

        when (layout) {
            "circular-cycle" -> {
                val r = max(230f, parsedNodes.size * 52f)
                parsedNodes.forEachIndexed { idx, n ->
                    val a = (idx.toFloat() / parsedNodes.size.toFloat()) * (2f * PI.toFloat())
                    pos[n.id] = (cos(a) * r) to (sin(a) * r)
                }
            }
            "comparison-split" -> {
                var ly = 0f; var ry = 0f
                parsedNodes.forEach { n ->
                    when (n.side) {
                        "left" -> { pos[n.id] = -230f to ly; ly += yGap }
                        "right" -> { pos[n.id] = 230f to ry; ry += yGap }
                        else -> pos[n.id] = 0f to max(ly, ry)
                    }
                }
                val lMid = max(0f, ly - yGap) / 2f
                val rMid = max(0f, ry - yGap) / 2f
                parsedNodes.forEach { n ->
                    pos[n.id]?.let { (x, y) ->
                        if (n.side == "left") pos[n.id] = x to (y - lMid)
                        else if (n.side == "right") pos[n.id] = x to (y - rMid)
                    }
                }
            }
            "split-list" -> {
                val lefts = parsedNodes.filter { it.side == "left" }
                val rights = parsedNodes.filter { it.side == "right" }
                val rowGap = 210f
                lefts.forEachIndexed { idx, ln ->
                    pos[ln.id] = -150f to (idx * rowGap)
                    visited.add(ln.id)
                    val edge = edges.firstOrNull { it.from == ln.id || it.to == ln.id }
                    val partnerId = if (edge?.from == ln.id) edge.to else edge?.from
                    rights.firstOrNull { it.id == partnerId }?.let { rn ->
                        pos[rn.id] = 150f to (idx * rowGap)
                        visited.add(rn.id)
                    }
                }
                var ry = 0f
                rights.filter { it.id !in visited }.forEach { rn ->
                    pos[rn.id] = 190f to ry
                    ry += rowGap
                }
                val mid = ((lefts.size - 1).coerceAtLeast(0) * rowGap) / 2f
                pos.keys.forEach { k -> pos[k]?.let { (x, y) -> pos[k] = x to (y - mid) } }
            }
            "horizontal-process" -> {
                val startY = -((roots.size - 1) * yGap * 1.6f) / 2f
                roots.forEachIndexed { idx, r -> placeSubtree(r.id, 0f, startY + idx * yGap * 1.6f) }
            }
            else -> {
                val startX = -((roots.size - 1) * xGap * 1.6f) / 2f
                roots.forEachIndexed { idx, r -> placeSubtree(r.id, startX + idx * xGap * 1.6f, 0f) }
            }
        }
    }

    val nodes = parsedNodes.map { n ->
        val fallback = pos[n.id] ?: (0f to 0f)
        BoardNode(
            id = n.id,
            type = n.type,
            title = n.title,
            text = n.text,
            imageUrl = n.imageUrl,
            side = n.side,
            x = if (useFlow) fallback.first else (n.explicitX ?: fallback.first),
            y = if (useFlow) fallback.second else (n.explicitY ?: fallback.second)
        )
    }
    return nodes to edges
}

@Composable
fun InlineBoardTriggerButton(
    boardId: String,
    supabase: SupabaseClient,
    t: (String, String) -> String,
    onOpenBoard: (JSONObject) -> Unit
) {
    val colors = LinkUpTheme.colors
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var loading by remember(boardId) { mutableStateOf(false) }

    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .background(colors.accentTeal.copy(alpha = 0.12f))
            .border(1.dp, colors.accentTeal, RoundedCornerShape(12.dp))
            .bounceClick(enabled = !loading) {
                loading = true
                scope.launch {
                    supabase.fetchBoardDrawingPayload(boardId)
                        .onSuccess { payload -> onOpenBoard(payload) }
                        .onFailure {
                            Toast.makeText(context, "Board asset not found.", Toast.LENGTH_SHORT).show()
                        }
                    loading = false
                }
            }
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (loading) {
            CircularProgressIndicator(color = colors.accentTeal, strokeWidth = 2.dp, modifier = Modifier.size(15.dp))
        } else {
            Icon(LinkUpIcons.Layers, contentDescription = null, tint = colors.accentTeal, modifier = Modifier.size(16.dp))
        }
        Text(
            text = if (loading) t("board_fetch_asset", "Fetching Asset...") else t("board_view_diag", "View Diagram / Board"),
            color = colors.accentTeal,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold
        )
    }
}

@Composable
fun InteractiveBoardOverlay(
    payload: JSONObject,
    onClose: () -> Unit
) {
    val colors = LinkUpTheme.colors
    val (nodes, edges) = remember(payload) { computeNativeBoardLayout(payload) }
    val nodeMap = remember(nodes) { nodes.associateBy { it.id } }

    var scale by remember(payload) { mutableFloatStateOf(0.82f) }
    var panOffset by remember(payload) { mutableStateOf(Offset.Zero) }

    BackHandler { onClose() }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xF507080B))
            .pointerInput(payload) {
                detectTransformGestures { _, pan, zoom, _ ->
                    scale = (scale * zoom).coerceIn(0.3f, 3.2f)
                    panOffset += pan
                }
            }
    ) {
        // Transformed Canvas Layer
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                    translationX = panOffset.x
                    translationY = panOffset.y
                },
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val cx = size.width / 2f
                val cy = size.height / 2f
                val teal = colors.accentTeal
                val dashEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 10f))

                edges.forEach { edge ->
                    val from = nodeMap[edge.from] ?: return@forEach
                    val to = nodeMap[edge.to] ?: return@forEach
                    val x1 = cx + from.x * density
                    val y1 = cy + from.y * density
                    val x2 = cx + to.x * density
                    val y2 = cy + to.y * density
                    val mx = (x1 + x2) / 2f
                    val my = (y1 + y2) / 2f

                    val path = Path().apply {
                        moveTo(x1, y1)
                        quadraticBezierTo(mx, y1, x2, y2)
                    }
                    drawPath(
                        path = path,
                        color = teal.copy(alpha = 0.72f),
                        style = Stroke(width = 3.dp.toPx(), pathEffect = if (edge.dashed) dashEffect else null)
                    )

                    val angle = atan2(y2 - y1, x2 - x1)
                    val arrowLen = 11.dp.toPx()
                    val head = Path().apply {
                        moveTo(x2, y2)
                        lineTo(x2 - arrowLen * cos(angle - 0.45f), y2 - arrowLen * sin(angle - 0.45f))
                        lineTo(x2 - arrowLen * cos(angle + 0.45f), y2 - arrowLen * sin(angle + 0.45f))
                        close()
                    }
                    drawPath(path = head, color = teal)
                }
            }

            nodes.forEach { node ->
                val isCircle = node.type == "circle"
                val nodeShape = if (isCircle) CircleShape else RoundedCornerShape(16.dp)
                Column(
                    modifier = Modifier
                        .offset {
                            IntOffset(
                                x = (node.x * density).roundToInt(),
                                y = (node.y * density).roundToInt()
                            )
                        }
                        .width(if (isCircle) 160.dp else 195.dp)
                        .clip(nodeShape)
                        .background(Color(0xFF14171F))
                        .border(1.8.dp, colors.accentTeal, nodeShape)
                        .padding(14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (node.title.isNotBlank()) {
                        Text(
                            text = node.title.uppercase(),
                            color = colors.accentTeal,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.8.sp,
                            textAlign = TextAlign.Center
                        )
                    }
                    if (!node.imageUrl.isNullOrBlank()) {
                        AsyncImage(
                            model = node.imageUrl,
                            contentDescription = node.title,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(100.dp)
                                .clip(RoundedCornerShape(8.dp))
                        )
                    }
                    if (node.text.isNotBlank()) {
                        Text(
                            text = node.text,
                            color = Color(0xFFF3F4F6),
                            fontSize = 12.sp,
                            lineHeight = 17.sp,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        }

        // Top Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = payload.optString("title", "Interactive Diagram"),
                color = colors.accentTeal,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier
                    .clip(RoundedCornerShape(99.dp))
                    .background(Color(0xCC12141C))
                    .border(1.dp, colors.accentTeal.copy(alpha = 0.4f), RoundedCornerShape(99.dp))
                    .padding(horizontal = 12.dp, vertical = 6.dp)
            )
            IconButton(
                onClick = onClose,
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(Color(0xCC181B22))
                    .border(1.dp, Color.White.copy(alpha = 0.2f), CircleShape)
            ) {
                Icon(LinkUpIcons.X, contentDescription = "Close Board", tint = Color.White, modifier = Modifier.size(18.dp))
            }
        }
    }
}
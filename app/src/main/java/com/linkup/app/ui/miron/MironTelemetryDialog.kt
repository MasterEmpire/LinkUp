package com.linkup.app.ui.miron

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.linkup.app.ui.components.SleekModalDialog
import com.linkup.app.ui.components.SleekPrimaryButton
import com.linkup.app.ui.theme.LinkUpIcons
import com.linkup.app.ui.theme.LinkUpTheme
import org.json.JSONObject
import kotlin.math.max

private data class TelemetryRow(
    val label: String,
    val ms: Long? = null,
    val metaText: String? = null,
    val highlight: Boolean = false
)

@Composable
fun MironTelemetryDialog(
    telemetryJson: JSONObject,
    onDismiss: () -> Unit
) {
    val colors = LinkUpTheme.colors
    val context = LocalContext.current
    var copied by remember { mutableStateOf(false) }

    val c = telemetryJson.optJSONObject("client") ?: JSONObject()
    val e = telemetryJson.optJSONObject("edge") ?: JSONObject()
    val p = telemetryJson.optJSONObject("phone") ?: JSONObject()

    fun optLong(obj: JSONObject, key: String): Long? = if (obj.has(key) && !obj.isNull(key)) obj.optLong(key) else null
    fun delta(b: Long?, a: Long?): Long? = if (b != null && a != null) max(0L, b - a) else null

    val providerUsed = telemetryJson.optString("provider_used", "?")
    val fallback = telemetryJson.optString("fallback_reason", "").takeIf { it.isNotBlank() && it != "null" }

    val rows = listOf(
        TelemetryRow("Provider", metaText = if (fallback != null) "$providerUsed (fallback: $fallback)" else providerUsed),
        TelemetryRow("1. Client Pre-Invoke (DB thread/msg)", ms = optLong(c, "pre_invoke_ms")),
        TelemetryRow("2. Edge Auth", ms = optLong(e, "auth_done")),
        TelemetryRow("3. Edge Credits RPC", ms = delta(optLong(e, "credits_done"), optLong(e, "auth_done"))),
        TelemetryRow("4. Edge Profile Fetch", ms = delta(optLong(e, "profile_done"), optLong(e, "credits_done"))),
        TelemetryRow("5. Edge Bridge Config & Workers", ms = delta(optLong(e, "bridge_cfg_done"), optLong(e, "profile_done"))),
        TelemetryRow("6. Edge Job Insert", ms = delta(optLong(e, "job_inserted"), optLong(e, "bridge_cfg_done"))),
        TelemetryRow("7. Edge Realtime Sub + Doorbell", ms = delta(optLong(e, "doorbell_sent"), optLong(e, "job_inserted"))),
        TelemetryRow("8. Pickup Wait (Doorbell → Claim)", ms = delta(optLong(e, "bridge_claimed"), optLong(e, "doorbell_sent"))),
        TelemetryRow("9. Phone Claim RPC", ms = optLong(p, "claim_rpc_ms")),
        TelemetryRow("10. Phone Stream Subscribe", ms = optLong(p, "stream_sub_ms")),
        TelemetryRow("11. Phone Slot Acquire/Boot", ms = optLong(p, "slot_acquire_ms")),
        TelemetryRow("12. Phone Configure / SysPrompt", ms = optLong(p, "configure_ms")),
        TelemetryRow("13. Phone Thread Swap", ms = optLong(p, "swap_ms")),
        TelemetryRow("14. AI Studio → First Token", ms = optLong(p, "send_to_first_token_ms"), highlight = true),
        TelemetryRow("15. AI Studio Internal Wire TTFT", ms = optLong(p, "wire_ttft_ms")),
        TelemetryRow("16. Thinking → First Output", ms = delta(optLong(p, "send_to_first_output_ms"), optLong(p, "send_to_first_thought_ms"))),
        TelemetryRow("17. First Real Thinking", ms = optLong(c, "first_thinking_ms")),
        TelemetryRow("18. Answer TTFT (First Word)", ms = optLong(c, "first_chunk_ms"), highlight = true),
        TelemetryRow("19. Total Client Wall Time", ms = optLong(c, "total_ms"))
    ).filter { it.metaText != null || it.ms != null }

    val maxStep = rows.filter { !it.highlight && it.ms != null }.maxOfOrNull { it.ms!! }?.coerceAtLeast(1L) ?: 1L

    SleekModalDialog(
        onDismissRequest = onDismiss,
        icon = LinkUpIcons.Clock,
        iconTint = colors.accentTeal,
        eyebrow = "DEV TELEMETRY",
        title = "Pipeline Latency",
        body = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 360.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                rows.forEach { row ->
                    if (row.metaText != null) {
                        Text(
                            text = "${row.label}: ${row.metaText}",
                            color = colors.textPrimary,
                            fontSize = 12.sp,
                            fontFamily = FontFamily.Monospace,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(colors.bg.copy(alpha = 0.6f))
                                .padding(horizontal = 10.dp, vertical = 7.dp)
                        )
                    } else {
                        val ms = row.ms ?: 0L
                        val isHot = !row.highlight && ms >= 1500L
                        val pct = if (row.highlight) 1f else (ms.toFloat() / maxStep.toFloat()).coerceIn(0.03f, 1f)
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (row.highlight) colors.accentTeal.copy(alpha = 0.14f) else colors.bg.copy(alpha = 0.45f))
                                .border(
                                    width = if (row.highlight) 1.dp else 0.dp,
                                    color = if (row.highlight) colors.accentTeal.copy(alpha = 0.45f) else Color.Transparent,
                                    shape = RoundedCornerShape(8.dp)
                                )
                                .padding(horizontal = 10.dp, vertical = 7.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = row.label,
                                    color = if (row.highlight) colors.accentTeal else colors.textSecondary,
                                    fontSize = 11.sp,
                                    fontFamily = FontFamily.Monospace,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = "$ms ms",
                                    color = when {
                                        row.highlight -> colors.accentTeal
                                        isHot -> Color(0xFFFF7B72)
                                        else -> colors.textPrimary
                                    },
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = FontFamily.Monospace
                                )
                            }
                            if (!row.highlight) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(4.dp)
                                        .clip(RoundedCornerShape(99.dp))
                                        .background(colors.border)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth(pct)
                                            .height(4.dp)
                                            .clip(RoundedCornerShape(99.dp))
                                            .background(
                                                if (isHot) Brush.horizontalGradient(listOf(Color(0xFFFFAB40), Color(0xFFFF5252)))
                                                else Brush.horizontalGradient(listOf(colors.accentTeal, Color(0xFF58A6FF)))
                                            )
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        actions = {
            SleekPrimaryButton(
                text = if (copied) "Copied JSON!" else "Copy Telemetry JSON",
                leadingIcon = if (copied) LinkUpIcons.Check else LinkUpIcons.Copy,
                onClick = {
                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    cm.setPrimaryClip(ClipData.newPlainText("Miron Telemetry", telemetryJson.toString(2)))
                    copied = true
                    Toast.makeText(context, "Copied Telemetry JSON", Toast.LENGTH_SHORT).show()
                },
                modifier = Modifier.fillMaxWidth()
            )
        }
    )
}
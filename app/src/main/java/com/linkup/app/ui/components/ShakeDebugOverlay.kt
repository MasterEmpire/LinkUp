package com.linkup.app.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.SystemClock
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.linkup.app.ui.theme.LinkUpIcons
import com.linkup.app.ui.theme.LinkUpTheme
import com.linkup.app.util.AppDebugLog
import kotlin.math.sqrt

@Composable
fun ShakeDebugOverlay() {
    val context = LocalContext.current
    val colors = LinkUpTheme.colors
    var isOpen by remember { mutableStateOf(false) }

    DisposableEffect(context) {
        val sm = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        val accel = sm?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        if (sm == null || accel == null) {
            onDispose { }
        } else {
            var lastSpikeMs = 0L
            var spikeCount = 0
            var lastOpenMs = 0L

            val listener = object : SensorEventListener {
                override fun onSensorChanged(event: SensorEvent?) {
                    val v = event?.values ?: return
                    val gX = v[0] / SensorManager.GRAVITY_EARTH
                    val gY = v[1] / SensorManager.GRAVITY_EARTH
                    val gZ = v[2] / SensorManager.GRAVITY_EARTH
                    val gForce = sqrt(gX * gX + gY * gY + gZ * gZ)
                    val now = SystemClock.elapsedRealtime()

                    if (gForce > 2.6f) {
                        if (now - lastSpikeMs > 650L) {
                            spikeCount = 0
                        }
                        lastSpikeMs = now
                        spikeCount++
                        if ((spikeCount >= 2 || gForce > 3.2f) && (now - lastOpenMs > 1500L)) {
                            lastOpenMs = now
                            spikeCount = 0
                            isOpen = true
                        }
                    }
                }

                override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
            }

            sm.registerListener(listener, accel, SensorManager.SENSOR_DELAY_UI)
            onDispose {
                sm.unregisterListener(listener)
            }
        }
    }

    if (!isOpen) return

    val logs by AppDebugLog.entries.collectAsState()
    val scrollState = rememberScrollState()

    LaunchedEffect(isOpen, logs.size) {
        if (isOpen && logs.isNotEmpty()) {
            scrollState.scrollTo(scrollState.maxValue)
        }
    }

    Dialog(
        onDismissRequest = { isOpen = false },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xF507090F))
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "GLOBAL LOGS",
                        color = colors.accentTeal,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "${logs.size}",
                        color = Color(0xFF06090B),
                        fontFamily = FontFamily.Monospace,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier
                            .clip(RoundedCornerShape(99.dp))
                            .background(colors.accentTeal)
                            .padding(horizontal = 8.dp, vertical = 2.dp)
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(99.dp))
                            .background(colors.accentTeal)
                            .clickable {
                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                cm.setPrimaryClip(ClipData.newPlainText("LinkUp Logs", AppDebugLog.exportAll()))
                                Toast.makeText(context, "Copied ${logs.size} log(s)", Toast.LENGTH_SHORT).show()
                            }
                            .padding(horizontal = 12.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(LinkUpIcons.Copy, contentDescription = "Copy All", tint = Color(0xFF06090B), modifier = Modifier.size(13.dp))
                        Text("Copy All", color = Color(0xFF06090B), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }

                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(99.dp))
                            .background(Color(0xFF1E293B))
                            .border(1.dp, Color(0xFF334155), RoundedCornerShape(99.dp))
                            .clickable { AppDebugLog.clear() }
                            .padding(horizontal = 12.dp, vertical = 7.dp)
                    ) {
                        Text("Clear", color = Color(0xFFF8FAFC), fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    }

                    IconButton(
                        onClick = { isOpen = false },
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(colors.liveRed.copy(alpha = 0.16f))
                            .border(1.dp, colors.liveRed.copy(alpha = 0.4f), CircleShape)
                    ) {
                        Icon(LinkUpIcons.X, contentDescription = "Close", tint = colors.liveRed, modifier = Modifier.size(16.dp))
                    }
                }
            }

            Text(
                text = "Hold any text below to select & copy natively. Shake phone anytime to open.",
                color = Color(0xFF94A3B8),
                fontSize = 11.5.sp
            )

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color(0xFF0B111D))
                    .border(1.dp, Color(0xFF1E293B), RoundedCornerShape(14.dp))
                    .padding(12.dp)
            ) {
                if (logs.isEmpty()) {
                    Text(
                        text = "No logs recorded yet.",
                        color = Color(0xFF64748B),
                        fontFamily = FontFamily.Monospace,
                        fontSize = 12.sp,
                        modifier = Modifier.align(Alignment.Center)
                    )
                } else {
                    SelectionContainer {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .verticalScroll(scrollState)
                        ) {
                            val formatted = remember(logs) {
                                buildAnnotatedString {
                                    logs.forEachIndexed { idx, entry ->
                                        val lvlCol = when (entry.level) {
                                            "E" -> Color(0xFFFF6B81)
                                            "W" -> Color(0xFFFBBF24)
                                            else -> Color(0xFF3EE4C0)
                                        }
                                        withStyle(SpanStyle(color = Color(0xFF64748B))) {
                                            append("${entry.time} ")
                                        }
                                        withStyle(SpanStyle(color = lvlCol, fontWeight = FontWeight.Bold)) {
                                            append("[${entry.level}/${entry.tag}] ")
                                        }
                                        withStyle(SpanStyle(color = Color(0xFFE2E8F0))) {
                                            append(entry.message)
                                        }
                                        if (idx < logs.lastIndex) append("\n")
                                    }
                                }
                            }
                            Text(
                                text = formatted,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 11.5.sp,
                                lineHeight = 16.sp
                            )
                        }
                    }
                }
            }
        }
    }
}
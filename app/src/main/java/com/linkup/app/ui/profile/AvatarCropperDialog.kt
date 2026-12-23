package com.linkup.app.ui.profile

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas as AndroidCanvas
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.media.ExifInterface
import android.net.Uri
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.linkup.app.ui.components.SleekPrimaryButton
import com.linkup.app.ui.components.SleekSecondaryButton
import com.linkup.app.ui.components.sleekCard
import com.linkup.app.ui.theme.LinkUpIcons
import com.linkup.app.ui.theme.LinkUpTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import kotlin.math.max
import kotlin.math.roundToInt

private fun decodeSampledOrientedBitmap(context: Context, uri: Uri, maxDim: Int = 1440): Bitmap? {
    val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    context.contentResolver.openInputStream(uri)?.use {
        BitmapFactory.decodeStream(it, null, boundsOpts)
    } ?: return null

    var sample = 1
    while (boundsOpts.outWidth / sample > maxDim || boundsOpts.outHeight / sample > maxDim) {
        sample *= 2
    }

    val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sample }
    val raw = context.contentResolver.openInputStream(uri)?.use {
        BitmapFactory.decodeStream(it, null, decodeOpts)
    } ?: return null

    val rotationDegrees = try {
        context.contentResolver.openInputStream(uri)?.use { stream ->
            when (ExifInterface(stream).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
                ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                else -> 0f
            }
        } ?: 0f
    } catch (_: Exception) {
        0f
    }

    if (rotationDegrees == 0f) return raw
    val matrix = Matrix().apply { postRotate(rotationDegrees) }
    val rotated = Bitmap.createBitmap(raw, 0, 0, raw.width, raw.height, matrix, true)
    if (rotated !== raw) raw.recycle()
    return rotated
}

private fun cropBitmapToCirclePng(
    source: Bitmap,
    viewportPx: Float,
    zoom: Float,
    offset: Offset
): ByteArray {
    val outSize = 512
    val out = Bitmap.createBitmap(outSize, outSize, Bitmap.Config.ARGB_8888)
    val canvas = AndroidCanvas(out)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)

    val circlePath = android.graphics.Path().apply {
        addCircle(outSize / 2f, outSize / 2f, outSize / 2f, android.graphics.Path.Direction.CW)
    }
    canvas.save()
    canvas.clipPath(circlePath)
    canvas.drawColor(android.graphics.Color.parseColor("#0F1014"))

    val ratioToOut = outSize / viewportPx
    val baseScale = max(viewportPx / source.width.toFloat(), viewportPx / source.height.toFloat())
    val drawW = source.width * baseScale * zoom * ratioToOut
    val drawH = source.height * baseScale * zoom * ratioToOut
    val centerX = outSize / 2f + offset.x * ratioToOut
    val centerY = outSize / 2f + offset.y * ratioToOut

    val dstRect = android.graphics.RectF(
        centerX - drawW / 2f,
        centerY - drawH / 2f,
        centerX + drawW / 2f,
        centerY + drawH / 2f
    )
    paint.xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_OVER)
    canvas.drawBitmap(source, null, dstRect, paint)
    canvas.restore()

    val stream = ByteArrayOutputStream()
    out.compress(Bitmap.CompressFormat.PNG, 100, stream)
    out.recycle()
    return stream.toByteArray()
}

@Composable
fun AvatarCropperDialog(
    imageUri: Uri,
    t: (String, String) -> String,
    onCancel: () -> Unit,
    onSave: (ByteArray) -> Unit
) {
    val colors = LinkUpTheme.colors
    val context = LocalContext.current
    val density = LocalDensity.current

    val viewportDp = 256.dp
    val viewportPx = with(density) { viewportDp.toPx() }

    var bitmap by remember { mutableStateOf<Bitmap?>(null) }
    var failed by remember { mutableStateOf(false) }
    var zoom by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }

    LaunchedEffect(imageUri) {
        val decoded = withContext(Dispatchers.IO) {
            try { decodeSampledOrientedBitmap(context, imageUri) } catch (_: Exception) { null }
        }
        if (decoded == null) failed = true else bitmap = decoded
    }

    Dialog(
        onDismissRequest = onCancel,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.86f))
                .padding(22.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .sleekCard(
                        shape = RoundedCornerShape(26.dp),
                        containerColor = colors.surfaceElevated,
                        accentGlow = colors.accentTeal
                    )
                    .padding(22.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = t("crop_title", "Adjust Profile Picture"),
                    color = colors.textPrimary,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(18.dp))

                Box(
                    modifier = Modifier
                        .size(viewportDp)
                        .clip(CircleShape)
                        .background(Color(0xFF0F1014))
                        .border(2.5.dp, colors.accentTeal, CircleShape)
                        .pointerInput(bitmap) {
                            detectTransformGestures { _, pan, gestureZoom, _ ->
                                val nextZoom = (zoom * gestureZoom).coerceIn(1f, 3f)
                                zoom = nextZoom
                                offset += pan
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    val bmp = bitmap
                    when {
                        failed -> Text("Failed to load image.", color = colors.liveRed, fontSize = 13.sp)
                        bmp == null -> CircularProgressIndicator(color = colors.accentTeal)
                        else -> {
                            val imgBmp = remember(bmp) { bmp.asImageBitmap() }
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                val baseScale = max(
                                    size.width / bmp.width.toFloat(),
                                    size.height / bmp.height.toFloat()
                                )
                                val drawW = bmp.width * baseScale * zoom
                                val drawH = bmp.height * baseScale * zoom
                                val left = (size.width - drawW) / 2f + offset.x
                                val top = (size.height - drawH) / 2f + offset.y
                                drawImage(
                                    image = imgBmp,
                                    dstOffset = IntOffset(left.roundToInt(), top.roundToInt()),
                                    dstSize = IntSize(drawW.roundToInt(), drawH.roundToInt())
                                )
                            }
                        }
                    }
                }

                Spacer(Modifier.height(18.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(LinkUpIcons.ZoomOut, contentDescription = null, tint = colors.textSecondary, modifier = Modifier.size(18.dp))
                    Slider(
                        value = zoom,
                        onValueChange = { zoom = it },
                        valueRange = 1f..3f,
                        colors = SliderDefaults.colors(
                            thumbColor = colors.accentTeal,
                            activeTrackColor = colors.accentTeal,
                            inactiveTrackColor = colors.border
                        ),
                        modifier = Modifier.weight(1f)
                    )
                    Icon(LinkUpIcons.ZoomIn, contentDescription = null, tint = colors.textSecondary, modifier = Modifier.size(18.dp))
                }

                Spacer(Modifier.height(16.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    SleekSecondaryButton(
                        text = t("crop_cancel", "Cancel"),
                        onClick = onCancel,
                        contentColor = colors.textSecondary,
                        modifier = Modifier.weight(1f)
                    )
                    SleekPrimaryButton(
                        text = t("crop_apply", "Apply"),
                        enabled = bitmap != null,
                        onClick = {
                            val bmp = bitmap ?: return@SleekPrimaryButton
                            val pngBytes = cropBitmapToCirclePng(bmp, viewportPx, zoom, offset)
                            onSave(pngBytes)
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}
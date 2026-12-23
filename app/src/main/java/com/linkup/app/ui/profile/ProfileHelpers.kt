package com.linkup.app.ui.profile

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import java.net.URLEncoder

internal fun profileAvatarFallbackUrl(name: String?, size: Int = 256): String {
    val encoded = URLEncoder.encode(name?.takeIf { it.isNotBlank() } ?: "Scholar", "UTF-8")
    return "https://ui-avatars.com/api/?name=$encoded&background=1e1e1e&color=42d7b8&size=$size"
}

internal fun maskEmailAddress(email: String): String {
    if (!email.contains("@")) return email
    val parts = email.split("@", limit = 2)
    val local = parts[0]
    val domain = parts[1]
    return when {
        local.length <= 1 -> "*@$domain"
        local.length == 2 -> "${local[0]}*@$domain"
        local.length <= 4 -> "${local[0]}${"*".repeat(local.length - 2)}${local.last()}@$domain"
        else -> "${local.take(2)}${"*".repeat((local.length - 4).coerceAtMost(6))}${local.takeLast(2)}@$domain"
    }
}

internal fun normalizeEthiopianPhone(raw: String): String {
    val cleaned = raw.replace(Regex("\\s+"), "")
    if (cleaned.isEmpty()) return ""
    return when {
        cleaned.startsWith("+") -> cleaned
        cleaned.startsWith("0") -> "+251${cleaned.substring(1)}"
        else -> "+$cleaned"
    }
}

internal fun parseBoldHtmlText(raw: String): AnnotatedString {
    val regex = Regex("<strong>(.*?)</strong>", RegexOption.IGNORE_CASE)
    return buildAnnotatedString {
        var lastIndex = 0
        for (match in regex.findAll(raw)) {
            if (match.range.first > lastIndex) {
                append(raw.substring(lastIndex, match.range.first))
            }
            withStyle(SpanStyle(fontWeight = FontWeight.Bold)) {
                append(match.groupValues[1])
            }
            lastIndex = match.range.last + 1
        }
        if (lastIndex < raw.length) {
            append(raw.substring(lastIndex))
        }
    }
}

internal fun formatPriceValue(value: Double?): String {
    if (value == null) return "---"
    return if (value % 1.0 == 0.0) value.toInt().toString() else String.format(java.util.Locale.US, "%.2f", value)
}

internal fun openExternalUrl(context: Context, url: String) {
    try {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
        context.startActivity(intent)
    } catch (_: Exception) {
        Toast.makeText(context, "Could not open link.", Toast.LENGTH_SHORT).show()
    }
}
package com.linkup.app.ui.connect

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.linkup.app.data.SupabaseClient
import com.linkup.app.ui.theme.LinkUpTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.json.JSONObject

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun GroupCreatorScreen(
    currentUserId: String,
    initialMode: String?, // "academic" | "class" | null
    supabase: SupabaseClient,
    t: (String, String) -> String,
    onCreated: () -> Unit,
    onClose: () -> Unit
) {
    val colors = LinkUpTheme.colors
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var type by remember { mutableStateOf(if (initialMode == "class" || initialMode == "academic") initialMode else "") }
    var step by remember { mutableIntStateOf(if (type.isNotEmpty()) 2 else 1) }
    var title by remember { mutableStateOf("") }
    var focus by remember { mutableStateOf(if (type == "class") "Class" else "") }
    var privacy by remember { mutableStateOf("public") }
    var slug by remember { mutableStateOf("") }
    var slugStatus by remember { mutableStateOf("idle") } // idle | invalid | checking | available | taken

    var loadingCount by remember { mutableStateOf(true) }
    var ownedCount by remember { mutableIntStateOf(0) }
    var submitting by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(currentUserId) {
        ownedCount = supabase.countOwnedGroups(currentUserId)
        loadingCount = false
    }

    LaunchedEffect(slug, type) {
        if (type != "class" || slug.isEmpty()) {
            slugStatus = "idle"
            return@LaunchedEffect
        }
        if (slug.length < 3) {
            slugStatus = "invalid"
            return@LaunchedEffect
        }
        slugStatus = "checking"
        delay(500L)
        val avail = supabase.checkSquadSlugAvailable(slug)
        slugStatus = if (avail) "available" else "taken"
    }

    BackHandler {
        if (!submitting) onClose()
    }

    fun submitCreate() {
        if (title.trim().length < 3) {
            errorMsg = "Name must be at least 3 characters."
            return
        }
        if (type == "class" && slugStatus != "available") {
            errorMsg = "Please provide an available link handle."
            return
        }
        submitting = true
        errorMsg = null
        scope.launch {
            val meta = JSONObject()
                .put("focus", focus.ifBlank { "General" })
                .put("privacy", privacy)
            if (type == "class" && slug.isNotBlank()) meta.put("slug", slug)
            supabase.createStudyGroup(title.trim(), meta)
                .onSuccess { onCreated() }
                .onFailure { err ->
                    errorMsg = err.message ?: "Failed to create group."
                    submitting = false
                }
        }
    }

    Column(modifier = Modifier.fillMaxSize().background(colors.bg)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(colors.surface)
                .border(0.5.dp, colors.border)
                .statusBarsPadding()
                .padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = { if (!submitting) onClose() }) {
                Icon(Icons.Rounded.ChevronLeft, contentDescription = "Close", tint = colors.textPrimary)
            }
            Text(
                text = when (type) {
                    "class" -> t("create_official_class", "Create Official Class")
                    "academic" -> t("create_study_squad", "Create Study Squad")
                    else -> t("create_new_group", "Create New Group")
                },
                color = colors.textPrimary,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold
            )
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(22.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            when {
                loadingCount -> {
                    Box(modifier = Modifier.fillMaxWidth().padding(48.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = colors.accentTeal)
                    }
                }

                ownedCount >= 3 -> {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(20.dp))
                            .background(colors.surface)
                            .border(1.dp, colors.border, RoundedCornerShape(20.dp))
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(Icons.Rounded.Lock, contentDescription = null, tint = colors.warning, modifier = Modifier.size(44.dp))
                        Spacer(Modifier.height(12.dp))
                        Text(t("connect_limit_reached_title", "Limit Reached"), color = colors.textPrimary, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = t("connect_limit_reached_desc", "You have already established 3 study squads. Students are restricted to 3 active owned groups."),
                            color = colors.textSecondary,
                            fontSize = 13.sp,
                            textAlign = TextAlign.Center
                        )
                    }
                }

                else -> {
                    if (!errorMsg.isNullOrBlank()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(colors.liveRed.copy(alpha = 0.14f))
                                .padding(12.dp)
                        ) {
                            Text(errorMsg!!, color = colors.liveRed, fontSize = 13.sp)
                        }
                    }

                    if (step == 1) {
                        Text(t("select_group_format", "Select Format"), color = colors.textSecondary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(18.dp))
                                    .background(colors.surface)
                                    .border(1.dp, colors.border, RoundedCornerShape(18.dp))
                                    .clickable { type = "academic"; step = 2 }
                                    .padding(18.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Icon(Icons.AutoMirrored.Rounded.MenuBook, contentDescription = null, tint = colors.accentTeal, modifier = Modifier.size(32.dp))
                                Spacer(Modifier.height(10.dp))
                                Text(t("create_study_squad", "Study Squad"), color = colors.textPrimary, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                                Spacer(Modifier.height(4.dp))
                                Text(t("study_squad_desc", "Subject-specific prep & collaboration"), color = colors.textSecondary, fontSize = 11.sp, textAlign = TextAlign.Center)
                            }
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(18.dp))
                                    .background(colors.surface)
                                    .border(1.dp, colors.border, RoundedCornerShape(18.dp))
                                    .clickable { type = "class"; focus = "Class"; privacy = "public"; step = 2 }
                                    .padding(18.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Icon(Icons.Rounded.Groups, contentDescription = null, tint = Color(0xFF60A5FA), modifier = Modifier.size(32.dp))
                                Spacer(Modifier.height(10.dp))
                                Text(t("create_official_class", "Official Class"), color = colors.textPrimary, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                                Spacer(Modifier.height(4.dp))
                                Text(t("official_class_desc", "Section coordination & batch announcements"), color = colors.textSecondary, fontSize = 11.sp, textAlign = TextAlign.Center)
                            }
                        }
                    }

                    if (step == 2 && type == "academic") {
                        Text(t("connect_subject_classification", "Subject Classification"), color = colors.textPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf("Physics", "Chemistry", "Mathematics", "Biology", "CS", "General").forEach { subj ->
                                val active = focus == subj
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(if (active) colors.accentTeal else colors.surface)
                                        .border(1.dp, if (active) colors.accentTeal else colors.border, RoundedCornerShape(12.dp))
                                        .clickable { focus = subj }
                                        .padding(horizontal = 16.dp, vertical = 10.dp)
                                ) {
                                    Text(subj, color = if (active) Color.Black else colors.textPrimary, fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedButton(onClick = { if (!initialMode.isNullOrBlank()) onClose() else step = 1 }, modifier = Modifier.weight(1f)) {
                                Text(t("common_back", "Back"), color = colors.textSecondary)
                            }
                            Button(
                                enabled = focus.isNotBlank(),
                                onClick = { step = 3 },
                                colors = ButtonDefaults.buttonColors(containerColor = colors.accentTeal, contentColor = Color.Black),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(t("common_next", "Next"), fontWeight = FontWeight.Bold)
                            }
                        }
                    }

                    if (step == 3 && type == "academic") {
                        Text(t("group_name", "Squad Name"), color = colors.textPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                        OutlinedTextField(
                            value = title,
                            onValueChange = { title = it },
                            placeholder = { Text("e.g. Physics Core 101") },
                            singleLine = true,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = colors.accentTeal,
                                unfocusedBorderColor = colors.border,
                                focusedTextColor = colors.textPrimary,
                                unfocusedTextColor = colors.textPrimary
                            ),
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedButton(onClick = { step = 2 }, modifier = Modifier.weight(1f)) {
                                Text(t("common_back", "Back"), color = colors.textSecondary)
                            }
                            Button(
                                enabled = title.trim().length >= 3,
                                onClick = { step = 4 },
                                colors = ButtonDefaults.buttonColors(containerColor = colors.accentTeal, contentColor = Color.Black),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(t("common_continue", "Continue"), fontWeight = FontWeight.Bold)
                            }
                        }
                    }

                    if (step == 4 && type == "academic") {
                        Text(t("access_control", "Access Control"), color = colors.textPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                        listOf(
                            Triple("public", Icons.Rounded.Public, t("public_squad", "Public Squad") to t("public_squad_desc", "Searchable by anyone on the platform.")),
                            Triple("private", Icons.Rounded.Lock, t("private_squad", "Private Squad") to t("private_squad_desc", "Access restricted to invitees only."))
                        ).forEach { (key, icon, texts) ->
                            val active = privacy == key
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(if (active) colors.accentTeal.copy(alpha = 0.12f) else colors.surface)
                                    .border(1.dp, if (active) colors.accentTeal else colors.border, RoundedCornerShape(14.dp))
                                    .clickable { privacy = key }
                                    .padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(icon, contentDescription = null, tint = if (active) colors.accentTeal else colors.textSecondary)
                                Spacer(Modifier.width(12.dp))
                                Column {
                                    Text(texts.first, color = colors.textPrimary, fontWeight = FontWeight.Bold)
                                    Text(texts.second, color = colors.textSecondary, fontSize = 12.sp)
                                }
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedButton(enabled = !submitting, onClick = { step = 3 }, modifier = Modifier.weight(1f)) {
                                Text(t("common_back", "Back"), color = colors.textSecondary)
                            }
                            Button(
                                enabled = !submitting,
                                onClick = ::submitCreate,
                                colors = ButtonDefaults.buttonColors(containerColor = colors.accentTeal, contentColor = Color.Black),
                                modifier = Modifier.weight(1f)
                            ) {
                                if (submitting) CircularProgressIndicator(color = Color.Black, strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
                                else Text(t("connect_initialize_btn", "Initialize"), fontWeight = FontWeight.Bold)
                            }
                        }
                    }

                    if (step == 2 && type == "class") {
                        Text(t("connect_class_section_name", "Class / Section Name"), color = colors.textPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                        OutlinedTextField(
                            value = title,
                            onValueChange = { title = it },
                            placeholder = { Text("e.g. Section B 2026") },
                            singleLine = true,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = colors.accentTeal,
                                unfocusedBorderColor = colors.border,
                                focusedTextColor = colors.textPrimary,
                                unfocusedTextColor = colors.textPrimary
                            ),
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedButton(onClick = { if (!initialMode.isNullOrBlank()) onClose() else step = 1 }, modifier = Modifier.weight(1f)) {
                                Text(t("common_back", "Back"), color = colors.textSecondary)
                            }
                            Button(
                                enabled = title.trim().length >= 3,
                                onClick = {
                                    if (slug.isBlank()) {
                                        slug = title.lowercase().replace(Regex("[^a-z0-9]"), "").take(20)
                                    }
                                    step = 3
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = colors.accentTeal, contentColor = Color.Black),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(t("common_next", "Next"), fontWeight = FontWeight.Bold)
                            }
                        }
                    }

                    if (step == 3 && type == "class") {
                        Text(t("connect_secure_invite_link", "Secure Invitation Link"), color = colors.textPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                        Text(t("connect_customize_handle", "Customize the public link handle for your class."), color = colors.textSecondary, fontSize = 12.sp)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(colors.surface)
                                .border(
                                    1.dp,
                                    when (slugStatus) {
                                        "available" -> colors.accentTeal
                                        "taken", "invalid" -> colors.liveRed
                                        else -> colors.border
                                    },
                                    RoundedCornerShape(12.dp)
                                )
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("?sq=", color = colors.textSecondary, fontFamily = FontFamily.Monospace, fontSize = 13.sp)
                            OutlinedTextField(
                                value = slug,
                                onValueChange = { v -> slug = v.lowercase().replace(Regex("[^a-z0-9]"), "").take(20) },
                                placeholder = { Text("handle") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            when (slugStatus) {
                                "checking" -> CircularProgressIndicator(color = colors.accentTeal, strokeWidth = 2.dp, modifier = Modifier.size(16.dp))
                                "available" -> Icon(Icons.Rounded.Check, contentDescription = null, tint = colors.accentTeal)
                                "taken", "invalid" -> Icon(Icons.Rounded.Close, contentDescription = null, tint = colors.liveRed)
                            }
                            if (slugStatus == "available") {
                                IconButton(onClick = {
                                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                    cm.setPrimaryClip(ClipData.newPlainText("Invite", "https://linkup.app/?sq=$slug"))
                                    Toast.makeText(context, "Invite link copied!", Toast.LENGTH_SHORT).show()
                                }) {
                                    Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy", tint = colors.accentTeal, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                        val hint = when (slugStatus) {
                            "invalid" -> "Must be at least 3 alphanumeric characters."
                            "taken" -> "This link handle is already taken."
                            "available" -> "Looks great! Handle is available."
                            else -> ""
                        }
                        if (hint.isNotEmpty()) {
                            Text(
                                text = hint,
                                color = if (slugStatus == "available") colors.accentTeal else colors.liveRed,
                                fontSize = 12.sp
                            )
                        }
                        HorizontalDivider(color = colors.border)
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedButton(enabled = !submitting, onClick = { step = 2 }, modifier = Modifier.weight(1f)) {
                                Text(t("common_back", "Back"), color = colors.textSecondary)
                            }
                            Button(
                                enabled = !submitting && slugStatus == "available",
                                onClick = ::submitCreate,
                                colors = ButtonDefaults.buttonColors(containerColor = colors.accentTeal, contentColor = Color.Black),
                                modifier = Modifier.weight(1f)
                            ) {
                                if (submitting) CircularProgressIndicator(color = Color.Black, strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
                                else Text(t("connect_establish_class", "Establish Class"), fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }
    }
}
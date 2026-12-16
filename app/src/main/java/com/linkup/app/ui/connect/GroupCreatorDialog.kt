package com.linkup.app.ui.connect

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.linkup.app.data.SupabaseClient
import com.linkup.app.ui.components.SleekPrimaryButton
import com.linkup.app.ui.components.SleekSecondaryButton
import com.linkup.app.ui.components.SleekTextField
import com.linkup.app.ui.components.bounceClick
import com.linkup.app.ui.components.sleekCard
import com.linkup.app.ui.theme.LinkUpIcons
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
    var slugStatus by remember { mutableStateOf("idle") }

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
                .background(colors.surfaceElevated)
                .border(0.5.dp, colors.border)
                .statusBarsPadding()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(colors.bg.copy(alpha = 0.6f))
                    .border(1.dp, colors.border, CircleShape)
                    .bounceClick(enabled = !submitting, onClick = onClose),
                contentAlignment = Alignment.Center
            ) {
                Icon(LinkUpIcons.ChevronLeft, contentDescription = "Close", tint = colors.textPrimary, modifier = Modifier.size(18.dp))
            }
            Spacer(Modifier.width(12.dp))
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
                            .sleekCard(
                                shape = RoundedCornerShape(22.dp),
                                containerColor = colors.surfaceElevated,
                                accentGlow = colors.warning
                            )
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(LinkUpIcons.Lock, contentDescription = null, tint = colors.warning, modifier = Modifier.size(40.dp))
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
                                .sleekCard(shape = RoundedCornerShape(12.dp), containerColor = colors.liveRed.copy(alpha = 0.14f), accentGlow = colors.liveRed)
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
                                    .sleekCard(shape = RoundedCornerShape(20.dp), containerColor = colors.surfaceElevated, accentGlow = colors.accentTeal)
                                    .bounceClick { type = "academic"; step = 2 }
                                    .padding(18.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Icon(LinkUpIcons.BookOpen, contentDescription = null, tint = colors.accentTeal, modifier = Modifier.size(30.dp))
                                Spacer(Modifier.height(10.dp))
                                Text(t("create_study_squad", "Study Squad"), color = colors.textPrimary, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                                Spacer(Modifier.height(4.dp))
                                Text(t("study_squad_desc", "Subject-specific prep & collaboration"), color = colors.textSecondary, fontSize = 11.sp, textAlign = TextAlign.Center)
                            }
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .sleekCard(shape = RoundedCornerShape(20.dp), containerColor = colors.surfaceElevated, accentGlow = Color(0xFF60A5FA))
                                    .bounceClick { type = "class"; focus = "Class"; privacy = "public"; step = 2 }
                                    .padding(18.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Icon(LinkUpIcons.Users, contentDescription = null, tint = Color(0xFF60A5FA), modifier = Modifier.size(30.dp))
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
                                        .sleekCard(
                                            shape = RoundedCornerShape(12.dp),
                                            containerColor = if (active) colors.accentTeal else colors.surfaceElevated,
                                            accentGlow = if (active) colors.accentTeal else null
                                        )
                                        .bounceClick { focus = subj }
                                        .padding(horizontal = 16.dp, vertical = 10.dp)
                                ) {
                                    Text(subj, color = if (active) Color(0xFF06090B) else colors.textPrimary, fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            SleekSecondaryButton(
                                text = t("common_back", "Back"),
                                onClick = { if (!initialMode.isNullOrBlank()) onClose() else step = 1 },
                                contentColor = colors.textSecondary,
                                modifier = Modifier.weight(1f)
                            )
                            SleekPrimaryButton(
                                text = t("common_next", "Next"),
                                enabled = focus.isNotBlank(),
                                onClick = { step = 3 },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    if (step == 3 && type == "academic") {
                        Text(t("group_name", "Squad Name"), color = colors.textPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                        SleekTextField(
                            value = title,
                            onValueChange = { title = it },
                            placeholder = "e.g. Physics Core 101"
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            SleekSecondaryButton(
                                text = t("common_back", "Back"),
                                onClick = { step = 2 },
                                contentColor = colors.textSecondary,
                                modifier = Modifier.weight(1f)
                            )
                            SleekPrimaryButton(
                                text = t("common_continue", "Continue"),
                                enabled = title.trim().length >= 3,
                                onClick = { step = 4 },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    if (step == 4 && type == "academic") {
                        Text(t("access_control", "Access Control"), color = colors.textPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                        listOf(
                            Triple("public", LinkUpIcons.Globe, t("public_squad", "Public Squad") to t("public_squad_desc", "Searchable by anyone on the platform.")),
                            Triple("private", LinkUpIcons.Lock, t("private_squad", "Private Squad") to t("private_squad_desc", "Access restricted to invitees only."))
                        ).forEach { (key, icon, texts) ->
                            val active = privacy == key
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .sleekCard(
                                        shape = RoundedCornerShape(16.dp),
                                        containerColor = if (active) colors.accentTeal.copy(alpha = 0.12f) else colors.surfaceElevated,
                                        accentGlow = if (active) colors.accentTeal else null
                                    )
                                    .bounceClick { privacy = key }
                                    .padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(icon, contentDescription = null, tint = if (active) colors.accentTeal else colors.textSecondary, modifier = Modifier.size(20.dp))
                                Spacer(Modifier.width(12.dp))
                                Column {
                                    Text(texts.first, color = colors.textPrimary, fontWeight = FontWeight.Bold)
                                    Text(texts.second, color = colors.textSecondary, fontSize = 12.sp)
                                }
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            SleekSecondaryButton(
                                text = t("common_back", "Back"),
                                enabled = !submitting,
                                onClick = { step = 3 },
                                contentColor = colors.textSecondary,
                                modifier = Modifier.weight(1f)
                            )
                            SleekPrimaryButton(
                                text = t("connect_initialize_btn", "Initialize"),
                                enabled = !submitting,
                                isLoading = submitting,
                                onClick = ::submitCreate,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    if (step == 2 && type == "class") {
                        Text(t("connect_class_section_name", "Class / Section Name"), color = colors.textPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                        SleekTextField(
                            value = title,
                            onValueChange = { title = it },
                            placeholder = "e.g. Section B 2026"
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            SleekSecondaryButton(
                                text = t("common_back", "Back"),
                                onClick = { if (!initialMode.isNullOrBlank()) onClose() else step = 1 },
                                contentColor = colors.textSecondary,
                                modifier = Modifier.weight(1f)
                            )
                            SleekPrimaryButton(
                                text = t("common_next", "Next"),
                                enabled = title.trim().length >= 3,
                                onClick = {
                                    if (slug.isBlank()) {
                                        slug = title.lowercase().replace(Regex("[^a-z0-9]"), "").take(20)
                                    }
                                    step = 3
                                },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    if (step == 3 && type == "class") {
                        Text(t("connect_secure_invite_link", "Secure Invitation Link"), color = colors.textPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                        Text(t("connect_customize_handle", "Customize the public link handle for your class."), color = colors.textSecondary, fontSize = 12.sp)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .sleekCard(
                                    shape = RoundedCornerShape(14.dp),
                                    containerColor = colors.surfaceElevated,
                                    accentGlow = when (slugStatus) {
                                        "available" -> colors.accentTeal
                                        "taken", "invalid" -> colors.liveRed
                                        else -> null
                                    }
                                )
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("?sq=", color = colors.textSecondary, fontFamily = FontFamily.Monospace, fontSize = 13.sp)
                            Box(modifier = Modifier.weight(1f)) {
                                if (slug.isEmpty()) Text("handle", color = colors.textSecondary, fontSize = 14.sp)
                                BasicTextField(
                                    value = slug,
                                    onValueChange = { v -> slug = v.lowercase().replace(Regex("[^a-z0-9]"), "").take(20) },
                                    singleLine = true,
                                    textStyle = TextStyle(color = colors.textPrimary, fontSize = 14.5.sp),
                                    cursorBrush = SolidColor(colors.accentTeal),
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                            when (slugStatus) {
                                "checking" -> CircularProgressIndicator(color = colors.accentTeal, strokeWidth = 2.dp, modifier = Modifier.size(16.dp))
                                "available" -> Icon(LinkUpIcons.Check, contentDescription = null, tint = colors.accentTeal, modifier = Modifier.size(18.dp))
                                "taken", "invalid" -> Icon(LinkUpIcons.X, contentDescription = null, tint = colors.liveRed, modifier = Modifier.size(18.dp))
                            }
                            if (slugStatus == "available") {
                                Spacer(Modifier.width(8.dp))
                                Box(
                                    modifier = Modifier
                                        .size(30.dp)
                                        .clip(CircleShape)
                                        .background(colors.accentTeal.copy(alpha = 0.14f))
                                        .bounceClick {
                                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                            cm.setPrimaryClip(ClipData.newPlainText("Invite", "https://linkup.app/?sq=$slug"))
                                            Toast.makeText(context, "Invite link copied!", Toast.LENGTH_SHORT).show()
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(LinkUpIcons.Copy, contentDescription = "Copy", tint = colors.accentTeal, modifier = Modifier.size(15.dp))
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
                            SleekSecondaryButton(
                                text = t("common_back", "Back"),
                                enabled = !submitting,
                                onClick = { step = 2 },
                                contentColor = colors.textSecondary,
                                modifier = Modifier.weight(1f)
                            )
                            SleekPrimaryButton(
                                text = t("connect_establish_class", "Establish Class"),
                                enabled = !submitting && slugStatus == "available",
                                isLoading = submitting,
                                onClick = ::submitCreate,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        }
    }
}
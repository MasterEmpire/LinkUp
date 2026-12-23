package com.linkup.app.ui.connect

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.ui.text.style.TextAlign
import com.linkup.app.ui.components.SleekModalDialog
import com.linkup.app.ui.components.GoldBadge
import com.linkup.app.ui.components.GoldBadgeSize
import com.linkup.app.ui.components.SleekPrimaryButton
import com.linkup.app.ui.components.SleekSecondaryButton
import com.linkup.app.ui.components.SleekTextField
import com.linkup.app.ui.components.bounceClick
import com.linkup.app.ui.components.sleekCard
import com.linkup.app.ui.theme.LinkUpIcons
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.linkup.app.data.ChatMemberUi
import com.linkup.app.data.ChatMessageItem
import com.linkup.app.data.ConversationSummary
import com.linkup.app.data.PublicProfileInfo
import com.linkup.app.data.SupabaseClient
import com.linkup.app.data.UserProfile
import com.linkup.app.ui.theme.LinkUpTheme
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive
import org.json.JSONObject

@Composable
fun UserInfoScreen(
    userId: String,
    currentUserId: String,
    supabase: SupabaseClient,
    t: (String, String) -> String,
    onProfileUpdated: () -> Unit,
    onOpenFullSettings: () -> Unit,
    onClose: () -> Unit
) {
    val colors = LinkUpTheme.colors
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val isMe = userId == currentUserId

    var loading by remember { mutableStateOf(true) }
    var saving by remember { mutableStateOf(false) }
    var profile by remember { mutableStateOf<PublicProfileInfo?>(null) }
    var editName by remember { mutableStateOf("") }
    var editUsername by remember { mutableStateOf("") }
    var editBio by remember { mutableStateOf("") }

    val avatarPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        if (uri == null || !isMe) return@rememberLauncherForActivityResult
        scope.launch {
            saving = true
            try {
                val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                if (bytes != null) {
                    val path = "$currentUserId/avatar_${System.currentTimeMillis()}.png"
                    val url = supabase.uploadStorageObject("avatars", path, bytes, "image/png").getOrThrow()
                    supabase.updateProfile(currentUserId, JSONObject().put("avatar_url", url)).getOrThrow()
                    profile = profile?.copy(avatarUrl = url)
                    onProfileUpdated()
                    Toast.makeText(context, "Avatar updated!", Toast.LENGTH_SHORT).show()
                }
            } catch (e: Exception) {
                Toast.makeText(context, e.message ?: "Avatar upload failed.", Toast.LENGTH_SHORT).show()
            }
            saving = false
        }
    }

    LaunchedEffect(userId) {
        loading = true
        supabase.fetchPublicProfile(userId).onSuccess { p ->
            profile = p
            if (p != null) {
                editName = p.fullName.orEmpty()
                editUsername = p.username.orEmpty()
                editBio = p.bio.orEmpty()
            }
        }
        loading = false
    }

    BackHandler { onClose() }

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
            IconButton(onClick = onClose, enabled = !saving) {
                Icon(LinkUpIcons.ChevronLeft, contentDescription = "Back", tint = colors.textPrimary, modifier = Modifier.size(19.dp))
            }
            Text(
                text = if (isMe) t("nav_profile", "Profile") else "User Info",
                color = colors.textPrimary,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold
            )
        }

        if (loading) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = colors.accentTeal)
            }
        } else if (profile == null) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("User not found.", color = colors.textSecondary)
            }
        } else {
            val p = profile!!
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(22.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(104.dp)
                        .clickable(enabled = isMe && !saving) { avatarPicker.launch("image/*") }
                ) {
                    AsyncImage(
                        model = p.avatarUrl?.takeIf { it.isNotBlank() } ?: avatarFallbackUrl(p.fullName),
                        contentDescription = p.fullName,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize().clip(CircleShape).border(2.dp, colors.accentTeal, CircleShape)
                    )
                    if (isMe) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .size(30.dp)
                                .clip(CircleShape)
                                .background(colors.accentTeal),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(LinkUpIcons.Edit3, contentDescription = "Edit", tint = Color.Black, modifier = Modifier.size(15.dp))
                        }
                    }
                }

                if (!isMe) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(p.fullName ?: "Student", color = colors.textPrimary, fontSize = 21.sp, fontWeight = FontWeight.Bold)
                        if (p.isPro) GoldBadge(size = GoldBadgeSize.MD)
                    }
                    Text("@${p.username.orEmpty()}", color = colors.accentTeal, fontSize = 14.sp)
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(colors.surface)
                            .border(1.dp, colors.border, RoundedCornerShape(16.dp))
                            .padding(16.dp)
                    ) {
                        Text(t("user_info_about", "About").uppercase(), color = colors.textSecondary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = p.bio?.takeIf { it.isNotBlank() } ?: t("user_info_no_bio", "No bio provided."),
                            color = if (p.bio.isNullOrBlank()) colors.textSecondary else colors.textPrimary,
                            fontSize = 14.sp
                        )
                    }
                } else {
                    OutlinedTextField(
                        value = editName,
                        onValueChange = { editName = it },
                        label = { Text(t("user_info_full_name", "Full Name")) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = editUsername,
                        onValueChange = { editUsername = it },
                        label = { Text(t("user_info_username", "Username")) },
                        prefix = { Text("@") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = editBio,
                        onValueChange = { if (it.length <= 150) editBio = it },
                        label = { Text(t("user_info_about", "About")) },
                        supportingText = { Text("${editBio.length}/150") },
                        minLines = 3,
                        modifier = Modifier.fillMaxWidth()
                    )
                    val changed = editName != p.fullName.orEmpty() || editUsername != p.username.orEmpty() || editBio != p.bio.orEmpty()
                    if (changed) {
                        Button(
                            enabled = !saving && editName.isNotBlank() && editUsername.isNotBlank(),
                            onClick = {
                                saving = true
                                scope.launch {
                                    supabase.updateProfile(
                                        currentUserId,
                                        JSONObject()
                                            .put("full_name", editName.trim())
                                            .put("username", editUsername.trim().lowercase())
                                            .put("bio", editBio.trim())
                                    ).onSuccess {
                                        onProfileUpdated()
                                        Toast.makeText(context, "Profile updated.", Toast.LENGTH_SHORT).show()
                                    }.onFailure { err ->
                                        Toast.makeText(context, err.message ?: "Update failed", Toast.LENGTH_SHORT).show()
                                    }
                                    saving = false
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = colors.accentTeal, contentColor = Color.Black),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(t("user_info_save_changes", "Save Changes"), fontWeight = FontWeight.Bold)
                        }
                    }
                }

                if (!p.department.isNullOrBlank()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(colors.surface)
                            .border(1.dp, colors.border, RoundedCornerShape(16.dp))
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(LinkUpIcons.GraduationCap, contentDescription = null, tint = colors.accentTeal, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text(t("user_info_academic_program", "Academic Program"), color = colors.textSecondary, fontSize = 11.sp)
                            Text(p.department, color = colors.textPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }

                if (isMe) {
                    SleekSecondaryButton(
                        text = t("user_info_full_settings", "Full Account & Registry Settings"),
                        leadingIcon = LinkUpIcons.Sliders,
                        onClick = onOpenFullSettings,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}

@Composable
fun GroupInfoScreen(
    conversationId: String,
    title: String,
    avatarUrl: String?,
    metadata: JsonObject?,
    currentUser: UserProfile,
    members: Map<String, ChatMemberUi>,
    messages: List<ChatMessageItem>,
    myRole: String?,
    autoTriggerLink: Boolean,
    supabase: SupabaseClient,
    t: (String, String) -> String,
    onClearAutoLink: () -> Unit,
    onUpdated: (String, String?, JsonObject?) -> Unit,
    onMembersChanged: (Map<String, ChatMemberUi>) -> Unit,
    onProfileClassUpdated: (String?) -> Unit,
    onOpenUser: (String) -> Unit,
    onDisbandOrLeft: () -> Unit,
    onClose: () -> Unit
) {
    val colors = LinkUpTheme.colors
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val canSeeMembers = myRole == "owner" || myRole == "admin" || metadata?.get("hide_members")?.jsonPrimitive?.booleanOrNull != true
    val isMember = members[currentUser.id]?.isCurrentMember == true
    val isPublic = metadata?.get("privacy")?.jsonPrimitive?.contentOrNull != "private"
    val focusVal = metadata?.get("focus")?.jsonPrimitive?.contentOrNull
    val isClass = focusVal == "Class"
    val bioVal = metadata?.get("bio")?.jsonPrimitive?.contentOrNull
    val slugVal = metadata?.get("slug")?.jsonPrimitive?.contentOrNull
    val privateToken = metadata?.get("private_invite_token")?.jsonPrimitive?.contentOrNull

    var activeTab by remember { mutableStateOf(if (canSeeMembers) "members" else "media") }
    var mediaSubTab by remember { mutableStateOf("media") }
    var showOverflowMenu by remember { mutableStateOf(false) }
    var showAdminModal by remember { mutableStateOf(false) }
    var showAddMemberOverlay by remember { mutableStateOf(false) }
    var showLeaveConfirm by remember { mutableStateOf(false) }
    var showLinkConfirm by remember { mutableStateOf<String?>(null) } // "link" | "overwrite" | "unlink"
    var punishTarget by remember { mutableStateOf<Pair<String, String>?>(null) } // uid to "mute"|"ban"
    var kickTarget by remember { mutableStateOf<ChatMemberUi?>(null) }
    var showDisbandDialog by remember { mutableStateOf(false) }
    var disbandConfirmText by remember { mutableStateOf("") }
    var isBusy by remember { mutableStateOf(false) }

    // Control Panel Edit State
    var editTitle by remember(title) { mutableStateOf(title) }
    var editBio by remember(bioVal) { mutableStateOf(bioVal.orEmpty()) }
    var editSlug by remember(slugVal) { mutableStateOf(slugVal.orEmpty()) }
    var showPrivacyDialog by remember { mutableStateOf(false) }
    var tempPrivacy by remember(isPublic) { mutableStateOf(if (isPublic) "public" else "private") }

    LaunchedEffect(autoTriggerLink) {
        if (autoTriggerLink) {
            showLinkConfirm = if (!currentUser.classId.isNullOrBlank()) "overwrite" else "link"
            onClearAutoLink()
        }
    }

    val groupAvatarPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        if (uri == null || myRole != "owner") return@rememberLauncherForActivityResult
        scope.launch {
            isBusy = true
            try {
                val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                if (bytes != null) {
                    val path = "group_avatars/$conversationId/avatar_${System.currentTimeMillis()}.png"
                    val url = supabase.uploadStorageObject("chat_media", path, bytes, "image/png").getOrThrow()
                    supabase.updateConversationRow(conversationId, JSONObject().put("avatar_url", url)).getOrThrow()
                    onUpdated(title, url, metadata)
                    Toast.makeText(context, "Group avatar updated.", Toast.LENGTH_SHORT).show()
                }
            } catch (e: Exception) {
                Toast.makeText(context, e.message ?: "Avatar update failed.", Toast.LENGTH_SHORT).show()
            }
            isBusy = false
        }
    }

    BackHandler {
        if (showAddMemberOverlay) showAddMemberOverlay = false
        else onClose()
    }

    Box(modifier = Modifier.fillMaxSize().background(colors.bg)) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Top Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(colors.surface)
                    .statusBarsPadding()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onClose) {
                    Icon(LinkUpIcons.ChevronLeft, contentDescription = "Back", tint = colors.textPrimary, modifier = Modifier.size(19.dp))
                }
                Row {
                    if (myRole == "owner") {
                        IconButton(onClick = { showAdminModal = true }) {
                            Icon(LinkUpIcons.Key, contentDescription = "Admin Controls", tint = colors.accentTeal, modifier = Modifier.size(18.dp))
                        }
                    }
                    Box {
                        IconButton(onClick = { showOverflowMenu = true }) {
                            Icon(LinkUpIcons.MoreVertical, contentDescription = "More", tint = colors.textPrimary, modifier = Modifier.size(19.dp))
                        }
                        DropdownMenu(
                            expanded = showOverflowMenu,
                            onDismissRequest = { showOverflowMenu = false },
                            modifier = Modifier.background(colors.surfaceElevated)
                        ) {
                            val canAdd = myRole == "owner" || myRole == "admin" || metadata?.get("members_can_add")?.jsonPrimitive?.booleanOrNull != false
                            if (canAdd) {
                                DropdownMenuItem(
                                    text = { Text(t("invite_friends", "Add Members"), color = colors.textPrimary) },
                                    leadingIcon = { Icon(LinkUpIcons.UserPlus, contentDescription = null, tint = colors.accentTeal, modifier = Modifier.size(17.dp)) },
                                    onClick = { showOverflowMenu = false; showAddMemberOverlay = true }
                                )
                            }
                            if (myRole != "owner") {
                                DropdownMenuItem(
                                    text = { Text(t("leave_group", "Leave Group"), color = colors.liveRed) },
                                    leadingIcon = { Icon(LinkUpIcons.LogOut, contentDescription = null, tint = colors.liveRed, modifier = Modifier.size(17.dp)) },
                                    onClick = { showOverflowMenu = false; showLeaveConfirm = true }
                                )
                            }
                        }
                    }
                }
            }

            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(bottom = 32.dp)
            ) {
                // Hero Card
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(colors.surface)
                            .padding(horizontal = 20.dp, vertical = 16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(92.dp)
                                .clickable(enabled = myRole == "owner" && !isBusy) { groupAvatarPicker.launch("image/*") }
                        ) {
                            val shape = if (isClass) RoundedCornerShape(22.dp) else CircleShape
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .clip(shape)
                                    .background(if (isClass) Color(0xFF1E293B) else Color(0xFF101818))
                                    .border(2.dp, colors.accentTeal, shape),
                                contentAlignment = Alignment.Center
                            ) {
                                if (!avatarUrl.isNullOrBlank()) {
                                    AsyncImage(model = avatarUrl, contentDescription = title, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                                } else {
                                    Icon(LinkUpIcons.GraduationCap, contentDescription = null, tint = colors.accentTeal, modifier = Modifier.size(36.dp))
                                }
                            }
                            if (myRole == "owner") {
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.BottomEnd)
                                        .size(28.dp)
                                        .clip(CircleShape)
                                        .background(colors.accentTeal),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(LinkUpIcons.Edit3, contentDescription = null, tint = Color.Black, modifier = Modifier.size(14.dp))
                                }
                            }
                        }

                        Text(title, color = colors.textPrimary, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                        Text("#${conversationId.take(8).uppercase()}", color = colors.textSecondary, fontSize = 11.sp, fontFamily = FontFamily.Monospace)

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = if (isPublic) "PUBLIC" else "PRIVATE",
                                color = if (isPublic) colors.accentTeal else colors.liveRed,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background((if (isPublic) colors.accentTeal else colors.liveRed).copy(alpha = 0.14f))
                                    .padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                            if (!focusVal.isNullOrBlank()) {
                                Text(
                                    text = focusVal.uppercase(),
                                    color = colors.textSecondary,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(colors.bg)
                                        .padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }

                        if (!bioVal.isNullOrBlank()) {
                            Text(bioVal, color = colors.textSecondary, fontSize = 13.sp, modifier = Modifier.padding(top = 4.dp))
                        }

                        if (isPublic && !slugVal.isNullOrBlank()) {
                            val link = "https://linkup.app/?sq=$slugVal"
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(colors.bg)
                                    .border(1.dp, colors.border, RoundedCornerShape(12.dp))
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(link, color = colors.accentTeal, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                                IconButton(
                                    onClick = {
                                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                        cm.setPrimaryClip(ClipData.newPlainText("Invite", link))
                                        Toast.makeText(context, "Invite link copied!", Toast.LENGTH_SHORT).show()
                                    },
                                    modifier = Modifier.size(28.dp)
                                ) {
                                    Icon(LinkUpIcons.Copy, contentDescription = "Copy", tint = colors.accentTeal, modifier = Modifier.size(15.dp))
                                }
                            }
                        } else if (!isPublic && myRole == "owner") {
                            if (!privateToken.isNullOrBlank()) {
                                val privLink = "https://linkup.app/?invite=$privateToken"
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(colors.bg)
                                        .border(1.dp, colors.liveRed.copy(alpha = 0.4f), RoundedCornerShape(12.dp))
                                        .padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(privLink, color = colors.textPrimary, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                                    IconButton(
                                        onClick = {
                                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                            cm.setPrimaryClip(ClipData.newPlainText("Secret Invite", privLink))
                                            Toast.makeText(context, "Secret invite copied!", Toast.LENGTH_SHORT).show()
                                        },
                                        modifier = Modifier.size(28.dp)
                                    ) {
                                        Icon(LinkUpIcons.Copy, contentDescription = "Copy", tint = colors.accentTeal, modifier = Modifier.size(15.dp))
                                    }
                                    IconButton(
                                        onClick = {
                                            scope.launch {
                                                supabase.revokePrivateInviteLink(conversationId).onSuccess {
                                                    supabase.fetchGroupRow(conversationId)?.let { onUpdated(title, avatarUrl, it.metadata) }
                                                }
                                            }
                                        },
                                        modifier = Modifier.size(28.dp)
                                    ) {
                                        Icon(LinkUpIcons.Trash2, contentDescription = "Revoke", tint = colors.liveRed, modifier = Modifier.size(15.dp))
                                    }
                                }
                            } else {
                                SleekSecondaryButton(
                                    text = t("secret_invite_link", "Create Secret Invite Link"),
                                    leadingIcon = LinkUpIcons.Link2,
                                    contentColor = colors.accentTeal,
                                    onClick = {
                                        scope.launch {
                                            supabase.createPrivateInviteLink(conversationId).onSuccess {
                                                supabase.fetchGroupRow(conversationId)?.let { onUpdated(title, avatarUrl, it.metadata) }
                                            }
                                        }
                                    }
                                )
                            }
                        }

                        if (isMember && isClass) {
                            val isLinked = currentUser.classId == conversationId
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .border(1.dp, colors.accentTeal.copy(alpha = 0.35f), RoundedCornerShape(12.dp))
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(t("official_class_toggle", "Official Class"), color = colors.textPrimary, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                                    Text(t("sync_deadlines_toggle", "Sync deadlines to dashboard"), color = colors.textSecondary, fontSize = 11.sp)
                                }
                                Switch(
                                    checked = isLinked,
                                    onCheckedChange = {
                                        showLinkConfirm = if (isLinked) "unlink" else if (!currentUser.classId.isNullOrBlank()) "overwrite" else "link"
                                    },
                                    colors = SwitchDefaults.colors(checkedThumbColor = Color.Black, checkedTrackColor = colors.accentTeal)
                                )
                            }
                        }
                    }
                }

                // Tabs
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(colors.surface)
                            .border(0.5.dp, colors.border)
                    ) {
                        if (canSeeMembers) {
                            GroupTabButton(t("groups_tab_members", "Members"), activeTab == "members", Modifier.weight(1f)) { activeTab = "members" }
                        }
                        GroupTabButton(t("groups_tab_media", "Media"), activeTab == "media", Modifier.weight(1f)) { activeTab = "media" }
                        if (myRole == "owner") {
                            GroupTabButton(t("groups_tab_control_panel", "Control Panel"), activeTab == "settings", Modifier.weight(1f)) { activeTab = "settings" }
                        }
                    }
                }

                // Tab Body
                when (activeTab) {
                    "members" -> {
                        val activeList = members.values.filter { it.isCurrentMember }.toList()
                        items(activeList, key = { it.userId }) { m ->
                            var mMenu by remember { mutableStateOf(false) }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onOpenUser(m.userId) }
                                    .padding(horizontal = 18.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                AsyncImage(
                                    model = m.avatar.takeIf { it.isNotBlank() } ?: avatarFallbackUrl(m.name),
                                    contentDescription = m.name,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.size(44.dp).clip(CircleShape)
                                )
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                        Text(m.name, color = colors.textPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                                        if (m.isPro) GoldBadge(size = GoldBadgeSize.SM)
                                        if (m.userId == currentUser.id) Text(t("sq_you_tag", "(You)"), color = colors.textSecondary, fontSize = 11.sp)
                                    }
                                    Text(
                                        text = (m.role ?: "member").uppercase(),
                                        color = if (m.role == "owner") colors.warning else colors.textSecondary,
                                        fontSize = 10.5.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                if (myRole == "owner" && m.userId != currentUser.id) {
                                    Box {
                                        IconButton(onClick = { mMenu = true }) {
                                            Icon(LinkUpIcons.MoreVertical, contentDescription = "Manage", tint = colors.textSecondary, modifier = Modifier.size(18.dp))
                                        }
                                        DropdownMenu(expanded = mMenu, onDismissRequest = { mMenu = false }, modifier = Modifier.background(colors.surface)) {
                                            DropdownMenuItem(
                                                text = { Text(t("gm_kick_user", "Kick User"), color = colors.textPrimary) },
                                                onClick = { mMenu = false; kickTarget = m }
                                            )
                                            DropdownMenuItem(
                                                text = { Text(t("gm_restrict_writing", "Restrict Writing"), color = colors.warning) },
                                                onClick = { mMenu = false; punishTarget = m.userId to "mute" }
                                            )
                                            DropdownMenuItem(
                                                text = { Text(t("gm_ban_user", "Ban User"), color = colors.liveRed) },
                                                onClick = { mMenu = false; punishTarget = m.userId to "ban" }
                                            )
                                        }
                                    }
                                }
                            }
                            HorizontalDivider(color = colors.border.copy(alpha = 0.4f))
                        }
                    }

                    "media" -> {
                        item {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(14.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                listOf("media" to t("gmedia_tab_media", "Media"), "files" to t("gmedia_tab_files", "Files"), "links" to t("gmedia_tab_links", "Links")).forEach { (k, lbl) ->
                                    val active = mediaSubTab == k
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(if (active) colors.accentTeal else colors.surface)
                                            .border(1.dp, if (active) colors.accentTeal else colors.border, RoundedCornerShape(10.dp))
                                            .clickable { mediaSubTab = k }
                                            .padding(vertical = 8.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(lbl, color = if (active) Color.Black else colors.textSecondary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }

                        when (mediaSubTab) {
                            "media" -> {
                                val pics = messages.flatMap { it.attachments }.filter {
                                    it.type?.startsWith("image/") == true || it.type?.startsWith("video/") == true
                                }
                                if (pics.isEmpty()) {
                                    item { Text(t("gmedia_no_media", "No photos or videos yet."), color = colors.textSecondary, modifier = Modifier.padding(28.dp)) }
                                } else {
                                    items(pics.chunked(3)) { rowPics ->
                                        Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            rowPics.forEach { att ->
                                                AsyncImage(
                                                    model = att.url,
                                                    contentDescription = att.name,
                                                    contentScale = ContentScale.Crop,
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .aspectRatio(1f)
                                                        .clip(RoundedCornerShape(8.dp))
                                                        .clickable {
                                                            att.url?.let { u ->
                                                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(u)))
                                                            }
                                                        }
                                                )
                                            }
                                            repeat((3 - rowPics.size).coerceAtLeast(0)) { Spacer(Modifier.weight(1f)) }
                                        }
                                    }
                                }
                            }

                            "files" -> {
                                val docs = messages.flatMap { it.attachments }.filter {
                                    it.type != "poll" && it.type != "book_quote" &&
                                        it.type?.startsWith("image/") != true && it.type?.startsWith("video/") != true
                                }
                                if (docs.isEmpty()) {
                                    item { Text(t("gmedia_no_files", "No documents shared yet."), color = colors.textSecondary, modifier = Modifier.padding(28.dp)) }
                                } else {
                                    items(docs) { doc ->
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 14.dp, vertical = 4.dp)
                                                .clip(RoundedCornerShape(12.dp))
                                                .background(colors.surface)
                                                .clickable {
                                                    doc.url?.let { u -> context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(u))) }
                                                }
                                                .padding(12.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(LinkUpIcons.FileText, contentDescription = null, tint = colors.accentTeal, modifier = Modifier.size(18.dp))
                                            Spacer(Modifier.width(10.dp))
                                            Text(doc.name ?: "File", color = colors.textPrimary, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        }
                                    }
                                }
                            }

                            else -> {
                                val urlRegex = Regex("""https?://\S+""")
                                val links = messages.flatMap { m ->
                                    urlRegex.findAll(m.text.orEmpty()).map { it.value to (members[m.senderId]?.name ?: "Unknown") }.toList()
                                }
                                if (links.isEmpty()) {
                                    item { Text(t("gmedia_no_links", "No links shared yet."), color = colors.textSecondary, modifier = Modifier.padding(28.dp)) }
                                } else {
                                    items(links) { (u, senderName) ->
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 14.dp, vertical = 4.dp)
                                                .clip(RoundedCornerShape(12.dp))
                                                .background(colors.surface)
                                                .clickable { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(u))) }
                                                .padding(12.dp)
                                        ) {
                                            Text(u, color = colors.accentTeal, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            Text(t("gmedia_from_sender", "From {sender}").replace("{sender}", senderName), color = colors.textSecondary, fontSize = 11.sp)
                                        }
                                    }
                                }
                            }
                        }
                    }

                    "settings" -> {
                        item {
                            Column(
                                modifier = Modifier.fillMaxWidth().padding(18.dp),
                                verticalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                OutlinedTextField(
                                    value = editTitle,
                                    onValueChange = { editTitle = it },
                                    label = { Text(t("gs_name_label", "Group Name")) },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                if (editTitle != title && editTitle.isNotBlank()) {
                                    Button(
                                        onClick = {
                                            scope.launch {
                                                supabase.invokeSocialCore(
                                                    JSONObject()
                                                        .put("action", "update_group_meta")
                                                        .put("conversation_id", conversationId)
                                                        .put("updates", JSONObject().put("title", editTitle.trim()))
                                                ).onSuccess {
                                                    supabase.fetchGroupRow(conversationId)?.let { onUpdated(it.title ?: editTitle, it.avatarUrl, it.metadata) }
                                                    Toast.makeText(context, t("gs_name_updated", "Name updated!"), Toast.LENGTH_SHORT).show()
                                                }.onFailure { err -> Toast.makeText(context, err.message ?: "Failed", Toast.LENGTH_SHORT).show() }
                                            }
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = colors.accentTeal, contentColor = Color.Black)
                                    ) {
                                        Text(t("gs_save_name", "Save Name"), fontWeight = FontWeight.Bold)
                                    }
                                }

                                OutlinedTextField(
                                    value = editBio,
                                    onValueChange = { if (it.length <= 500) editBio = it },
                                    label = { Text(t("gs_desc_label", "Group Description / Rules")) },
                                    minLines = 3,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                if (editBio != bioVal.orEmpty()) {
                                    Button(
                                        onClick = {
                                            scope.launch {
                                                supabase.invokeSocialCore(
                                                    JSONObject()
                                                        .put("action", "update_group_meta")
                                                        .put("conversation_id", conversationId)
                                                        .put("updates", JSONObject().put("bio", editBio.trim()))
                                                ).onSuccess {
                                                    supabase.fetchGroupRow(conversationId)?.let { onUpdated(it.title ?: title, it.avatarUrl, it.metadata) }
                                                    Toast.makeText(context, t("gs_saved", "Saved!"), Toast.LENGTH_SHORT).show()
                                                }.onFailure { err -> Toast.makeText(context, err.message ?: "Failed", Toast.LENGTH_SHORT).show() }
                                            }
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = colors.accentTeal, contentColor = Color.Black)
                                    ) {
                                        Text(t("gs_save_desc", "Save Description"), fontWeight = FontWeight.Bold)
                                    }
                                }

                                if (isPublic) {
                                    OutlinedTextField(
                                        value = editSlug,
                                        onValueChange = { editSlug = it.lowercase().replace(Regex("[^a-z0-9]"), "") },
                                        label = { Text(t("gs_handle_label", "Group Link Handle")) },
                                        prefix = { Text("?sq=") },
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    if (editSlug != slugVal.orEmpty() && editSlug.isNotBlank()) {
                                        Button(
                                            onClick = {
                                                scope.launch {
                                                    supabase.invokeSocialCore(
                                                        JSONObject()
                                                            .put("action", "update_group_meta")
                                                            .put("conversation_id", conversationId)
                                                            .put("updates", JSONObject().put("slug", editSlug))
                                                    ).onSuccess {
                                                        supabase.fetchGroupRow(conversationId)?.let { onUpdated(it.title ?: title, it.avatarUrl, it.metadata) }
                                                        Toast.makeText(context, t("gs_handle_updated", "Handle updated!"), Toast.LENGTH_SHORT).show()
                                                    }.onFailure { err -> Toast.makeText(context, err.message ?: "Failed", Toast.LENGTH_SHORT).show() }
                                                }
                                            },
                                            colors = ButtonDefaults.buttonColors(containerColor = colors.accentTeal, contentColor = Color.Black)
                                        ) {
                                            Text(t("gs_save_handle", "Save Handle"), fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }

                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(colors.surface)
                                        .border(1.dp, colors.border, RoundedCornerShape(14.dp))
                                        .clickable { showPrivacyDialog = true }
                                        .padding(14.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column {
                                        Text(t("gs_privacy_status", "Privacy Status"), color = colors.textPrimary, fontWeight = FontWeight.Bold)
                                        Text(if (isPublic) t("gs_public_sub", "Anyone can find and join") else t("gs_private_sub", "Invite only"), color = colors.textSecondary, fontSize = 12.sp)
                                    }
                                    Text(if (isPublic) "public" else "private", color = colors.accentTeal, fontWeight = FontWeight.Bold)
                                }

                                HorizontalDivider(color = colors.border)

                                Text(t("gs_danger_zone", "Danger Zone"), color = colors.liveRed, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                SleekPrimaryButton(
                                    text = t("gs_delete_group_btn", "Delete Group"),
                                    containerColor = colors.liveRed.copy(alpha = 0.16f),
                                    contentColor = colors.liveRed,
                                    leadingIcon = LinkUpIcons.Trash2,
                                    onClick = { disbandConfirmText = ""; showDisbandDialog = true },
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }
                }
            }
        }

        // Add Member Overlay
        if (showAddMemberOverlay) {
            var contacts by remember { mutableStateOf<List<ConversationSummary>>(emptyList()) }
            var loadingContacts by remember { mutableStateOf(true) }
            LaunchedEffect(Unit) {
                supabase.fetchConversationsList(currentUser.id).onSuccess { list ->
                    contacts = list.filter {
                        it.type == "dm" && !it.otherUserId.isNullOrBlank() &&
                            members[it.otherUserId]?.isCurrentMember != true &&
                            it.otherUserName != "Deleted Account"
                    }
                }
                loadingContacts = false
            }

            Column(modifier = Modifier.fillMaxSize().background(colors.bg)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(colors.surfaceElevated)
                        .border(0.5.dp, colors.border)
                        .statusBarsPadding()
                        .padding(horizontal = 8.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = { showAddMemberOverlay = false }) {
                        Icon(LinkUpIcons.ChevronLeft, contentDescription = "Back", tint = colors.textPrimary, modifier = Modifier.size(19.dp))
                    }
                    Text(t("gm_add_member_title", "Add Member"), color = colors.textPrimary, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                }
                if (loadingContacts) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = colors.accentTeal)
                    }
                } else if (contacts.isEmpty()) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text(t("gm_no_contacts", "No eligible contacts found in your DMs."), color = colors.textSecondary)
                    }
                } else {
                    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(contacts, key = { it.conversationId }) { c ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .sleekCard(shape = RoundedCornerShape(16.dp), containerColor = colors.surfaceElevated)
                                    .bounceClick {
                                        val targetId = c.otherUserId ?: return@bounceClick
                                        scope.launch {
                                            supabase.invokeSocialCore(
                                                JSONObject()
                                                    .put("action", "admin_add_member")
                                                    .put("conversation_id", conversationId)
                                                    .put("target_user_id", targetId)
                                            ).onSuccess {
                                                val next = members.toMutableMap()
                                                next[targetId] = ChatMemberUi(
                                                    userId = targetId,
                                                    role = "member",
                                                    isCurrentMember = true,
                                                    name = c.otherUserName ?: "Member",
                                                    avatar = c.otherUserAvatar.orEmpty()
                                                )
                                                onMembersChanged(next)
                                                showAddMemberOverlay = false
                                                Toast.makeText(context, "${c.otherUserName} added!", Toast.LENGTH_SHORT).show()
                                            }.onFailure { err ->
                                                Toast.makeText(context, err.message ?: "Denied", Toast.LENGTH_SHORT).show()
                                            }
                                        }
                                    }
                                    .padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                AsyncImage(
                                    model = c.otherUserAvatar?.takeIf { it.isNotBlank() } ?: avatarFallbackUrl(c.otherUserName),
                                    contentDescription = c.otherUserName,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.size(44.dp).clip(CircleShape)
                                )
                                Spacer(Modifier.width(12.dp))
                                Text(c.otherUserName ?: "Contact", color = colors.textPrimary, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                                Icon(LinkUpIcons.Plus, contentDescription = "Add", tint = colors.accentTeal, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }
        }
    }

    // Admin Controls Modal
    if (showAdminModal) {
        fun toggleSetting(key: String, defaultVal: Boolean) {
            val current = metadata?.get(key)?.jsonPrimitive?.booleanOrNull ?: defaultVal
            val next = !current
            scope.launch {
                supabase.invokeSocialCore(
                    JSONObject()
                        .put("action", "toggle_admin_setting")
                        .put("conversation_id", conversationId)
                        .put("key", key)
                        .put("value", next)
                ).onSuccess {
                    supabase.fetchGroupRow(conversationId)?.let { onUpdated(it.title ?: title, it.avatarUrl, it.metadata) }
                }.onFailure { err -> Toast.makeText(context, err.message ?: "Denied", Toast.LENGTH_SHORT).show() }
            }
        }

        SleekModalDialog(
            onDismissRequest = { showAdminModal = false },
            icon = LinkUpIcons.Key,
            iconTint = colors.accentTeal,
            eyebrow = "PERMISSIONS",
            title = t("admin_controls", "Admin Controls"),
            body = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    AdminToggleRow(t("admin_members_add", "Members can add members"), metadata?.get("members_can_add")?.jsonPrimitive?.booleanOrNull ?: true) {
                        toggleSetting("members_can_add", true)
                    }
                    AdminToggleRow(t("admin_members_post", "Members can post"), metadata?.get("members_can_post")?.jsonPrimitive?.booleanOrNull ?: true) {
                        toggleSetting("members_can_post", true)
                    }
                    AdminToggleRow(t("admin_members_poll", "Members can attach polls"), metadata?.get("members_can_poll")?.jsonPrimitive?.booleanOrNull ?: true) {
                        toggleSetting("members_can_poll", true)
                    }
                    AdminToggleRow(t("admin_hide_members", "Hide member list"), metadata?.get("hide_members")?.jsonPrimitive?.booleanOrNull ?: false) {
                        toggleSetting("hide_members", false)
                    }
                }
            },
            actions = {
                SleekPrimaryButton(
                    text = t("common_done", "Done"),
                    onClick = { showAdminModal = false },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        )
    }

    // Link / Unlink Official Class Confirm
    showLinkConfirm?.let { mode ->
        SleekModalDialog(
            onDismissRequest = { showLinkConfirm = null },
            icon = LinkUpIcons.GraduationCap,
            iconTint = if (mode == "unlink") colors.liveRed else colors.accentTeal,
            eyebrow = "OFFICIAL CLASS",
            title = if (mode == "unlink") t("confirm_unlink_title", "Unlink Class") else t("confirm_link_title", "Link Official Class"),
            body = {
                Text(
                    text = when (mode) {
                        "unlink" -> t("confirm_unlink_desc", "Unlink this class? Your dashboard will stop tracking deadlines from this group.")
                        "overwrite" -> t("confirm_overwrite_desc", "Replace your currently linked class with this one?")
                        else -> t("confirm_link_desc", "Link {name} to your profile to sync deadlines and exam alerts?").replace("{name}", title)
                    },
                    color = colors.textSecondary,
                    fontSize = 13.5.sp,
                    lineHeight = 20.sp,
                    textAlign = TextAlign.Center
                )
            },
            actions = {
                SleekPrimaryButton(
                    text = if (mode == "unlink") t("confirm_unlink_btn", "Unlink") else t("confirm_link_btn", "Link Class"),
                    containerColor = if (mode == "unlink") colors.liveRed else colors.accentTeal,
                    contentColor = if (mode == "unlink") Color.White else Color(0xFF06090B),
                    onClick = {
                        val nextId = if (mode == "unlink") null else conversationId
                        showLinkConfirm = null
                        scope.launch {
                            supabase.updateProfile(currentUser.id, JSONObject().put("class_id", nextId ?: JSONObject.NULL))
                                .onSuccess {
                                    onProfileClassUpdated(nextId)
                                    Toast.makeText(context, "Dashboard synced!", Toast.LENGTH_SHORT).show()
                                }
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                )
                SleekSecondaryButton(
                    text = t("common_cancel", "Cancel"),
                    contentColor = colors.textSecondary,
                    onClick = { showLinkConfirm = null },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        )
    }

    // Leave Group Confirm
    if (showLeaveConfirm) {
        SleekModalDialog(
            onDismissRequest = { showLeaveConfirm = false },
            icon = LinkUpIcons.LogOut,
            iconTint = colors.liveRed,
            eyebrow = "CONFIRM",
            title = t("confirm_leave_title", "Leave Group"),
            body = {
                Text(
                    text = t("confirm_leave_desc", "Are you sure you want to leave this group?"),
                    color = colors.textSecondary,
                    fontSize = 13.5.sp,
                    lineHeight = 20.sp,
                    textAlign = TextAlign.Center
                )
            },
            actions = {
                SleekPrimaryButton(
                    text = t("leave_group", "Leave Group"),
                    containerColor = colors.liveRed,
                    contentColor = Color.White,
                    onClick = {
                        showLeaveConfirm = false
                        scope.launch {
                            supabase.leaveSquad(conversationId).onSuccess {
                                if (currentUser.classId == conversationId) onProfileClassUpdated(null)
                                onDisbandOrLeft()
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                )
                SleekSecondaryButton(
                    text = t("common_cancel", "Cancel"),
                    contentColor = colors.textSecondary,
                    onClick = { showLeaveConfirm = false },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        )
    }

    // Kick Confirm
    kickTarget?.let { targetMem ->
        SleekModalDialog(
            onDismissRequest = { kickTarget = null },
            icon = LinkUpIcons.UserX,
            iconTint = colors.liveRed,
            eyebrow = "MODERATION",
            title = t("confirm_kick_title", "Kick Member"),
            body = {
                Text(
                    text = t("confirm_kick_desc", "Remove {name} from the squad?").replace("{name}", targetMem.name),
                    color = colors.textSecondary,
                    fontSize = 13.5.sp,
                    lineHeight = 20.sp,
                    textAlign = TextAlign.Center
                )
            },
            actions = {
                SleekPrimaryButton(
                    text = t("confirm_kick_btn", "Kick User"),
                    containerColor = colors.liveRed,
                    contentColor = Color.White,
                    onClick = {
                        kickTarget = null
                        scope.launch {
                            supabase.squadKickMember(conversationId, targetMem.userId).onSuccess {
                                val next = members.toMutableMap()
                                next.remove(targetMem.userId)
                                onMembersChanged(next)
                                Toast.makeText(context, "Member removed.", Toast.LENGTH_SHORT).show()
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                )
                SleekSecondaryButton(
                    text = t("common_cancel", "Cancel"),
                    contentColor = colors.textSecondary,
                    onClick = { kickTarget = null },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        )
    }

    // Punish (Mute / Ban) Dialog
    punishTarget?.let { (uid, kind) ->
        var isTemp by remember { mutableStateOf(true) }
        var durationDays by remember { mutableIntStateOf(1) }
        SleekModalDialog(
            onDismissRequest = { punishTarget = null },
            icon = LinkUpIcons.AlertTriangle,
            iconTint = colors.liveRed,
            eyebrow = "MODERATION",
            title = if (kind == "ban") t("punish_ban_title", "Ban Member") else t("punish_restrict_title", "Restrict Writing"),
            body = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("${t("punish_configure", "Configure restriction for")} ${members[uid]?.name ?: "user"}:", color = colors.textSecondary, fontSize = 13.sp)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(selected = isTemp, onClick = { isTemp = true }, colors = RadioButtonDefaults.colors(selectedColor = colors.accentTeal))
                        Text(t("punish_temp", "Temporary"), color = colors.textPrimary)
                        Spacer(Modifier.width(12.dp))
                        RadioButton(selected = !isTemp, onClick = { isTemp = false }, colors = RadioButtonDefaults.colors(selectedColor = colors.accentTeal))
                        Text(t("punish_perm", "Permanent"), color = colors.textPrimary)
                    }
                    if (isTemp) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf(1, 3, 7, 30).forEach { d ->
                                val active = durationDays == d
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(if (active) colors.accentTeal else colors.bg)
                                        .clickable { durationDays = d }
                                        .padding(horizontal = 10.dp, vertical = 6.dp)
                                ) {
                                    Text("${d}d", color = if (active) Color(0xFF06090B) else colors.textSecondary, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            },
            actions = {
                SleekPrimaryButton(
                    text = t("punish_apply_restrict", "Apply Restriction"),
                    containerColor = colors.liveRed,
                    contentColor = Color.White,
                    onClick = {
                        punishTarget = null
                        val fmt = java.text.SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", java.util.Locale.US).apply {
                            timeZone = java.util.TimeZone.getTimeZone("UTC")
                        }
                        val untilIso = if (isTemp) {
                            fmt.format(java.util.Date(System.currentTimeMillis() + durationDays * 86_400_000L))
                        } else if (kind == "mute") {
                            fmt.format(java.util.Date(System.currentTimeMillis() + 3_153_600_000_000L))
                        } else null

                        scope.launch {
                            if (kind == "ban") {
                                supabase.squadBanMember(conversationId, uid, untilIso).onSuccess {
                                    val next = members.toMutableMap()
                                    next.remove(uid)
                                    onMembersChanged(next)
                                    Toast.makeText(context, "Member banned.", Toast.LENGTH_SHORT).show()
                                }
                            } else {
                                supabase.squadMuteMember(conversationId, uid, untilIso).onSuccess {
                                    Toast.makeText(context, "Writing restricted.", Toast.LENGTH_SHORT).show()
                                }
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                )
                SleekSecondaryButton(
                    text = t("common_cancel", "Cancel"),
                    contentColor = colors.textSecondary,
                    onClick = { punishTarget = null },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        )
    }

    // Privacy Switch Dialog
    if (showPrivacyDialog) {
        SleekModalDialog(
            onDismissRequest = { showPrivacyDialog = false },
            icon = LinkUpIcons.Globe,
            iconTint = colors.accentTeal,
            eyebrow = "VISIBILITY",
            title = t("sq_privacy_modal_title", "Squad Privacy"),
            body = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("public" to t("sq_public", "Public"), "private" to t("sq_private", "Private")).forEach { (k, lbl) ->
                        val active = tempPrivacy == k
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .sleekCard(
                                    shape = RoundedCornerShape(14.dp),
                                    containerColor = if (active) colors.accentTeal.copy(alpha = 0.12f) else colors.bg,
                                    accentGlow = if (active) colors.accentTeal else null
                                )
                                .bounceClick { tempPrivacy = k }
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(if (k == "public") LinkUpIcons.Globe else LinkUpIcons.Lock, contentDescription = null, tint = if (active) colors.accentTeal else colors.textSecondary, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(10.dp))
                            Text(lbl, color = colors.textPrimary, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            },
            actions = {
                SleekPrimaryButton(
                    text = t("sq_confirm_status", "Confirm Status"),
                    onClick = {
                        showPrivacyDialog = false
                        scope.launch {
                            supabase.invokeSocialCore(
                                JSONObject()
                                    .put("action", "update_group_meta")
                                    .put("conversation_id", conversationId)
                                    .put("updates", JSONObject().put("privacy", tempPrivacy))
                            ).onSuccess {
                                supabase.fetchGroupRow(conversationId)?.let { onUpdated(it.title ?: title, it.avatarUrl, it.metadata) }
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                )
                SleekSecondaryButton(
                    text = t("common_cancel", "Cancel"),
                    contentColor = colors.textSecondary,
                    onClick = { showPrivacyDialog = false },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        )
    }

    // Disband / Delete Group Confirm
    if (showDisbandDialog) {
        SleekModalDialog(
            onDismissRequest = { showDisbandDialog = false },
            icon = LinkUpIcons.Trash2,
            iconTint = colors.liveRed,
            eyebrow = "DANGER ZONE",
            title = t("gs_delete_group_btn", "Delete Group"),
            body = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(t("gs_delete_warning", "This action is irreversible."), color = colors.textSecondary, fontSize = 13.sp, textAlign = TextAlign.Center)
                    Text(t("sq_type_to_confirm", "Type {title} to confirm:").replace("{title}", title), color = colors.textPrimary, fontSize = 12.sp)
                    SleekTextField(
                        value = disbandConfirmText,
                        onValueChange = { disbandConfirmText = it },
                        placeholder = title
                    )
                }
            },
            actions = {
                SleekPrimaryButton(
                    text = t("gs_delete_group_btn", "Delete Group"),
                    enabled = disbandConfirmText == title,
                    containerColor = colors.liveRed,
                    contentColor = Color.White,
                    onClick = {
                        showDisbandDialog = false
                        scope.launch {
                            supabase.deleteConversationRow(conversationId).onSuccess { onDisbandOrLeft() }
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                )
                SleekSecondaryButton(
                    text = t("common_cancel", "Cancel"),
                    contentColor = colors.textSecondary,
                    onClick = { showDisbandDialog = false },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        )
    }
}
@Composable
private fun GroupTabButton(label: String, active: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val colors = LinkUpTheme.colors
    Column(
        modifier = modifier.clickable(onClick = onClick).padding(top = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = label,
            color = if (active) colors.accentTeal else colors.textSecondary,
            fontSize = 13.sp,
            fontWeight = if (active) FontWeight.Bold else FontWeight.Medium
        )
        Spacer(Modifier.height(10.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(2.dp)
                .background(if (active) colors.accentTeal else Color.Transparent)
        )
    }
}

@Composable
private fun AdminToggleRow(label: String, checked: Boolean, onToggle: () -> Unit) {
    val colors = LinkUpTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(colors.bg)
            .clickable(onClick = onToggle)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, color = colors.textPrimary, fontSize = 13.sp, modifier = Modifier.weight(1f).padding(end = 8.dp))
        Switch(
            checked = checked,
            onCheckedChange = { onToggle() },
            colors = SwitchDefaults.colors(checkedThumbColor = Color.Black, checkedTrackColor = colors.accentTeal)
        )
    }
}
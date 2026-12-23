package com.linkup.app.ui.profile

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.linkup.app.data.SupabaseClient
import com.linkup.app.data.UserProfile
import com.linkup.app.ui.components.SleekModalDialog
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

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun PrivacySecurityScreen(
    userProfile: UserProfile,
    sessionEmail: String,
    initialTarget: String?,
    supabase: SupabaseClient,
    t: (String, String) -> String,
    onProfileUpdated: (UserProfile) -> Unit,
    onClose: () -> Unit
) {
    val colors = LinkUpTheme.colors
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val isSyntheticEmail = sessionEmail.endsWith("@linkup.invalid")
    val isTelegramLinked = userProfile.registeredWithTelegram && userProfile.telegramId != null
    val telegramHandle = userProfile.telegramUsername?.takeIf { it.isNotBlank() }?.let { "@$it" }
    val linkedPhone = userProfile.phone?.takeIf { it.isNotBlank() }

    var showOnLeaderboard by remember(userProfile.showOnLeaderboard) { mutableStateOf(userProfile.showOnLeaderboard) }
    var updatingPrivacy by remember { mutableStateOf(false) }
    var linkingTelegram by remember { mutableStateOf(false) }
    var tgError by remember { mutableStateOf<String?>(null) }
    var hasPassword by remember(isSyntheticEmail) { mutableStateOf(!isSyntheticEmail) }
    var spotlightTelegram by remember { mutableStateOf(false) }

    var showPasswordModal by remember { mutableStateOf(initialTarget == "password") }
    var realEmail by remember { mutableStateOf("") }
    var currentPassword by remember { mutableStateOf("") }
    var newPassword by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    var showCurrent by remember { mutableStateOf(false) }
    var showNew by remember { mutableStateOf(false) }
    var showConfirm by remember { mutableStateOf(false) }
    var pwLoading by remember { mutableStateOf(false) }
    var pwStatusMsg by remember { mutableStateOf<Pair<Boolean, String>?>(null) } // isError to msg

    val tgRequester = remember { BringIntoViewRequester() }

    LaunchedEffect(Unit) {
        supabase.checkUserHasPassword().onSuccess { exists ->
            hasPassword = !isSyntheticEmail && exists
        }
    }

    LaunchedEffect(initialTarget) {
        if (initialTarget == "telegram") {
            delay(200)
            spotlightTelegram = true
            tgRequester.bringIntoView()
            delay(3000)
            spotlightTelegram = false
        }
    }

    fun resetPasswordForm() {
        realEmail = ""
        currentPassword = ""
        newPassword = ""
        confirmPassword = ""
        showCurrent = false
        showNew = false
        showConfirm = false
        pwStatusMsg = null
    }

    fun toggleLeaderboard() {
        if (updatingPrivacy) return
        val nextVal = !showOnLeaderboard
        showOnLeaderboard = nextVal
        updatingPrivacy = true
        scope.launch {
            supabase.updateProfileReturning(
                userProfile.id,
                JSONObject().put("show_on_leaderboard", nextVal)
            ).onSuccess { updated ->
                onProfileUpdated(updated)
            }.onFailure {
                showOnLeaderboard = !nextVal
            }
            updatingPrivacy = false
        }
    }

    BackHandler(enabled = !pwLoading) {
        if (showPasswordModal) {
            showPasswordModal = false
            resetPasswordForm()
        } else {
            onClose()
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
            IconButton(onClick = onClose) {
                Icon(LinkUpIcons.ChevronLeft, contentDescription = "Back", tint = colors.textPrimary, modifier = Modifier.size(20.dp))
            }
            Text(
                text = t("privacy_security", "Privacy & Security"),
                color = colors.textPrimary,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold
            )
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp, vertical = 20.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            tgError?.let { err ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(colors.liveRed.copy(alpha = 0.12f))
                        .border(1.dp, colors.liveRed.copy(alpha = 0.35f), RoundedCornerShape(12.dp))
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(LinkUpIcons.AlertTriangle, contentDescription = null, tint = colors.liveRed, modifier = Modifier.size(16.dp))
                    Text(err, color = colors.liveRed, fontSize = 12.5.sp)
                }
            }

            // 1. Academic Privacy
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    t("academic_privacy", "Academic Privacy").uppercase(),
                    color = colors.textSecondary,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.8.sp,
                    modifier = Modifier.padding(start = 4.dp)
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .sleekCard(shape = RoundedCornerShape(16.dp), containerColor = colors.surface)
                        .clickable(enabled = !updatingPrivacy) { toggleLeaderboard() }
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(colors.linkoinGold.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(LinkUpIcons.Trophy, contentDescription = null, tint = colors.linkoinGold, modifier = Modifier.size(18.dp))
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(t("campus_leaderboard", "Campus Leaderboard"), color = colors.textPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                        Text(
                            if (showOnLeaderboard) t("leaderboard_listed", "Listed on Ladder") else t("leaderboard_hidden", "Hidden from Rankings"),
                            color = colors.textSecondary,
                            fontSize = 12.sp
                        )
                    }
                    Switch(
                        checked = showOnLeaderboard,
                        onCheckedChange = { toggleLeaderboard() },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color(0xFF06090B),
                            checkedTrackColor = colors.accentTeal
                        )
                    )
                }
                Text(
                    t("pso_leaderboard_desc", "Controls whether your study streak and score are displayed on the Observatory campus leaderboard."),
                    color = colors.textSecondary,
                    fontSize = 11.5.sp,
                    lineHeight = 16.sp,
                    modifier = Modifier.padding(horizontal = 4.dp)
                )
            }

            // 2. Identity & Verification
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    t("identity_verification", "Identity & Verification").uppercase(),
                    color = colors.textSecondary,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.8.sp,
                    modifier = Modifier.padding(start = 4.dp)
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .bringIntoViewRequester(tgRequester)
                        .sleekCard(
                            shape = RoundedCornerShape(16.dp),
                            containerColor = colors.surface,
                            accentGlow = if (spotlightTelegram) Color(0xFF29A9EA) else null
                        )
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color(0xFF29A9EA).copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(LinkUpIcons.TelegramLogo, contentDescription = null, tint = Color(0xFF29A9EA), modifier = Modifier.size(19.dp))
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(t("telegram_identity", "Telegram Identity"), color = colors.textPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                        val meta = when {
                            isTelegramLinked -> "${telegramHandle ?: "Scholar"}${if (linkedPhone != null) " ($linkedPhone)" else ""}"
                            linkedPhone != null -> "${t("pso_unverified", "Unverified")} ($linkedPhone)"
                            else -> t("pso_not_linked", "Not Linked")
                        }
                        Text(meta, color = colors.textSecondary, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    if (isTelegramLinked) {
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(colors.accentTeal.copy(alpha = 0.14f))
                                .border(1.dp, colors.accentTeal.copy(alpha = 0.3f), RoundedCornerShape(8.dp))
                                .padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(LinkUpIcons.CheckCircle, contentDescription = null, tint = colors.accentTeal, modifier = Modifier.size(13.dp))
                            Text(t("common_linked", "Linked"), color = colors.accentTeal, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                        }
                    } else {
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(9.dp))
                                .background(Color(0xFF29A9EA).copy(alpha = 0.14f))
                                .border(1.dp, Color(0xFF29A9EA).copy(alpha = 0.4f), RoundedCornerShape(9.dp))
                                .bounceClick(enabled = !linkingTelegram) {
                                    linkingTelegram = true
                                    tgError = null
                                    scope.launch {
                                        supabase.initTelegramOidcLink()
                                            .onSuccess { authUrl -> openExternalUrl(context, authUrl) }
                                            .onFailure { err -> tgError = err.message ?: "Failed to initiate verification." }
                                        linkingTelegram = false
                                    }
                                }
                                .padding(horizontal = 12.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            if (linkingTelegram) {
                                CircularProgressIndicator(color = Color(0xFF29A9EA), strokeWidth = 2.dp, modifier = Modifier.size(13.dp))
                            } else {
                                Text(t("missions_verify", "Verify"), color = Color(0xFF29A9EA), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                Icon(LinkUpIcons.ExternalLink, contentDescription = null, tint = Color(0xFF29A9EA), modifier = Modifier.size(12.dp))
                            }
                        }
                    }
                }
                Text(
                    t("pso_telegram_desc", "Used for instant 1-tap authentication and account recovery protection."),
                    color = colors.textSecondary,
                    fontSize = 11.5.sp,
                    lineHeight = 16.sp,
                    modifier = Modifier.padding(horizontal = 4.dp)
                )
            }

            // 3. Account Security
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    t("account_security", "Account Security").uppercase(),
                    color = colors.textSecondary,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.8.sp,
                    modifier = Modifier.padding(start = 4.dp)
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .sleekCard(shape = RoundedCornerShape(16.dp), containerColor = colors.surface)
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(colors.accentTeal.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(LinkUpIcons.Key, contentDescription = null, tint = colors.accentTeal, modifier = Modifier.size(18.dp))
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(t("account_password", "Account Password"), color = colors.textPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                        val pwMeta = when {
                            hasPassword -> t("password_protected", "Protected")
                            isSyntheticEmail -> t("pso_no_email_linked", "No Email Linked")
                            else -> t("password_not_configured", "Not Configured")
                        }
                        Text(pwMeta, color = colors.textSecondary, fontSize = 12.sp)
                    }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(9.dp))
                            .background(colors.accentTeal.copy(alpha = 0.12f))
                            .border(1.dp, colors.accentTeal, RoundedCornerShape(9.dp))
                            .bounceClick {
                                resetPasswordForm()
                                showPasswordModal = true
                            }
                            .padding(horizontal = 14.dp, vertical = 7.dp)
                    ) {
                        Text(
                            if (hasPassword) t("change", "Change") else t("set_up", "Set Up"),
                            color = colors.accentTeal,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
                Text(
                    t("pso_password_desc", "Configure standard email and password credentials to sign in directly without third-party popups."),
                    color = colors.textSecondary,
                    fontSize = 11.5.sp,
                    lineHeight = 16.sp,
                    modifier = Modifier.padding(horizontal = 4.dp)
                )
            }
        }
    }

    if (showPasswordModal) {
        val modalTitle = when {
            hasPassword -> t("pso_change_password", "Change Password")
            isSyntheticEmail -> t("pso_set_email_password", "Set Email & Password")
            else -> t("pso_set_password", "Create Account Password")
        }

        SleekModalDialog(
            onDismissRequest = {
                if (!pwLoading) {
                    showPasswordModal = false
                    resetPasswordForm()
                }
            },
            icon = LinkUpIcons.Key,
            iconTint = colors.accentTeal,
            eyebrow = "SECURITY",
            title = modalTitle,
            dismissOnBackAndOutside = !pwLoading,
            body = {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(colors.accentTeal.copy(alpha = 0.1f))
                            .padding(horizontal = 10.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            if (isSyntheticEmail) LinkUpIcons.TelegramLogo else LinkUpIcons.ShieldCheck,
                            contentDescription = null,
                            tint = colors.accentTeal,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = if (isSyntheticEmail) {
                                t("pso_tg_no_email_badge", "Telegram Session • No Email Linked")
                            } else {
                                t("pso_linked_to", "Linked to {email}").replace("{email}", maskEmailAddress(sessionEmail))
                            },
                            color = colors.accentTeal,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    pwStatusMsg?.let { (isError, text) ->
                        val c = if (isError) colors.liveRed else colors.accentTeal
                        Text(
                            text = text,
                            color = c,
                            fontSize = 12.sp,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(c.copy(alpha = 0.12f))
                                .border(1.dp, c.copy(alpha = 0.35f), RoundedCornerShape(10.dp))
                                .padding(10.dp)
                        )
                    }

                    if (isSyntheticEmail) {
                        SleekTextField(
                            value = realEmail,
                            onValueChange = { realEmail = it },
                            placeholder = t("pso_enter_email_ph", "Enter your email (e.g. alex@gmail.com)"),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email)
                        )
                    }

                    if (hasPassword) {
                        PasswordInputRow(
                            value = currentPassword,
                            onValueChange = { currentPassword = it },
                            placeholder = t("pso_enter_current_ph", "Enter current password"),
                            visible = showCurrent,
                            onToggleVisible = { showCurrent = !showCurrent }
                        )
                    }

                    PasswordInputRow(
                        value = newPassword,
                        onValueChange = { newPassword = it },
                        placeholder = t("pso_min_6_ph", "Minimum 6 characters"),
                        visible = showNew,
                        onToggleVisible = { showNew = !showNew }
                    )

                    PasswordInputRow(
                        value = confirmPassword,
                        onValueChange = { confirmPassword = it },
                        placeholder = t("pso_repeat_pw_ph", "Repeat password"),
                        visible = showConfirm,
                        onToggleVisible = { showConfirm = !showConfirm }
                    )
                }
            },
            actions = {
                SleekPrimaryButton(
                    text = when {
                        hasPassword -> t("pso_update_password", "Update Password")
                        isSyntheticEmail -> t("pso_link_set_pw", "Link Email & Set Password")
                        else -> t("pso_set_pw_btn", "Set Password")
                    },
                    isLoading = pwLoading,
                    enabled = !pwLoading && newPassword.isNotBlank() && confirmPassword.isNotBlank() && (!isSyntheticEmail || realEmail.isNotBlank()),
                    onClick = {
                        pwStatusMsg = null
                        if (isSyntheticEmail) {
                            val cleanEmail = realEmail.lowercase().trim()
                            if (cleanEmail.isEmpty() || !cleanEmail.contains("@") || cleanEmail.endsWith("@linkup.invalid")) {
                                pwStatusMsg = true to t("pso_err_valid_email", "Please enter a valid personal email address.")
                                return@SleekPrimaryButton
                            }
                        }
                        if (newPassword.length < 6) {
                            pwStatusMsg = true to t("pso_err_min_6", "New password must be at least 6 characters.")
                            return@SleekPrimaryButton
                        }
                        if (newPassword != confirmPassword) {
                            pwStatusMsg = true to t("pso_err_mismatch", "New passwords do not match.")
                            return@SleekPrimaryButton
                        }
                        if (hasPassword && currentPassword.isEmpty()) {
                            pwStatusMsg = true to t("pso_err_current_req", "Please enter your current password.")
                            return@SleekPrimaryButton
                        }

                        pwLoading = true
                        scope.launch {
                            try {
                                if (hasPassword) {
                                    supabase.verifyCurrentPassword(sessionEmail, currentPassword).getOrElse {
                                        pwStatusMsg = true to t("pso_err_current_wrong", "Current password verification failed. Check your password and try again.")
                                        pwLoading = false
                                        return@launch
                                    }
                                }
                                val payload = JSONObject().put("password", newPassword)
                                if (isSyntheticEmail) {
                                    payload.put("email", realEmail.lowercase().trim())
                                }
                                supabase.updateAuthUser(payload).getOrThrow()
                                val wasSet = hasPassword
                                hasPassword = true
                                val successText = when {
                                    wasSet -> t("pso_ok_updated", "Password successfully updated!")
                                    isSyntheticEmail -> t("pso_ok_verify_email", "Verification link sent! Please check your email inbox to activate your new email.")
                                    else -> t("pso_ok_set", "Password set! You can now sign in using your email and this password.")
                                }
                                pwStatusMsg = false to successText
                                delay(2200)
                                showPasswordModal = false
                                resetPasswordForm()
                            } catch (err: Exception) {
                                pwStatusMsg = true to (err.message ?: "Failed to update credentials.")
                            } finally {
                                pwLoading = false
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                )
                SleekSecondaryButton(
                    text = t("common_cancel", "Cancel"),
                    enabled = !pwLoading,
                    contentColor = colors.textSecondary,
                    onClick = {
                        showPasswordModal = false
                        resetPasswordForm()
                    },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        )
    }
}

@Composable
private fun PasswordInputRow(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    visible: Boolean,
    onToggleVisible: () -> Unit
) {
    val colors = LinkUpTheme.colors
    Box(modifier = Modifier.fillMaxWidth()) {
        SleekTextField(
            value = value,
            onValueChange = onValueChange,
            placeholder = placeholder,
            visualTransformation = if (visible) VisualTransformation.None else PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
            modifier = Modifier.padding(end = 0.dp)
        )
        IconButton(
            onClick = onToggleVisible,
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .padding(end = 4.dp)
                .size(34.dp)
        ) {
            Icon(
                imageVector = if (visible) LinkUpIcons.EyeOff else LinkUpIcons.Eye,
                contentDescription = "Toggle password visibility",
                tint = colors.textSecondary,
                modifier = Modifier.size(17.dp)
            )
        }
    }
}
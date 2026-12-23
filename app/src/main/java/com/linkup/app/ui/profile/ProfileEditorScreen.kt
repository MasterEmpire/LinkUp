package com.linkup.app.ui.profile

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.linkup.app.data.SupabaseClient
import com.linkup.app.data.UniversityItem
import com.linkup.app.data.UserProfile
import com.linkup.app.ui.components.SleekBottomSheet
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

private val DEPARTMENTS = listOf(
    "Freshman",
    "Computer Science",
    "Software Engineering",
    "Management",
    "Economics",
    "Electrical Engineering",
    "Mechanical Engineering",
    "Health",
    "Other"
)
private val YEARS = listOf("1st", "2nd", "3rd", "4th", "5th", "6th", "7th", "8th")
private val PROGRAMS = listOf("Regular", "Extension")
private val STREAMS = listOf("Natural Science", "Social Science")

private data class SelectionSheetRequest(
    val fieldKey: String,
    val title: String,
    val options: List<Pair<String, String>>,
    val selectedValue: String
)

private data class EditorAlert(
    val title: String,
    val msg: String,
    val success: Boolean = false,
    val closeAfter: Boolean = false
)

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ProfileEditorScreen(
    userProfile: UserProfile,
    sessionEmail: String,
    universities: List<UniversityItem>,
    highlightTarget: String?,
    supabase: SupabaseClient,
    t: (String, String) -> String,
    onProfileUpdated: (UserProfile) -> Unit,
    onClose: () -> Unit
) {
    val colors = LinkUpTheme.colors
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val scrollState = rememberScrollState()

    val nameParts = (userProfile.fullName ?: "").trim().split(" ").filter { it.isNotBlank() }
    val initSureName = nameParts.firstOrNull().orEmpty()
    val initFatherName = if (nameParts.size > 1) nameParts.drop(1).joinToString(" ") else ""

    var sureName by remember(userProfile.id) { mutableStateOf(initSureName) }
    var fatherName by remember(userProfile.id) { mutableStateOf(initFatherName) }
    var username by remember(userProfile.id) { mutableStateOf(userProfile.username.orEmpty()) }
    var sex by remember(userProfile.id) { mutableStateOf(userProfile.sex.orEmpty()) }
    var bio by remember(userProfile.id) { mutableStateOf(userProfile.bio.orEmpty()) }
    var email by remember(userProfile.id, sessionEmail) { mutableStateOf(sessionEmail) }
    var phone by remember(userProfile.id) { mutableStateOf(userProfile.phone.orEmpty()) }
    var universityId by remember(userProfile.id) { mutableStateOf(userProfile.universityId.orEmpty()) }
    var program by remember(userProfile.id) { mutableStateOf(userProfile.program.orEmpty()) }
    var department by remember(userProfile.id) { mutableStateOf(userProfile.department.orEmpty()) }
    var freshmanStream by remember(userProfile.id) { mutableStateOf(userProfile.freshmanStream.orEmpty()) }
    var targetDepartment by remember(userProfile.id) { mutableStateOf(userProfile.targetDepartment.orEmpty()) }
    var year by remember(userProfile.id) { mutableStateOf(userProfile.year.orEmpty()) }

    var pendingCropUri by remember { mutableStateOf<Uri?>(null) }
    var croppedAvatarBytes by remember { mutableStateOf<ByteArray?>(null) }
    var saving by remember { mutableStateOf(false) }
    var linkingTelegram by remember { mutableStateOf(false) }
    var showDiscardDialog by remember { mutableStateOf(false) }
    var alertNotice by remember { mutableStateOf<EditorAlert?>(null) }
    var activeSheet by remember { mutableStateOf<SelectionSheetRequest?>(null) }
    var activeSpotlight by remember { mutableStateOf<String?>(null) }

    // Live username check
    var usernameStatus by remember { mutableStateOf("available") }
    LaunchedEffect(username, userProfile.username) {
        val clean = username.lowercase().trim()
        when {
            clean.isEmpty() -> usernameStatus = "idle"
            !userProfile.username.isNullOrBlank() && clean == userProfile.username.lowercase() -> {
                usernameStatus = "available"
            }
            !Regex("^[a-z0-9_]{3,20}$").matches(clean) -> usernameStatus = "invalid"
            else -> {
                delay(500)
                usernameStatus = "checking"
                supabase.checkUsernameAvailable(clean)
                    .onSuccess { avail -> usernameStatus = if (avail) "available" else "taken" }
                    .onFailure { usernameStatus = "error" }
            }
        }
    }

    // Live phone check
    var phoneStatus by remember { mutableStateOf("idle") }
    val isVerifiedTelegram = userProfile.registeredWithTelegram
    LaunchedEffect(phone, userProfile.phone, isVerifiedTelegram) {
        if (isVerifiedTelegram) {
            phoneStatus = "idle"
            return@LaunchedEffect
        }
        val clean = phone.replace(Regex("\\s+"), "")
        if (clean.isEmpty()) {
            phoneStatus = "idle"
            return@LaunchedEffect
        }
        val norm = normalizeEthiopianPhone(clean)
        val initNorm = normalizeEthiopianPhone(userProfile.phone.orEmpty())
        when {
            initNorm.isNotEmpty() && norm == initNorm -> phoneStatus = "available"
            !Regex("^(09|07)\\d{8}$|^\\+251[79]\\d{8}$").matches(clean) -> phoneStatus = "invalid"
            else -> {
                delay(500)
                phoneStatus = "checking"
                supabase.checkPhoneLinkStatus(norm)
                    .onSuccess { exists -> phoneStatus = if (exists) "taken" else "available" }
                    .onFailure { phoneStatus = "error" }
            }
        }
    }

    val avatarPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        if (uri != null) pendingCropUri = uri
    }

    // Field spotlight requesters
    val reqAvatar = remember { BringIntoViewRequester() }
    val reqSex = remember { BringIntoViewRequester() }
    val reqBio = remember { BringIntoViewRequester() }
    val reqUniversity = remember { BringIntoViewRequester() }
    val reqProgram = remember { BringIntoViewRequester() }
    val reqDepartment = remember { BringIntoViewRequester() }
    val reqAcademicSub = remember { BringIntoViewRequester() }

    LaunchedEffect(highlightTarget) {
        if (!highlightTarget.isNullOrBlank()) {
            delay(250)
            activeSpotlight = highlightTarget
            when (highlightTarget) {
                "avatar" -> {
                    reqAvatar.bringIntoView()
                    avatarPicker.launch("image/*")
                }
                "sex" -> reqSex.bringIntoView()
                "bio" -> reqBio.bringIntoView()
                "university" -> reqUniversity.bringIntoView()
                "program" -> reqProgram.bringIntoView()
                "department" -> reqDepartment.bringIntoView()
                "academic_sub" -> reqAcademicSub.bringIntoView()
            }
            delay(3000)
            activeSpotlight = null
        }
    }

    val hasChanges = croppedAvatarBytes != null ||
        sureName != initSureName ||
        fatherName != initFatherName ||
        username != userProfile.username.orEmpty() ||
        sex != userProfile.sex.orEmpty() ||
        bio != userProfile.bio.orEmpty() ||
        email != sessionEmail ||
        phone != userProfile.phone.orEmpty() ||
        universityId != userProfile.universityId.orEmpty() ||
        program != userProfile.program.orEmpty() ||
        department != userProfile.department.orEmpty() ||
        freshmanStream != userProfile.freshmanStream.orEmpty() ||
        targetDepartment != userProfile.targetDepartment.orEmpty() ||
        year != userProfile.year.orEmpty()

    val requestClose = {
        if (hasChanges) showDiscardDialog = true else onClose()
    }

    BackHandler(enabled = !saving) { requestClose() }

    val canSave = !saving &&
        usernameStatus != "taken" &&
        usernameStatus != "invalid" &&
        usernameStatus != "checking" &&
        (isVerifiedTelegram || phone.isBlank() || (phoneStatus != "taken" && phoneStatus != "invalid" && phoneStatus != "checking"))

    fun saveProfile() {
        saving = true
        scope.launch {
            try {
                var finalAvatarUrl = userProfile.avatarUrl
                val bytes = croppedAvatarBytes
                if (bytes != null) {
                    val path = "${userProfile.id}/avatar_${System.currentTimeMillis()}.png"
                    finalAvatarUrl = supabase.uploadStorageObject("avatars", path, bytes, "image/png").getOrElse {
                        alertNotice = EditorAlert(
                            t("editor_upload_blocked", "Upload Blocked"),
                            t("editor_avatar_too_large", "Avatar upload failed. Ensure the image is under 10MB.")
                        )
                        saving = false
                        return@launch
                    }
                }

                if (email.trim() != sessionEmail.trim() && email.isNotBlank()) {
                    supabase.updateAuthUser(JSONObject().put("email", email.trim())).getOrElse { err ->
                        alertNotice = EditorAlert(
                            t("editor_email_err", "Email Error"),
                            err.message ?: "Failed to update email."
                        )
                        saving = false
                        return@launch
                    }
                }

                val fullName = if (fatherName.trim().isNotEmpty()) {
                    "${sureName.trim()} ${fatherName.trim()}"
                } else {
                    sureName.trim()
                }
                val normalizedPhone = normalizeEthiopianPhone(phone)
                val phoneChanged = normalizedPhone != normalizeEthiopianPhone(userProfile.phone.orEmpty())
                val isFreshman = department == "Freshman"

                val patch = JSONObject()
                    .put("full_name", fullName)
                    .put("username", username.lowercase().trim())
                    .put("bio", bio.trim())
                    .put("avatar_url", finalAvatarUrl ?: JSONObject.NULL)
                    .put("phone", if (isVerifiedTelegram) (userProfile.phone ?: JSONObject.NULL) else (normalizedPhone.ifBlank { JSONObject.NULL }))
                    .put("sex", sex.ifBlank { JSONObject.NULL })
                    .put("university_id", universityId.ifBlank { JSONObject.NULL })
                    .put("program", program.ifBlank { JSONObject.NULL })
                    .put("department", department.ifBlank { JSONObject.NULL })
                    .put("freshman_stream", if (isFreshman) freshmanStream.ifBlank { JSONObject.NULL } else JSONObject.NULL)
                    .put("target_department", if (isFreshman) targetDepartment.ifBlank { JSONObject.NULL } else JSONObject.NULL)
                    .put("year", if (!isFreshman) year.ifBlank { JSONObject.NULL } else JSONObject.NULL)

                val updated = supabase.updateProfileReturning(userProfile.id, patch).getOrThrow()
                onProfileUpdated(updated)
                val emailChanged = email.trim() != sessionEmail.trim() && email.isNotBlank()
                val msg = when {
                    emailChanged -> t("editor_email_verify_msg", "Email change requested. Please check your new inbox for a verification link.")
                    phoneChanged && isVerifiedTelegram -> t("editor_phone_reset_msg", "Phone number updated. Please re-verify in Privacy & Security.")
                    else -> t("editor_saved_msg", "Your profile has been securely updated.")
                }
                alertNotice = EditorAlert(t("common_success", "Success"), msg, success = true, closeAfter = true)
            } catch (err: Exception) {
                alertNotice = EditorAlert(
                    t("editor_update_failed", "Update Failed"),
                    err.message ?: "Failed to save profile."
                )
            } finally {
                saving = false
            }
        }
    }

    val displayAvatarModel: Any = croppedAvatarBytes
        ?: userProfile.avatarUrl?.takeIf { it.isNotBlank() }
        ?: profileAvatarFallbackUrl(sureName.ifBlank { "Scholar" })

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.bg)
            .imePadding()
    ) {
        // Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(colors.surface)
                .border(0.5.dp, colors.border)
                .statusBarsPadding()
                .padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = requestClose, enabled = !saving) {
                Icon(LinkUpIcons.ChevronLeft, contentDescription = "Back", tint = colors.textPrimary, modifier = Modifier.size(20.dp))
            }
            Text(
                text = t("editor_title", "Account Settings"),
                color = colors.textPrimary,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold
            )
        }

        // Scrollable Body
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(scrollState)
                .padding(horizontal = 18.dp, vertical = 20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Avatar Picker
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .bringIntoViewRequester(reqAvatar)
                    .spotlightBorder(activeSpotlight == "avatar", colors.accentTeal),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(106.dp)
                        .clickable(enabled = !saving) { avatarPicker.launch("image/*") }
                ) {
                    AsyncImage(
                        model = displayAvatarModel,
                        contentDescription = "Avatar Preview",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(CircleShape)
                            .background(colors.surface)
                            .border(3.dp, colors.accentTeal, CircleShape)
                    )
                    if (!saving) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(colors.accentTeal)
                                .border(3.dp, colors.bg, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(LinkUpIcons.Edit3, contentDescription = "Change Avatar", tint = Color(0xFF06090B), modifier = Modifier.size(15.dp))
                        }
                    }
                }
                Text(
                    text = listOf(sureName, fatherName).filter { it.isNotBlank() }.joinToString(" ").ifBlank { "Scholar" },
                    color = colors.textPrimary,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "@${username.ifBlank { "username" }}",
                    color = colors.accentTeal,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 12.5.sp
                )
            }

            EditorSectionTitle(t("editor_identity_bio", "Identity & Bio"))

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                EditorLabeledField(
                    label = t("editor_sure_name", "Sure Name"),
                    modifier = Modifier.weight(1f)
                ) {
                    SleekTextField(
                        value = sureName,
                        onValueChange = { if (!saving) sureName = it },
                        placeholder = "First name"
                    )
                }
                EditorLabeledField(
                    label = "${t("editor_father_name", "Father Name")} (${t("common_optional", "Opt")})",
                    modifier = Modifier.weight(1f)
                ) {
                    SleekTextField(
                        value = fatherName,
                        onValueChange = { if (!saving) fatherName = it },
                        placeholder = "Last name"
                    )
                }
            }

            // Username Field with live availability check
            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                EditorFieldLabel(t("user_info_username", "Username"))
                val uBorderColor = when (usernameStatus) {
                    "taken", "invalid" -> colors.liveRed
                    "available" -> colors.accentTeal
                    else -> colors.border
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(colors.bg.copy(alpha = 0.65f))
                        .border(1.dp, uBorderColor, RoundedCornerShape(14.dp))
                        .padding(horizontal = 14.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("@", color = colors.textSecondary, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.width(4.dp))
                    Box(modifier = Modifier.weight(1f)) {
                        androidx.compose.foundation.text.BasicTextField(
                            value = username,
                            onValueChange = { if (!saving && it.length <= 20) username = it },
                            singleLine = true,
                            textStyle = androidx.compose.ui.text.TextStyle(
                                color = colors.textPrimary,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 14.5.sp,
                                fontWeight = FontWeight.SemiBold
                            ),
                            cursorBrush = androidx.compose.ui.graphics.SolidColor(colors.accentTeal),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 10.dp)
                        )
                        if (username.isEmpty()) {
                            Text(
                                t("usr_placeholder", "scholar_joe"),
                                color = colors.textSecondary,
                                fontSize = 14.sp,
                                modifier = Modifier.padding(vertical = 10.dp)
                            )
                        }
                    }
                    when (usernameStatus) {
                        "checking" -> CircularProgressIndicator(color = colors.accentTeal, strokeWidth = 2.dp, modifier = Modifier.size(16.dp))
                        "available" -> Icon(LinkUpIcons.Check, contentDescription = null, tint = colors.accentTeal, modifier = Modifier.size(16.dp))
                        "taken" -> Icon(LinkUpIcons.X, contentDescription = null, tint = colors.liveRed, modifier = Modifier.size(16.dp))
                        "invalid" -> Icon(LinkUpIcons.AlertCircle, contentDescription = null, tint = colors.liveRed, modifier = Modifier.size(16.dp))
                    }
                }
                val uHint = when (usernameStatus) {
                    "invalid" -> t("usr_invalid", "3-20 chars. Lowercase, numbers, underscores.")
                    "taken" -> t("usr_taken", "This username is already taken.")
                    "error" -> t("usr_error", "Connection error. Try again.")
                    "available" -> t("usr_available", "Looks great! It's all yours.")
                    else -> t("usr_idle", "Choose your unique identity.")
                }
                Text(
                    text = uHint,
                    color = when (usernameStatus) {
                        "taken", "invalid" -> colors.liveRed
                        "available" -> colors.accentTeal
                        else -> colors.textSecondary
                    },
                    fontSize = 11.5.sp
                )
            }

            // Gender selector
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .bringIntoViewRequester(reqSex)
                    .spotlightBorder(activeSpotlight == "sex", colors.accentTeal),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                EditorFieldLabel(t("editor_gender", "Gender / ጾታ"))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    GenderCard(
                        emoji = "👨",
                        label = t("auth_male", "Male"),
                        selected = sex == "male",
                        modifier = Modifier.weight(1f),
                        onClick = { if (!saving) sex = "male" }
                    )
                    GenderCard(
                        emoji = "👩",
                        label = t("auth_female", "Female"),
                        selected = sex == "female",
                        modifier = Modifier.weight(1f),
                        onClick = { if (!saving) sex = "female" }
                    )
                }
            }

            // Bio
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .bringIntoViewRequester(reqBio)
                    .spotlightBorder(activeSpotlight == "bio", colors.accentTeal),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                EditorFieldLabel(t("editor_about_me", "About Me"))
                SleekTextField(
                    value = bio,
                    onValueChange = { if (!saving && it.length <= 150) bio = it },
                    placeholder = t("editor_bio_placeholder", "Write a short bio..."),
                    singleLine = false,
                    modifier = Modifier.heightIn(min = 90.dp)
                )
                Text(
                    text = "${bio.length}/150",
                    color = colors.textSecondary,
                    fontSize = 11.sp,
                    textAlign = TextAlign.End,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            EditorSectionTitle(t("editor_security_details", "Security Details"))

            EditorLabeledField(label = t("editor_email_address", "Email Address")) {
                SleekTextField(
                    value = email,
                    onValueChange = { if (!saving) email = it },
                    placeholder = "you@example.com",
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email)
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    EditorFieldLabel(t("editor_phone_number", "Phone Number"))
                    if (isVerifiedTelegram) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(LinkUpIcons.ShieldCheck, contentDescription = null, tint = colors.accentTeal, modifier = Modifier.size(13.dp))
                            Text(
                                t("editor_verified_telegram", "Verified with Telegram"),
                                color = colors.accentTeal,
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
                Box {
                    SleekTextField(
                        value = phone,
                        onValueChange = { if (!saving && !isVerifiedTelegram) phone = it },
                        placeholder = "09... or +251...",
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone)
                    )
                    if (isVerifiedTelegram) {
                        Icon(
                            LinkUpIcons.Lock,
                            contentDescription = "Locked",
                            tint = colors.accentTeal,
                            modifier = Modifier
                                .align(Alignment.CenterEnd)
                                .padding(end = 14.dp)
                                .size(16.dp)
                        )
                    }
                }

                if (isVerifiedTelegram) {
                    Text(
                        text = t("editor_verified_locked", "Verified numbers are locked. To transfer to a new SIM, update via Telegram."),
                        color = colors.textSecondary,
                        fontSize = 11.5.sp,
                        lineHeight = 16.sp
                    )
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color(0xFF29A9EA).copy(alpha = 0.14f))
                            .border(1.dp, Color(0xFF29A9EA).copy(alpha = 0.4f), RoundedCornerShape(10.dp))
                            .bounceClick(enabled = !linkingTelegram) {
                                linkingTelegram = true
                                scope.launch {
                                    supabase.initTelegramOidcLink()
                                        .onSuccess { authUrl -> openExternalUrl(context, authUrl) }
                                        .onFailure { err ->
                                            Toast.makeText(context, err.message ?: "Could not connect to Telegram.", Toast.LENGTH_LONG).show()
                                        }
                                    linkingTelegram = false
                                }
                            }
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (linkingTelegram) {
                            CircularProgressIndicator(color = Color(0xFF29A9EA), strokeWidth = 2.dp, modifier = Modifier.size(14.dp))
                        } else {
                            Icon(LinkUpIcons.TelegramLogo, contentDescription = null, tint = Color(0xFF29A9EA), modifier = Modifier.size(15.dp))
                            Text(
                                t("editor_change_via_bot", "Update via Telegram"),
                                color = Color(0xFF29A9EA),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                } else if (phone.isNotBlank() && phoneStatus != "idle") {
                    val pMsg = when (phoneStatus) {
                        "checking" -> t("editor_checking", "Checking availability...")
                        "taken" -> t("editor_phone_taken", "This phone number is already registered to another account.")
                        "invalid" -> t("editor_phone_invalid", "Enter a valid phone number (e.g. 09... or +251...).")
                        "available" -> t("editor_phone_avail", "Phone number available.")
                        else -> ""
                    }
                    if (pMsg.isNotEmpty()) {
                        Text(
                            text = pMsg,
                            color = if (phoneStatus == "taken" || phoneStatus == "invalid") colors.liveRed else colors.accentTeal,
                            fontSize = 11.5.sp
                        )
                    }
                }
            }

            EditorSectionTitle(t("editor_academic_info", "Academic Information"))

            val uniName = universities.firstOrNull { it.id == universityId }?.name.orEmpty()
            SelectionFieldRow(
                label = t("editor_university", "University"),
                value = uniName,
                placeholder = t("editor_select_university", "Select your university..."),
                highlighted = activeSpotlight == "university",
                modifier = Modifier.bringIntoViewRequester(reqUniversity),
                onClick = {
                    activeSheet = SelectionSheetRequest(
                        fieldKey = "university_id",
                        title = t("editor_university", "University"),
                        options = universities.map { it.id to it.name },
                        selectedValue = universityId
                    )
                }
            )

            SelectionFieldRow(
                label = t("editor_program_type", "Program Type"),
                value = program,
                placeholder = t("editor_select_prompt", "Select..."),
                highlighted = activeSpotlight == "program",
                modifier = Modifier.bringIntoViewRequester(reqProgram),
                onClick = {
                    activeSheet = SelectionSheetRequest(
                        fieldKey = "program",
                        title = t("editor_program_type", "Program Type"),
                        options = PROGRAMS.map { it to it },
                        selectedValue = program
                    )
                }
            )

            SelectionFieldRow(
                label = t("editor_department", "Department"),
                value = department,
                placeholder = t("editor_select_prompt", "Select..."),
                highlighted = activeSpotlight == "department",
                modifier = Modifier.bringIntoViewRequester(reqDepartment),
                onClick = {
                    activeSheet = SelectionSheetRequest(
                        fieldKey = "department",
                        title = t("editor_department", "Department"),
                        options = DEPARTMENTS.map { it to it },
                        selectedValue = department
                    )
                }
            )

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .bringIntoViewRequester(reqAcademicSub)
                    .spotlightBorder(activeSpotlight == "academic_sub", colors.accentTeal),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                if (department == "Freshman") {
                    SelectionFieldRow(
                        label = t("editor_freshman_stream", "Freshman Stream"),
                        value = freshmanStream,
                        placeholder = t("editor_select_prompt", "Select..."),
                        highlighted = false,
                        onClick = {
                            activeSheet = SelectionSheetRequest(
                                fieldKey = "freshman_stream",
                                title = t("editor_freshman_stream", "Freshman Stream"),
                                options = STREAMS.map { it to it },
                                selectedValue = freshmanStream
                            )
                        }
                    )
                    SelectionFieldRow(
                        label = t("editor_target_department", "Target Department"),
                        value = targetDepartment,
                        placeholder = t("editor_select_prompt", "Select..."),
                        highlighted = false,
                        onClick = {
                            activeSheet = SelectionSheetRequest(
                                fieldKey = "target_department",
                                title = t("editor_target_department", "Target Department"),
                                options = DEPARTMENTS.filter { it != "Freshman" }.map { it to it },
                                selectedValue = targetDepartment
                            )
                        }
                    )
                } else {
                    SelectionFieldRow(
                        label = t("editor_year_of_study", "Year of Study"),
                        value = year,
                        placeholder = t("editor_select_prompt", "Select..."),
                        highlighted = false,
                        onClick = {
                            activeSheet = SelectionSheetRequest(
                                fieldKey = "year",
                                title = t("editor_year_of_study", "Year of Study"),
                                options = YEARS.map { it to it },
                                selectedValue = year
                            )
                        }
                    )
                }
            }

            Spacer(Modifier.height(16.dp))
        }

        // Sticky Footer
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(colors.surface)
                .border(0.5.dp, colors.border)
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            SleekSecondaryButton(
                text = t("common_cancel", "Cancel"),
                enabled = !saving,
                contentColor = colors.textSecondary,
                onClick = requestClose,
                modifier = Modifier.weight(0.9f)
            )
            SleekPrimaryButton(
                text = t("user_info_save_changes", "Save Changes"),
                enabled = canSave,
                isLoading = saving,
                onClick = ::saveProfile,
                modifier = Modifier.weight(1.3f)
            )
        }
    }

    pendingCropUri?.let { uri ->
        AvatarCropperDialog(
            imageUri = uri,
            t = t,
            onCancel = { pendingCropUri = null },
            onSave = { pngBytes ->
                croppedAvatarBytes = pngBytes
                pendingCropUri = null
            }
        )
    }

    activeSheet?.let { req ->
        SleekBottomSheet(onDismissRequest = { activeSheet = null }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 18.dp, vertical = 12.dp)
            ) {
                Text(
                    text = req.title,
                    color = colors.textPrimary,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(12.dp))
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 380.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    req.options.forEach { (value, label) ->
                        val isSelected = value == req.selectedValue
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (isSelected) colors.accentTeal.copy(alpha = 0.14f) else colors.surface)
                                .border(
                                    1.dp,
                                    if (isSelected) colors.accentTeal else colors.border,
                                    RoundedCornerShape(12.dp)
                                )
                                .clickable {
                                    when (req.fieldKey) {
                                        "university_id" -> universityId = value
                                        "program" -> program = value
                                        "department" -> department = value
                                        "freshman_stream" -> freshmanStream = value
                                        "target_department" -> targetDepartment = value
                                        "year" -> year = value
                                    }
                                    activeSheet = null
                                }
                                .padding(horizontal = 14.dp, vertical = 14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = label,
                                color = if (isSelected) colors.accentTeal else colors.textPrimary,
                                fontSize = 14.5.sp,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                modifier = Modifier.weight(1f)
                            )
                            if (isSelected) {
                                Icon(LinkUpIcons.Check, contentDescription = null, tint = colors.accentTeal, modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
            }
        }
    }

    if (showDiscardDialog) {
        SleekModalDialog(
            onDismissRequest = { showDiscardDialog = false },
            icon = LinkUpIcons.AlertTriangle,
            iconTint = colors.liveRed,
            eyebrow = "UNSAVED",
            title = t("editor_discard_title", "Discard Changes?"),
            body = {
                Text(
                    text = t("editor_discard_desc", "You have unsaved changes. Are you sure you want to leave?"),
                    color = colors.textSecondary,
                    fontSize = 13.5.sp,
                    textAlign = TextAlign.Center
                )
            },
            actions = {
                SleekPrimaryButton(
                    text = t("editor_discard", "Discard"),
                    containerColor = colors.liveRed,
                    contentColor = Color.White,
                    onClick = {
                        showDiscardDialog = false
                        onClose()
                    },
                    modifier = Modifier.fillMaxWidth()
                )
                SleekSecondaryButton(
                    text = t("editor_stay", "Stay"),
                    contentColor = colors.textSecondary,
                    onClick = { showDiscardDialog = false },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        )
    }

    alertNotice?.let { notice ->
        SleekModalDialog(
            onDismissRequest = {
                val close = notice.closeAfter
                alertNotice = null
                if (close) onClose()
            },
            icon = if (notice.success) LinkUpIcons.CheckCircle else LinkUpIcons.AlertCircle,
            iconTint = if (notice.success) colors.accentTeal else colors.warning,
            eyebrow = if (notice.success) "SAVED" else "NOTICE",
            title = notice.title,
            body = {
                Text(
                    text = notice.msg,
                    color = colors.textSecondary,
                    fontSize = 13.5.sp,
                    lineHeight = 20.sp,
                    textAlign = TextAlign.Center
                )
            },
            actions = {
                SleekPrimaryButton(
                    text = t("common_ok", "Okay"),
                    onClick = {
                        val close = notice.closeAfter
                        alertNotice = null
                        if (close) onClose()
                    },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        )
    }
}

private fun Modifier.spotlightBorder(active: Boolean, accent: Color): Modifier =
    if (active) {
        this
            .clip(RoundedCornerShape(16.dp))
            .border(2.dp, accent, RoundedCornerShape(16.dp))
            .padding(6.dp)
    } else this

@Composable
private fun EditorSectionTitle(text: String) {
    val colors = LinkUpTheme.colors
    Column(modifier = Modifier.padding(top = 6.dp)) {
        Text(
            text = text.uppercase(),
            color = colors.accentTeal,
            fontSize = 11.5.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.9.sp
        )
        Spacer(Modifier.height(4.dp))
        HorizontalDivider(color = colors.border)
    }
}

@Composable
private fun EditorFieldLabel(text: String) {
    Text(
        text = text.uppercase(),
        color = LinkUpTheme.colors.textSecondary,
        fontSize = 11.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = 0.5.sp
    )
}

@Composable
private fun EditorLabeledField(
    label: String,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        EditorFieldLabel(label)
        content()
    }
}

@Composable
private fun GenderCard(
    emoji: String,
    label: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val colors = LinkUpTheme.colors
    Row(
        modifier = modifier
            .sleekCard(
                shape = RoundedCornerShape(14.dp),
                containerColor = if (selected) colors.accentTeal.copy(alpha = 0.14f) else colors.surface,
                accentGlow = if (selected) colors.accentTeal else null
            )
            .bounceClick(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(emoji, fontSize = 20.sp)
        Text(
            text = label,
            color = if (selected) colors.accentTeal else colors.textPrimary,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold
        )
    }
}

@Composable
private fun SelectionFieldRow(
    label: String,
    value: String,
    placeholder: String,
    highlighted: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val colors = LinkUpTheme.colors
    Column(
        modifier = modifier
            .fillMaxWidth()
            .spotlightBorder(highlighted, colors.accentTeal),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        EditorFieldLabel(label)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(colors.bg.copy(alpha = 0.65f))
                .border(1.dp, if (value.isNotEmpty()) colors.accentTeal.copy(alpha = 0.45f) else colors.border, RoundedCornerShape(14.dp))
                .bounceClick(onClick = onClick)
                .padding(horizontal = 14.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = value.ifBlank { placeholder },
                color = if (value.isNotBlank()) colors.textPrimary else colors.textSecondary,
                fontSize = 14.sp,
                fontWeight = if (value.isNotBlank()) FontWeight.SemiBold else FontWeight.Normal,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Icon(LinkUpIcons.ChevronDown, contentDescription = null, tint = colors.textSecondary, modifier = Modifier.size(16.dp))
        }
    }
}
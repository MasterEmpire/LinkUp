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
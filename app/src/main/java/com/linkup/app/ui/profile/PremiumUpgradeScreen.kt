package com.linkup.app.ui.profile

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.linkup.app.data.LinkUpConfig
import com.linkup.app.data.MembershipQuoteResponse
import com.linkup.app.data.PaymentMethodsResponse
import com.linkup.app.data.PaymentSubmissionItem
import com.linkup.app.data.SessionStorage
import com.linkup.app.data.SupabaseClient
import com.linkup.app.data.UserProfile
import com.linkup.app.ui.components.SleekPrimaryButton
import com.linkup.app.ui.components.SleekSecondaryButton
import com.linkup.app.ui.components.SleekTextField
import com.linkup.app.ui.components.bounceClick
import com.linkup.app.ui.theme.LinkUpIcons
import com.linkup.app.ui.theme.LinkUpTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

private val GoldMain = Color(0xFFF1C40F)
private val GoldLight = Color(0xFFFFF3A8)
private val EmeraldAccent = Color(0xFF42D7B8)
private val CbeAccent = Color(0xFF8E44AD)
private val TelebirrAccent = Color(0xFF2980B9)

private fun parseTransactionRef(text: String): String {
    if (text.isBlank()) return ""
    val cbe = Regex("\\b(FT[A-Z0-9]{8,20})\\b", RegexOption.IGNORE_CASE).find(text)
        ?: Regex("Txn\\s*ID[:\\s]*([A-Z0-9]+)", RegexOption.IGNORE_CASE).find(text)
    if (cbe != null) return cbe.groupValues[1].uppercase(Locale.US)

    val tb = Regex("(?:transaction\\s*no\\.?|trans\\.?\\s*id[:\\s]*)([A-Z0-9]{8,20})", RegexOption.IGNORE_CASE).find(text)
        ?: Regex("\\b(TB[A-Z0-9]{8,20})\\b", RegexOption.IGNORE_CASE).find(text)
    if (tb != null) return tb.groupValues[1].uppercase(Locale.US)
    return ""
}

private fun formatExpiryShort(iso: String?): String {
    if (iso.isNullOrBlank()) return ""
    return try {
        val parser = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }
        val d = parser.parse(iso.take(19)) ?: return iso.take(10)
        SimpleDateFormat("MMM d, yyyy", Locale.US).format(d)
    } catch (_: Exception) {
        iso.take(10)
    }
}

private fun queryDisplayName(context: Context, uri: Uri): String {
    return try {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (cursor.moveToFirst() && idx >= 0) cursor.getString(idx) else null
        } ?: "receipt.png"
    } catch (_: Exception) {
        "receipt.png"
    }
}

@Composable
fun PremiumUpgradeScreen(
    userProfile: UserProfile,
    userId: String,
    supabase: SupabaseClient,
    storage: SessionStorage,
    t: (String, String) -> String,
    onClose: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var view by remember { mutableStateOf(if (userProfile.isPro) "active_pro" else "pricing") }
    var plan by remember { mutableStateOf("annual") }
    var selectedMethod by remember { mutableStateOf("cbe") }

    var quote by remember { mutableStateOf<MembershipQuoteResponse?>(null) }
    var quoteLoading by remember { mutableStateOf(true) }
    var quoteError by remember { mutableStateOf<String?>(null) }

    var accounts by remember { mutableStateOf<PaymentMethodsResponse?>(null) }
    var accountsLoading by remember { mutableStateOf(true) }
    var accountsError by remember { mutableStateOf<String?>(null) }

    var existingSubmission by remember { mutableStateOf<PaymentSubmissionItem?>(null) }
    var smsText by remember { mutableStateOf("") }
    var txnRef by remember { mutableStateOf("") }
    var receiptBytes by remember { mutableStateOf<ByteArray?>(null) }
    var receiptName by remember { mutableStateOf<String?>(null) }
    var receiptMime by remember { mutableStateOf("image/png") }
    var isSubmitting by remember { mutableStateOf(false) }
    var copiedKey by remember { mutableStateOf<String?>(null) }

    val receiptPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            try {
                val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                if (bytes == null) return@launch
                if (bytes.size > 10 * 1024 * 1024) {
                    Toast.makeText(context, "File is too large. Please select a receipt under 10MB.", Toast.LENGTH_LONG).show()
                    return@launch
                }
                receiptBytes = bytes
                receiptName = queryDisplayName(context, uri)
                receiptMime = context.contentResolver.getType(uri) ?: "image/png"
            } catch (_: Exception) {
                Toast.makeText(context, "Could not read selected file.", Toast.LENGTH_SHORT).show()
            }
        }
    }

    fun loadPaymentAccounts(force: Boolean = false) {
        scope.launch {
            accountsLoading = true
            accountsError = null
            if (!force) {
                val cached = storage.loadPaymentMethods()
                if (cached != null && (!cached.cbe?.accountNumber.isNullOrBlank() || !cached.telebirr?.phoneNumber.isNullOrBlank())) {
                    accounts = cached
                    accountsLoading = false
                    return@launch
                }
            }
            supabase.fetchPaymentMethods()
                .onSuccess { res ->
                    if (!res.cbe?.accountNumber.isNullOrBlank() || !res.telebirr?.phoneNumber.isNullOrBlank()) {
                        storage.savePaymentMethods(res)
                        accounts = res
                    } else {
                        accountsError = "Payment channels are currently offline. Official recipient numbers could not be verified."
                        accounts = null
                    }
                }
                .onFailure { err ->
                    accountsError = err.message ?: "Failed to load payment accounts from server."
                    accounts = null
                }
            accountsLoading = false
        }
    }

    LaunchedEffect(userId, userProfile.isPro) {
        loadPaymentAccounts(force = false)

        val cachedQuote = storage.loadMembershipQuote()
        if (cachedQuote != null) {
            quote = cachedQuote
            quoteLoading = false
        } else {
            supabase.calculateMembershipQuote(plan)
                .onSuccess { q ->
                    storage.saveMembershipQuote(q)
                    quote = q
                }
                .onFailure { err ->
                    quoteError = err.message ?: "Pricing information is temporarily unavailable."
                }
            quoteLoading = false
        }

        if (userProfile.isPro) {
            view = "active_pro"
            return@LaunchedEffect
        }

        supabase.fetchLatestPaymentSubmission(userId).onSuccess { sub ->
            if (sub != null) {
                existingSubmission = sub
                view = when (sub.status) {
                    "pending" -> "pending"
                    "rejected" -> "rejected"
                    else -> "pricing"
                }
            }
        }
    }

    fun copyValue(text: String, key: String) {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText("Account", text))
        copiedKey = key
        Toast.makeText(context, t("premium_copied", "Copied"), Toast.LENGTH_SHORT).show()
        scope.launch {
            delay(2000)
            if (copiedKey == key) copiedKey = null
        }
    }

    BackHandler {
        when (view) {
            "methods" -> view = "pricing"
            "verify" -> view = "methods"
            else -> onClose()
        }
    }

    val semesterPlan = quote?.plans?.semester
    val annualPlan = quote?.plans?.annual
    val amountDue = if (plan == "semester") semesterPlan?.finalPrice else annualPlan?.finalPrice

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0A0806))
            .imePadding()
    ) {
        // Hero Background Image
        AsyncImage(
            model = LinkUpConfig.PREMIUM_HERO_URL,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            alpha = 0.45f,
            modifier = Modifier
                .fillMaxWidth()
                .height(340.dp)
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(340.dp)
                .background(
                    Brush.verticalGradient(
                        listOf(Color(0x330A0806), Color(0xCC0A0806), Color(0xFF0A0806))
                    )
                )
        )

        Column(modifier = Modifier.fillMaxSize()) {
            // Top Controls
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (view == "methods" || view == "verify") {
                    IconButton(
                        onClick = { view = if (view == "verify") "methods" else "pricing" },
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.65f))
                            .border(1.dp, Color.White.copy(alpha = 0.22f), CircleShape)
                    ) {
                        Icon(LinkUpIcons.ArrowLeft, contentDescription = "Back", tint = Color.White, modifier = Modifier.size(18.dp))
                    }
                } else {
                    Spacer(Modifier.size(40.dp))
                }

                IconButton(
                    onClick = onClose,
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.65f))
                        .border(1.dp, Color.White.copy(alpha = 0.22f), CircleShape)
                ) {
                    Icon(LinkUpIcons.X, contentDescription = "Close", tint = Color.White, modifier = Modifier.size(18.dp))
                }
            }

            // Content Body
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                when (view) {
                    "pricing" -> {
                        Box(
                            modifier = Modifier
                                .size(68.dp)
                                .clip(CircleShape)
                                .background(Brush.radialGradient(listOf(GoldLight, GoldMain, Color(0xFFB78A08))))
                                .border(2.dp, Color.White.copy(alpha = 0.35f), CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(LinkUpIcons.Crown, contentDescription = null, tint = Color(0xFF0C0805), modifier = Modifier.size(30.dp))
                        }

                        Text(
                            text = "ACADEMIC PRIVILEGE",
                            color = GoldMain,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 2.sp
                        )

                        Text(
                            text = t("premium_title", "LinkUp Premium Pass"),
                            color = GoldLight,
                            fontSize = 26.sp,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center
                        )

                        Text(
                            text = t("premium_subtitle", "Unrestricted AI reasoning, complete multi-year exam pavilion archives, and live audio co-hosting."),
                            color = Color(0xFFD0C5BB),
                            fontSize = 13.sp,
                            lineHeight = 19.sp,
                            textAlign = TextAlign.Center
                        )

                        Spacer(Modifier.height(4.dp))

                        val perks = listOf(
                            t("premium_perk_1", "<strong>Unlimited Miron AI:</strong> 24/7 Deep Reasoning & Tutoring"),
                            t("premium_perk_2", "<strong>Exam Pavilion:</strong> Full Multi-Year University Archives"),
                            t("premium_perk_3", "<strong>Live Audio Stages:</strong> AI Co-Hosting & Lecture Sync"),
                            t("premium_perk_4", "<strong>Scholar Distinction:</strong> Verified Gold Crown & Priority Network")
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            perks.forEach { perk ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(Color.White.copy(alpha = 0.05f))
                                        .border(1.dp, Color.White.copy(alpha = 0.09f), RoundedCornerShape(12.dp))
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(24.dp)
                                            .clip(CircleShape)
                                            .background(EmeraldAccent.copy(alpha = 0.2f))
                                            .border(1.dp, EmeraldAccent, CircleShape),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(LinkUpIcons.Check, contentDescription = null, tint = EmeraldAccent, modifier = Modifier.size(13.dp))
                                    }
                                    Text(parseBoldHtmlText(perk), color = Color(0xFFF5ECE5), fontSize = 13.sp)
                                }
                            }
                        }

                        if (!quoteError.isNullOrBlank()) {
                            Text(
                                text = quoteError!!,
                                color = Color(0xFFFF6B6B),
                                fontSize = 12.5.sp,
                                textAlign = TextAlign.Center,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(Color(0x22FF5F5F))
                                    .border(1.dp, Color(0x55FF5F5F), RoundedCornerShape(12.dp))
                                    .padding(12.dp)
                            )
                        }

                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            PlanCard(
                                title = semesterPlan?.title ?: t("premium_plan_sem", "Semester Pass"),
                                priceText = formatPriceValue(semesterPlan?.finalPrice),
                                period = semesterPlan?.period ?: "Single semester",
                                savingsBadge = null,
                                loading = quoteLoading,
                                active = plan == "semester",
                                modifier = Modifier.weight(1f),
                                onClick = { plan = "semester" }
                            )
                            val pct = annualPlan?.savingsPct
                            PlanCard(
                                title = annualPlan?.title ?: t("premium_plan_ann", "Annual Pass"),
                                priceText = formatPriceValue(annualPlan?.finalPrice),
                                period = annualPlan?.period ?: "Full academic year",
                                savingsBadge = if (pct != null && pct > 0) {
                                    t("premium_save_pct", "Save {pct}%").replace("{pct}", formatPriceValue(pct))
                                } else null,
                                loading = quoteLoading,
                                active = plan == "annual",
                                modifier = Modifier.weight(1f),
                                onClick = { plan = "annual" }
                            )
                        }

                        Spacer(Modifier.height(4.dp))

                        SleekPrimaryButton(
                            text = when {
                                quoteLoading -> t("premium_calc", "Calculating Price...")
                                amountDue == null || quoteError != null -> t("premium_unavail", "Pricing Unavailable")
                                else -> t("premium_proceed", "Proceed to Payment • {amount} ETB").replace("{amount}", formatPriceValue(amountDue))
                            },
                            enabled = !quoteLoading && amountDue != null && quoteError == null,
                            containerColor = GoldMain,
                            contentColor = Color(0xFF0C0805),
                            leadingIcon = if (!quoteLoading && amountDue != null) LinkUpIcons.ArrowRight else null,
                            onClick = { view = "methods" },
                            modifier = Modifier.fillMaxWidth().height(52.dp)
                        )

                        SleekSecondaryButton(
                            text = t("premium_already_paid", "Already Transferred? Verify Payment"),
                            leadingIcon = LinkUpIcons.FileText,
                            contentColor = Color.White,
                            onClick = { view = "verify" },
                            modifier = Modifier.fillMaxWidth()
                        )

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.padding(top = 4.dp, bottom = 12.dp)
                        ) {
                            Icon(LinkUpIcons.ShieldCheck, contentDescription = null, tint = EmeraldAccent, modifier = Modifier.size(14.dp))
                            Text(t("premium_instant", "Instant activation via Telebirr & CBE Birr"), color = Color(0xFF9E8E82), fontSize = 11.5.sp)
                        }
                    }

                    "methods" -> {
                        Text("SELECT PAYMENT CHANNEL", color = GoldMain, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.6.sp)
                        Text(
                            t("premium_pay_amount", "Pay {amount} ETB").replace("{amount}", formatPriceValue(amountDue)),
                            color = GoldLight,
                            fontSize = 26.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            t("premium_pay_sub", "Transfer the exact amount to either account below, then submit your confirmation text or receipt."),
                            color = Color(0xFFD0C5BB),
                            fontSize = 13.sp,
                            textAlign = TextAlign.Center
                        )

                        Spacer(Modifier.height(6.dp))

                        when {
                            accountsLoading -> {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(18.dp))
                                        .background(Color.Black.copy(alpha = 0.45f))
                                        .border(1.dp, GoldMain.copy(alpha = 0.35f), RoundedCornerShape(18.dp))
                                        .padding(28.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    CircularProgressIndicator(color = GoldMain)
                                    Text(t("premium_verifying_channels", "Verifying official banking channels..."), color = Color.LightGray, fontSize = 13.sp)
                                }
                            }
                            accountsError != null || accounts == null -> {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(18.dp))
                                        .background(Color(0x22FF5F5F))
                                        .border(1.dp, Color(0x66FF5F5F), RoundedCornerShape(18.dp))
                                        .padding(20.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(LinkUpIcons.AlertTriangle, contentDescription = null, tint = Color(0xFFFF5F5F), modifier = Modifier.size(28.dp))
                                    Text(t("premium_channels_unavail", "Payment Channels Unavailable"), color = Color.White, fontWeight = FontWeight.Bold)
                                    Text(accountsError.orEmpty(), color = Color.LightGray, fontSize = 12.sp, textAlign = TextAlign.Center)
                                    SleekSecondaryButton(
                                        text = t("premium_retry", "Retry Connection"),
                                        leadingIcon = LinkUpIcons.RotateCw,
                                        onClick = { loadPaymentAccounts(force = true) }
                                    )
                                }
                            }
                            else -> {
                                val accs = accounts!!
                                accs.cbe?.accountNumber?.takeIf { it.isNotBlank() }?.let { cbeNum ->
                                    BankAccountCard(
                                        accent = CbeAccent,
                                        logoUrl = accs.cbe?.iconUrl?.takeIf { it.isNotBlank() } ?: LinkUpConfig.CBE_LOGO_URL,
                                        bankTitle = accs.cbe?.bankName?.takeIf { it.isNotBlank() } ?: "Commercial Bank of Ethiopia",
                                        holderLabel = "Account Holder:",
                                        holderName = accs.cbe?.accountName?.takeIf { it.isNotBlank() } ?: "LinkUp",
                                        numberTag = "ACCOUNT NUMBER",
                                        numberValue = cbeNum,
                                        isCopied = copiedKey == "cbe",
                                        copyText = if (copiedKey == "cbe") t("premium_copied", "Copied") else t("premium_copy", "Copy"),
                                        onCopy = { copyValue(cbeNum, "cbe") }
                                    )
                                }
                                accs.telebirr?.phoneNumber?.takeIf { it.isNotBlank() }?.let { tbNum ->
                                    BankAccountCard(
                                        accent = TelebirrAccent,
                                        logoUrl = accs.telebirr?.iconUrl?.takeIf { it.isNotBlank() } ?: LinkUpConfig.TELEBIRR_LOGO_URL,
                                        bankTitle = "Telebirr SuperApp",
                                        holderLabel = "Receiver Name:",
                                        holderName = accs.telebirr?.accountName?.takeIf { it.isNotBlank() } ?: "LinkUp",
                                        numberTag = "PHONE NUMBER",
                                        numberValue = tbNum,
                                        isCopied = copiedKey == "telebirr",
                                        copyText = if (copiedKey == "telebirr") t("premium_copied", "Copied") else t("premium_copy", "Copy"),
                                        onCopy = { copyValue(tbNum, "telebirr") }
                                    )
                                }
                            }
                        }

                        Spacer(Modifier.height(6.dp))

                        SleekPrimaryButton(
                            text = t("premium_already_paid_btn", "Already Paid? Verify Payment"),
                            enabled = !accountsLoading && accounts != null && accountsError == null,
                            containerColor = GoldMain,
                            contentColor = Color(0xFF0C0805),
                            leadingIcon = LinkUpIcons.CheckCheck,
                            onClick = { view = "verify" },
                            modifier = Modifier.fillMaxWidth().height(52.dp)
                        )

                        Text(
                            text = "@linkupregistrationbot",
                            color = GoldMain,
                            textDecoration = TextDecoration.Underline,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier
                                .padding(top = 6.dp, bottom = 12.dp)
                                .clickable { openExternalUrl(context, "https://t.me/linkupregistrationbot") }
                        )
                    }

                    "verify" -> {
                        Text(t("premium_proof_title", "Proof of Payment").uppercase(), color = GoldMain, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.6.sp)
                        Text(
                            t("premium_proof_amount", "Verify {amount} ETB").replace("{amount}", formatPriceValue(amountDue)),
                            color = GoldLight,
                            fontSize = 24.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            t("premium_proof_sub", "Paste the confirmation SMS you received or attach a screenshot."),
                            color = Color(0xFFD0C5BB),
                            fontSize = 13.sp,
                            textAlign = TextAlign.Center
                        )

                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf("cbe" to t("premium_paid_cbe", "Paid with CBE"), "telebirr" to t("premium_paid_tb", "Paid with Telebirr")).forEach { (key, label) ->
                                val active = selectedMethod == key
                                Row(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(if (active) GoldMain.copy(alpha = 0.16f) else Color.Black.copy(alpha = 0.45f))
                                        .border(1.dp, if (active) GoldMain else Color.White.copy(alpha = 0.14f), RoundedCornerShape(10.dp))
                                        .bounceClick { selectedMethod = key }
                                        .padding(vertical = 10.dp, horizontal = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center
                                ) {
                                    Text(label, color = if (active) GoldMain else Color.LightGray, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }

                        Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(t("premium_sms_label", "Confirmation SMS Text"), color = Color(0xFFCCCCCC), fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
                            SleekTextField(
                                value = smsText,
                                onValueChange = { next ->
                                    smsText = next
                                    val found = parseTransactionRef(next)
                                    if (found.isNotEmpty()) txnRef = found
                                },
                                placeholder = t("premium_sms_placeholder", "Paste the transaction SMS from CBE or Telebirr here..."),
                                singleLine = false,
                                modifier = Modifier.heightIn(min = 96.dp)
                            )
                            if (txnRef.isNotBlank()) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(LinkUpIcons.CheckCircle, contentDescription = null, tint = EmeraldAccent, modifier = Modifier.size(14.dp))
                                    Text("${t("premium_detected_txn", "Detected Txn Ref:")} $txnRef", color = EmeraldAccent, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }

                        Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(t("premium_pic_label", "Screenshot / Receipt"), color = Color(0xFFCCCCCC), fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(if (receiptBytes != null) EmeraldAccent.copy(alpha = 0.08f) else Color.Black.copy(alpha = 0.4f))
                                    .border(
                                        width = 1.5.dp,
                                        color = if (receiptBytes != null) EmeraldAccent else Color.White.copy(alpha = 0.22f),
                                        shape = RoundedCornerShape(14.dp)
                                    )
                                    .clickable(enabled = !isSubmitting) { receiptPicker.launch("image/*") }
                                    .padding(20.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    if (receiptBytes != null) LinkUpIcons.ImageIcon else LinkUpIcons.UploadCloud,
                                    contentDescription = null,
                                    tint = if (receiptBytes != null) EmeraldAccent else Color.Gray,
                                    modifier = Modifier.size(26.dp)
                                )
                                Text(
                                    text = if (receiptName != null) {
                                        t("premium_pic_change", "{name} (Tap to change)").replace("{name}", receiptName!!)
                                    } else {
                                        t("premium_pic_attach", "Tap to attach receipt screenshot")
                                    },
                                    color = if (receiptBytes != null) EmeraldAccent else Color.LightGray,
                                    fontSize = 12.5.sp,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }

                        Spacer(Modifier.height(6.dp))

                        SleekPrimaryButton(
                            text = if (isSubmitting) t("premium_submitting", "Submitting Proof...") else t("premium_submit_btn", "Submit for Verification"),
                            isLoading = isSubmitting,
                            enabled = !isSubmitting && (smsText.isNotBlank() || receiptBytes != null),
                            containerColor = GoldMain,
                            contentColor = Color(0xFF0C0805),
                            leadingIcon = LinkUpIcons.Send,
                            onClick = {
                                if (amountDue == null) {
                                    Toast.makeText(context, "Pricing could not be verified. Please retry.", Toast.LENGTH_LONG).show()
                                    return@SleekPrimaryButton
                                }
                                isSubmitting = true
                                scope.launch {
                                    try {
                                        var uploadedUrl = existingSubmission?.screenshotUrl
                                        val bytes = receiptBytes
                                        if (bytes != null) {
                                            val path = "$userId/${System.currentTimeMillis()}_receipt.png"
                                            uploadedUrl = supabase.uploadStorageObject("payment_receipts", path, bytes, receiptMime).getOrThrow()
                                        }
                                        val payload = JSONObject()
                                            .put("user_id", userId)
                                            .put("plan", plan)
                                            .put("amount", amountDue)
                                            .put("credits_applied", 0)
                                            .put("discount_applied", 0)
                                            .put("payment_method", selectedMethod)
                                            .put("transaction_ref", txnRef.trim().ifBlank { JSONObject.NULL })
                                            .put("sms_text", smsText.trim().ifBlank { JSONObject.NULL })
                                            .put("screenshot_url", uploadedUrl ?: JSONObject.NULL)
                                            .put("status", "pending")
                                        val created = supabase.insertPaymentSubmission(payload).getOrThrow()
                                        existingSubmission = created
                                        view = "pending"
                                    } catch (err: Exception) {
                                        Toast.makeText(context, err.message ?: "Failed to submit verification.", Toast.LENGTH_LONG).show()
                                    } finally {
                                        isSubmitting = false
                                    }
                                }
                            },
                            modifier = Modifier.fillMaxWidth().height(52.dp)
                        )
                    }

                    "pending" -> {
                        Spacer(Modifier.height(24.dp))
                        Box(
                            modifier = Modifier
                                .size(82.dp)
                                .clip(CircleShape)
                                .background(GoldMain.copy(alpha = 0.16f))
                                .border(2.dp, GoldMain, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(LinkUpIcons.Hourglass, contentDescription = null, tint = GoldMain, modifier = Modifier.size(34.dp))
                        }
                        Text(t("premium_pending_title", "Verification in Progress"), color = GoldLight, fontSize = 23.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                        Text(
                            t("premium_pending_sub", "We received your payment submission. Our team will verify the transaction and activate your Gold Pass shortly."),
                            color = Color(0xFFD0C5BB),
                            fontSize = 13.sp,
                            textAlign = TextAlign.Center
                        )
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(Color.Black.copy(alpha = 0.45f))
                                .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(16.dp))
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            val sub = existingSubmission
                            Text(
                                "${t("premium_plan_lbl", "Plan:")} ${if (sub?.plan == "annual") t("premium_plan_ann", "Annual Pass") else t("premium_plan_sem", "Semester Pass")} (${formatPriceValue(sub?.amount ?: amountDue)} ETB)",
                                color = Color.White,
                                fontSize = 13.5.sp
                            )
                            if (!sub?.transactionRef.isNullOrBlank()) {
                                Text("Txn Ref: ${sub!!.transactionRef}", color = Color.White, fontSize = 13.sp, fontFamily = FontFamily.Monospace)
                            }
                            Text(
                                "${t("premium_status", "Status:")} ${t("premium_under_review", "Under Review")}",
                                color = GoldMain,
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        SleekSecondaryButton(
                            text = t("premium_update_proof", "Update / Re-Upload Proof"),
                            leadingIcon = LinkUpIcons.Edit3,
                            onClick = { view = "verify" },
                            modifier = Modifier.fillMaxWidth()
                        )
                        SleekPrimaryButton(
                            text = t("common_done", "Done"),
                            containerColor = GoldMain,
                            contentColor = Color(0xFF0C0805),
                            onClick = onClose,
                            modifier = Modifier.fillMaxWidth().height(50.dp)
                        )
                    }

                    "active_pro" -> {
                        Spacer(Modifier.height(28.dp))
                        Box(
                            modifier = Modifier
                                .size(84.dp)
                                .clip(CircleShape)
                                .background(EmeraldAccent.copy(alpha = 0.16f))
                                .border(2.dp, EmeraldAccent, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(LinkUpIcons.Crown, contentDescription = null, tint = EmeraldAccent, modifier = Modifier.size(36.dp))
                        }
                        Text("PREMIUM PASS ACTIVE", color = GoldMain, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.6.sp)
                        Text(t("premium_active_title", "You Are Premium!"), color = GoldLight, fontSize = 26.sp, fontWeight = FontWeight.Bold)
                        Text(
                            t("premium_active_sub", "All academic privileges are fully unlocked on your account."),
                            color = Color(0xFFD0C5BB),
                            fontSize = 13.sp,
                            textAlign = TextAlign.Center
                        )
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(Color.Black.copy(alpha = 0.45f))
                                .border(1.dp, EmeraldAccent.copy(alpha = 0.35f), RoundedCornerShape(16.dp))
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text("${t("premium_membership", "Membership:")} LinkUp Premium Scholar", color = Color.White, fontSize = 13.5.sp)
                            if (!userProfile.proExpiresAt.isNullOrBlank()) {
                                Text("${t("premium_expires", "Expires:")} ${formatExpiryShort(userProfile.proExpiresAt)}", color = EmeraldAccent, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }
                        SleekPrimaryButton(
                            text = t("premium_return_dash", "Return to Dashboard"),
                            containerColor = GoldMain,
                            contentColor = Color(0xFF0C0805),
                            onClick = onClose,
                            modifier = Modifier.fillMaxWidth().height(50.dp)
                        )
                    }

                    "rejected" -> {
                        Spacer(Modifier.height(28.dp))
                        Box(
                            modifier = Modifier
                                .size(82.dp)
                                .clip(CircleShape)
                                .background(Color(0x26FF5F5F))
                                .border(2.dp, Color(0xFFFF5F5F), CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(LinkUpIcons.AlertTriangle, contentDescription = null, tint = Color(0xFFFF5F5F), modifier = Modifier.size(34.dp))
                        }
                        Text(t("premium_rejected_title", "Verification Issue"), color = Color(0xFFFF5F5F), fontSize = 23.sp, fontWeight = FontWeight.Bold)
                        Text(
                            t("premium_rejected_sub", "We could not confirm your previous transaction."),
                            color = Color(0xFFD0C5BB),
                            fontSize = 13.sp,
                            textAlign = TextAlign.Center
                        )
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(Color.Black.copy(alpha = 0.45f))
                                .border(1.dp, Color(0x55FF5F5F), RoundedCornerShape(16.dp))
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                "${t("premium_reason", "Reason:")} ${existingSubmission?.rejectionReason ?: "Transaction could not be matched with bank records."}",
                                color = Color.White,
                                fontSize = 13.5.sp
                            )
                            Text(
                                t("premium_please_verify", "Please verify your account details or re-upload a clear receipt screenshot."),
                                color = Color.LightGray,
                                fontSize = 12.sp
                            )
                        }
                        SleekPrimaryButton(
                            text = t("premium_resubmit", "Re-Submit Proof"),
                            containerColor = GoldMain,
                            contentColor = Color(0xFF0C0805),
                            leadingIcon = LinkUpIcons.RotateCw,
                            onClick = { view = "verify" },
                            modifier = Modifier.fillMaxWidth().height(50.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PlanCard(
    title: String,
    priceText: String,
    period: String,
    savingsBadge: String?,
    loading: Boolean,
    active: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Box(modifier = modifier) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 114.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(
                    if (active) Brush.linearGradient(listOf(Color(0x28F1C40F), Color(0xCC23140A)))
                    else Brush.linearGradient(listOf(Color(0x88000000), Color(0x88000000)))
                )
                .border(1.2.dp, if (active) GoldMain else Color.White.copy(alpha = 0.14f), RoundedCornerShape(16.dp))
                .bounceClick(onClick = onClick)
                .padding(14.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                title.uppercase(),
                color = if (active) GoldLight else Color(0xFFB0A095),
                fontSize = 10.5.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.7.sp
            )
            if (loading) {
                CircularProgressIndicator(color = GoldMain, strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
            } else {
                Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        priceText,
                        color = if (priceText == "---") Color.Gray else Color.White,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Text("ETB", color = Color.Gray, fontSize = 11.sp, modifier = Modifier.padding(bottom = 3.dp))
                }
            }
            Text(period, color = Color(0xFF999999), fontSize = 11.sp)
        }
        if (!savingsBadge.isNullOrBlank()) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(end = 8.dp)
                    .clip(RoundedCornerShape(7.dp))
                    .background(GoldMain)
                    .padding(horizontal = 7.dp, vertical = 2.dp)
            ) {
                Text(savingsBadge.uppercase(), color = Color(0xFF0C0805), fontSize = 9.sp, fontWeight = FontWeight.ExtraBold)
            }
        }
    }
}

@Composable
private fun BankAccountCard(
    accent: Color,
    logoUrl: String,
    bankTitle: String,
    holderLabel: String,
    holderName: String,
    numberTag: String,
    numberValue: String,
    isCopied: Boolean,
    copyText: String,
    onCopy: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(Color.White.copy(alpha = 0.05f))
            .border(1.dp, accent.copy(alpha = 0.5f), RoundedCornerShape(18.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            AsyncImage(
                model = logoUrl,
                contentDescription = bankTitle,
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color.White)
                    .padding(2.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(bankTitle, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                Text("$holderLabel $holderName", color = Color(0xFFBBBBBB), fontSize = 12.sp)
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(Color.Black.copy(alpha = 0.45f))
                .border(1.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(10.dp))
                .padding(horizontal = 12.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(numberTag, color = Color.Gray, fontSize = 9.5.sp, letterSpacing = 0.8.sp)
                Text(numberValue, color = GoldLight, fontFamily = FontFamily.Monospace, fontSize = 16.sp, fontWeight = FontWeight.Bold)
            }
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (isCopied) EmeraldAccent else Color.White.copy(alpha = 0.12f))
                    .bounceClick(onClick = onCopy)
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Icon(
                    if (isCopied) LinkUpIcons.Check else LinkUpIcons.Copy,
                    contentDescription = "Copy",
                    tint = if (isCopied) Color.Black else Color.White,
                    modifier = Modifier.size(13.dp)
                )
                Text(copyText, color = if (isCopied) Color.Black else Color.White, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}
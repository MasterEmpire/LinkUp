package com.linkup.app.ui

import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.viewmodel.compose.viewModel
import com.linkup.app.data.AppTab
import com.linkup.app.ui.components.MagicBottomNav
import com.linkup.app.ui.components.SleekModalDialog
import com.linkup.app.ui.components.SleekPrimaryButton
import com.linkup.app.ui.components.SleekSecondaryButton
import com.linkup.app.ui.components.bounceClick
import com.linkup.app.ui.theme.LinkUpIcons
import dev.chrisbanes.haze.HazeDefaults
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.haze
import dev.chrisbanes.haze.hazeChild
import com.linkup.app.ui.screens.HomeScreen
import com.linkup.app.ui.screens.ModulePlaceholderScreen
import com.linkup.app.ui.screens.ProfileShellScreen
import com.linkup.app.ui.screens.QuickAuthScreen
import com.linkup.app.ui.connect.ChatRoomScreen
import com.linkup.app.ui.connect.ConnectScreen
import com.linkup.app.ui.connect.DiscoveryScreen
import com.linkup.app.ui.connect.GlobalSearchOverlay
import com.linkup.app.ui.connect.GroupCreatorScreen
import com.linkup.app.ui.connect.NotesScreen
import com.linkup.app.ui.connect.UserInfoScreen
import com.linkup.app.ui.exams.ExamPavilionScreen
import com.linkup.app.ui.flashcards.FlashcardPavilionScreen
import com.linkup.app.ui.math.MathVisualizerScreen
import com.linkup.app.ui.reader.BookReaderScreen
import com.linkup.app.ui.profile.AppearanceScreen
import com.linkup.app.ui.profile.PremiumUpgradeScreen
import com.linkup.app.ui.profile.PrivacySecurityScreen
import com.linkup.app.ui.profile.ProfileEditorScreen
import com.linkup.app.ui.profile.ProfileScreen
import com.linkup.app.ui.profile.SupportAboutScreen
import com.linkup.app.ui.profile.AppearanceScreen
import com.linkup.app.ui.profile.PremiumUpgradeScreen
import com.linkup.app.ui.profile.PrivacySecurityScreen
import com.linkup.app.ui.profile.ProfileEditorScreen
import com.linkup.app.ui.profile.ProfileScreen
import com.linkup.app.ui.profile.SupportAboutScreen
import com.linkup.app.ui.profile.AppearanceScreen
import com.linkup.app.ui.profile.PremiumUpgradeScreen
import com.linkup.app.ui.profile.PrivacySecurityScreen
import com.linkup.app.ui.profile.ProfileEditorScreen
import com.linkup.app.ui.profile.ProfileScreen
import com.linkup.app.ui.profile.SupportAboutScreen
import com.linkup.app.ui.screens.StudyScreen
import com.linkup.app.ui.theme.LinkUpTheme

@Composable
fun AppRoot(vm: LinkUpViewModel = viewModel()) {
    val state by vm.uiState.collectAsState()
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_START) vm.onForegroundChanged(true)
            if (event == Lifecycle.Event.ON_STOP) vm.onForegroundChanged(false)
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LinkUpTheme(darkTheme = state.theme != "light") {
        val colors = LinkUpTheme.colors
        val t: (String, String) -> String = { key, fallback -> vm.t(key, fallback) }

        Box(modifier = Modifier.fillMaxSize().background(colors.bg)) {
            val hazeState = remember { HazeState() }
            when {
                state.isCheckingAuth || (state.session != null && !state.isProfileLoaded) -> {
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        CircularProgressIndicator(color = colors.accentTeal, strokeWidth = 2.5.dp)
                        Spacer(Modifier.height(16.dp))
                        Text(
                            text = t("app_init", "INITIALIZING LINKUP"),
                            color = colors.accentTeal,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 12.sp,
                            letterSpacing = 2.sp
                        )
                    }
                }

                state.session == null -> {
                    QuickAuthScreen(
                        isLoading = state.isAuthLoading,
                        error = state.authError,
                        t = t,
                        onSignIn = { email, pass -> vm.signIn(email, pass) }
                    )
                }

                state.userProfile?.username.isNullOrBlank() -> {
                    ModulePlaceholderScreen(
                        title = "Complete Onboarding",
                        subtitle = "Your account needs a username & university profile. Full native Onboarding Gate is next in Phase 1!",
                        phaseLabel = "PHASE 1 GATE"
                    )
                }

                else -> {
                    Box(modifier = Modifier.fillMaxSize()) {
                        // Main Tab Content (Haze source sibling of floating bottom nav)
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .haze(state = hazeState)
                        ) {
                            when (state.activeTab) {
                                AppTab.HOME -> HomeScreen(
                                    state = state,
                                    t = t,
                                    onNavigateTab = vm::setTab,
                                    onOpenMiron = { prompt ->
                                        val msg = if (prompt.isNullOrBlank()) {
                                            "Miron AI Chat arrives in Phase 5"
                                        } else {
                                            "Queued for Miron: $prompt"
                                        }
                                        Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                                    },
                                    onShowSoonToast = { msg ->
                                        Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                                    }
                                )
                                AppTab.DISCOVER -> ModulePlaceholderScreen(
                                    title = t("nav_discover", "Discover"),
                                    subtitle = "Gibi News feed, campus channels, and announcements arrive in Phase 2.",
                                    phaseLabel = "PHASE 2"
                                )
                                AppTab.STUDY -> StudyScreen(
                                    state = state,
                                    t = t,
                                    onNavigateTab = vm::setTab,
                                    onOpenMiron = {
                                        Toast.makeText(context, "Miron AI Chat arrives next", Toast.LENGTH_SHORT).show()
                                    },
                                    onOpenBook = { book, page ->
                                        vm.openBook(book, page)
                                    },
                                    onOpenExams = {
                                        vm.openExamPavilion()
                                    },
                                    onOpenFlashcards = {
                                        vm.openFlashcards()
                                    },
                                    onOpenMathVisualizer = {
                                        vm.openMathVisualizer()
                                    },
                                    onShowToast = { msg ->
                                        Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                                    }
                                )
                                AppTab.CONNECT -> ConnectScreen(
                                    state = state,
                                    storage = vm.storage,
                                    t = t,
                                    onNavigateTab = vm::setTab,
                                    onOpenMiron = {
                                        Toast.makeText(context, "Miron AI Chat arrives in Miron phase", Toast.LENGTH_SHORT).show()
                                    },
                                    onOpenNotes = {
                                        vm.handleNotesEntryTap {
                                            Toast.makeText(context, t("sq_saved_notes", "Saved to My Notes"), Toast.LENGTH_SHORT).show()
                                        }
                                    },
                                    onOpenDiscovery = vm::openDiscovery,
                                    onOpenSearch = vm::openGlobalSearch,
                                    onOpenChat = { chat ->
                                        if (state.forwardTarget != null) {
                                            vm.executeForwardToChat(chat) { msg ->
                                                Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                                            }
                                        } else {
                                            vm.openChat(chat)
                                        }
                                    },
                                    onJoinSquad = { squadId ->
                                        vm.joinSquad(squadId) { msg ->
                                            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                                        }
                                    },
                                    onCreateGroup = vm::openGroupCreator,
                                    onCancelForward = vm::cancelForward,
                                    onLoadSquadsTab = vm::loadSuggestedSquads,
                                    onLoadClassTab = vm::loadCampusClasses
                                )
                                AppTab.PROFILE -> ProfileScreen(
                                    state = state,
                                    supabase = vm.supabase,
                                    t = t,
                                    onRefreshProfile = { vm.refreshProfileTabData(force = false) },
                                    onOpenEditor = vm::openProfileEditor,
                                    onOpenPrivacy = vm::openPrivacy,
                                    onOpenAppearance = vm::openAppearance,
                                    onOpenSupport = vm::openSupportAbout,
                                    onOpenPremium = vm::openPremium,
                                    onWave2Toast = { label ->
                                        Toast.makeText(context, "$label is coming in Wave 2!", Toast.LENGTH_SHORT).show()
                                    },
                                    onSignOut = vm::signOut
                                )
                            }
                        }

                        // Floating Frosted-Glass Pill Dock
                        Box(modifier = Modifier.align(Alignment.BottomCenter)) {
                            MagicBottomNav(
                                activeTab = state.activeTab,
                                onSelectTab = vm::setTab,
                                t = t,
                                hasActiveLive = state.liveStudySessions.isNotEmpty(),
                                connectUnreadCount = state.connectUnreadCount,
                                hazeState = hazeState
                            )
                        }
                    }
                }
            }
            // Fullscreen Native Math Step Visualizer Overlay
            if (state.isMathVisualizerOpen) {
                MathVisualizerScreen(onClose = vm::closeMathVisualizer)
            }

            // Fullscreen Native Flashcards Pavilion Overlay
            if (state.isFlashcardsOpen) {
                FlashcardPavilionScreen(
                    books = state.books,
                    isProUser = state.userProfile?.isPro == true,
                    supabase = vm.supabase,
                    storage = vm.storage,
                    t = t,
                    onClose = vm::closeFlashcards
                )
            }

            // Fullscreen Native Exam Pavilion Overlay
            if (state.isExamPavilionOpen) {
                ExamPavilionScreen(
                    books = state.books,
                    universities = state.universities,
                    homeUniversityId = state.userProfile?.universityId,
                    isProUser = state.userProfile?.isPro == true,
                    supabase = vm.supabase,
                    storage = vm.storage,
                    t = t,
                    onOpenBookAtPage = { book, page -> vm.openBook(book, page) },
                    onClose = vm::closeExamPavilion
                )
            }

            // Connect Step 1 & 2 Overlays (ChatRoom, Notes, Discovery, Global Search, GroupCreator, UserInfo)
            if (state.activeChat != null && state.userProfile != null) {
                ChatRoomScreen(
                    target = state.activeChat!!,
                    currentUser = state.userProfile!!,
                    onlineUsers = state.onlineUsers,
                    presenceSynced = state.presenceSynced,
                    supabase = vm.supabase,
                    storage = vm.storage,
                    realtime = vm.realtime,
                    t = t,
                    onDraftChanged = vm::bumpDraftTick,
                    onOpenUser = vm::openUserInfo,
                    onOpenBook = { book, page -> vm.openBook(book, page) },
                    onForward = { payload ->
                        vm.closeChat()
                        vm.startForward(payload)
                    },
                    onJoinedGroup = {
                        vm.refreshConversations()
                        vm.loadSuggestedSquads()
                        vm.loadCampusClasses()
                    },
                    onProfileClassUpdated = vm::updateLocalClassId,
                    onClose = vm::closeChat
                )
            }

            if (state.isNotesOpen && state.session != null) {
                NotesScreen(
                    currentUserId = state.session!!.user.id,
                    supabase = vm.supabase,
                    storage = vm.storage,
                    realtime = vm.realtime,
                    t = t,
                    onDraftChanged = vm::bumpDraftTick,
                    onOpenBookAtPage = { book, page -> vm.openBook(book, page) },
                    onForwardNote = vm::startForward,
                    onClose = vm::closeNotes
                )
            }

            if (state.isDiscoveryOpen && state.session != null) {
                DiscoveryScreen(
                    currentUserId = state.session!!.user.id,
                    supabase = vm.supabase,
                    t = t,
                    onStartChat = { peer ->
                        vm.openDmWithPeer(
                            userId = peer.id,
                            name = peer.fullName ?: peer.username ?: "Classmate",
                            avatar = peer.avatarUrl
                        )
                    },
                    onOpenSearch = vm::openGlobalSearch,
                    onClose = vm::closeDiscovery
                )
            }

            if (state.isGlobalSearchOpen && state.session != null) {
                GlobalSearchOverlay(
                    currentUserId = state.session!!.user.id,
                    supabase = vm.supabase,
                    t = t,
                    onSelectUser = { userItem ->
                        vm.openDmWithPeer(
                            userId = userItem.id,
                            name = userItem.title,
                            avatar = userItem.avatarUrl
                        )
                    },
                    onSelectGroup = { groupItem ->
                        if (state.forwardTarget != null) {
                            Toast.makeText(context, t("sq_join_before_forward", "You must join this group first to forward messages."), Toast.LENGTH_SHORT).show()
                        } else {
                            vm.openGroupFromSearch(groupItem)
                        }
                    },
                    onClose = vm::closeGlobalSearch
                )
            }

            if (state.groupCreatorMode != null && state.session != null) {
                GroupCreatorScreen(
                    currentUserId = state.session!!.user.id,
                    initialMode = state.groupCreatorMode,
                    supabase = vm.supabase,
                    t = t,
                    onCreated = vm::onGroupCreated,
                    onClose = vm::closeGroupCreator
                )
            }

            if (state.viewingUserId != null && state.session != null) {
                UserInfoScreen(
                    userId = state.viewingUserId!!,
                    currentUserId = state.session!!.user.id,
                    supabase = vm.supabase,
                    t = t,
                    onProfileUpdated = vm::refreshMyProfile,
                    onOpenFullSettings = {
                        vm.closeUserInfo()
                        vm.closeChat()
                        vm.setTab(AppTab.PROFILE)
                    },
                    onClose = vm::closeUserInfo
                )
            }
            // Wave 1 Profile & Settings Overlays
            if (state.isProfileEditorOpen && state.userProfile != null && state.session != null) {
                ProfileEditorScreen(
                    userProfile = state.userProfile!!,
                    sessionEmail = state.session!!.user.email.orEmpty(),
                    universities = state.universities,
                    highlightTarget = state.profileEditorHighlight,
                    supabase = vm.supabase,
                    t = t,
                    onProfileUpdated = vm::applyUpdatedProfile,
                    onClose = vm::closeProfileEditor
                )
            }

            if (state.isPrivacyOpen && state.userProfile != null && state.session != null) {
                PrivacySecurityScreen(
                    userProfile = state.userProfile!!,
                    sessionEmail = state.session!!.user.email.orEmpty(),
                    initialTarget = state.privacyHighlightTarget,
                    supabase = vm.supabase,
                    t = t,
                    onProfileUpdated = { updated -> vm.applyUpdatedProfile(updated) },
                    onClose = vm::closePrivacy
                )
            }

            if (state.isAppearanceOpen) {
                AppearanceScreen(
                    currentTheme = state.theme,
                    currentLanguage = state.language,
                    t = t,
                    onSelectTheme = vm::setTheme,
                    onSelectLanguage = vm::setLanguage,
                    onClose = vm::closeAppearance
                )
            }

            if (state.isSupportAboutOpen) {
                SupportAboutScreen(
                    t = t,
                    onClose = vm::closeSupportAbout
                )
            }

            if (state.isPremiumOpen && state.userProfile != null && state.session != null) {
                PremiumUpgradeScreen(
                    userProfile = state.userProfile!!,
                    userId = state.session!!.user.id,
                    supabase = vm.supabase,
                    storage = vm.storage,
                    t = t,
                    onClose = vm::closePremium
                )
            }

            state.telegramCallbackMessage?.let { msg ->
                SleekModalDialog(
                    onDismissRequest = vm::clearTelegramCallbackMessage,
                    icon = if (state.telegramCallbackIsError) LinkUpIcons.AlertTriangle else LinkUpIcons.CheckCircle,
                    iconTint = if (state.telegramCallbackIsError) colors.liveRed else colors.accentTeal,
                    eyebrow = "TELEGRAM",
                    title = if (state.telegramCallbackIsError) {
                        t("tg_verify_failed", "Verification Issue")
                    } else {
                        t("tg_verify_success_title", "Verified!")
                    },
                    body = {
                        Text(
                            text = msg,
                            color = colors.textSecondary,
                            fontSize = 13.5.sp,
                            lineHeight = 20.sp,
                            textAlign = TextAlign.Center
                        )
                    },
                    actions = {
                        SleekPrimaryButton(
                            text = t("common_ok", "Okay"),
                            onClick = vm::clearTelegramCallbackMessage,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                )
            }
            // Wave 1 Profile & Settings Overlays
            if (state.isProfileEditorOpen && state.userProfile != null && state.session != null) {
                ProfileEditorScreen(
                    userProfile = state.userProfile!!,
                    sessionEmail = state.session!!.user.email.orEmpty(),
                    universities = state.universities,
                    highlightTarget = state.profileEditorHighlight,
                    supabase = vm.supabase,
                    t = t,
                    onProfileUpdated = vm::applyUpdatedProfile,
                    onClose = vm::closeProfileEditor
                )
            }

            if (state.isPrivacyOpen && state.userProfile != null && state.session != null) {
                PrivacySecurityScreen(
                    userProfile = state.userProfile!!,
                    sessionEmail = state.session!!.user.email.orEmpty(),
                    initialTarget = state.privacyHighlightTarget,
                    supabase = vm.supabase,
                    t = t,
                    onProfileUpdated = { updated -> vm.applyUpdatedProfile(updated) },
                    onClose = vm::closePrivacy
                )
            }

            if (state.isAppearanceOpen) {
                AppearanceScreen(
                    currentTheme = state.theme,
                    currentLanguage = state.language,
                    t = t,
                    onSelectTheme = vm::setTheme,
                    onSelectLanguage = vm::setLanguage,
                    onClose = vm::closeAppearance
                )
            }

            if (state.isSupportAboutOpen) {
                SupportAboutScreen(
                    t = t,
                    onClose = vm::closeSupportAbout
                )
            }

            if (state.isPremiumOpen && state.userProfile != null && state.session != null) {
                PremiumUpgradeScreen(
                    userProfile = state.userProfile!!,
                    userId = state.session!!.user.id,
                    supabase = vm.supabase,
                    storage = vm.storage,
                    t = t,
                    onClose = vm::closePremium
                )
            }

            state.telegramCallbackMessage?.let { msg ->
                SleekModalDialog(
                    onDismissRequest = vm::clearTelegramCallbackMessage,
                    icon = if (state.telegramCallbackIsError) LinkUpIcons.AlertTriangle else LinkUpIcons.CheckCircle,
                    iconTint = if (state.telegramCallbackIsError) colors.liveRed else colors.accentTeal,
                    eyebrow = "TELEGRAM",
                    title = if (state.telegramCallbackIsError) {
                        t("tg_verify_failed", "Verification Issue")
                    } else {
                        t("tg_verify_success_title", "Verified!")
                    },
                    body = {
                        Text(
                            text = msg,
                            color = colors.textSecondary,
                            fontSize = 13.5.sp,
                            lineHeight = 20.sp,
                            textAlign = TextAlign.Center
                        )
                    },
                    actions = {
                        SleekPrimaryButton(
                            text = t("common_ok", "Okay"),
                            onClick = vm::clearTelegramCallbackMessage,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                )
            }
            // Wave 1 Profile & Settings Overlays
            if (state.isProfileEditorOpen && state.userProfile != null && state.session != null) {
                ProfileEditorScreen(
                    userProfile = state.userProfile!!,
                    sessionEmail = state.session!!.user.email.orEmpty(),
                    universities = state.universities,
                    highlightTarget = state.profileEditorHighlight,
                    supabase = vm.supabase,
                    t = t,
                    onProfileUpdated = vm::applyUpdatedProfile,
                    onClose = vm::closeProfileEditor
                )
            }

            if (state.isPrivacyOpen && state.userProfile != null && state.session != null) {
                PrivacySecurityScreen(
                    userProfile = state.userProfile!!,
                    sessionEmail = state.session!!.user.email.orEmpty(),
                    initialTarget = state.privacyHighlightTarget,
                    supabase = vm.supabase,
                    t = t,
                    onProfileUpdated = { updated -> vm.applyUpdatedProfile(updated) },
                    onClose = vm::closePrivacy
                )
            }

            if (state.isAppearanceOpen) {
                AppearanceScreen(
                    currentTheme = state.theme,
                    currentLanguage = state.language,
                    t = t,
                    onSelectTheme = vm::setTheme,
                    onSelectLanguage = vm::setLanguage,
                    onClose = vm::closeAppearance
                )
            }

            if (state.isSupportAboutOpen) {
                SupportAboutScreen(
                    t = t,
                    onClose = vm::closeSupportAbout
                )
            }

            if (state.isPremiumOpen && state.userProfile != null && state.session != null) {
                PremiumUpgradeScreen(
                    userProfile = state.userProfile!!,
                    userId = state.session!!.user.id,
                    supabase = vm.supabase,
                    storage = vm.storage,
                    t = t,
                    onClose = vm::closePremium
                )
            }

            state.telegramCallbackMessage?.let { msg ->
                SleekModalDialog(
                    onDismissRequest = vm::clearTelegramCallbackMessage,
                    icon = if (state.telegramCallbackIsError) LinkUpIcons.AlertTriangle else LinkUpIcons.CheckCircle,
                    iconTint = if (state.telegramCallbackIsError) colors.liveRed else colors.accentTeal,
                    eyebrow = "TELEGRAM",
                    title = if (state.telegramCallbackIsError) {
                        t("tg_verify_failed", "Verification Issue")
                    } else {
                        t("tg_verify_success_title", "Verified!")
                    },
                    body = {
                        Text(
                            text = msg,
                            color = colors.textSecondary,
                            fontSize = 13.5.sp,
                            lineHeight = 20.sp,
                            textAlign = TextAlign.Center
                        )
                    },
                    actions = {
                        SleekPrimaryButton(
                            text = t("common_ok", "Okay"),
                            onClick = vm::clearTelegramCallbackMessage,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                )
            }

            // Fullscreen Native Book Reader Overlay (highest Z-order so Read-in-Book from chats opens cleanly on top)
            state.activeBook?.let { openedBook ->
                BookReaderScreen(
                    book = openedBook,
                    initialPage = state.activeBookInitialPage,
                    isPro = state.userProfile?.isPro == true,
                    supabase = vm.supabase,
                    t = t,
                    onProgressDwell = vm::syncBookDwell,
                    onPageUpdated = vm::updateLastReadPage,
                    onShareToConnect = vm::shareBookQuoteToConnect,
                    onClose = vm::closeBook
                )
            }

            // Global Floating Offline / Connection Restored Pill
            AnimatedVisibility(
                visible = state.showOfflineBanner,
                enter = slideInVertically { -it },
                exit = slideOutVertically { -it },
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .padding(top = 12.dp, start = 20.dp, end = 20.dp)
            ) {
                val pillAccent = if (state.isOffline) colors.liveRed else colors.accentTeal
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(99.dp))
                        .hazeChild(
                            state = hazeState,
                            style = HazeDefaults.style(
                                backgroundColor = colors.surfaceElevated.copy(alpha = 0.85f),
                                blurRadius = 18.dp
                            )
                        )
                        .border(
                            1.dp,
                            Brush.verticalGradient(listOf(pillAccent.copy(alpha = 0.55f), pillAccent.copy(alpha = 0.2f))),
                            RoundedCornerShape(99.dp)
                        )
                        .padding(horizontal = 14.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = if (state.isOffline) LinkUpIcons.WifiOff else LinkUpIcons.Wifi,
                        contentDescription = null,
                        tint = pillAccent,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(9.dp))
                    Text(
                        text = if (state.isOffline) {
                            t("common_offline", "Offline. Waiting for network...")
                        } else {
                            t("common_connection_restored", "Connection restored.")
                        },
                        color = if (state.isOffline) colors.textPrimary else colors.accentTeal,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(Modifier.width(10.dp))
                    Box(
                        modifier = Modifier
                            .size(20.dp)
                            .bounceClick(onClick = vm::dismissOfflineBanner),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = LinkUpIcons.X,
                            contentDescription = "Dismiss",
                            tint = colors.textSecondary,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
            }

            // Primary Phone Transfer Prompt (Sleek Modal)
            state.primaryTransferPrompt?.let { currentPrimary ->
                SleekModalDialog(
                    onDismissRequest = {},
                    dismissOnBackAndOutside = false,
                    icon = LinkUpIcons.Smartphone,
                    iconTint = colors.warning,
                    eyebrow = "DEVICE GUARD",
                    title = t("device_transfer_title", "Transfer Primary Phone?"),
                    body = {
                        Text(
                            text = t(
                                "device_transfer_desc",
                                "Your primary phone is currently {device}. Setting this phone as your active device will disconnect your old phone."
                            ).replace("{device}", currentPrimary),
                            color = colors.textSecondary,
                            fontSize = 13.5.sp,
                            lineHeight = 20.sp,
                            textAlign = TextAlign.Center
                        )
                    },
                    actions = {
                        SleekPrimaryButton(
                            text = t("device_switch_phone", "Switch Phone"),
                            onClick = { vm.launchDeviceSync(forceTransfer = true) },
                            modifier = Modifier.fillMaxWidth()
                        )
                        SleekSecondaryButton(
                            text = t("common_cancel", "Cancel"),
                            onClick = vm::signOut,
                            contentColor = colors.textSecondary,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                )
            }

            // Single-Stream Lease Conflict Barrier (Sleek Modal)
            state.leaseConflictHolder?.let { holder ->
                SleekModalDialog(
                    onDismissRequest = {},
                    dismissOnBackAndOutside = false,
                    icon = LinkUpIcons.Pause,
                    iconTint = colors.warning,
                    eyebrow = "SESSION LOCKED",
                    title = t("device_active_another_title", "Active on Another Device"),
                    body = {
                        Text(
                            text = t(
                                "device_active_another_desc",
                                "Your account is currently active on {device}. Sessions are single-stream."
                            ).replace("{device}", holder),
                            color = colors.textSecondary,
                            fontSize = 13.5.sp,
                            lineHeight = 20.sp,
                            textAlign = TextAlign.Center
                        )
                    },
                    actions = {
                        SleekPrimaryButton(
                            text = t("device_resume_here", "Resume on this Device"),
                            onClick = vm::resumeLeaseHere,
                            modifier = Modifier.fillMaxWidth()
                        )
                        SleekSecondaryButton(
                            text = t("device_sign_out", "Sign Out"),
                            onClick = vm::signOut,
                            contentColor = colors.textSecondary,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                )
            }
        }
    }
}
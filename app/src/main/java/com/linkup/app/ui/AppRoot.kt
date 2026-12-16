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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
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
            when {
                state.isCheckingAuth || (state.session != null && !state.isProfileLoaded) -> {
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        CircularProgressIndicator(color = colors.accentTeal, strokeWidth = 3.dp)
                        Spacer(Modifier.height(16.dp))
                        Text(
                            text = t("app_init", "INITIALIZING LINKUP"),
                            color = colors.accentTeal,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 13.sp,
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
                    Scaffold(
                        containerColor = colors.bg,
                        bottomBar = {
                            MagicBottomNav(
                                activeTab = state.activeTab,
                                onSelectTab = vm::setTab,
                                t = t,
                                hasActiveLive = state.liveStudySessions.isNotEmpty(),
                                connectUnreadCount = state.connectUnreadCount
                            )
                        }
                    ) { innerPadding ->
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(bottom = innerPadding.calculateBottomPadding())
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
                                AppTab.PROFILE -> ProfileShellScreen(
                                    state = state,
                                    t = t,
                                    onToggleTheme = vm::toggleTheme,
                                    onToggleLanguage = vm::toggleLanguage,
                                    onSignOut = vm::signOut
                                )
                            }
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

            // Global Floating Offline / Connection Restored Banner
            AnimatedVisibility(
                visible = state.showOfflineBanner,
                enter = slideInVertically { -it },
                exit = slideOutVertically { -it },
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .padding(top = 12.dp, start = 20.dp, end = 20.dp)
            ) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(
                            if (state.isOffline) colors.surface.copy(alpha = 0.96f)
                            else Color(0xFF132D28)
                        )
                        .border(
                            1.dp,
                            if (state.isOffline) colors.border else colors.accentTeal.copy(alpha = 0.5f),
                            RoundedCornerShape(12.dp)
                        )
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = if (state.isOffline) Icons.Rounded.WifiOff else Icons.Rounded.Wifi,
                        contentDescription = null,
                        tint = if (state.isOffline) colors.liveRed else colors.accentTeal,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = if (state.isOffline) {
                            t("common_offline", "Offline. Waiting for network...")
                        } else {
                            t("common_connection_restored", "Connection restored.")
                        },
                        color = if (state.isOffline) colors.textPrimary else colors.accentTeal,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium
                    )
                    Spacer(Modifier.width(8.dp))
                    IconButton(onClick = vm::dismissOfflineBanner, modifier = Modifier.size(22.dp)) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Dismiss",
                            tint = colors.textSecondary,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                }
            }

            // Primary Phone Transfer Prompt (Device Guard)
            state.primaryTransferPrompt?.let { currentPrimary ->
                AlertDialog(
                    onDismissRequest = {},
                    containerColor = colors.surface,
                    icon = {
                        Icon(
                            imageVector = Icons.Rounded.PhoneAndroid,
                            contentDescription = null,
                            tint = colors.warning,
                            modifier = Modifier.size(34.dp)
                        )
                    },
                    title = {
                        Text(
                            text = t("device_transfer_title", "Transfer Primary Phone?"),
                            color = colors.textPrimary,
                            fontWeight = FontWeight.Bold
                        )
                    },
                    text = {
                        Text(
                            text = t(
                                "device_transfer_desc",
                                "Your primary phone is currently {device}. Setting this phone as your active device will disconnect your old phone."
                            ).replace("{device}", currentPrimary),
                            color = colors.textSecondary,
                            textAlign = TextAlign.Center
                        )
                    },
                    confirmButton = {
                        Button(
                            onClick = { vm.launchDeviceSync(forceTransfer = true) },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = colors.accentTeal,
                                contentColor = Color(0xFF0C0C0C)
                            )
                        ) {
                            Text(t("device_switch_phone", "Switch Phone"), fontWeight = FontWeight.Bold)
                        }
                    },
                    dismissButton = {
                        OutlinedButton(onClick = vm::signOut) {
                            Text(t("common_cancel", "Cancel"), color = colors.textSecondary)
                        }
                    }
                )
            }

            // Single-Stream Lease Conflict Blocking Barrier
            state.leaseConflictHolder?.let { holder ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color(0xF50A0A0E))
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(24.dp))
                            .background(colors.surface)
                            .border(1.dp, colors.warning.copy(alpha = 0.45f), RoundedCornerShape(24.dp))
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Pause,
                            contentDescription = null,
                            tint = colors.warning,
                            modifier = Modifier.size(38.dp)
                        )
                        Spacer(Modifier.height(14.dp))
                        Text(
                            text = t("device_active_another_title", "Active on Another Device"),
                            color = colors.textPrimary,
                            fontSize = 19.sp,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = t(
                                "device_active_another_desc",
                                "Your account is currently active on {device}. Sessions are single-stream."
                            ).replace("{device}", holder),
                            color = colors.textSecondary,
                            fontSize = 13.sp,
                            textAlign = TextAlign.Center
                        )
                        Spacer(Modifier.height(20.dp))
                        Button(
                            onClick = vm::resumeLeaseHere,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = colors.accentTeal,
                                contentColor = Color(0xFF0C0C0C)
                            ),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth().height(48.dp)
                        ) {
                            Text(t("device_resume_here", "Resume on this Device"), fontWeight = FontWeight.Bold)
                        }
                        Spacer(Modifier.height(10.dp))
                        OutlinedButton(
                            onClick = vm::signOut,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth().height(46.dp)
                        ) {
                            Text(t("device_sign_out", "Sign Out"), color = colors.textSecondary)
                        }
                    }
                }
            }
        }
    }
}
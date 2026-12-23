package com.linkup.app.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import android.net.Uri
import android.net.Uri
import android.net.Uri
import androidx.lifecycle.viewModelScope
import com.linkup.app.data.AppTab
import com.linkup.app.data.AuthSession
import com.linkup.app.data.ActiveChatTarget
import com.linkup.app.data.BookItem
import com.linkup.app.data.ConversationSummary
import com.linkup.app.data.DeviceSessionManager
import com.linkup.app.data.DiscoveryPeerItem
import com.linkup.app.data.GlobalSearchItem
import com.linkup.app.data.ExtractedDeadline
import com.linkup.app.data.ForwardPayload
import com.linkup.app.data.LastReadBook
import com.linkup.app.data.LiveStudySession
import com.linkup.app.data.SessionStorage
import com.linkup.app.data.ProfileCompletionStatus
import com.linkup.app.data.ProfileCompletionStatus
import com.linkup.app.data.ProfileCompletionStatus
import com.linkup.app.data.SuggestedSquadItem
import com.linkup.app.data.SupabaseClient
import com.linkup.app.data.SupabaseRealtimeClient
import com.linkup.app.data.TelemetryEngine
import com.linkup.app.data.UniversityItem
import com.linkup.app.data.UserProfile
import org.json.JSONArray
import com.linkup.app.i18n.TranslationStore
import com.linkup.app.util.DateUtils
import com.linkup.app.util.NetworkMonitor
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.json.JSONObject

data class LinkUpUiState(
    val isCheckingAuth: Boolean = true,
    val isProfileLoaded: Boolean = false,
    val session: AuthSession? = null,
    val userProfile: UserProfile? = null,
    val activeTab: AppTab = AppTab.HOME,
    val theme: String = "dark",
    val language: String = "en",
    val isOffline: Boolean = false,
    val showOfflineBanner: Boolean = false,
    val unreadCount: Int = 0,
    val connectUnreadCount: Int = 0,
    val deadlines: List<ExtractedDeadline> = emptyList(),
    val liveStudySessions: List<LiveStudySession> = emptyList(),
    val liveSessionsLoading: Boolean = true,
    val primaryTransferPrompt: String? = null,
    val leaseConflictHolder: String? = null,
    val isAuthLoading: Boolean = false,
    val authError: String? = null,
    val mironInitialPrompt: String? = null,
    val books: List<BookItem> = emptyList(),
    val universities: List<UniversityItem> = emptyList(),
    val mistakeCount: Int = 0,
    val lastReadBook: LastReadBook? = null,
    val isBooksLoading: Boolean = true,
    val activeBook: BookItem? = null,
    val activeBookInitialPage: Int = 1,
    val isExamPavilionOpen: Boolean = false,
    val isFlashcardsOpen: Boolean = false,
    val isMathVisualizerOpen: Boolean = false,
    val conversations: List<ConversationSummary> = emptyList(),
    val suggestedSquads: List<SuggestedSquadItem> = emptyList(),
    val campusClasses: List<SuggestedSquadItem> = emptyList(),
    val onlineUsers: Set<String> = emptySet(),
    val presenceSynced: Boolean = false,
    val joiningSquadId: String? = null,
    val isNotesOpen: Boolean = false,
    val isDiscoveryOpen: Boolean = false,
    val isGlobalSearchOpen: Boolean = false,
    val forwardTarget: ForwardPayload? = null,
    val connectDraftTick: Int = 0,
    val activeChat: ActiveChatTarget? = null,
    val viewingUserId: String? = null,
    val groupCreatorMode: String? = null,
    val profileCompletion: ProfileCompletionStatus = ProfileCompletionStatus(),
    val observatoryRating: Int? = null,
    val isProfileEditorOpen: Boolean = false,
    val profileEditorHighlight: String? = null,
    val isPrivacyOpen: Boolean = false,
    val privacyHighlightTarget: String? = null,
    val isAppearanceOpen: Boolean = false,
    val isSupportAboutOpen: Boolean = false,
    val isPremiumOpen: Boolean = false,
    val telegramCallbackMessage: String? = null,
    val telegramCallbackIsError: Boolean = false
)

class LinkUpViewModel(application: Application) : AndroidViewModel(application) {
    val storage = SessionStorage(application)
    val supabase = SupabaseClient(storage)
    private val deviceGuard = DeviceSessionManager(supabase, storage)
    private val translations = TranslationStore(application)
    private val networkMonitor = NetworkMonitor(application)
    private val telemetry = TelemetryEngine(supabase, viewModelScope)
    val realtime = SupabaseRealtimeClient(storage, viewModelScope)

    private val _uiState = MutableStateFlow(
        LinkUpUiState(
            theme = storage.getTheme(),
            language = storage.getLanguage(),
            isOffline = !networkMonitor.isOnline.value,
            showOfflineBanner = !networkMonitor.isOnline.value
        )
    )
    val uiState: StateFlow<LinkUpUiState> = _uiState.asStateFlow()

    private var isDeviceSeated = false
    private var isAppForeground = true
    private var heartbeatJob: Job? = null
    private var bannerHideJob: Job? = null
    private var pendingTelegramUri: Uri? = null
    private var pendingTelegramUri: Uri? = null
    private var pendingTelegramUri: Uri? = null

    init {
        observeConnectivity()
        observeRealtime()
        bootstrapSession()
    }

    private fun observeRealtime() {
        viewModelScope.launch {
            realtime.onlineUsers.collect { set ->
                _uiState.update { it.copy(onlineUsers = set) }
            }
        }
        viewModelScope.launch {
            realtime.presenceSynced.collect { synced ->
                _uiState.update { it.copy(presenceSynced = synced) }
            }
        }
        realtime.onMessageInsert = { msg ->
            val cid = msg.optString("conversation_id", "")
            val senderId = msg.optString("sender_id", "")
            val myId = _uiState.value.session?.user?.id
            if (cid.isNotBlank() && _uiState.value.conversations.any { it.conversationId == cid }) {
                val preview = msg.optString("text", "").ifBlank {
                    val atts = msg.optJSONArray("attachments")
                    if (atts != null && atts.length() > 0) {
                        val first = atts.optJSONObject(0)
                        val tp = first?.optString("type", "").orEmpty()
                        when {
                            tp == "poll" -> "📊 Poll"
                            tp.startsWith("image/") -> "📷 Photo"
                            tp.startsWith("video/") -> "🎥 Video"
                            tp.startsWith("audio/") -> "🎵 Audio"
                            else -> "📎 ${first?.optString("name", "File") ?: "File"}"
                        }
                    } else ""
                }
                val created = msg.optString("created_at", "")
                _uiState.update { st ->
                    val updated = st.conversations.map { c ->
                        if (c.conversationId != cid) c
                        else c.copy(
                            lastMessageAt = created.ifBlank { c.lastMessageAt },
                            lastMessageText = preview,
                            unreadCount = if (senderId != myId) c.unreadCount + 1 else c.unreadCount
                        )
                    }.sortedByDescending { it.lastMessageAt ?: it.createdAt.orEmpty() }
                    st.copy(
                        conversations = updated,
                        connectUnreadCount = updated.sumOf { it.unreadCount }
                    )
                }
            }
        }
        realtime.onConversationUpdate = { conv ->
            val id = conv.optString("id", "")
            if (id.isNotBlank()) {
                _uiState.update { st ->
                    st.copy(
                        conversations = st.conversations.map { c ->
                            if (c.conversationId != id) c
                            else c.copy(
                                title = conv.optString("title", "").ifBlank { c.title },
                                avatarUrl = conv.optString("avatar_url", "").ifBlank { c.avatarUrl }
                            )
                        }
                    )
                }
            }
        }
        realtime.onMemberChange = { _, _ ->
            refreshConversations()
        }
    }

    fun t(key: String, fallback: String = key): String {
        val state = _uiState.value
        return translations.t(state.language, key, state.userProfile?.sex, fallback)
    }

    private fun observeConnectivity() {
        viewModelScope.launch {
            var wasOffline = _uiState.value.isOffline
            networkMonitor.isOnline.collect { online ->
                if (!online) {
                    bannerHideJob?.cancel()
                    wasOffline = true
                    _uiState.update { it.copy(isOffline = true, showOfflineBanner = true) }
                } else {
                    _uiState.update { it.copy(isOffline = false) }
                    if (wasOffline) {
                        wasOffline = false
                        _uiState.update { it.copy(showOfflineBanner = true) }
                        bannerHideJob?.cancel()
                        bannerHideJob = viewModelScope.launch {
                            delay(3000)
                            _uiState.update { it.copy(showOfflineBanner = false) }
                        }
                    }
                }
            }
        }
    }

    fun dismissOfflineBanner() {
        bannerHideJob?.cancel()
        _uiState.update { it.copy(showOfflineBanner = false) }
    }

    private fun bootstrapSession() {
        viewModelScope.launch {
            val existing = supabase.getValidSession()
            if (existing == null) {
                _uiState.update { it.copy(isCheckingAuth = false, session = null) }
                return@launch
            }
            _uiState.update { it.copy(session = existing) }
            onAuthenticated(existing)
        }
    }

    fun signIn(email: String, password: String) {
        if (email.isBlank() || password.isBlank()) {
            _uiState.update { it.copy(authError = "Please enter both email and password.") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isAuthLoading = true, authError = null) }
            val result = supabase.signInWithPassword(email, password)
            result.onSuccess { session ->
                _uiState.update { it.copy(isAuthLoading = false, session = session) }
                onAuthenticated(session)
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isAuthLoading = false,
                        authError = err.message ?: "Unable to sign in."
                    )
                }
            }
        }
    }

    private suspend fun onAuthenticated(session: AuthSession) {
        val userId = session.user.id
        val profileRes = supabase.fetchProfile(userId)
        val profile = profileRes.getOrNull()

        if (profile == null) {
            if (profileRes.exceptionOrNull() is SupabaseClient.UnauthorizedException) {
                signOut()
                return
            }
            _uiState.update { it.copy(isCheckingAuth = false, isProfileLoaded = false) }
            return
        }

        val resolvedTheme = profile.theme?.takeIf { it == "dark" || it == "light" } ?: storage.getTheme()
        storage.setTheme(resolvedTheme)

        _uiState.update {
            it.copy(
                isCheckingAuth = false,
                isProfileLoaded = true,
                userProfile = profile,
                theme = resolvedTheme
            )
        }

        // Background sync tasks matching App.jsx bootstrap
        telemetry.start()
        realtime.connect(userId)
        launchStreakCheck(userId)
        launchDeviceSync(forceTransfer = false)
        refreshHomeData(userId)
        refreshConversations(userId)
        loadStudyCatalog()
        startHeartbeatLoop()
        refreshProfileTabData(userId = userId)
        pendingTelegramUri?.let { uri ->
            pendingTelegramUri = null
            processTelegramCallback(uri)
        }
        refreshProfileTabData(userId = userId)
        pendingTelegramUri?.let { uri ->
            pendingTelegramUri = null
            processTelegramCallback(uri)
        }
        refreshProfileTabData(userId = userId)
        pendingTelegramUri?.let { uri ->
            pendingTelegramUri = null
            processTelegramCallback(uri)
        }
    }

    private fun buildShelfItems(rawBooks: List<BookItem>): List<BookItem> {
        val examBook = BookItem(
            id = "exam-trigger-001",
            title = t("exams", "Exams"),
            isExamTrigger = true,
            coverUrl = "https://linkup-gateway.getyeteklu2.workers.dev/storage/v1/object/public/book-assets/covers/Exams.jpg"
        )
        val flashcardBook = BookItem(
            id = "flashcard-trigger-001",
            title = t("flashcards", "Flashcards"),
            isFlashcardTrigger = true,
            coverUrl = "https://linkup-gateway.getyeteklu2.workers.dev/storage/v1/object/public/book-assets/covers/Flashcards.jpg"
        )
        return listOf(examBook, flashcardBook) + rawBooks
    }

    fun loadStudyCatalog() {
        val lastRead = storage.loadLastReadBook()
        val (cachedBooks, booksFresh) = storage.loadBooksCatalog()
        val (cachedUnis, unisFresh) = storage.loadUniversitiesCatalog()

        _uiState.update {
            it.copy(
                lastReadBook = lastRead,
                books = if (cachedBooks.isNotEmpty()) buildShelfItems(cachedBooks) else it.books,
                universities = if (cachedUnis.isNotEmpty()) cachedUnis else it.universities,
                isBooksLoading = cachedBooks.isEmpty()
            )
        }

        if (!booksFresh) {
            viewModelScope.launch {
                supabase.fetchBooksCatalog().onSuccess { raw ->
                    storage.saveBooksCatalog(raw)
                    _uiState.update { it.copy(books = buildShelfItems(raw), isBooksLoading = false) }
                }.onFailure {
                    _uiState.update { it.copy(isBooksLoading = false) }
                }
            }
        }

        if (!unisFresh) {
            viewModelScope.launch {
                supabase.fetchUniversitiesCatalog().onSuccess { unis ->
                    storage.saveUniversitiesCatalog(unis)
                    _uiState.update { it.copy(universities = unis) }
                }
            }
        }

        viewModelScope.launch {
            val mistakes = supabase.fetchMistakeVaultCount()
            _uiState.update { it.copy(mistakeCount = mistakes) }
        }
    }

    private fun launchStreakCheck(userId: String) {
        val today = DateUtils.todayAddisIso()
        if (storage.getLastStreakDate(userId) == today) return
        viewModelScope.launch {
            supabase.rpcRaw("update_user_streak").onSuccess {
                storage.setLastStreakDate(userId, today)
                supabase.fetchProfile(userId).getOrNull()?.let { fresh ->
                    _uiState.update { it.copy(userProfile = fresh) }
                }
            }
        }
    }

    fun refreshHomeData(userId: String? = _uiState.value.session?.user?.id) {
        if (userId.isNullOrBlank()) return
        viewModelScope.launch {
            val unread = supabase.fetchUnreadNotificationsCount(userId)
            val connectUnread = supabase.fetchConnectUnreadCount(userId)
            val deadlines = supabase.fetchUpcomingDeadlines()
            val live = supabase.fetchLiveStudySessions(userId)
            _uiState.update {
                it.copy(
                    unreadCount = unread,
                    connectUnreadCount = connectUnread,
                    deadlines = deadlines,
                    liveStudySessions = live,
                    liveSessionsLoading = false
                )
            }
        }
    }

    fun launchDeviceSync(forceTransfer: Boolean) {
        viewModelScope.launch {
            deviceGuard.syncDeviceSession(forceTransfer).onSuccess { res ->
                when (res.status) {
                    "requires_primary_confirmation" -> {
                        isDeviceSeated = false
                        _uiState.update { it.copy(primaryTransferPrompt = res.currentPrimaryName) }
                    }
                    "registered", "active", "replaced_secondary", "transferred_primary" -> {
                        isDeviceSeated = true
                        _uiState.update { it.copy(primaryTransferPrompt = null) }
                    }
                }
            }
        }
    }

    fun resumeLeaseHere() {
        viewModelScope.launch {
            deviceGuard.claimLease().onSuccess {
                _uiState.update { it.copy(leaseConflictHolder = null) }
            }
        }
    }

    private fun startHeartbeatLoop() {
        heartbeatJob?.cancel()
        heartbeatJob = viewModelScope.launch {
            while (true) {
                delay(35_000L)
                runHeartbeatOnce()
            }
        }
    }

    private suspend fun runHeartbeatOnce() {
        if (!isDeviceSeated || !isAppForeground) return
        deviceGuard.heartbeatLease().onSuccess { res ->
            when (res.status) {
                "evicted" -> {
                    isDeviceSeated = false
                    signOut()
                }
                "lease_conflict" -> {
                    _uiState.update { it.copy(leaseConflictHolder = res.holderName ?: "another device") }
                }
                "ok" -> {
                    _uiState.update { it.copy(leaseConflictHolder = null) }
                }
            }
        }
    }

    fun onForegroundChanged(foreground: Boolean) {
        isAppForeground = foreground
        telemetry.onForegroundChanged(foreground)
        if (foreground && _uiState.value.session != null) {
            viewModelScope.launch { runHeartbeatOnce() }
        }
    }

    fun setTab(tab: AppTab) {
        telemetry.switchFeature(tab.id)
        telemetry.logInteraction()
        _uiState.update { it.copy(activeTab = tab) }
    }

    fun openBook(book: BookItem, page: Int = 1) {
        telemetry.switchFeature("books")
        telemetry.logInteraction()
        _uiState.update {
            it.copy(
                activeBook = book,
                activeBookInitialPage = page.coerceAtLeast(1)
            )
        }
    }

    fun closeBook() {
        telemetry.flush()
        telemetry.clearBookContext()
        telemetry.switchFeature(if (_uiState.value.isExamPavilionOpen) "exam" else _uiState.value.activeTab.id)
        _uiState.update { it.copy(activeBook = null) }
    }

    fun openExamPavilion() {
        telemetry.switchFeature("exam")
        telemetry.logInteraction()
        _uiState.update { it.copy(isExamPavilionOpen = true) }
    }

    fun closeExamPavilion() {
        telemetry.switchFeature(_uiState.value.activeTab.id)
        _uiState.update { it.copy(isExamPavilionOpen = false) }
    }

    fun openFlashcards() {
        telemetry.switchFeature("flashcards")
        telemetry.logInteraction()
        _uiState.update { it.copy(isFlashcardsOpen = true) }
    }

    fun closeFlashcards() {
        telemetry.switchFeature(_uiState.value.activeTab.id)
        _uiState.update { it.copy(isFlashcardsOpen = false) }
        viewModelScope.launch {
            val mistakes = supabase.fetchMistakeVaultCount()
            _uiState.update { it.copy(mistakeCount = mistakes) }
        }
    }

    fun openMathVisualizer() {
        telemetry.logInteraction()
        _uiState.update { it.copy(isMathVisualizerOpen = true) }
    }

    fun closeMathVisualizer() {
        _uiState.update { it.copy(isMathVisualizerOpen = false) }
    }

    fun refreshConversations(userId: String? = _uiState.value.session?.user?.id) {
        if (userId.isNullOrBlank()) return
        viewModelScope.launch {
            supabase.fetchConversationsList(userId).onSuccess { list ->
                _uiState.update {
                    it.copy(
                        conversations = list,
                        connectUnreadCount = list.sumOf { c -> c.unreadCount }
                    )
                }
            }
        }
    }

    fun loadSuggestedSquads() {
        val uid = _uiState.value.session?.user?.id ?: return
        viewModelScope.launch {
            supabase.fetchSuggestedSquads(uid).onSuccess { list ->
                _uiState.update { it.copy(suggestedSquads = list) }
            }
        }
    }

    fun loadCampusClasses() {
        val uid = _uiState.value.session?.user?.id ?: return
        viewModelScope.launch {
            supabase.fetchCampusClasses(uid).onSuccess { list ->
                _uiState.update { it.copy(campusClasses = list) }
            }
        }
    }

    fun joinSquad(conversationId: String, onResult: (String) -> Unit) {
        val uid = _uiState.value.session?.user?.id ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(joiningSquadId = conversationId) }
            supabase.joinStudyGroup(conversationId, uid)
                .onSuccess {
                    refreshConversations(uid)
                    loadSuggestedSquads()
                    loadCampusClasses()
                    onResult("Joined group!")
                }
                .onFailure { err ->
                    onResult(err.message ?: "Unable to join group.")
                }
            _uiState.update { it.copy(joiningSquadId = null) }
        }
    }

    fun openNotes() {
        _uiState.update { it.copy(isNotesOpen = true) }
    }

    fun handleNotesEntryTap(onSaved: () -> Unit) {
        val fwd = _uiState.value.forwardTarget
        if (fwd == null) {
            _uiState.update { it.copy(isNotesOpen = true) }
            return
        }
        val uid = _uiState.value.session?.user?.id ?: return
        viewModelScope.launch {
            supabase.getOrCreateNotes(uid).onSuccess { notesCid ->
                val attsJson = JSONArray()
                val msgText: String
                var metaJson: JSONObject? = null
                if (fwd.isQuote && fwd.quoteAttachment != null) {
                    val q = fwd.quoteAttachment
                    attsJson.put(
                        JSONObject()
                            .put("type", "book_quote")
                            .put("book_id", q.bookId ?: "")
                            .put("book_title", q.bookTitle ?: "")
                            .put("course_code", q.courseCode ?: "")
                            .put("page_number", q.pageNumber)
                            .put("text", q.text ?: "")
                    )
                    msgText = "📖 Quote: ${q.bookTitle ?: q.courseCode ?: "Textbook"} (p. ${q.pageNumber})"
                } else {
                    msgText = fwd.text.orEmpty()
                    fwd.attachments.forEach { a ->
                        attsJson.put(
                            JSONObject()
                                .put("name", a.name ?: JSONObject.NULL)
                                .put("url", a.url ?: JSONObject.NULL)
                                .put("path", a.path ?: JSONObject.NULL)
                                .put("type", a.type ?: JSONObject.NULL)
                                .put("size", a.size)
                        )
                    }
                    fwd.forwardMeta?.let { fm ->
                        metaJson = JSONObject()
                            .put("original_sender_id", fm.originalSenderId ?: JSONObject.NULL)
                            .put("original_sender_name", fm.originalSenderName ?: JSONObject.NULL)
                            .put("original_sender_avatar", fm.originalSenderAvatar ?: JSONObject.NULL)
                            .put("original_conversation_id", fm.originalConversationId ?: JSONObject.NULL)
                            .put("original_conversation_title", fm.originalConversationTitle ?: JSONObject.NULL)
                    }
                }
                supabase.insertMessage(notesCid, uid, msgText, attsJson, metaJson).onSuccess {
                    _uiState.update { it.copy(forwardTarget = null, isNotesOpen = true) }
                    refreshConversations(uid)
                    onSaved()
                }
            }
        }
    }

    fun closeNotes() {
        _uiState.update { it.copy(isNotesOpen = false) }
        refreshConversations()
    }

    fun openDiscovery() { _uiState.update { it.copy(isDiscoveryOpen = true) } }
    fun closeDiscovery() { _uiState.update { it.copy(isDiscoveryOpen = false) } }
    fun openGlobalSearch() { _uiState.update { it.copy(isGlobalSearchOpen = true) } }
    fun closeGlobalSearch() { _uiState.update { it.copy(isGlobalSearchOpen = false) } }

    fun startForward(payload: ForwardPayload) {
        _uiState.update { it.copy(forwardTarget = payload, isNotesOpen = false, activeTab = AppTab.CONNECT) }
    }

    fun executeForwardToChat(targetChat: ConversationSummary, onDone: (String) -> Unit) {
        val fwd = _uiState.value.forwardTarget ?: return
        val uid = _uiState.value.session?.user?.id ?: return
        viewModelScope.launch {
            val attsJson = JSONArray()
            val msgText: String
            var metaJson: JSONObject? = null
            if (fwd.isQuote && fwd.quoteAttachment != null) {
                val q = fwd.quoteAttachment
                attsJson.put(
                    JSONObject()
                        .put("type", "book_quote")
                        .put("book_id", q.bookId ?: "")
                        .put("book_title", q.bookTitle ?: "")
                        .put("course_code", q.courseCode ?: "")
                        .put("page_number", q.pageNumber)
                        .put("text", q.text ?: "")
                )
                msgText = "📖 Quote: ${q.bookTitle ?: q.courseCode ?: "Textbook"} (p. ${q.pageNumber})"
            } else {
                msgText = fwd.text.orEmpty()
                fwd.attachments.forEach { a ->
                    attsJson.put(
                        JSONObject()
                            .put("name", a.name ?: JSONObject.NULL)
                            .put("url", a.url ?: JSONObject.NULL)
                            .put("path", a.path ?: JSONObject.NULL)
                            .put("type", a.type ?: JSONObject.NULL)
                            .put("size", a.size)
                    )
                }
                val fm = fwd.forwardMeta
                metaJson = JSONObject()
                    .put("original_sender_id", fm?.originalSenderId ?: uid)
                    .put("original_sender_name", fm?.originalSenderName ?: _uiState.value.userProfile?.fullName ?: "Scholar")
                    .put("original_conversation_title", fm?.originalConversationTitle ?: fwd.sourceTitle)
            }
            supabase.insertMessage(targetChat.conversationId, uid, msgText, attsJson, metaJson)
                .onSuccess {
                    _uiState.update { it.copy(forwardTarget = null) }
                    refreshConversations(uid)
                    onDone(t("sq_msg_forwarded", "Message forwarded"))
                }
                .onFailure { err ->
                    onDone(err.message ?: "Forward failed")
                }
        }
    }

    fun cancelForward() { _uiState.update { it.copy(forwardTarget = null) } }
    fun bumpDraftTick() { _uiState.update { it.copy(connectDraftTick = it.connectDraftTick + 1) } }

    fun openChat(conv: ConversationSummary) {
        val target = ActiveChatTarget(
            key = conv.conversationId,
            conversationId = conv.conversationId,
            type = conv.type,
            title = if (conv.type == "dm") (conv.otherUserName ?: "Classmate") else (conv.title ?: "Squad"),
            avatarUrl = if (conv.type == "dm") conv.otherUserAvatar else conv.avatarUrl,
            otherUserId = conv.otherUserId,
            metadata = conv.metadata,
            isPreview = false
        )
        _uiState.update { state ->
            val updated = state.conversations.map { c ->
                if (c.conversationId == conv.conversationId) c.copy(unreadCount = 0) else c
            }
            state.copy(
                activeChat = target,
                isNotesOpen = false,
                conversations = updated,
                connectUnreadCount = updated.sumOf { it.unreadCount }
            )
        }
    }

    fun openDmWithPeer(userId: String, name: String, avatar: String?) {
        val existing = _uiState.value.conversations.firstOrNull { it.type == "dm" && it.otherUserId == userId }
        if (existing != null) {
            openChat(existing)
            return
        }
        val ghost = ActiveChatTarget(
            key = "ghost_$userId",
conversationId = null,
            type = "dm",
            title = name,
            avatarUrl = avatar,
            otherUserId = userId,
            isPreview = false
        )
        _uiState.update { it.copy(activeChat = ghost, isDiscoveryOpen = false, isGlobalSearchOpen = false) }
    }

    fun openGroupFromSearch(item: GlobalSearchItem) {
        if (item.isMember) {
            val existing = _uiState.value.conversations.firstOrNull { it.conversationId == item.id }
            if (existing != null) {
                openChat(existing)
                return
            }
        }
        val target = ActiveChatTarget(
            key = item.id,
            conversationId = item.id,
            type = "group",
            title = item.title,
            avatarUrl = item.avatarUrl,
            metadata = item.metadata,
            isPreview = !item.isMember
        )
        _uiState.update { it.copy(activeChat = target, isGlobalSearchOpen = false) }
    }

    fun closeChat() {
        _uiState.update { it.copy(activeChat = null) }
        refreshConversations()
        loadSuggestedSquads()
        loadCampusClasses()
    }

    fun openUserInfo(userId: String) {
        _uiState.update { it.copy(viewingUserId = userId) }
    }

    fun closeUserInfo() {
        _uiState.update { it.copy(viewingUserId = null) }
    }

    fun openGroupCreator(mode: String) {
        _uiState.update { it.copy(groupCreatorMode = mode) }
    }

    fun closeGroupCreator() {
        _uiState.update { it.copy(groupCreatorMode = null) }
    }

    fun onGroupCreated() {
        _uiState.update { it.copy(groupCreatorMode = null) }
        refreshConversations()
        loadSuggestedSquads()
        loadCampusClasses()
    }

    fun updateLocalClassId(newClassId: String?) {
        _uiState.update { state ->
            state.copy(userProfile = state.userProfile?.copy(classId = newClassId))
        }
    }

    fun refreshMyProfile() {
        val uid = _uiState.value.session?.user?.id ?: return
        viewModelScope.launch {
            supabase.fetchProfile(uid).getOrNull()?.let { fresh ->
                _uiState.update { it.copy(userProfile = fresh) }
            }
        }
    }

    fun shareBookQuoteToConnect(payload: ForwardPayload) {
        _uiState.update {
            it.copy(
                activeBook = null,
                activeTab = AppTab.CONNECT,
                activeChat = null,
                isNotesOpen = false,
                forwardTarget = payload
            )
        }
    }

    fun updateLastReadPage(book: BookItem, page: Int) {
        val last = LastReadBook(
            id = book.id,
            title = book.title,
            courseCode = book.courseCode,
            page = page,
            coverUrl = book.coverUrl
        )
        storage.saveLastReadBook(last)
        _uiState.update { it.copy(lastReadBook = last) }
    }

    fun syncBookDwell(
        book: BookItem,
        page: Int,
        chapterTitle: String?,
        sectionTitle: String?,
        totalPages: Int
    ) {
        telemetry.setBookContext(
            bookId = book.id,
            courseCode = book.courseCode,
            currentPage = page,
            chapterTitle = chapterTitle,
            sectionTitle = sectionTitle,
            totalPages = totalPages
        )
    }

    fun toggleTheme() {
        val next = if (_uiState.value.theme == "dark") "light" else "dark"
        storage.setTheme(next)
        _uiState.update { it.copy(theme = next) }
        val userId = _uiState.value.session?.user?.id ?: return
        viewModelScope.launch {
            supabase.updateProfile(userId, JSONObject().put("theme", next))
        }
    }

    fun toggleLanguage() {
        val next = if (_uiState.value.language == "en") "am" else "en"
        storage.setLanguage(next)
        _uiState.update { it.copy(language = next) }
    }

    fun signOut() {
        heartbeatJob?.cancel()
        telemetry.stop()
        realtime.disconnect()
        isDeviceSeated = false
        viewModelScope.launch {
            supabase.signOut()
            _uiState.update {
                LinkUpUiState(
                    isCheckingAuth = false,
                    theme = storage.getTheme(),
                    language = storage.getLanguage(),
                    isOffline = !networkMonitor.isOnline.value
                )
            }
        }
    }

    fun refreshProfileTabData(
        force: Boolean = false,
        userId: String? = _uiState.value.session?.user?.id
    ) {
        if (userId.isNullOrBlank()) return
        storage.loadProfileCompletion(userId)?.let { cachedComp ->
            _uiState.update { it.copy(profileCompletion = cachedComp) }
        }
        val (cachedRating, ratingFresh) = storage.loadObservatoryRating(userId)
        if (cachedRating != null) {
            _uiState.update { it.copy(observatoryRating = cachedRating) }
        }

        viewModelScope.launch {
            supabase.fetchProfileCompletionStatus().onSuccess { status ->
                storage.saveProfileCompletion(userId, status)
                _uiState.update { it.copy(profileCompletion = status) }
            }
        }
        if (force || !ratingFresh) {
            viewModelScope.launch {
                supabase.fetchObservatoryRating(userId).onSuccess { rating ->
                    if (rating != null) {
                        storage.saveObservatoryRating(userId, rating)
                        _uiState.update { it.copy(observatoryRating = rating) }
                    }
                }
            }
        }
    }

    fun applyUpdatedProfile(profile: UserProfile) {
        _uiState.update { it.copy(userProfile = profile) }
        refreshProfileTabData(force = false, userId = profile.id)
    }

    fun setTheme(next: String) {
        if (next != "dark" && next != "light") return
        storage.setTheme(next)
        _uiState.update { it.copy(theme = next) }
        val userId = _uiState.value.session?.user?.id ?: return
        viewModelScope.launch {
            supabase.updateProfile(userId, JSONObject().put("theme", next))
        }
    }

    fun setLanguage(next: String) {
        if (next != "en" && next != "am") return
        storage.setLanguage(next)
        _uiState.update { it.copy(language = next) }
    }

    fun openProfileEditor(highlight: String? = null) {
        _uiState.update { it.copy(isProfileEditorOpen = true, profileEditorHighlight = highlight) }
    }

    fun closeProfileEditor() {
        _uiState.update { it.copy(isProfileEditorOpen = false, profileEditorHighlight = null) }
        refreshProfileTabData(force = false)
    }

    fun openPrivacy(target: String? = null) {
        _uiState.update { it.copy(isPrivacyOpen = true, privacyHighlightTarget = target) }
    }

    fun closePrivacy() {
        _uiState.update { it.copy(isPrivacyOpen = false, privacyHighlightTarget = null) }
        refreshProfileTabData(force = false)
    }

    fun openAppearance() { _uiState.update { it.copy(isAppearanceOpen = true) } }
    fun closeAppearance() { _uiState.update { it.copy(isAppearanceOpen = false) } }

    fun openSupportAbout() { _uiState.update { it.copy(isSupportAboutOpen = true) } }
    fun closeSupportAbout() { _uiState.update { it.copy(isSupportAboutOpen = false) } }

    fun openPremium() { _uiState.update { it.copy(isPremiumOpen = true) } }
    fun closePremium() {
        _uiState.update { it.copy(isPremiumOpen = false) }
        refreshMyProfile()
    }

    fun handleDeepLink(uri: Uri?) {
        if (uri == null) return
        if (uri.scheme != "linkup" || uri.host != "tg-callback") return
        if (_uiState.value.session == null || !_uiState.value.isProfileLoaded) {
            pendingTelegramUri = uri
            return
        }
        processTelegramCallback(uri)
    }

    private fun processTelegramCallback(uri: Uri) {
        val state = uri.getQueryParameter("state").orEmpty()
        val code = uri.getQueryParameter("code").orEmpty()
        val error = uri.getQueryParameter("error").orEmpty()
        val errorDesc = uri.getQueryParameter("error_description").orEmpty()

        if (!state.startsWith("lu_tg_")) return
        if (error.isNotBlank()) {
            _uiState.update {
                it.copy(
                    telegramCallbackMessage = errorDesc.ifBlank { error },
                    telegramCallbackIsError = true
                )
            }
            return
        }
        if (code.isBlank()) return

        viewModelScope.launch {
            supabase.completeTelegramOidc(code, state)
                .onSuccess {
                    val uid = _uiState.value.session?.user?.id
                    if (!uid.isNullOrBlank()) {
                        supabase.fetchProfile(uid).getOrNull()?.let { fresh ->
                            _uiState.update { it.copy(userProfile = fresh) }
                        }
                        refreshProfileTabData(force = false, userId = uid)
                    }
                    _uiState.update {
                        it.copy(
                            activeTab = AppTab.PROFILE,
                            telegramCallbackMessage = t("tg_link_success", "Your Telegram identity has been securely verified!"),
                            telegramCallbackIsError = false
                        )
                    }
                }
                .onFailure { err ->
                    val raw = err.message ?: "Telegram verification failed."
                    val friendly = when {
                        raw == "PHONE_PERMISSION_REQUIRED" -> "Please share your phone number permission in Telegram to verify your account."
                        raw == "PHONE_ALREADY_TAKEN" -> "That phone number is already verified on another LinkUp account."
                        raw == "TARGET_ALREADY_LINKED" -> "This account is already bound to a different Telegram account."
                        raw.startsWith("REAL_ACCOUNT_EXISTS:") -> "This Telegram account is already linked to ${raw.removePrefix("REAL_ACCOUNT_EXISTS:")}."
                        else -> raw
                    }
                    _uiState.update {
                        it.copy(
                            telegramCallbackMessage = friendly,
                            telegramCallbackIsError = true
                        )
                    }
                }
        }
    }

    fun clearTelegramCallbackMessage() {
        _uiState.update { it.copy(telegramCallbackMessage = null, telegramCallbackIsError = false) }
    }
    fun refreshProfileTabData(
        force: Boolean = false,
        userId: String? = _uiState.value.session?.user?.id
    ) {
        if (userId.isNullOrBlank()) return
        storage.loadProfileCompletion(userId)?.let { cachedComp ->
            _uiState.update { it.copy(profileCompletion = cachedComp) }
        }
        val (cachedRating, ratingFresh) = storage.loadObservatoryRating(userId)
        if (cachedRating != null) {
            _uiState.update { it.copy(observatoryRating = cachedRating) }
        }

        viewModelScope.launch {
            supabase.fetchProfileCompletionStatus().onSuccess { status ->
                storage.saveProfileCompletion(userId, status)
                _uiState.update { it.copy(profileCompletion = status) }
            }
        }
        if (force || !ratingFresh) {
            viewModelScope.launch {
                supabase.fetchObservatoryRating(userId).onSuccess { rating ->
                    if (rating != null) {
                        storage.saveObservatoryRating(userId, rating)
                        _uiState.update { it.copy(observatoryRating = rating) }
                    }
                }
            }
        }
    }

    fun applyUpdatedProfile(profile: UserProfile) {
        _uiState.update { it.copy(userProfile = profile) }
        refreshProfileTabData(force = false, userId = profile.id)
    }

    fun setTheme(next: String) {
        if (next != "dark" && next != "light") return
        storage.setTheme(next)
        _uiState.update { it.copy(theme = next) }
        val userId = _uiState.value.session?.user?.id ?: return
        viewModelScope.launch {
            supabase.updateProfile(userId, JSONObject().put("theme", next))
        }
    }

    fun setLanguage(next: String) {
        if (next != "en" && next != "am") return
        storage.setLanguage(next)
        _uiState.update { it.copy(language = next) }
    }

    fun openProfileEditor(highlight: String? = null) {
        _uiState.update { it.copy(isProfileEditorOpen = true, profileEditorHighlight = highlight) }
    }

    fun closeProfileEditor() {
        _uiState.update { it.copy(isProfileEditorOpen = false, profileEditorHighlight = null) }
        refreshProfileTabData(force = false)
    }

    fun openPrivacy(target: String? = null) {
        _uiState.update { it.copy(isPrivacyOpen = true, privacyHighlightTarget = target) }
    }

    fun closePrivacy() {
        _uiState.update { it.copy(isPrivacyOpen = false, privacyHighlightTarget = null) }
        refreshProfileTabData(force = false)
    }

    fun openAppearance() { _uiState.update { it.copy(isAppearanceOpen = true) } }
    fun closeAppearance() { _uiState.update { it.copy(isAppearanceOpen = false) } }

    fun openSupportAbout() { _uiState.update { it.copy(isSupportAboutOpen = true) } }
    fun closeSupportAbout() { _uiState.update { it.copy(isSupportAboutOpen = false) } }

    fun openPremium() { _uiState.update { it.copy(isPremiumOpen = true) } }
    fun closePremium() {
        _uiState.update { it.copy(isPremiumOpen = false) }
        refreshMyProfile()
    }

    fun handleDeepLink(uri: Uri?) {
        if (uri == null) return
        if (uri.scheme != "linkup" || uri.host != "tg-callback") return
        if (_uiState.value.session == null || !_uiState.value.isProfileLoaded) {
            pendingTelegramUri = uri
            return
        }
        processTelegramCallback(uri)
    }

    private fun processTelegramCallback(uri: Uri) {
        val state = uri.getQueryParameter("state").orEmpty()
        val code = uri.getQueryParameter("code").orEmpty()
        val error = uri.getQueryParameter("error").orEmpty()
        val errorDesc = uri.getQueryParameter("error_description").orEmpty()

        if (!state.startsWith("lu_tg_")) return
        if (error.isNotBlank()) {
            _uiState.update {
                it.copy(
                    telegramCallbackMessage = errorDesc.ifBlank { error },
                    telegramCallbackIsError = true
                )
            }
            return
        }
        if (code.isBlank()) return

        viewModelScope.launch {
            supabase.completeTelegramOidc(code, state)
                .onSuccess {
                    val uid = _uiState.value.session?.user?.id
                    if (!uid.isNullOrBlank()) {
                        supabase.fetchProfile(uid).getOrNull()?.let { fresh ->
                            _uiState.update { it.copy(userProfile = fresh) }
                        }
                        refreshProfileTabData(force = false, userId = uid)
                    }
                    _uiState.update {
                        it.copy(
                            activeTab = AppTab.PROFILE,
                            telegramCallbackMessage = t("tg_link_success", "Your Telegram identity has been securely verified!"),
                            telegramCallbackIsError = false
                        )
                    }
                }
                .onFailure { err ->
                    val raw = err.message ?: "Telegram verification failed."
                    val friendly = when {
                        raw == "PHONE_PERMISSION_REQUIRED" -> "Please share your phone number permission in Telegram to verify your account."
                        raw == "PHONE_ALREADY_TAKEN" -> "That phone number is already verified on another LinkUp account."
                        raw == "TARGET_ALREADY_LINKED" -> "This account is already bound to a different Telegram account."
                        raw.startsWith("REAL_ACCOUNT_EXISTS:") -> "This Telegram account is already linked to ${raw.removePrefix("REAL_ACCOUNT_EXISTS:")}."
                        else -> raw
                    }
                    _uiState.update {
                        it.copy(
                            telegramCallbackMessage = friendly,
                            telegramCallbackIsError = true
                        )
                    }
                }
        }
    }

    fun clearTelegramCallbackMessage() {
        _uiState.update { it.copy(telegramCallbackMessage = null, telegramCallbackIsError = false) }
    }
    fun refreshProfileTabData(
        force: Boolean = false,
        userId: String? = _uiState.value.session?.user?.id
    ) {
        if (userId.isNullOrBlank()) return
        storage.loadProfileCompletion(userId)?.let { cachedComp ->
            _uiState.update { it.copy(profileCompletion = cachedComp) }
        }
        val (cachedRating, ratingFresh) = storage.loadObservatoryRating(userId)
        if (cachedRating != null) {
            _uiState.update { it.copy(observatoryRating = cachedRating) }
        }

        viewModelScope.launch {
            supabase.fetchProfileCompletionStatus().onSuccess { status ->
                storage.saveProfileCompletion(userId, status)
                _uiState.update { it.copy(profileCompletion = status) }
            }
        }
        if (force || !ratingFresh) {
            viewModelScope.launch {
                supabase.fetchObservatoryRating(userId).onSuccess { rating ->
                    if (rating != null) {
                        storage.saveObservatoryRating(userId, rating)
                        _uiState.update { it.copy(observatoryRating = rating) }
                    }
                }
            }
        }
    }

    fun applyUpdatedProfile(profile: UserProfile) {
        _uiState.update { it.copy(userProfile = profile) }
        refreshProfileTabData(force = false, userId = profile.id)
    }

    fun setTheme(next: String) {
        if (next != "dark" && next != "light") return
        storage.setTheme(next)
        _uiState.update { it.copy(theme = next) }
        val userId = _uiState.value.session?.user?.id ?: return
        viewModelScope.launch {
            supabase.updateProfile(userId, JSONObject().put("theme", next))
        }
    }

    fun setLanguage(next: String) {
        if (next != "en" && next != "am") return
        storage.setLanguage(next)
        _uiState.update { it.copy(language = next) }
    }

    fun openProfileEditor(highlight: String? = null) {
        _uiState.update { it.copy(isProfileEditorOpen = true, profileEditorHighlight = highlight) }
    }

    fun closeProfileEditor() {
        _uiState.update { it.copy(isProfileEditorOpen = false, profileEditorHighlight = null) }
        refreshProfileTabData(force = false)
    }

    fun openPrivacy(target: String? = null) {
        _uiState.update { it.copy(isPrivacyOpen = true, privacyHighlightTarget = target) }
    }

    fun closePrivacy() {
        _uiState.update { it.copy(isPrivacyOpen = false, privacyHighlightTarget = null) }
        refreshProfileTabData(force = false)
    }

    fun openAppearance() { _uiState.update { it.copy(isAppearanceOpen = true) } }
    fun closeAppearance() { _uiState.update { it.copy(isAppearanceOpen = false) } }

    fun openSupportAbout() { _uiState.update { it.copy(isSupportAboutOpen = true) } }
    fun closeSupportAbout() { _uiState.update { it.copy(isSupportAboutOpen = false) } }

    fun openPremium() { _uiState.update { it.copy(isPremiumOpen = true) } }
    fun closePremium() {
        _uiState.update { it.copy(isPremiumOpen = false) }
        refreshMyProfile()
    }

    fun handleDeepLink(uri: Uri?) {
        if (uri == null) return
        if (uri.scheme != "linkup" || uri.host != "tg-callback") return
        if (_uiState.value.session == null || !_uiState.value.isProfileLoaded) {
            pendingTelegramUri = uri
            return
        }
        processTelegramCallback(uri)
    }

    private fun processTelegramCallback(uri: Uri) {
        val state = uri.getQueryParameter("state").orEmpty()
        val code = uri.getQueryParameter("code").orEmpty()
        val error = uri.getQueryParameter("error").orEmpty()
        val errorDesc = uri.getQueryParameter("error_description").orEmpty()

        if (!state.startsWith("lu_tg_")) return
        if (error.isNotBlank()) {
            _uiState.update {
                it.copy(
                    telegramCallbackMessage = errorDesc.ifBlank { error },
                    telegramCallbackIsError = true
                )
            }
            return
        }
        if (code.isBlank()) return

        viewModelScope.launch {
            supabase.completeTelegramOidc(code, state)
                .onSuccess {
                    val uid = _uiState.value.session?.user?.id
                    if (!uid.isNullOrBlank()) {
                        supabase.fetchProfile(uid).getOrNull()?.let { fresh ->
                            _uiState.update { it.copy(userProfile = fresh) }
                        }
                        refreshProfileTabData(force = false, userId = uid)
                    }
                    _uiState.update {
                        it.copy(
                            activeTab = AppTab.PROFILE,
                            telegramCallbackMessage = t("tg_link_success", "Your Telegram identity has been securely verified!"),
                            telegramCallbackIsError = false
                        )
                    }
                }
                .onFailure { err ->
                    val raw = err.message ?: "Telegram verification failed."
                    val friendly = when {
                        raw == "PHONE_PERMISSION_REQUIRED" -> "Please share your phone number permission in Telegram to verify your account."
                        raw == "PHONE_ALREADY_TAKEN" -> "That phone number is already verified on another LinkUp account."
                        raw == "TARGET_ALREADY_LINKED" -> "This account is already bound to a different Telegram account."
                        raw.startsWith("REAL_ACCOUNT_EXISTS:") -> "This Telegram account is already linked to ${raw.removePrefix("REAL_ACCOUNT_EXISTS:")}."
                        else -> raw
                    }
                    _uiState.update {
                        it.copy(
                            telegramCallbackMessage = friendly,
                            telegramCallbackIsError = true
                        )
                    }
                }
        }
    }

    fun clearTelegramCallbackMessage() {
        _uiState.update { it.copy(telegramCallbackMessage = null, telegramCallbackIsError = false) }
    }
    override fun onCleared() {
        super.onCleared()
        realtime.disconnect()
        networkMonitor.release()
    }
}
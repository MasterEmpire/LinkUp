package com.linkup.app.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.linkup.app.data.AppTab
import com.linkup.app.data.AuthSession
import com.linkup.app.data.BookItem
import com.linkup.app.data.DeviceSessionManager
import com.linkup.app.data.ExtractedDeadline
import com.linkup.app.data.LastReadBook
import com.linkup.app.data.LiveStudySession
import com.linkup.app.data.SessionStorage
import com.linkup.app.data.SupabaseClient
import com.linkup.app.data.TelemetryEngine
import com.linkup.app.data.UniversityItem
import com.linkup.app.data.UserProfile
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
    val isMathVisualizerOpen: Boolean = false
)

class LinkUpViewModel(application: Application) : AndroidViewModel(application) {
    val storage = SessionStorage(application)
    val supabase = SupabaseClient(storage)
    private val deviceGuard = DeviceSessionManager(supabase, storage)
    private val translations = TranslationStore(application)
    private val networkMonitor = NetworkMonitor(application)
    private val telemetry = TelemetryEngine(supabase, viewModelScope)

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

    init {
        observeConnectivity()
        bootstrapSession()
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
        launchStreakCheck(userId)
        launchDeviceSync(forceTransfer = false)
        refreshHomeData(userId)
        loadStudyCatalog()
        startHeartbeatLoop()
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

    override fun onCleared() {
        super.onCleared()
        networkMonitor.release()
    }
}
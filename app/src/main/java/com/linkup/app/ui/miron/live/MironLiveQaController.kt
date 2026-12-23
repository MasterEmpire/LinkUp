package com.linkup.app.ui.miron.live

import android.os.SystemClock
import com.linkup.app.data.CourseVisualAsset
import com.linkup.app.util.AppDebugLog
import com.linkup.app.data.LinkUpConfig
import com.linkup.app.data.SupabaseClient
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import java.util.concurrent.TimeUnit
import kotlin.math.max

data class QaMessageItem(
    val id: String,
    val role: String, // "user" | "miron"
    val text: String
)

data class QaVisualCard(
    val title: String,
    val html: String,
    val key: String
)

data class QaBookFocusStep(
    val page: Int?,
    val blockIndex: Int?,
    val quote: String = ""
)

data class QaBookAsset(
    val bookId: String,
    val bookTitle: String,
    val courseCode: String,
    val prefix: String,
    val pageOffset: Int,
    val pageNumber: Int,
    val initialBlockIndex: Int?,
    val blocksJson: kotlinx.serialization.json.JsonElement?,
    val customCss: String?
)

data class QaQuizFocusStep(
    val questionId: String,
    val optionId: String? = null
)

data class QaUiState(
    val isOpen: Boolean = false,
    val qaMode: String = "lecture_qa", // lecture_qa | book_review | quiz_review
    val isStudioBridging: Boolean = false,
    val bridgeCaption: String = "",
    val connectionState: String = "idle", // idle | connecting | ready | reconnecting | error
    val qaPhase: String = "idle", // idle | thinking | speaking | bridging
    val messages: List<QaMessageItem> = emptyList(),
    val liveTranscript: String = "",
    val activeVisual: QaVisualCard? = null,
    val diagramAsset: CourseVisualAsset? = null,
    val focusedNodeId: String? = null,
    val bookAsset: QaBookAsset? = null,
    val focusedBookStep: QaBookFocusStep? = null,
    val visualMode: String = "none", // none | diagram | book | card | quiz
    val quizQuestions: List<MissedQuizQuestion> = emptyList(),
    val focusedQuizStep: QaQuizFocusStep? = null,
    val tourBeat: Int = 0,
    val isTourActive: Boolean = false,
    val errorMsg: String? = null,
    val hasAskedQuestion: Boolean = false
)

private data class SyncTask(
    val targetAudioSec: Double,
    val action: () -> Unit
)

private class QaSocketSlot(
    val id: Int,
    var role: String, // PRIMARY | STANDBY
    val openedAtMs: Long
) {
    var ws: WebSocket? = null
    var ready: Boolean = false
    var closed: Boolean = false
    var connectJob: Job? = null
}

class MironLiveQaController(
    private val supabase: SupabaseClient,
    private val scope: CoroutineScope
) {
    private val wsClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(0, TimeUnit.MILLISECONDS)
        .pingInterval(25, TimeUnit.SECONDS)
        .build()

    private val audioEngine = MironLiveAudioTrack(scope)

    private val _state = MutableStateFlow(QaUiState())
    val state: StateFlow<QaUiState> = _state.asStateFlow()

    private val wsBaseUrl = LinkUpConfig.GATEWAY_BASE
        .replaceFirst("https://", "wss://")
        .replaceFirst("http://", "ws://") + "/miron-qa"

    private var slotSeq = 0
    private var activeSlot: QaSocketSlot? = null
    private var standbySlot: QaSocketSlot? = null
    private var standbyRefreshJob: Job? = null
    private var syncLoopJob: Job? = null
    private var bridgeFallbackJob: Job? = null
    private var bridgeDrainJob: Job? = null

    private var pendingHandoverMode: String? = null
    private var consecutiveFailovers = 0
    private var isSessionActive = false
    private var isBridging = false
    private var tourActive = false
    private var tourBeat = 0
    private var tourTopic = ""
    private val coveredNodes = mutableListOf<String>()
    private val coveredBlocks = mutableListOf<Int>()
    private val coveredQuizQs = mutableListOf<String>()
    private var currentTurnEnded = false
    private var currentTurnFinishedTour = false
    private var tickleDispatched = false
    private var awaitingAudioSinceMs: Long? = null
    private var turnAudioChunks = 0
    private var beatDrawnNodeId: String? = null
    private var turnAutoNudged = false
    private var prevTurnTailAudioSec = 0.0
    private var activeEpoch = 0

    private var diagramId = ""
    private var diagramNodeCount = 0
    private var initialContext = ""
    private var transcriptBuf = StringBuilder()
    private val syncQueue = mutableListOf<SyncTask>()
    private val pendingTurns = mutableListOf<JSONObject>()
    private var resumeCallback: (() -> Unit)? = null

    private fun closeSlot(slot: QaSocketSlot?, reason: String = "") {
        if (slot == null) return
        slot.closed = true
        slot.connectJob?.cancel()
        slot.connectJob = null
        try {
            if (reason == "teardown") {
                slot.ws?.send(JSONObject().put("action", "hangup").toString())
            }
            slot.ws?.close(1000, reason.ifBlank { "Closed" })
        } catch (_: Exception) {}
    }

    fun closeImmediately() {
        isSessionActive = false
        isBridging = false
        tourActive = false
        awaitingAudioSinceMs = null
        pendingHandoverMode = null
        consecutiveFailovers = 0
        syncLoopJob?.cancel()
        standbyRefreshJob?.cancel()
        bridgeFallbackJob?.cancel()
        bridgeDrainJob?.cancel()
        audioEngine.stopAndFlush()

        syncQueue.clear()
        pendingTurns.clear()
        coveredNodes.clear()
        coveredBlocks.clear()
        coveredQuizQs.clear()
        resumeCallback = null
        transcriptBuf.clear()
        prevTurnTailAudioSec = 0.0
        currentTurnEnded = false
        currentTurnFinishedTour = false
        tickleDispatched = false
        turnAudioChunks = 0
        beatDrawnNodeId = null
        turnAutoNudged = false
        activeEpoch = 0
        tourBeat = 0
        tourTopic = ""

        closeSlot(activeSlot, "teardown")
        activeSlot = null
        closeSlot(standbySlot, "teardown")
        standbySlot = null

        _state.value = QaUiState()
    }

    fun destroy() {
        closeImmediately()
        audioEngine.release()
    }

    private fun finalizeBridgeAndResume() {
        val cb = resumeCallback
        resumeCallback = null
        closeImmediately()
        cb?.invoke()
    }

    private fun waitForAudioDrainThen(onDrained: () -> Unit) {
        bridgeDrainJob?.cancel()
        bridgeDrainJob = scope.launch {
            val start = SystemClock.elapsedRealtime()
            while (audioEngine.remainingAudioMs() > 25L && (SystemClock.elapsedRealtime() - start) < 16_000L) {
                delay(60L)
            }
            delay(240L)
            onDrained()
        }
    }

    private fun executeSyncedTask(task: JSONObject) {
        when (task.optString("type")) {
            "focus_node" -> {
                val nid = task.optString("nodeId", "")
                if (nid.isNotBlank()) {
                    if (nid !in coveredNodes) coveredNodes.add(nid)
                    _state.update { it.copy(focusedNodeId = nid, visualMode = "diagram") }
                }
            }
            "finish_tour" -> _state.update { it.copy(focusedNodeId = null, visualMode = "diagram") }
            "render_visual" -> _state.update {
                it.copy(
                    activeVisual = QaVisualCard(
                        title = task.optString("title", "Visual Whiteboard"),
                        html = task.optString("html", ""),
                        key = "${System.currentTimeMillis()}"
                    ),
                    visualMode = "card"
                )
            }
            "book_focus" -> {
                val bIdx = if (task.has("blockIndex") && !task.isNull("blockIndex")) task.optInt("blockIndex") else null
                if (bIdx != null && bIdx !in coveredBlocks) coveredBlocks.add(bIdx)
                val pg = if (task.has("page") && !task.isNull("page")) task.optInt("page") else _state.value.bookAsset?.pageNumber
                _state.update {
                    it.copy(
                        focusedBookStep = QaBookFocusStep(pg, bIdx, task.optString("quote", "")),
                        visualMode = "book"
                    )
                }
            }
            "book_finish" -> _state.update { it.copy(focusedBookStep = null, visualMode = "book") }
            "quiz_focus" -> {
                val qid = task.optString("questionId", "")
                val rawOpt = task.optString("optionId", "").ifBlank { null }
                val opt = if (rawOpt == "overview") null else rawOpt
                if (qid.isNotBlank() && qid !in coveredQuizQs) coveredQuizQs.add(qid)
                _state.update { it.copy(focusedQuizStep = QaQuizFocusStep(qid, opt)) }
            }
            "quiz_finish" -> _state.update {
                it.copy(focusedQuizStep = it.focusedQuizStep?.copy(optionId = null))
            }
        }
    }

    private fun scheduleToolForTurn(task: JSONObject) {
        val type = task.optString("type")
        val now = audioEngine.currentPlaybackSec()
        val isFinish = type == "finish_tour" || type == "quiz_finish" || type == "book_finish"
        val targetSec = if (isFinish && (turnAudioChunks > 0 || audioEngine.queuedTailSec() > prevTurnTailAudioSec)) {
            max(now, audioEngine.queuedTailSec())
        } else {
            max(now, prevTurnTailAudioSec)
        }
        if (targetSec <= now + 0.02) {
            executeSyncedTask(task)
        } else {
            synchronized(syncQueue) {
                syncQueue.add(SyncTask(targetSec) { executeSyncedTask(task) })
            }
        }
    }

    private fun startSyncLoop() {
        syncLoopJob?.cancel()
        syncLoopJob = scope.launch {
            while (isSessionActive) {
                delay(32L)
                val audNow = audioEngine.currentPlaybackSec()
                val readyTasks = mutableListOf<SyncTask>()
                synchronized(syncQueue) {
                    val iter = syncQueue.iterator()
                    while (iter.hasNext()) {
                        val t = iter.next()
                        if (audNow >= t.targetAudioSec) {
                            readyTasks.add(t)
                            iter.remove()
                        }
                    }
                }
                readyTasks.forEach { it.action() }

                val bufMs = audioEngine.remainingAudioMs()
                if (tourActive && currentTurnEnded && !currentTurnFinishedTour && !tickleDispatched && bufMs <= 1100L) {
                    tickleDispatched = true
                    dispatchNextBeat()
                }

                val stallStart = awaitingAudioSinceMs
                if (stallStart != null && !isBridging && (SystemClock.elapsedRealtime() - stallStart) > 4500L) {
                    awaitingAudioSinceMs = null
                    triggerStandbyFailover("Silent stall > 4.5s")
                }
            }
        }
    }

    private fun dispatchHandoverOnSlot(slot: QaSocketSlot, handoverMode: String) {
        if (slot.closed) return
        awaitingAudioSinceMs = SystemClock.elapsedRealtime()
        turnAudioChunks = 0
        turnAutoNudged = false
        transcriptBuf.clear()
        _state.update { it.copy(liveTranscript = "", qaPhase = "thinking") }

        val histArr = JSONArray().apply {
            _state.value.messages.takeLast(6).forEach { m ->
                put(JSONObject().put("role", m.role).put("text", m.text))
            }
        }
        val missedArr = JSONArray().apply {
            _state.value.quizQuestions.forEach { q -> put(missedQuestionToJson(q)) }
        }
        val payload = JSONObject()
            .put("action", "qa_handover")
            .put("mode", handoverMode)
            .put("beat", max(1, tourBeat))
            .put("question", tourTopic)
            .put("drawnNodeId", beatDrawnNodeId.orEmpty())
            .put("coveredNodes", JSONArray(coveredNodes))
            .put("coveredBlocks", JSONArray(coveredBlocks))
            .put("coveredQuestions", JSONArray(coveredQuizQs))
            .put("missedQuestions", missedArr)
            .put("contextBefore", initialContext)
            .put("history", histArr)
        slot.ws?.send(payload.toString())
    }

    private fun promoteStandbyNow(handoverMode: String?) {
        val promoted = standbySlot
        standbySlot = null
        if (promoted == null || promoted.closed) return
        promoted.role = "PRIMARY"
        activeSlot = promoted
        pendingHandoverMode = null
        _state.update { it.copy(connectionState = "ready", errorMsg = null) }
        if (handoverMode != null) {
            dispatchHandoverOnSlot(promoted, handoverMode)
        }
        ensureWarmStandby()
    }

    private fun triggerStandbyFailover(reason: String) {
        if (!isSessionActive || isBridging) return
        AppDebugLog.w("MironQA", "Failover triggered: $reason (count=${consecutiveFailovers + 1})")
        consecutiveFailovers++
        if (consecutiveFailovers > 4) {
            awaitingAudioSinceMs = null
            _state.update {
                it.copy(
                    connectionState = "error",
                    qaPhase = "idle",
                    errorMsg = "Connection stalled repeatedly. Tap Retry to reconnect."
                )
            }
            return
        }
        val hasPendingTurn = _state.value.hasAskedQuestion || tourActive || awaitingAudioSinceMs != null
        val handoverMode: String? = if (!hasPendingTurn) null else if (!beatDrawnNodeId.isNullOrBlank()) "SPEAK_ONLY" else "BEAT"
        val old = activeSlot
        activeSlot = null
        closeSlot(old, reason)

        val stby = standbySlot
        when {
            stby != null && stby.ready && !stby.closed -> promoteStandbyNow(handoverMode)
            stby != null && !stby.closed -> {
                pendingHandoverMode = handoverMode
                stby.role = "PRIMARY"
                activeSlot = stby
                standbySlot = null
                _state.update { it.copy(connectionState = "reconnecting") }
            }
            else -> {
                pendingHandoverMode = handoverMode
                _state.update { it.copy(connectionState = "reconnecting") }
                scope.launch {
                    val np = createSocketSlot("PRIMARY")
                    if (np != null && isSessionActive) activeSlot = np
                }
            }
        }
    }

    private fun ensureWarmStandby() {
        if (!isSessionActive || isBridging) return
        if (standbySlot == null || standbySlot?.closed == true) {
            scope.launch {
                val stby = createSocketSlot("STANDBY")
                if (stby != null && isSessionActive && !isBridging) standbySlot = stby
                else closeSlot(stby, "Ended")
            }
        }
        standbyRefreshJob?.cancel()
        standbyRefreshJob = scope.launch {
            while (isSessionActive) {
                delay(15_000L)
                val stby = standbySlot
                if (!tourActive && awaitingAudioSinceMs == null) {
                    if (stby != null) {
                        standbySlot = null
                        closeSlot(stby, "Idle tour done")
                    }
                    break
                }
                if (stby != null && stby.ready && (SystemClock.elapsedRealtime() - stby.openedAtMs) > 95_000L) {
                    standbySlot = null
                    closeSlot(stby, "95s refresh")
                    ensureWarmStandby()
                    break
                }
            }
        }
    }

    private suspend fun createSocketSlot(role: String): QaSocketSlot? {
        if (!isSessionActive) return null
        val session = supabase.getValidSession()
        if (!isSessionActive) return null
        if (session == null) {
            if (role == "PRIMARY") {
                _state.update { it.copy(connectionState = "error", errorMsg = "Please sign in to ask Miron live questions.") }
            }
            return null
        }

        val st = _state.value
        val qs = buildString {
            append("s=${System.currentTimeMillis()}")
            append("&role=${URLEncoder.encode(role, "UTF-8")}")
            append("&mode=${URLEncoder.encode(st.qaMode, "UTF-8")}")
            if (st.qaMode == "lecture_qa" && diagramId.isNotBlank()) {
                append("&diagramId=${URLEncoder.encode(diagramId, "UTF-8")}&device=mobile")
            } else if (st.qaMode == "book_review" && st.bookAsset != null) {
                val ba = st.bookAsset
                if (ba.bookId.isNotBlank()) append("&bookId=${URLEncoder.encode(ba.bookId, "UTF-8")}")
                if (ba.courseCode.isNotBlank()) append("&courseCode=${URLEncoder.encode(ba.courseCode, "UTF-8")}")
                append("&pageNumber=${ba.pageNumber}")
                ba.initialBlockIndex?.let { append("&blockIndex=$it") }
            }
        }

        val slot = QaSocketSlot(++slotSeq, role, SystemClock.elapsedRealtime())
        AppDebugLog.d("MironQA", "Dialing slot #${slot.id} ($role | ${st.qaMode})")
        val req = Request.Builder()
            .url("$wsBaseUrl?$qs")
            .addHeader("Sec-WebSocket-Protocol", "access_token, ${session.accessToken}")
            .build()

        val connectTimeoutMs = if (_state.value.hasAskedQuestion || tourActive) 6500L else 10000L
        slot.connectJob = scope.launch {
            delay(connectTimeoutMs)
            if (slot.closed || slot.ready || !isSessionActive) return@launch
            if (slot === activeSlot) {
                triggerStandbyFailover("5s connect timeout")
            } else if (slot === standbySlot) {
                standbySlot = null
                closeSlot(slot, "Standby 5s timeout")
            }
        }

        slot.ws = wsClient.newWebSocket(req, object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                if (slot.closed || !isSessionActive) return
                scope.launch {
                    if (slot === activeSlot) {
                        while (pendingTurns.isNotEmpty()) {
                            val q = pendingTurns.removeAt(0)
                            webSocket.send(q.toString())
                        }
                    }
                }
            }

            override fun onMessage(webSocket: WebSocket, text: String) {
                if (slot.closed || !isSessionActive) return
                val msg = try { JSONObject(text) } catch (_: Exception) { return }
                val type = msg.optString("type", "")

                scope.launch {
                    if (type == "qa_ready") {
                        AppDebugLog.d("MironQA", "Slot #${slot.id} (${slot.role}) READY")
                        slot.connectJob?.cancel()
                        slot.ready = true
                        if (slot.role == "STANDBY") {
                            if (pendingHandoverMode != null && (activeSlot == null || activeSlot?.ready == false)) {
                                promoteStandbyNow(pendingHandoverMode!!)
                            }
                            return@launch
                        }
                        consecutiveFailovers = 0
                        _state.update { it.copy(connectionState = "ready", errorMsg = null) }
                        pendingHandoverMode?.let { m ->
                            pendingHandoverMode = null
                            dispatchHandoverOnSlot(slot, m)
                        }
                        return@launch
                    }

                    if (type == "qa_go_away") {
                        if (slot === standbySlot) {
                            standbySlot = null
                            closeSlot(slot, "Standby goAway")
                            if (tourActive) ensureWarmStandby()
                        } else if (slot === activeSlot && !isBridging) {
                            triggerStandbyFailover("Server goAway")
                        }
                        return@launch
                    }

                    if (slot !== activeSlot) return@launch

                    val epoch = if (msg.has("epoch")) msg.optInt("epoch") else null
                    if (epoch != null && epoch < activeEpoch && type != "qa_state") return@launch

                    when (type) {
                        "stop_audio" -> {
                            audioEngine.stopAndFlush()
                            prevTurnTailAudioSec = 0.0
                            synchronized(syncQueue) { syncQueue.clear() }
                        }
                        "qa_state" -> {
                            if (epoch != null) activeEpoch = epoch
                            when (msg.optString("state")) {
                                "thinking" -> {
                                    transcriptBuf.clear()
                                    _state.update { it.copy(liveTranscript = "", qaPhase = "thinking") }
                                }
                                "bridging" -> {
                                    transcriptBuf.clear()
                                    _state.update { it.copy(bridgeCaption = "", qaPhase = "bridging") }
                                }
                            }
                        }
                        "qa_focus_node" -> {
                            beatDrawnNodeId = msg.optString("nodeId", "")
                            if (msg.has("continueTour") && !currentTurnFinishedTour) {
                                val cont = msg.optBoolean("continueTour")
                                tourActive = cont
                                if (cont && tourBeat == 0) tourBeat = 1
                                _state.update { it.copy(isTourActive = cont, tourBeat = tourBeat) }
                            }
                            scheduleToolForTurn(JSONObject().put("type", "focus_node").put("nodeId", beatDrawnNodeId))
                            if (turnAudioChunks == 0) awaitingAudioSinceMs = SystemClock.elapsedRealtime()
                        }
                        "qa_book_focus" -> {
                            val bIdx = msg.optInt("blockIndex", 0)
                            beatDrawnNodeId = "block:$bIdx"
                            if (msg.has("continueTour") && !currentTurnFinishedTour) {
                                val cont = msg.optBoolean("continueTour")
                                tourActive = cont
                                if (cont && tourBeat == 0) tourBeat = 1
                                _state.update { it.copy(isTourActive = cont, tourBeat = tourBeat) }
                            }
                            scheduleToolForTurn(
                                JSONObject()
                                    .put("type", "book_focus")
                                    .put("page", msg.opt("page"))
                                    .put("blockIndex", bIdx)
                                    .put("quote", msg.optString("quote", ""))
                            )
                            if (turnAudioChunks == 0) awaitingAudioSinceMs = SystemClock.elapsedRealtime()
                        }
                        "qa_book_finish" -> {
                            currentTurnFinishedTour = true
                            scheduleToolForTurn(JSONObject().put("type", "book_finish"))
                            if (turnAudioChunks == 0) awaitingAudioSinceMs = SystemClock.elapsedRealtime()
                        }
                        "qa_finish_tour" -> {
                            currentTurnFinishedTour = true
                            scheduleToolForTurn(JSONObject().put("type", "finish_tour"))
                            if (turnAudioChunks == 0) awaitingAudioSinceMs = SystemClock.elapsedRealtime()
                        }
                        "qa_visual" -> {
                            beatDrawnNodeId = msg.optString("title", "visual")
                            scheduleToolForTurn(
                                JSONObject()
                                    .put("type", "render_visual")
                                    .put("title", msg.optString("title", "Visual Whiteboard"))
                                    .put("html", msg.optString("html", ""))
                            )
                            if (turnAudioChunks == 0) awaitingAudioSinceMs = SystemClock.elapsedRealtime()
                        }
                        "qa_quiz_focus" -> {
                            val qid = msg.optString("questionId", "")
                            val oid = msg.optString("optionId", "")
                            beatDrawnNodeId = "$qid::$oid"
                            if (msg.has("continueTour") && !currentTurnFinishedTour) {
                                val cont = msg.optBoolean("continueTour")
                                tourActive = cont
                                if (cont && tourBeat == 0) tourBeat = 1
                                _state.update { it.copy(isTourActive = cont, tourBeat = tourBeat) }
                            }
                            scheduleToolForTurn(
                                JSONObject()
                                    .put("type", "quiz_focus")
                                    .put("questionId", qid)
                                    .put("optionId", oid)
                            )
                            if (turnAudioChunks == 0) awaitingAudioSinceMs = SystemClock.elapsedRealtime()
                        }
                        "qa_quiz_finish" -> {
                            currentTurnFinishedTour = true
                            scheduleToolForTurn(JSONObject().put("type", "quiz_finish"))
                            if (turnAudioChunks == 0) awaitingAudioSinceMs = SystemClock.elapsedRealtime()
                        }
                        "qa_audio" -> {
                            bridgeFallbackJob?.cancel()
                            awaitingAudioSinceMs = null
                            consecutiveFailovers = 0
                            turnAudioChunks++
                            _state.update { it.copy(qaPhase = if (it.qaPhase == "bridging") "bridging" else "speaking") }
                            audioEngine.enqueueBase64Pcm16(msg.optString("data", ""))
                        }
                        "qa_transcript" -> {
                            val chunk = msg.optString("text", "")
                            if (chunk.isNotEmpty()) {
                                transcriptBuf.append(chunk)
                                val txt = transcriptBuf.toString().trim()
                                _state.update {
                                    if (isBridging) it.copy(bridgeCaption = txt)
                                    else it.copy(liveTranscript = txt)
                                }
                            }
                        }
                        "qa_turn_complete" -> {
                            awaitingAudioSinceMs = null
                            bridgeFallbackJob?.cancel()
                            prevTurnTailAudioSec = max(audioEngine.currentPlaybackSec(), audioEngine.queuedTailSec())
                            val spoken = transcriptBuf.toString().trim()
                            transcriptBuf.clear()

                            if (msg.optString("mode") == "bridge" || isBridging) {
                                if (spoken.isNotEmpty()) _state.update { it.copy(bridgeCaption = spoken) }
                                waitForAudioDrainThen { if (isBridging) finalizeBridgeAndResume() }
                                return@launch
                            }

                            if (tourActive && turnAudioChunks == 0 && !turnAutoNudged) {
                                turnAutoNudged = true
                                triggerStandbyFailover("Silent turn")
                                return@launch
                            }

                            _state.update { st ->
                                val nextMsgs = if (spoken.isNotEmpty()) {
                                    st.messages + QaMessageItem("m_${System.currentTimeMillis()}", "miron", spoken)
                                } else st.messages
                                st.copy(liveTranscript = "", messages = nextMsgs)
                            }

                            if (currentTurnFinishedTour) {
                                tourActive = false
                                _state.update { it.copy(isTourActive = false) }
                                standbySlot?.let { s -> standbySlot = null; closeSlot(s, "Tour done") }
                                waitForAudioDrainThen {
                                    if (isSessionActive && !isBridging) _state.update { it.copy(qaPhase = "idle") }
                                }
                            } else if (tourActive) {
                                currentTurnEnded = true
                                tickleDispatched = false
                            } else {
                                waitForAudioDrainThen {
                                    if (isSessionActive && !isBridging && !tourActive) _state.update { it.copy(qaPhase = "idle") }
                                }
                            }
                        }
                        "qa_error" -> {
                            AppDebugLog.e("MironQA", "Server qa_error: ${msg.optString("error", "unknown")}")
                            awaitingAudioSinceMs = null
                            if (isBridging) finalizeBridgeAndResume()
                            else triggerStandbyFailover(msg.optString("error", "Voice error"))
                        }
                    }
                }
            }

            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                if (slot.closed) return
                slot.closed = true
                slot.ready = false
                slot.connectJob?.cancel()
                scope.launch {
                    if (slot === standbySlot) {
                        standbySlot = null
                        if (isSessionActive && !isBridging && (tourActive || awaitingAudioSinceMs != null)) {
                            delay(700L)
                            ensureWarmStandby()
                        }
                    } else if (slot === activeSlot && isSessionActive) {
                        if (isBridging) finalizeBridgeAndResume()
                        else triggerStandbyFailover("Socket closed")
                    }
                }
            }
        })
        return slot
    }

    private fun dispatchNextBeat() {
        val slot = activeSlot ?: return
        if (slot.closed || !slot.ready || !tourActive || isBridging) return
        val st = _state.value
        val maxBeats = when (st.qaMode) {
            "quiz_review" -> max(2, st.quizQuestions.size + 2)
            "book_review" -> max(4, 12)
            else -> max(4, diagramNodeCount + 2)
        }
        if (tourBeat >= maxBeats) {
            tourActive = false
            _state.update { it.copy(isTourActive = false) }
            return
        }
        tourBeat++
        currentTurnEnded = false
        turnAudioChunks = 0
        beatDrawnNodeId = null
        turnAutoNudged = false
        awaitingAudioSinceMs = SystemClock.elapsedRealtime()
        _state.update { it.copy(tourBeat = tourBeat) }

        val payload = JSONObject().put("action", "qa_next_beat").put("beat", tourBeat)
        when (st.qaMode) {
            "quiz_review" -> payload.put("coveredQuestions", JSONArray(coveredQuizQs))
            "book_review" -> payload.put("coveredBlocks", JSONArray(coveredBlocks)).put("topic", tourTopic)
            else -> payload.put("coveredNodes", JSONArray(coveredNodes)).put("topic", tourTopic)
        }
        slot.ws?.send(payload.toString())
    }

    private fun resetSharedSessionState() {
        bridgeFallbackJob?.cancel()
        bridgeDrainJob?.cancel()
        audioEngine.stopAndFlush()
        closeSlot(activeSlot, "Reset")
        activeSlot = null
        closeSlot(standbySlot, "Reset")
        standbySlot = null

        isSessionActive = true
        isBridging = false
        tourActive = false
        tourBeat = 0
        tourTopic = ""
        coveredNodes.clear()
        coveredBlocks.clear()
        coveredQuizQs.clear()
        synchronized(syncQueue) { syncQueue.clear() }
        pendingTurns.clear()
        pendingHandoverMode = null
        consecutiveFailovers = 0
        awaitingAudioSinceMs = null
        transcriptBuf.clear()
        prevTurnTailAudioSec = 0.0
        currentTurnEnded = false
        currentTurnFinishedTour = false
        tickleDispatched = false
        turnAudioChunks = 0
        beatDrawnNodeId = null
        turnAutoNudged = false
        activeEpoch = 0
    }

    fun openLectureSession(
        contextBefore: String,
        diagramAsset: CourseVisualAsset?,
        nodeCount: Int,
        onResume: () -> Unit
    ) {
        resetSharedSessionState()
        resumeCallback = onResume
        diagramId = diagramAsset?.id.orEmpty()
        diagramNodeCount = nodeCount
        initialContext = contextBefore

        _state.value = QaUiState(
            isOpen = true,
            qaMode = "lecture_qa",
            connectionState = "connecting",
            diagramAsset = diagramAsset,
            visualMode = if (diagramAsset != null) "diagram" else "none"
        )
        startSyncLoop()
        scope.launch {
            val primary = createSocketSlot("PRIMARY")
            if (primary != null && isSessionActive) activeSlot = primary
        }
    }

    fun openBookReview(
        contextBefore: String,
        bookAsset: QaBookAsset,
        onResume: () -> Unit
    ) {
        resetSharedSessionState()
        resumeCallback = onResume
        diagramId = ""
        diagramNodeCount = 0
        initialContext = contextBefore

        _state.value = QaUiState(
            isOpen = true,
            qaMode = "book_review",
            connectionState = "connecting",
            bookAsset = bookAsset,
            focusedBookStep = bookAsset.initialBlockIndex?.let { QaBookFocusStep(bookAsset.pageNumber, it) },
            visualMode = "book"
        )
        startSyncLoop()
        scope.launch {
            val primary = createSocketSlot("PRIMARY")
            if (primary != null && isSessionActive) activeSlot = primary
        }
    }

    fun openQuizReview(
        missedQuestions: List<MissedQuizQuestion>,
        contextBefore: String,
        onResume: () -> Unit
    ) {
        if (missedQuestions.isEmpty()) {
            onResume()
            return
        }
        resetSharedSessionState()
        resumeCallback = onResume
        diagramId = ""
        diagramNodeCount = 0
        initialContext = contextBefore

        val shouldTour = missedQuestions.size > 1
        tourActive = shouldTour
        tourBeat = 1
        tourTopic = "Quiz Mistake Review"
        currentTurnEnded = false
        currentTurnFinishedTour = false
        tickleDispatched = false
        turnAudioChunks = 0
        awaitingAudioSinceMs = SystemClock.elapsedRealtime()

        _state.value = QaUiState(
            isOpen = true,
            qaMode = "quiz_review",
            connectionState = "connecting",
            qaPhase = "thinking",
            visualMode = "quiz",
            quizQuestions = missedQuestions,
            focusedQuizStep = QaQuizFocusStep(missedQuestions.first().id, null),
            tourBeat = 1,
            isTourActive = shouldTour,
            hasAskedQuestion = true
        )

        val missedArr = JSONArray().apply { missedQuestions.forEach { put(missedQuestionToJson(it)) } }
        pendingTurns.add(
            JSONObject()
                .put("action", "qa_start_quiz_review")
                .put("missedQuestions", missedArr)
                .put("contextBefore", contextBefore)
        )

        startSyncLoop()
        scope.launch {
            val primary = createSocketSlot("PRIMARY")
            if (primary != null && isSessionActive) {
                activeSlot = primary
                ensureWarmStandby()
            }
        }
    }

    fun askQuestion(rawText: String, forceTour: Boolean = false, forceBookTour: Boolean = false) {
        val clean = rawText.trim()
        if (clean.isEmpty() || isBridging) return
        audioEngine.stopAndFlush()
        prevTurnTailAudioSec = 0.0
        synchronized(syncQueue) { syncQueue.clear() }
        transcriptBuf.clear()

        val st = _state.value
        val startBookTour = st.qaMode == "book_review" && (forceBookTour || forceTour)
        val startDiagTour = st.qaMode == "lecture_qa" && st.diagramAsset != null && forceTour
        val startTour = startBookTour || startDiagTour

        if (startBookTour) coveredBlocks.clear()
        else if (startDiagTour) coveredNodes.clear()

        tourActive = startTour
        tourBeat = if (startTour) 1 else 0
        tourTopic = clean
        currentTurnEnded = false
        currentTurnFinishedTour = false
        tickleDispatched = false
        turnAudioChunks = 0
        beatDrawnNodeId = null
        turnAutoNudged = false
        awaitingAudioSinceMs = SystemClock.elapsedRealtime()

        val historyArr = JSONArray().apply {
            st.messages.takeLast(6).forEach { m -> put(JSONObject().put("role", m.role).put("text", m.text)) }
        }

        _state.update {
            it.copy(
                liveTranscript = "",
                errorMsg = null,
                hasAskedQuestion = true,
                qaPhase = "thinking",
                isTourActive = startTour,
                tourBeat = tourBeat,
                visualMode = when {
                    it.qaMode == "book_review" -> "book"
                    it.qaMode == "lecture_qa" && it.diagramAsset != null -> "diagram"
                    else -> it.visualMode
                },
                messages = it.messages + QaMessageItem("u_${System.currentTimeMillis()}", "user", clean)
            )
        }

        val payload = JSONObject()
            .put("action", "qa_ask")
            .put("question", clean)
            .put("contextBefore", initialContext)
            .put("isDiagramTour", startDiagTour)
            .put("isBookTour", startBookTour)
        if (st.qaMode == "quiz_review") {
            payload.put("missedQuestions", JSONArray().apply { st.quizQuestions.forEach { put(missedQuestionToJson(it)) } })
        }
        if (historyArr.length() > 0) payload.put("history", historyArr)

        ensureWarmStandby()
        sendOrQueue(payload)
    }

    fun stopTour() {
        tourActive = false
        currentTurnEnded = false
        awaitingAudioSinceMs = null
        synchronized(syncQueue) { syncQueue.clear() }
        audioEngine.stopAndFlush()
        prevTurnTailAudioSec = 0.0
        _state.update { it.copy(isTourActive = false, qaPhase = "idle") }
        activeSlot?.ws?.send(JSONObject().put("action", "qa_interrupt").toString())
    }

    fun jumpToQuizQuestion(questionId: String) {
        if (_state.value.qaMode != "quiz_review" || isBridging) return
        audioEngine.stopAndFlush()
        prevTurnTailAudioSec = 0.0
        synchronized(syncQueue) { syncQueue.clear() }
        transcriptBuf.clear()
        tourActive = false
        currentTurnEnded = false
        currentTurnFinishedTour = false
        tickleDispatched = false
        turnAudioChunks = 0
        beatDrawnNodeId = questionId
        turnAutoNudged = false
        awaitingAudioSinceMs = SystemClock.elapsedRealtime()

        _state.update {
            it.copy(
                liveTranscript = "",
                errorMsg = null,
                isTourActive = false,
                focusedQuizStep = QaQuizFocusStep(questionId, null),
                qaPhase = "thinking"
            )
        }
        val missedArr = JSONArray().apply { _state.value.quizQuestions.forEach { put(missedQuestionToJson(it)) } }
        val histArr = JSONArray().apply {
            _state.value.messages.takeLast(4).forEach { m -> put(JSONObject().put("role", m.role).put("text", m.text)) }
        }
        val payload = JSONObject()
            .put("action", "qa_jump_quiz_question")
            .put("questionId", questionId)
            .put("missedQuestions", missedArr)
            .put("history", histArr)
        ensureWarmStandby()
        sendOrQueue(payload)
    }

    fun jumpToDiagramNode(nodeId: String?) {
        if (isBridging) return
        val clean = nodeId?.trim().orEmpty()
        if (clean.isEmpty()) {
            tourActive = false
            _state.update { it.copy(isTourActive = false, focusedNodeId = null, visualMode = "diagram") }
            return
        }
        audioEngine.stopAndFlush()
        prevTurnTailAudioSec = 0.0
        synchronized(syncQueue) { syncQueue.clear() }
        transcriptBuf.clear()
        tourActive = false
        currentTurnEnded = false
        currentTurnFinishedTour = false
        tickleDispatched = false
        turnAudioChunks = 0
        beatDrawnNodeId = clean
        turnAutoNudged = false
        awaitingAudioSinceMs = SystemClock.elapsedRealtime()

        _state.update {
            it.copy(
                liveTranscript = "",
                errorMsg = null,
                hasAskedQuestion = true,
                isTourActive = false,
                focusedNodeId = clean,
                visualMode = "diagram",
                qaPhase = "thinking"
            )
        }
        val histArr = JSONArray().apply {
            _state.value.messages.takeLast(4).forEach { m -> put(JSONObject().put("role", m.role).put("text", m.text)) }
        }
        sendOrQueue(JSONObject().put("action", "qa_jump_diagram_node").put("nodeId", clean).put("history", histArr))
        ensureWarmStandby()
    }

    fun jumpToBookBlock(blockIndex: Int?) {
        if (_state.value.qaMode != "book_review" || isBridging) return
        if (blockIndex == null) {
            tourActive = false
            _state.update { it.copy(isTourActive = false, focusedBookStep = null, visualMode = "book") }
            return
        }
        audioEngine.stopAndFlush()
        prevTurnTailAudioSec = 0.0
        synchronized(syncQueue) { syncQueue.clear() }
        transcriptBuf.clear()
        tourActive = false
        currentTurnEnded = false
        currentTurnFinishedTour = false
        tickleDispatched = false
        turnAudioChunks = 0
        beatDrawnNodeId = "block:$blockIndex"
        turnAutoNudged = false
        awaitingAudioSinceMs = SystemClock.elapsedRealtime()

        val pg = _state.value.bookAsset?.pageNumber ?: 1
        _state.update {
            it.copy(
                liveTranscript = "",
                errorMsg = null,
                hasAskedQuestion = true,
                isTourActive = false,
                focusedBookStep = QaBookFocusStep(pg, blockIndex),
                visualMode = "book",
                qaPhase = "thinking"
            )
        }
        val histArr = JSONArray().apply {
            _state.value.messages.takeLast(4).forEach { m -> put(JSONObject().put("role", m.role).put("text", m.text)) }
        }
        sendOrQueue(
            JSONObject()
                .put("action", "qa_jump_book_block")
                .put("blockIndex", blockIndex)
                .put("pageNumber", pg)
                .put("history", histArr)
        )
        ensureWarmStandby()
    }

    fun setVisualMode(mode: String) {
        _state.update { it.copy(visualMode = mode) }
    }

    fun retryConnection() {
        if (!isSessionActive) return
        consecutiveFailovers = 0
        _state.update { it.copy(errorMsg = null, connectionState = "connecting") }
        closeSlot(activeSlot, "Manual retry")
        activeSlot = null
        scope.launch {
            val primary = createSocketSlot("PRIMARY")
            if (primary != null && isSessionActive) activeSlot = primary
        }
    }

    fun finishAndResume(upcomingContext: String) {
        tourActive = false
        val st = _state.value
        val slot = activeSlot
        if (!st.hasAskedQuestion || slot == null || slot.closed || !slot.ready) {
            finalizeBridgeAndResume()
            return
        }
        audioEngine.stopAndFlush()
        prevTurnTailAudioSec = 0.0
        synchronized(syncQueue) { syncQueue.clear() }
        awaitingAudioSinceMs = null
        isBridging = true
        transcriptBuf.clear()

        closeSlot(standbySlot, "Bridging")
        standbySlot = null

        _state.update {
            it.copy(
                isOpen = false,
                isTourActive = false,
                liveTranscript = "",
                isStudioBridging = true,
                bridgeCaption = "",
                qaPhase = "bridging"
            )
        }

        slot.ws?.send(JSONObject().put("action", "qa_resume").put("upcomingContext", upcomingContext).toString())

        bridgeFallbackJob?.cancel()
        bridgeFallbackJob = scope.launch {
            delay(6000L)
            if (isBridging) finalizeBridgeAndResume()
        }
    }

    fun skipBridgeAndResume() {
        finalizeBridgeAndResume()
    }

    private fun sendOrQueue(payload: JSONObject) {
        val slot = activeSlot
        if (slot != null && !slot.closed && slot.ws != null) {
            slot.ws?.send(payload.toString())
        } else {
            pendingTurns.add(payload)
            if (_state.value.connectionState == "error") retryConnection()
        }
    }

    private fun missedQuestionToJson(q: MissedQuizQuestion): JSONObject =
        JSONObject()
            .put("id", q.id)
            .put("questionIndex", q.questionIndex)
            .put("type", q.type)
            .put("prompt", q.prompt)
            .put("selectedOptionId", q.selectedOptionId)
            .put("selectedOptionText", q.selectedOptionText)
            .put("correctOptionId", q.correctOptionId)
            .put("correctOptionText", q.correctOptionText)
            .put("explanation", q.explanation)
            .put("options", JSONArray().apply {
                q.options.forEach { o ->
                    put(
                        JSONObject()
                            .put("id", o.id)
                            .put("letter", o.letter)
                            .put("text", o.text)
                            .put("isCorrect", o.isCorrect)
                            .put("isUserChoice", o.isUserChoice)
                            .put("description", o.description)
                    )
                }
            })
}
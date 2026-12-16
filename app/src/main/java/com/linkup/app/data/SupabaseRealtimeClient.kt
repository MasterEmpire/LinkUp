package com.linkup.app.data

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

class SupabaseRealtimeClient(
    private val storage: SessionStorage,
    private val scope: CoroutineScope
) {
    private val http = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(0, TimeUnit.MILLISECONDS)
        .build()

    private val refSeq = AtomicInteger(1)
    private var ws: WebSocket? = null
    private var heartbeatJob: Job? = null
    private var activeUserId: String? = null
    private var isConnected = false

    private val _onlineUsers = MutableStateFlow<Set<String>>(emptySet())
    val onlineUsers: StateFlow<Set<String>> = _onlineUsers.asStateFlow()

    private val _presenceSynced = MutableStateFlow(false)
    val presenceSynced: StateFlow<Boolean> = _presenceSynced.asStateFlow()

    var onMessageInsert: ((JSONObject) -> Unit)? = null
    var onConversationUpdate: ((JSONObject) -> Unit)? = null
    var onMemberChange: ((String?, String?) -> Unit)? = null

    private var roomTopic: String? = null
    private var roomConvId: String? = null
    private var onRoomInsert: ((JSONObject) -> Unit)? = null
    private var onRoomUpdate: ((JSONObject) -> Unit)? = null
    private var onRoomDelete: ((String) -> Unit)? = null
    private var onRoomTyping: ((Set<String>) -> Unit)? = null
    private var onRoomMemberEvent: ((String, JSONObject) -> Unit)? = null
    private var onRoomConvUpdate: ((JSONObject) -> Unit)? = null
    private val roomPresenceMap = mutableMapOf<String, Boolean>()

    fun connect(userId: String) {
        if (activeUserId == userId && ws != null) return
        disconnect()
        activeUserId = userId

        val wsBase = LinkUpConfig.GATEWAY_BASE.replaceFirst("https://", "wss://").replaceFirst("http://", "ws://")
        val url = "$wsBase/realtime/v1/websocket?apikey=${LinkUpConfig.SUPABASE_ANON_KEY}&vsn=1.0.0"
        val req = Request.Builder().url(url).build()

        ws = http.newWebSocket(req, object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                isConnected = true
                startHeartbeat()
                val token = storage.loadSession()?.accessToken
                joinChatListChannel(webSocket, userId, token)
                joinPresenceChannel(webSocket, userId, token)
                roomConvId?.let { cid -> joinRoomChannel(webSocket, cid, token) }
            }

            override fun onMessage(webSocket: WebSocket, text: String) {
                handleFrame(text)
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                isConnected = false
                scheduleReconnect()
            }

            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                isConnected = false
            }
        })
    }

    fun disconnect() {
        heartbeatJob?.cancel()
        heartbeatJob = null
        activeUserId = null
        isConnected = false
        ws?.close(1000, "Sign out")
        ws = null
        _onlineUsers.value = emptySet()
        _presenceSynced.value = false
    }

    fun subscribeRoom(
        conversationId: String,
        onInsert: (JSONObject) -> Unit,
        onDelete: (String) -> Unit,
        onUpdate: (JSONObject) -> Unit = {},
        onTypingChanged: (Set<String>) -> Unit = {},
        onMemberChanged: (String, JSONObject) -> Unit = { _, _ -> },
        onConvUpdated: (JSONObject) -> Unit = {}
    ) {
        unsubscribeRoom()
        roomConvId = conversationId
        onRoomInsert = onInsert
        onRoomUpdate = onUpdate
        onRoomDelete = onDelete
        onRoomTyping = onTypingChanged
        onRoomMemberEvent = onMemberChanged
        onRoomConvUpdate = onConvUpdated
        roomPresenceMap.clear()
        val socket = ws ?: return
        if (isConnected) {
            joinRoomChannel(socket, conversationId, storage.loadSession()?.accessToken)
        }
    }

    fun sendRoomTyping(isTyping: Boolean) {
        val topic = roomTopic ?: return
        if (!isConnected) return
        sendFrame(
            topic,
            "presence",
            JSONObject()
                .put("type", "presence")
                .put("event", "track")
                .put("payload", JSONObject().put("isTyping", isTyping).put("updatedAt", System.currentTimeMillis()))
        )
    }

    fun unsubscribeRoom() {
        val topic = roomTopic
        roomTopic = null
        roomConvId = null
        onRoomInsert = null
        onRoomUpdate = null
        onRoomDelete = null
        onRoomTyping = null
        onRoomMemberEvent = null
        onRoomConvUpdate = null
        roomPresenceMap.clear()
        if (topic != null && isConnected) {
            sendFrame(topic, "phx_leave", JSONObject())
        }
    }

    private fun scheduleReconnect() {
        val uid = activeUserId ?: return
        scope.launch(Dispatchers.IO) {
            delay(4000L)
            if (activeUserId == uid && !isConnected) {
                ws = null
                connect(uid)
            }
        }
    }

    private fun startHeartbeat() {
        heartbeatJob?.cancel()
        heartbeatJob = scope.launch(Dispatchers.IO) {
            while (isConnected) {
                delay(25_000L)
                sendFrame("phoenix", "heartbeat", JSONObject())
            }
        }
    }

    private fun joinChatListChannel(socket: WebSocket, userId: String, token: String?) {
        val changes = JSONArray()
            .put(JSONObject().put("event", "INSERT").put("schema", "public").put("table", "messages"))
            .put(JSONObject().put("event", "*").put("schema", "public").put("table", "conversation_members").put("filter", "user_id=eq.$userId"))
            .put(JSONObject().put("event", "UPDATE").put("schema", "public").put("table", "conversations"))
        val payload = JSONObject().put("config", JSONObject().put("postgres_changes", changes))
        if (!token.isNullOrBlank()) payload.put("access_token", token)
        sendFrame("realtime:chat_list_$userId", "phx_join", payload, socket)
    }

    private fun joinPresenceChannel(socket: WebSocket, userId: String, token: String?) {
        val payload = JSONObject().put(
            "config",
            JSONObject().put("presence", JSONObject().put("key", userId))
        )
        if (!token.isNullOrBlank()) payload.put("access_token", token)
        sendFrame("realtime:global_presence", "phx_join", payload, socket)
        sendFrame(
            "realtime:global_presence",
            "presence",
            JSONObject()
                .put("type", "presence")
                .put("event", "track")
                .put("payload", JSONObject().put("online_at", System.currentTimeMillis().toString())),
            socket
        )
    }

    private fun joinRoomChannel(socket: WebSocket, conversationId: String, token: String?) {
        val topic = "realtime:room_$conversationId"
        roomTopic = topic
        val changes = JSONArray()
            .put(JSONObject().put("event", "*").put("schema", "public").put("table", "messages").put("filter", "conversation_id=eq.$conversationId"))
            .put(JSONObject().put("event", "*").put("schema", "public").put("table", "conversation_members").put("filter", "conversation_id=eq.$conversationId"))
            .put(JSONObject().put("event", "UPDATE").put("schema", "public").put("table", "conversations").put("filter", "id=eq.$conversationId"))
        val config = JSONObject().put("postgres_changes", changes)
        activeUserId?.let { uid -> config.put("presence", JSONObject().put("key", uid)) }
        val payload = JSONObject().put("config", config)
        if (!token.isNullOrBlank()) payload.put("access_token", token)
        sendFrame(topic, "phx_join", payload, socket)
        sendFrame(
            topic,
            "presence",
            JSONObject()
                .put("type", "presence")
                .put("event", "track")
                .put("payload", JSONObject().put("isTyping", false).put("updatedAt", System.currentTimeMillis())),
            socket
        )
    }

    private fun sendFrame(topic: String, event: String, payload: JSONObject, socket: WebSocket? = ws) {
        val frame = JSONObject()
            .put("topic", topic)
            .put("event", event)
            .put("payload", payload)
            .put("ref", refSeq.getAndIncrement().toString())
        socket?.send(frame.toString())
    }

    private fun parsePresenceTyping(obj: JSONObject?): Boolean {
        val metas = obj?.optJSONArray("metas") ?: return false
        var latestTs = -1L
        var typing = false
        for (i in 0 until metas.length()) {
            val m = metas.optJSONObject(i) ?: continue
            val ts = m.optLong("updatedAt", 0L)
            if (ts >= latestTs) {
                latestTs = ts
                typing = m.optBoolean("isTyping", false)
            }
        }
        return typing
    }

    private fun handleFrame(raw: String) {
        try {
            val frame = JSONObject(raw)
            val topic = frame.optString("topic", "")
            val event = frame.optString("event", "")
            val payload = frame.optJSONObject("payload") ?: return

            when (event) {
                "presence_state" -> {
                    if (topic == roomTopic) {
                        roomPresenceMap.clear()
                        payload.keys().forEach { uid ->
                            if (uid != activeUserId) {
                                roomPresenceMap[uid] = parsePresenceTyping(payload.optJSONObject(uid))
                            }
                        }
                        onRoomTyping?.invoke(roomPresenceMap.filterValues { it }.keys.toSet())
                    } else {
                        val keys = payload.keys().asSequence().toSet()
                        _onlineUsers.value = keys
                        _presenceSynced.value = true
                    }
                }
                "presence_diff" -> {
                    if (topic == roomTopic) {
                        payload.optJSONObject("joins")?.let { joins ->
                            joins.keys().forEach { uid ->
                                if (uid != activeUserId) {
                                    roomPresenceMap[uid] = parsePresenceTyping(joins.optJSONObject(uid))
                                }
                            }
                        }
                        payload.optJSONObject("leaves")?.keys()?.forEach { uid ->
                            roomPresenceMap.remove(uid)
                        }
                        onRoomTyping?.invoke(roomPresenceMap.filterValues { it }.keys.toSet())
                    } else {
                        val current = _onlineUsers.value.toMutableSet()
                        payload.optJSONObject("joins")?.keys()?.forEach { current.add(it) }
                        payload.optJSONObject("leaves")?.keys()?.forEach { current.remove(it) }
                        _onlineUsers.value = current
                        _presenceSynced.value = true
                    }
                }
                "postgres_changes" -> {
                    val data = payload.optJSONObject("data") ?: return
                    val table = data.optString("table", "")
                    val type = data.optString("type", "")
                    if (topic == roomTopic) {
                        when (table) {
                            "messages" -> when (type) {
                                "INSERT" -> data.optJSONObject("record")?.let { onRoomInsert?.invoke(it) }
                                "UPDATE" -> data.optJSONObject("record")?.let { onRoomUpdate?.invoke(it) }
                                "DELETE" -> data.optJSONObject("old_record")?.optString("id")?.takeIf { it.isNotBlank() }?.let { onRoomDelete?.invoke(it) }
                            }
                            "conversation_members" -> {
                                val rec = data.optJSONObject("record") ?: data.optJSONObject("old_record") ?: JSONObject()
                                onRoomMemberEvent?.invoke(type, rec)
                            }
                            "conversations" -> if (type == "UPDATE") data.optJSONObject("record")?.let { onRoomConvUpdate?.invoke(it) }
                        }
                        return
                    }
                    when (table) {
                        "messages" -> if (type == "INSERT") data.optJSONObject("record")?.let { onMessageInsert?.invoke(it) }
                        "conversations" -> if (type == "UPDATE") data.optJSONObject("record")?.let { onConversationUpdate?.invoke(it) }
                        "conversation_members" -> {
                            val rec = data.optJSONObject("record")
                            onMemberChange?.invoke(type, rec?.optString("conversation_id"))
                        }
                    }
                }
            }
        } catch (_: Exception) {
        }
    }
}
package com.linkup.app.data

import android.os.Build
import org.json.JSONObject

class DeviceSessionManager(
    private val supabase: SupabaseClient,
    private val storage: SessionStorage
) {
    fun getDeviceName(): String {
        val manufacturer = Build.MANUFACTURER?.trim().orEmpty()
        val model = Build.MODEL?.trim().orEmpty()
        val label = when {
            model.isBlank() -> "Android Phone"
            manufacturer.isNotBlank() && !model.startsWith(manufacturer, ignoreCase = true) ->
                "${manufacturer.replaceFirstChar { it.uppercase() }} $model"
            else -> model
        }
        return "$label (Android App)"
    }

    suspend fun syncDeviceSession(forceTransfer: Boolean = false): Result<DeviceSyncResult> {
        val params = JSONObject()
            .put("p_device_id", storage.getDeviceId())
            .put("p_device_type", "mobile")
            .put("p_device_name", getDeviceName())
            .put("p_force_transfer", forceTransfer)

        return supabase.rpcRaw("sync_device_session", params).mapCatching { body ->
            supabase.json.decodeFromString<DeviceSyncResult>(body)
        }
    }

    suspend fun heartbeatLease(): Result<HeartbeatResult> {
        val params = JSONObject().put("p_device_id", storage.getDeviceId())
        return supabase.rpcRaw("heartbeat_device_lease", params).mapCatching { body ->
            supabase.json.decodeFromString<HeartbeatResult>(body)
        }
    }

    suspend fun claimLease(): Result<Unit> {
        val params = JSONObject().put("p_device_id", storage.getDeviceId())
        return supabase.rpcRaw("claim_device_lease", params).map { Unit }
    }
}
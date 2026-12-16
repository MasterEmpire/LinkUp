package com.linkup.app.data

import android.util.Base64
import org.json.JSONObject
import java.security.MessageDigest
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

object BookShield {
    private const val SHIELD_SEED = "LinkUp-Book-Shield-2026"

    fun unpackIfNeeded(rawJson: String): String {
        val trimmed = rawJson.trim()
        if (!trimmed.startsWith("{")) return rawJson
        return try {
            val obj = JSONObject(trimmed)
            if (obj.optInt("_v", 0) != 1 || !obj.has("s") || !obj.has("n") || !obj.has("d")) {
                return rawJson
            }
            val saltBytes = Base64.decode(obj.getString("s"), Base64.DEFAULT)
            val ivBytes = Base64.decode(obj.getString("n"), Base64.DEFAULT)
            val cipherBytes = Base64.decode(obj.getString("d"), Base64.DEFAULT)

            val hexSalt = saltBytes.joinToString("") { "%02x".format(it) }
            val keyMaterial = "$SHIELD_SEED:$hexSalt".toByteArray(Charsets.UTF_8)
            val keyDigest = MessageDigest.getInstance("SHA-256").digest(keyMaterial)

            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(
                Cipher.DECRYPT_MODE,
                SecretKeySpec(keyDigest, "AES"),
                GCMParameterSpec(128, ivBytes)
            )
            String(cipher.doFinal(cipherBytes), Charsets.UTF_8)
        } catch (_: Exception) {
            rawJson
        }
    }
}
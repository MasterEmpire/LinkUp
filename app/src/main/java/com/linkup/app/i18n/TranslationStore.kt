package com.linkup.app.i18n

import android.content.Context
import com.linkup.app.R
import org.json.JSONObject

class TranslationStore(context: Context) {
    private val root: JSONObject = try {
        val raw = context.resources.openRawResource(R.raw.translations)
            .bufferedReader()
            .use { it.readText() }
        JSONObject(raw)
    } catch (e: Exception) {
        JSONObject()
    }

    fun t(
        lang: String,
        key: String,
        sex: String? = null,
        fallback: String = key
    ): String {
        val activeLang = if (root.has(lang)) lang else "en"
        val dict = root.optJSONObject(activeLang) ?: root.optJSONObject("en") ?: return fallback
        if (!dict.has(key)) {
            val enDict = root.optJSONObject("en")
            if (enDict != null && enDict.has(key)) {
                return resolveValue(enDict, key, sex, fallback)
            }
            return fallback
        }
        return resolveValue(dict, key, sex, fallback)
    }

    private fun resolveValue(
        dict: JSONObject,
        key: String,
        sex: String?,
        fallback: String
    ): String {
        val obj = dict.optJSONObject(key)
        if (obj != null) {
            val resolvedSex = if (sex == "male" || sex == "female") sex else "polite"
            return obj.optString(resolvedSex).takeIf { it.isNotEmpty() }
                ?: obj.optString("polite").takeIf { it.isNotEmpty() }
                ?: obj.optString("male").takeIf { it.isNotEmpty() }
                ?: fallback
        }
        return dict.optString(key).takeIf { it.isNotEmpty() } ?: fallback
    }
}
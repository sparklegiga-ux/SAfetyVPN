package com.safetyaza.vpn.data

import android.content.Context
import com.safetyaza.vpn.model.VlessConfig
import org.json.JSONArray

class ConfigStorage(context: Context) {

    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val lock = Any()

    fun loadProfiles(): List<VlessConfig> = synchronized(lock) {
        val raw = prefs.getString(KEY_PROFILES, null) ?: return emptyList()
        return runCatching {
            val array = JSONArray(raw)
            buildList {
                for (i in 0 until array.length()) {
                    add(VlessConfig.fromJson(array.getJSONObject(i)))
                }
            }
        }.getOrDefault(emptyList())
    }

    fun saveProfiles(profiles: List<VlessConfig>) = synchronized(lock) {
        val array = JSONArray()
        profiles.forEach { array.put(it.toJson()) }
        prefs.edit().putString(KEY_PROFILES, array.toString()).apply()
    }

    fun getActiveProfileId(): String? = synchronized(lock) {
        prefs.getString(KEY_ACTIVE_PROFILE_ID, null)
    }

    fun setActiveProfileId(id: String?) = synchronized(lock) {
        prefs.edit().putString(KEY_ACTIVE_PROFILE_ID, id).apply()
    }

    fun getActiveProfile(): VlessConfig? = synchronized(lock) {
        val profiles = loadProfiles()
        val activeId = getActiveProfileId()
        profiles.firstOrNull { it.id == activeId } ?: profiles.firstOrNull()
    }

    fun getSubscriptionUrl(): String? = synchronized(lock) {
        prefs.getString(KEY_SUBSCRIPTION_URL, null)
    }

    fun saveSubscriptionUrl(url: String?) = synchronized(lock) {
        prefs.edit().putString(KEY_SUBSCRIPTION_URL, url).apply()
    }

    fun clearAll() = synchronized(lock) {
        prefs.edit().clear().apply()
    }

    companion object {
        private const val PREFS_NAME = "safetyaza_prefs"
        private const val KEY_PROFILES = "profiles_json"
        private const val KEY_ACTIVE_PROFILE_ID = "active_profile_id"
        private const val KEY_SUBSCRIPTION_URL = "subscription_url"
    }
}

package com.gharledger.app.data

import android.content.Context
import com.gharledger.app.sync.FirebaseConfig
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Small key-value settings stored privately on the phone. */
class Prefs(context: Context) {
    private val sp = context.getSharedPreferences("ghar_ledger_prefs", Context.MODE_PRIVATE)

    private val _themeMode = MutableStateFlow(sp.getString(K_THEME, "system") ?: "system")
    val themeMode: StateFlow<String> = _themeMode.asStateFlow()

    private val _displayName = MutableStateFlow(sp.getString(K_NAME, "") ?: "")
    val displayName: StateFlow<String> = _displayName.asStateFlow()

    fun setThemeMode(mode: String) {
        sp.edit().putString(K_THEME, mode).apply()
        _themeMode.value = mode
    }

    fun setDisplayName(name: String) {
        sp.edit().putString(K_NAME, name.trim()).apply()
        _displayName.value = name.trim()
    }

    var firebaseConfig: FirebaseConfig?
        get() {
            val a = sp.getString(K_FB_KEY, null)
            val b = sp.getString(K_FB_APP, null)
            val c = sp.getString(K_FB_PROJECT, null)
            return if (a.isNullOrBlank() || b.isNullOrBlank() || c.isNullOrBlank()) null else FirebaseConfig(a, b, c)
        }
        set(value) {
            val e = sp.edit()
            if (value == null) {
                e.remove(K_FB_KEY).remove(K_FB_APP).remove(K_FB_PROJECT)
            } else {
                e.putString(K_FB_KEY, value.apiKey).putString(K_FB_APP, value.appId)
                    .putString(K_FB_PROJECT, value.projectId)
            }
            e.apply()
        }

    var householdId: String?
        get() = sp.getString(K_HOUSEHOLD, null)
        set(v) = sp.edit().putString(K_HOUSEHOLD, v).apply()

    var householdName: String?
        get() = sp.getString(K_HOUSEHOLD_NAME, null)
        set(v) = sp.edit().putString(K_HOUSEHOLD_NAME, v).apply()

    var userId: String?
        get() = sp.getString(K_UID, null)
        set(v) = sp.edit().putString(K_UID, v).apply()

    var lastSyncAt: Long
        get() = sp.getLong(K_LAST_SYNC, 0L)
        set(v) = sp.edit().putLong(K_LAST_SYNC, v).apply()

    private companion object {
        const val K_THEME = "theme_mode"
        const val K_NAME = "display_name"
        const val K_FB_KEY = "fb_api_key"
        const val K_FB_APP = "fb_app_id"
        const val K_FB_PROJECT = "fb_project_id"
        const val K_HOUSEHOLD = "household_id"
        const val K_HOUSEHOLD_NAME = "household_name"
        const val K_UID = "user_id"
        const val K_LAST_SYNC = "last_sync_at"
    }
}

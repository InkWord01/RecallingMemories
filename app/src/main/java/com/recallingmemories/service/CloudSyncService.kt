package com.recallingmemories.service

import android.content.Context
import android.content.SharedPreferences
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class CloudSyncService @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val prefs: SharedPreferences by lazy {
        context.getSharedPreferences("recalling_memories_prefs", Context.MODE_PRIVATE)
    }

    companion object {
        private const val KEY_CLOUD_SYNC_ENABLED = "cloud_sync_enabled"
        private const val KEY_CLOUD_SYNC_AGREED = "cloud_sync_agreed"
        private const val KEY_INCLUDE_MEDIA = "cloud_sync_include_media"
    }

    val isEnabled: Boolean
        get() = prefs.getBoolean(KEY_CLOUD_SYNC_ENABLED, false)

    val includeMedia: Boolean
        get() = prefs.getBoolean(KEY_INCLUDE_MEDIA, false)

    val hasAgreed: Boolean
        get() = prefs.contains(KEY_CLOUD_SYNC_AGREED)

    fun setEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_CLOUD_SYNC_ENABLED, enabled).apply()
    }

    fun setIncludeMedia(value: Boolean) {
        prefs.edit().putBoolean(KEY_INCLUDE_MEDIA, value).apply()
    }

    fun recordAgreement() {
        prefs.edit().putLong(KEY_CLOUD_SYNC_AGREED, System.currentTimeMillis()).apply()
    }

    fun revokeAgreement() {
        prefs.edit().remove(KEY_CLOUD_SYNC_AGREED).apply()
        setEnabled(false)
    }
}

package com.recallingmemories.service

import android.content.Context
import android.content.SharedPreferences
import com.recallingmemories.domain.model.WebDavConfig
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
        private const val KEY_WEBDAV_URL = "cloud_sync_webdav_url"
        private const val KEY_WEBDAV_USER = "cloud_sync_webdav_user"
        private const val KEY_WEBDAV_PASSWORD_ENC = "cloud_sync_webdav_password_enc"
    }

    val isEnabled: Boolean
        get() = prefs.getBoolean(KEY_CLOUD_SYNC_ENABLED, false)

    val includeMedia: Boolean
        get() = prefs.getBoolean(KEY_INCLUDE_MEDIA, false)

    val hasAgreed: Boolean
        get() = prefs.contains(KEY_CLOUD_SYNC_AGREED)

    val serverUrl: String
        get() = prefs.getString(KEY_WEBDAV_URL, "").orEmpty()

    val username: String
        get() = prefs.getString(KEY_WEBDAV_USER, "").orEmpty()

    val hasStoredPassword: Boolean
        get() = !prefs.getString(KEY_WEBDAV_PASSWORD_ENC, null).isNullOrBlank()

    fun setEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_CLOUD_SYNC_ENABLED, enabled).apply()
    }

    fun setIncludeMedia(value: Boolean) {
        prefs.edit().putBoolean(KEY_INCLUDE_MEDIA, value).apply()
    }

    fun recordAgreement() {
        prefs.edit().putLong(KEY_CLOUD_SYNC_AGREED, System.currentTimeMillis()).apply()
    }

    /** 保存 WebDAV 配置；应用密码经 Android Keystore 加密后落盘。返回是否保存成功。 */
    fun saveWebDavConfig(serverUrl: String, username: String, password: String): Boolean {
        val encrypted = DeviceSecretCipher.encrypt(password) ?: return false
        return prefs.edit()
            .putString(KEY_WEBDAV_URL, serverUrl.trim())
            .putString(KEY_WEBDAV_USER, username.trim())
            .putString(KEY_WEBDAV_PASSWORD_ENC, encrypted)
            .commit()
    }

    /** 读取完整配置；密码解密失败时返回 null，提示用户重新填写。 */
    fun loadWebDavConfig(): WebDavConfig? {
        val url = serverUrl
        val user = username
        val encrypted = prefs.getString(KEY_WEBDAV_PASSWORD_ENC, null)
        val password = DeviceSecretCipher.decrypt(encrypted)
        if (url.isBlank() || user.isBlank() || password.isNullOrBlank()) return null
        return WebDavConfig(serverUrl = url, username = user, password = password)
    }

    fun clearWebDavConfig() {
        prefs.edit()
            .remove(KEY_WEBDAV_URL)
            .remove(KEY_WEBDAV_USER)
            .remove(KEY_WEBDAV_PASSWORD_ENC)
            .apply()
    }

    fun revokeAgreement() {
        prefs.edit()
            .remove(KEY_CLOUD_SYNC_AGREED)
            .putBoolean(KEY_CLOUD_SYNC_ENABLED, false)
            .remove(KEY_WEBDAV_URL)
            .remove(KEY_WEBDAV_USER)
            .remove(KEY_WEBDAV_PASSWORD_ENC)
            .apply()
    }
}

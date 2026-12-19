package com.recallingmemories.service

import android.content.Context
import androidx.biometric.BiometricManager
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

/** 应用锁配置快照，供设置页与主界面观察。 */
data class AppLockConfig(
    val enabled: Boolean = false,
    val bioEnabled: Boolean = false,
    val autoLockDelayMs: Long = 0L,
    val hideRecentPreview: Boolean = false,
    val passwordLength: Int = 4
)

sealed interface PasswordVerifyResult {
    data object Success : PasswordVerifyResult
    data class Wrong(val remainingAttempts: Int) : PasswordVerifyResult
    data class LockedOut(val remainingMs: Long) : PasswordVerifyResult
    data object Disabled : PasswordVerifyResult
}

/**
 * 应用锁：开启后冷启动或从后台超时返回时需验证生物识别或应用内数字密码。
 * 密码仅保存 PBKDF2 哈希与随机盐；连续输错 5 次冷却 30 秒，失败计数持久化。
 */
@Singleton
class AppLockService @Inject constructor(
    @ApplicationContext private val context: Context
) {
    companion object {
        private const val PREFS = "app_lock_prefs"
        private const val KEY_ENABLED = "enabled"
        private const val KEY_PASSWORD_HASH = "password_hash"
        private const val KEY_PASSWORD_SALT = "password_salt"
        private const val KEY_ITERATIONS = "password_iterations"
        private const val KEY_PASSWORD_LENGTH = "password_length"
        private const val KEY_BIO_ENABLED = "bio_enabled"
        private const val KEY_AUTO_LOCK_MS = "auto_lock_delay_ms"
        private const val KEY_HIDE_RECENT = "hide_recent_preview"
        private const val KEY_FAILED_ATTEMPTS = "failed_attempts"
        private const val KEY_LOCKOUT_UNTIL = "lockout_until"

        const val MAX_FAILED_ATTEMPTS = 5
        const val LOCKOUT_DURATION_MS = 30_000L

        val AUTO_LOCK_OPTIONS = listOf(
            0L to "立即",
            60_000L to "1 分钟后",
            300_000L to "5 分钟后"
        )
        private val ALLOWED_DELAYS = AUTO_LOCK_OPTIONS.map { it.first }.toSet()

        fun autoLockLabel(delayMs: Long): String =
            AUTO_LOCK_OPTIONS.firstOrNull { it.first == delayMs }?.second ?: "立即"
    }

    private val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    private val _config = MutableStateFlow(readConfig())
    val config: StateFlow<AppLockConfig> = _config.asStateFlow()

    fun isEnabled(): Boolean = _config.value.enabled

    fun isBiometricAvailable(): Boolean = runCatching {
        BiometricManager.from(context)
            .canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_WEAK) ==
            BiometricManager.BIOMETRIC_SUCCESS
    }.getOrDefault(false)

    /** 首次开启：校验密码格式、生成随机盐与哈希并启用应用锁（设备支持生物识别时默认勾选）。 */
    suspend fun enable(password: String): Boolean {
        if (!AppLockPassword.isValidPassword(password)) return false
        val bioAvailable = isBiometricAvailable()
        return withContext(Dispatchers.Default) {
            val salt = AppLockPassword.generateSalt()
            val hash = AppLockPassword.hash(password, salt)
            val committed = prefs.edit()
                .clear()
                .putBoolean(KEY_ENABLED, true)
                .putString(KEY_PASSWORD_HASH, hash)
                .putString(KEY_PASSWORD_SALT, salt.toHex())
                .putInt(KEY_ITERATIONS, AppLockPassword.DEFAULT_ITERATIONS)
                .putInt(KEY_PASSWORD_LENGTH, password.length)
                .putBoolean(KEY_BIO_ENABLED, bioAvailable)
                .putLong(KEY_AUTO_LOCK_MS, 0L)
                .putBoolean(KEY_HIDE_RECENT, false)
                .putInt(KEY_FAILED_ATTEMPTS, 0)
                .remove(KEY_LOCKOUT_UNTIL)
                .commit()
            if (committed) publish()
            committed
        }
    }

    suspend fun changePassword(newPassword: String): Boolean {
        if (!AppLockPassword.isValidPassword(newPassword)) return false
        if (!_config.value.enabled) return false
        return withContext(Dispatchers.Default) {
            val salt = AppLockPassword.generateSalt()
            val hash = AppLockPassword.hash(newPassword, salt)
            val committed = prefs.edit()
                .putString(KEY_PASSWORD_HASH, hash)
                .putString(KEY_PASSWORD_SALT, salt.toHex())
                .putInt(KEY_ITERATIONS, AppLockPassword.DEFAULT_ITERATIONS)
                .putInt(KEY_PASSWORD_LENGTH, newPassword.length)
                .putInt(KEY_FAILED_ATTEMPTS, 0)
                .remove(KEY_LOCKOUT_UNTIL)
                .commit()
            if (committed) publish()
            committed
        }
    }

    fun disable() {
        prefs.edit().clear().commit()
        publish()
    }

    /**
     * 校验应用密码，带持久化失败计数与 30 秒冷却。
     * 成功时清空失败计数；第 5 次失败时返回 [PasswordVerifyResult.LockedOut]。
     */
    suspend fun verifyPassword(input: String): PasswordVerifyResult = withContext(Dispatchers.Default) {
        if (!readConfig().enabled) return@withContext PasswordVerifyResult.Disabled
        val now = System.currentTimeMillis()
        val lockoutUntil = prefs.getLong(KEY_LOCKOUT_UNTIL, 0L)
        if (lockoutUntil > now) {
            return@withContext PasswordVerifyResult.LockedOut(lockoutUntil - now)
        }
        if (lockoutUntil != 0L) {
            prefs.edit().remove(KEY_LOCKOUT_UNTIL).remove(KEY_FAILED_ATTEMPTS).commit()
        }

        val saltHex = prefs.getString(KEY_PASSWORD_SALT, null)
        val expectedHash = prefs.getString(KEY_PASSWORD_HASH, null)
        if (saltHex.isNullOrBlank() || expectedHash.isNullOrBlank()) {
            return@withContext PasswordVerifyResult.Disabled
        }
        val iterations = prefs.getInt(KEY_ITERATIONS, AppLockPassword.DEFAULT_ITERATIONS)
        if (AppLockPassword.verify(input, saltHex, expectedHash, iterations)) {
            recordVerificationSuccess()
            PasswordVerifyResult.Success
        } else {
            val failed = prefs.getInt(KEY_FAILED_ATTEMPTS, 0) + 1
            if (failed >= MAX_FAILED_ATTEMPTS) {
                val until = now + LOCKOUT_DURATION_MS
                prefs.edit()
                    .putInt(KEY_FAILED_ATTEMPTS, 0)
                    .putLong(KEY_LOCKOUT_UNTIL, until)
                    .commit()
                PasswordVerifyResult.LockedOut(LOCKOUT_DURATION_MS)
            } else {
                prefs.edit().putInt(KEY_FAILED_ATTEMPTS, failed).commit()
                PasswordVerifyResult.Wrong(MAX_FAILED_ATTEMPTS - failed)
            }
        }
    }

    fun lockoutRemainingMs(): Long {
        val until = prefs.getLong(KEY_LOCKOUT_UNTIL, 0L)
        val remaining = until - System.currentTimeMillis()
        return if (remaining > 0) remaining else 0L
    }

    fun recordVerificationSuccess() {
        prefs.edit()
            .remove(KEY_FAILED_ATTEMPTS)
            .remove(KEY_LOCKOUT_UNTIL)
            .commit()
    }

    fun setBiometricEnabled(enabled: Boolean): Boolean {
        if (!_config.value.enabled) return false
        if (enabled && !isBiometricAvailable()) return false
        val committed = prefs.edit().putBoolean(KEY_BIO_ENABLED, enabled).commit()
        if (committed) publish()
        return committed
    }

    fun setAutoLockDelay(delayMs: Long): Boolean {
        if (!_config.value.enabled) return false
        if (delayMs !in ALLOWED_DELAYS) return false
        val committed = prefs.edit().putLong(KEY_AUTO_LOCK_MS, delayMs).commit()
        if (committed) publish()
        return committed
    }

    fun setHideRecentPreview(enabled: Boolean): Boolean {
        if (!_config.value.enabled) return false
        val committed = prefs.edit().putBoolean(KEY_HIDE_RECENT, enabled).commit()
        if (committed) publish()
        return committed
    }

    private fun publish() {
        _config.value = readConfig()
    }

    private fun readConfig(): AppLockConfig {
        val enabled = prefs.getBoolean(KEY_ENABLED, false) &&
            !prefs.getString(KEY_PASSWORD_HASH, null).isNullOrBlank()
        val delay = prefs.getLong(KEY_AUTO_LOCK_MS, 0L).let { if (it in ALLOWED_DELAYS) it else 0L }
        return AppLockConfig(
            enabled = enabled,
            bioEnabled = enabled && prefs.getBoolean(KEY_BIO_ENABLED, false),
            autoLockDelayMs = delay,
            hideRecentPreview = enabled && prefs.getBoolean(KEY_HIDE_RECENT, false),
            passwordLength = prefs.getInt(KEY_PASSWORD_LENGTH, AppLockPassword.MIN_LENGTH)
                .coerceIn(AppLockPassword.MIN_LENGTH, AppLockPassword.MAX_LENGTH)
        )
    }

    private fun ByteArray.toHex(): String = joinToString("") { "%02x".format(it) }
}
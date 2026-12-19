package com.recallingmemories.service

import android.content.Context
import android.content.SharedPreferences
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/** 检查更新的本地偏好：启动时检查默认关闭，并记录已提醒过的版本避免重复通知。 */
@Singleton
class UpdateSettingsService @Inject constructor(
    @ApplicationContext context: Context
) {
    private val prefs: SharedPreferences by lazy {
        context.getSharedPreferences("update_prefs", Context.MODE_PRIVATE)
    }

    var checkOnStart: Boolean
        get() = prefs.getBoolean(KEY_CHECK_ON_START, false)
        set(value) {
            prefs.edit().putBoolean(KEY_CHECK_ON_START, value).apply()
        }

    var lastNotifiedVersionCode: Int
        get() = prefs.getInt(KEY_LAST_NOTIFIED_CODE, 0)
        set(value) {
            prefs.edit().putInt(KEY_LAST_NOTIFIED_CODE, value).apply()
        }

    var lastNotifiedVersionName: String?
        get() = prefs.getString(KEY_LAST_NOTIFIED_NAME, null)
        set(value) {
            prefs.edit().putString(KEY_LAST_NOTIFIED_NAME, value).apply()
        }

    companion object {
        private const val KEY_CHECK_ON_START = "check_on_start"
        private const val KEY_LAST_NOTIFIED_CODE = "last_notified_version_code"
        private const val KEY_LAST_NOTIFIED_NAME = "last_notified_version_name"
    }
}

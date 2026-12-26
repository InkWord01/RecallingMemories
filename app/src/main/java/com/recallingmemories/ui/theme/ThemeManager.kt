package com.recallingmemories.ui.theme

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class AppTheme(val displayName: String, val description: String) {
    FRESH("纸墨", "暖纸墨色，琥珀点睛"),
    WARM("暖阳", "陶土暖橙，温润纸面"),
    SAKURA("樱花粉", "梅子玫瑰，柔和纸面"),
    MINT("薄荷绿", "松烟墨绿，清透纸面"),
    NIGHT("深邃夜", "墨蓝夜色，沉静专注"),
    GLACIER("冰川蓝", "钢蓝清冷，纸面利落"),
    CHOCO("巧克力", "可可棕调，复古纸感"),
    SUNSET("日落橙", "余烬暖橙，纸上黄昏"),
    NIGHT_GOLD("暗夜金", "暖黑纸面，金色点睛")
}

/** 当前主题是否为深色主题，用于决定状态栏/导航栏图标的明暗。 */
fun isDarkTheme(theme: AppTheme): Boolean = when (theme) {
    AppTheme.NIGHT, AppTheme.NIGHT_GOLD -> true
    else -> false
}

object ThemeManager {
    private const val PREFS_NAME = "theme_prefs"
    private const val KEY_THEME = "current_theme"

    private val _currentTheme = MutableStateFlow(AppTheme.FRESH)
    val currentTheme: StateFlow<AppTheme> = _currentTheme.asStateFlow()

    fun init(context: Context) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val themeName = prefs.getString(KEY_THEME, AppTheme.FRESH.name)
        _currentTheme.value = try {
            AppTheme.valueOf(themeName ?: AppTheme.FRESH.name)
        } catch (e: Exception) {
            AppTheme.FRESH
        }
    }

    fun setTheme(context: Context, theme: AppTheme) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putString(KEY_THEME, theme.name).apply()
        _currentTheme.value = theme
    }
}
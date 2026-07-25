package com.recallingmemories.ui.theme

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class AppTheme(val displayName: String, val description: String) {
    FRESH("小清新", "清新淡雅，舒适自然"),
    WARM("暖阳", "温暖柔和，如沐春风"),
    SAKURA("樱花粉", "浪漫粉嫩，甜美可人"),
    MINT("薄荷绿", "清爽自然，生机盎然"),
    NIGHT("深邃夜", "沉浸深邃，专注创作"),
    GLACIER("冰川蓝", "冷静理智，清澈透明"),
    CHOCO("巧克力", "醇厚温暖，复古优雅"),
    SUNSET("日落橙", "热情活力，充满能量"),
    NIGHT_GOLD("暗夜金", "深邃金色，沉稳典雅")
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
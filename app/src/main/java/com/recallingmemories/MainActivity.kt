package com.recallingmemories

import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.recallingmemories.ui.navigation.AppNavGraph
import com.recallingmemories.ui.theme.AppTheme
import com.recallingmemories.ui.theme.RecappTheme
import com.recallingmemories.ui.theme.ThemeManager
import com.recallingmemories.ui.theme.isDarkTheme
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.flow.MutableStateFlow

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    private val currentIntent = MutableStateFlow<Intent?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        val app = application as App
        // 必须在 super.onCreate 前安装 SplashScreen：否则 Activity 主题停在上面的
        // Theme.RecallingMemories.Splash（含忆字图标），首帧 Compose 渲染「拾忆」标题时
        // 会与残留的 Splash 图标叠加，出现「两次拾忆」的视觉错位。
        val splashScreen = installSplashScreen()
        // 待恢复备份替换 DB/附件期间停留启动页，等后台恢复流程完成后再渲染业务内容。
        splashScreen.setKeepOnScreenCondition { !app.restoreCompleted.value }
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        currentIntent.value = intent

        // 适配 Realme UI 7.0 挖孔屏/刘海屏
        setupDisplayCutout()

        setContent {
            val restoreCompleted by app.restoreCompleted.collectAsState()
            val activeIntent by currentIntent.collectAsState()
            // ThemeManager 已在 App.onCreate 初始化，这里只读取当前主题。
            val currentTheme by ThemeManager.currentTheme.collectAsState()
            RecappTheme {
                val view = LocalView.current
                val color = MaterialTheme.colorScheme.background
                val dark = isDarkTheme(currentTheme)

                SideEffect {
                    val window = (view.context as? ComponentActivity)?.window
                    window?.let {
                        // 状态栏/导航栏/window 背景统一跟随主题背景色，消除 edge-to-edge 下的白条
                        it.statusBarColor = color.toArgb()
                        it.navigationBarColor = color.toArgb()
                        it.decorView.setBackgroundColor(color.toArgb())

                        // 状态栏/导航栏图标明暗随主题切换：
                        // 浅色主题用深色图标，深色主题用浅色图标，避免在
                        // 真我 UI 7.0 浅色背景下看不清状态栏图标。
                        val controller = WindowInsetsControllerCompat(it, view)
                        controller.isAppearanceLightStatusBars = !dark
                        controller.isAppearanceLightNavigationBars = !dark
                    }
                }

                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    if (restoreCompleted) {
                        AppNavGraph(intent = activeIntent ?: intent)
                    }
                }
            }
        }
    }

    /**
     * 适配 Realme UI 7.0 的 Display Cutout (挖孔屏/刘海屏)
     * 确保内容可以延伸到挖孔区域
     */
    private fun setupDisplayCutout() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            window.attributes.layoutInDisplayCutoutMode =
                android.view.WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        currentIntent.value = intent
    }
}

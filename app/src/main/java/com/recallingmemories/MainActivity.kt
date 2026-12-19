package com.recallingmemories

import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.view.WindowManager
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.core.content.ContextCompat
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.fragment.app.FragmentActivity
import com.recallingmemories.service.AppLockConfig
import com.recallingmemories.service.AppLockService
import com.recallingmemories.ui.lock.AppLockScreen
import com.recallingmemories.ui.navigation.AppNavGraph
import com.recallingmemories.ui.theme.RecappTheme
import com.recallingmemories.ui.theme.ThemeManager
import com.recallingmemories.ui.theme.isDarkTheme
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.flow.MutableStateFlow
import javax.inject.Inject

/** 携带递增事件号的 Intent：即使连续两次深链内容相同，也能重新触发导航/模板带入。 */
data class NavIntentEvent(val eventId: Long, val intent: Intent?)

@AndroidEntryPoint
class MainActivity : FragmentActivity() {
    @Inject
    lateinit var appLockService: AppLockService

    private val currentIntent = MutableStateFlow(NavIntentEvent(0L, null))
    private var intentEventSeq = 0L
    private val lockedState = MutableStateFlow(false)
    private var backgroundAtElapsed = 0L

    private var biometricPrompt: BiometricPrompt? = null
    private var biometricCallback: ((Boolean) -> Unit)? = null
    private var biometricInFlight = false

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
        // Hilt 字段注入在 super.onCreate 中完成，此后才能读取应用锁配置。
        lockedState.value = appLockService.isEnabled()
        applySecureFlag(appLockService.config.value)
        currentIntent.value = NavIntentEvent(intentEventSeq, intent)

        // 适配 Realme UI 7.0 挖孔屏/刘海屏
        setupDisplayCutout()

        setContent {
            val restoreCompleted by app.restoreCompleted.collectAsState()
            val activeIntentEvent by currentIntent.collectAsState()
            val activeIntent = activeIntentEvent.intent
            val locked by lockedState.collectAsState()
            val lockConfig by appLockService.config.collectAsState()
            // ThemeManager 已在 App.onCreate 初始化，这里只读取当前主题。
            val currentTheme by ThemeManager.currentTheme.collectAsState()
            val biometricAvailable = remember(locked, lockConfig.enabled) {
                if (locked) {
                    runCatching { appLockService.isBiometricAvailable() }.getOrDefault(false)
                } else {
                    false
                }
            }
            RecappTheme {
                val view = LocalView.current
                val color = MaterialTheme.colorScheme.background
                val dark = isDarkTheme(currentTheme)

                SideEffect {
                    val window = (view.context as? FragmentActivity)?.window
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
                    applySecureFlag(lockConfig)
                }

                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    if (restoreCompleted) {
                        if (locked) {
                            AppLockScreen(
                                passwordLength = lockConfig.passwordLength,
                                biometricEnabled = lockConfig.bioEnabled && biometricAvailable,
                                lockoutRemainingMs = { appLockService.lockoutRemainingMs() },
                                onBiometricUnlock = { callback -> requestBiometricUnlock(callback) },
                                verifyPassword = { input -> appLockService.verifyPassword(input) },
                                onUnlockSuccess = {
                                    backgroundAtElapsed = 0L
                                    lockedState.value = false
                                }
                            )
                        } else {
                            AppNavGraph(
                                intent = activeIntent ?: intent,
                                intentEventId = activeIntentEvent.eventId
                            )
                        }
                    }
                }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        if (appLockService.isEnabled() && !lockedState.value && backgroundAtElapsed > 0L) {
            val delayMs = appLockService.config.value.autoLockDelayMs
            val elapsed = SystemClock.elapsedRealtime() - backgroundAtElapsed
            if (elapsed >= delayMs) {
                lockedState.value = true
            }
            backgroundAtElapsed = 0L
        } else if (backgroundAtElapsed > 0L) {
            backgroundAtElapsed = 0L
        }
    }

    override fun onStop() {
        super.onStop()
        if (!isChangingConfigurations &&
            appLockService.isEnabled() &&
            !lockedState.value
        ) {
            backgroundAtElapsed = SystemClock.elapsedRealtime()
        }
    }

    private fun applySecureFlag(config: AppLockConfig) {
        window?.let { window ->
            if (config.enabled && config.hideRecentPreview) {
                window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
            } else {
                window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
            }
        }
    }

    private fun requestBiometricUnlock(onResult: (Boolean) -> Unit) {
        if (biometricInFlight) {
            onResult(false)
            return
        }
        if (!appLockService.isEnabled() ||
            !appLockService.config.value.bioEnabled ||
            !appLockService.isBiometricAvailable()
        ) {
            onResult(false)
            return
        }
        biometricInFlight = true
        biometricCallback = { success ->
            if (success) {
                appLockService.recordVerificationSuccess()
            }
            onResult(success)
        }
        val prompt = biometricPrompt ?: BiometricPrompt(
            this,
            ContextCompat.getMainExecutor(this),
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    biometricInFlight = false
                    val callback = biometricCallback
                    biometricCallback = null
                    callback?.invoke(true)
                }

                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                    biometricInFlight = false
                    val callback = biometricCallback
                    biometricCallback = null
                    callback?.invoke(false)
                }

                override fun onAuthenticationFailed() {
                    // 系统会保持验证框并提示重试，不在这里结束流程。
                }
            }
        ).also { biometricPrompt = it }

        val promptInfo = BiometricPrompt.PromptInfo.Builder()
            .setTitle("验证身份")
            .setSubtitle("验证后即可查看你的记忆")
            .setNegativeButtonText("使用应用密码")
            .setAllowedAuthenticators(BiometricManager.Authenticators.BIOMETRIC_WEAK)
            .setConfirmationRequired(false)
            .build()
        runCatching {
            prompt.authenticate(promptInfo)
        }.onFailure {
            biometricInFlight = false
            val callback = biometricCallback
            biometricCallback = null
            callback?.invoke(false)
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
        intentEventSeq += 1
        currentIntent.value = NavIntentEvent(intentEventSeq, intent)
    }
}
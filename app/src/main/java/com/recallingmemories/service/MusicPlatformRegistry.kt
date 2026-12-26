package com.recallingmemories.service

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import com.recallingmemories.domain.model.MemoryMusic
import com.recallingmemories.domain.model.MusicPlatform

/**
 * 四家音乐 App 的安装检测与外部跳转。
 *
 * 不调用非公开接口，也不在 App 内播放/下载歌曲：打开对应 App 前把「歌名 歌手」复制到剪贴板，
 * 用户可直接粘贴搜索；未安装时只复制歌名并提示。若未来接入官方开放平台，可在此替换为深链。
 */
class MusicPlatformRegistry(context: Context) {
    private val appContext = context.applicationContext

    fun isInstalled(platform: MusicPlatform): Boolean {
        if (platform.packageName.isBlank()) return false
        return runCatching {
            appContext.packageManager.getLaunchIntentForPackage(platform.packageName) != null
        }.getOrDefault(false)
    }

    fun installedPlatforms(): List<MusicPlatform> =
        MusicPlatform.streamingPlatforms.filter { isInstalled(it) }

    fun copyToClipboard(query: String) {
        if (query.isBlank()) return
        runCatching {
            val clipboard = appContext.getSystemService(ClipboardManager::class.java)
            clipboard?.setPrimaryClip(ClipData.newPlainText("歌曲", query))
        }
    }

    fun openApp(platform: MusicPlatform): Boolean {
        if (platform.packageName.isBlank()) return false
        val intent = appContext.packageManager.getLaunchIntentForPackage(platform.packageName)
            ?: return false
        val launch = Intent(intent).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return runCatching { appContext.startActivity(launch) }.isSuccess
    }

    /** 复制歌曲查询词并打开对应 App，返回给用户 Toast 的明确反馈。 */
    fun openWithFeedback(platform: MusicPlatform, music: MemoryMusic?): String {
        val query = music?.searchQuery().orEmpty()
        if (query.isNotBlank()) copyToClipboard(query)
        if (platform == MusicPlatform.MANUAL) {
            return if (query.isNotBlank()) {
                "已复制「$query」，可打开音乐 App 粘贴搜索"
            } else {
                "请选择要打开的音乐 App"
            }
        }
        val opened = openApp(platform)
        return when {
            opened && query.isNotBlank() -> "已打开${platform.label}，并复制「$query」，可直接粘贴搜索"
            opened -> "已打开${platform.label}"
            query.isNotBlank() -> "未安装${platform.label}，已复制「$query」"
            else -> "未安装${platform.label}"
        }
    }

    /** 从已保存歌曲直接打开（平台为手动选歌时只复制歌名）。 */
    fun openSavedMusic(music: MemoryMusic): String = openWithFeedback(music.platform, music)
}
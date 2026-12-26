package com.recallingmemories.service

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.service.notification.NotificationListenerService
import androidx.core.app.NotificationManagerCompat
import com.recallingmemories.domain.model.MemoryMusic
import com.recallingmemories.domain.model.MusicPlatform
import com.recallingmemories.domain.model.MusicSourceKind
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

/** 从系统媒体会话读取到的正在播放歌曲（仅限四家白名单音乐 App）。 */
data class NowPlayingTrack(
    val title: String,
    val artist: String = "",
    val album: String? = null,
    val platform: MusicPlatform = MusicPlatform.MANUAL,
    val trackId: String? = null,
    val artworkPath: String? = null,
    val isPlaying: Boolean = false,
    val updatedAt: Long = System.currentTimeMillis()
) {
    fun toMemoryMusic(): MemoryMusic = MemoryMusic(
        title = title,
        artist = artist,
        album = album,
        platform = platform,
        trackId = trackId,
        artworkPath = artworkPath,
        sourceKind = MusicSourceKind.NOW_PLAYING
    )
}

/**
 * 读取系统「正在播放」的音乐元数据。
 *
 * 通过 NotificationListenerService 权限获取 MediaSessionManager 的活跃会话，
 * 只关注网易云 / QQ音乐 / 酷狗 / 汽水音乐四个包名，不读取通知正文。
 * 首次需要用户在系统设置中开启通知使用权；未开启或没有歌曲时返回空，由界面引导。
 */
@Singleton
class NowPlayingRepository @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val _track = MutableStateFlow<NowPlayingTrack?>(null)
    val track: StateFlow<NowPlayingTrack?> = _track.asStateFlow()

    fun hasNotificationAccess(): Boolean =
        runCatching {
            NotificationManagerCompat.getEnabledListenerPackages(context).contains(context.packageName)
        }.getOrDefault(false)

    fun requestListenerRebind() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.N) return
        runCatching {
            NotificationListenerService.requestRebind(
                ComponentName(context, NowPlayingService::class.java)
            )
        }
    }

    fun openNotificationAccessSettings(): Boolean {
        val intent = Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching { context.startActivity(intent) }
            .recoverCatching {
                context.startActivity(Intent(Settings.ACTION_SETTINGS).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                })
            }
            .isSuccess
    }

    /** 刷新当前正在播放；无权限/读取失败时清空，不抛异常。 */
    suspend fun refresh() = withContext(Dispatchers.IO) {
        if (!hasNotificationAccess()) {
            _track.value = null
            return@withContext
        }
        val chosen = runCatching {
            val manager = context.getSystemService(MediaSessionManager::class.java)
                ?: return@runCatching null
            val component = ComponentName(context, NowPlayingService::class.java)
            val controllers = manager.getActiveSessions(component)
                .filter { MusicPlatform.fromPackage(it.packageName) != null }
            val playing = controllers.filter {
                it.playbackState?.state == PlaybackState.STATE_PLAYING
            }
            (playing.ifEmpty { controllers }).maxByOrNull { controller ->
                val state = controller.playbackState
                (state?.lastPositionUpdateTime ?: 0L) + if (state?.state == PlaybackState.STATE_PLAYING) {
                    Long.MAX_VALUE / 4
                } else {
                    0L
                }
            }
        }.getOrNull()
        if (chosen == null) {
            _track.value = null
            return@withContext
        }
        _track.value = extractTrack(chosen) ?: _track.value?.takeIf {
            it.platform == MusicPlatform.fromPackage(chosen.packageName)
        }
    }

    private fun extractTrack(controller: MediaController): NowPlayingTrack? {
        val metadata = controller.metadata ?: return null
        val title = metadata.getString(MediaMetadata.METADATA_KEY_TITLE)?.trim().orEmpty()
        if (title.isEmpty()) return null
        val artist = listOfNotNull(
            metadata.getString(MediaMetadata.METADATA_KEY_ARTIST),
            metadata.getString(MediaMetadata.METADATA_KEY_ALBUM_ARTIST),
            metadata.getString(MediaMetadata.METADATA_KEY_DISPLAY_SUBTITLE)
        ).map { it.trim() }
            .firstOrNull { it.isNotEmpty() && it != title }
            .orEmpty()
        val album = metadata.getString(MediaMetadata.METADATA_KEY_ALBUM)?.trim()?.takeIf { it.isNotEmpty() }
        val platform = MusicPlatform.fromPackage(controller.packageName) ?: return null
        val artwork: Bitmap? = metadata.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART)
            ?: metadata.getBitmap(MediaMetadata.METADATA_KEY_ART)
            ?: metadata.getBitmap(MediaMetadata.METADATA_KEY_DISPLAY_ICON)
        val artworkUri = metadata.getString(MediaMetadata.METADATA_KEY_ALBUM_ART_URI)
            ?: metadata.getString(MediaMetadata.METADATA_KEY_ART_URI)
        val artworkKey = listOf(platform.raw, title, artist, album.orEmpty(), artworkUri.orEmpty())
            .joinToString("|")
        val artworkPath = artwork?.let { MusicArtworkCache.save(context, it, artworkKey) }
        return NowPlayingTrack(
            title = title.take(80),
            artist = artist.take(80),
            album = album?.take(80),
            platform = platform,
            trackId = metadata.getString(MediaMetadata.METADATA_KEY_MEDIA_ID)?.takeIf { it.isNotBlank() }
                ?: metadata.getString(MediaMetadata.METADATA_KEY_MEDIA_URI)?.let { uri ->
                    runCatching { Uri.parse(uri).lastPathSegment }.getOrNull()
                },
            artworkPath = artworkPath,
            isPlaying = controller.playbackState?.state == PlaybackState.STATE_PLAYING
        )
    }
}
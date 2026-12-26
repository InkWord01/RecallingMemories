package com.recallingmemories.ui.music

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.recallingmemories.domain.model.MemoryMusic
import com.recallingmemories.domain.model.MusicPlatform
import com.recallingmemories.domain.model.MusicSourceKind
import com.recallingmemories.domain.usecase.MusicRecommendationInput
import com.recallingmemories.domain.usecase.MusicRecommendationPolicy
import com.recallingmemories.domain.usecase.SongCatalogEntry
import com.recallingmemories.domain.usecase.SongRecommendation
import com.recallingmemories.service.MusicCatalogRepository
import com.recallingmemories.service.MusicPlatformRegistry
import com.recallingmemories.service.NowPlayingRepository
import com.recallingmemories.service.NowPlayingTrack
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

/**
 * 背景音乐面板的状态管理：正在播放读取、本地推荐（防抖 400ms）、手动选歌与平台跳转。
 */
@HiltViewModel
class MusicPickerViewModel @Inject constructor(
    @ApplicationContext context: Context,
    private val nowPlayingRepository: NowPlayingRepository,
    private val catalogRepository: MusicCatalogRepository
) : ViewModel() {

    val platformRegistry = MusicPlatformRegistry(context)
    val catalog: List<SongCatalogEntry> get() = catalogRepository.songs

    private val _nowPlaying = MutableStateFlow<NowPlayingTrack?>(null)
    val nowPlaying: StateFlow<NowPlayingTrack?> = _nowPlaying.asStateFlow()

    private val _hasNotificationAccess = MutableStateFlow(false)
    val hasNotificationAccess: StateFlow<Boolean> = _hasNotificationAccess.asStateFlow()

    private val _nowPlayingLoaded = MutableStateFlow(false)
    val nowPlayingLoaded: StateFlow<Boolean> = _nowPlayingLoaded.asStateFlow()

    private val _recommendations = MutableStateFlow<List<SongRecommendation>>(emptyList())
    val recommendations: StateFlow<List<SongRecommendation>> = _recommendations.asStateFlow()

    private val _canRecommend = MutableStateFlow(false)
    val canRecommend: StateFlow<Boolean> = _canRecommend.asStateFlow()

    private var lastContext = MusicRecommendationInput()
    private var recommendJob: Job? = null
    private var trackJob: Job? = null

    init {
        viewModelScope.launch {
            nowPlayingRepository.track.collect { _nowPlaying.value = it }
        }
    }

    fun refreshNowPlaying() {
        val hasAccess = nowPlayingRepository.hasNotificationAccess()
        _hasNotificationAccess.value = hasAccess
        if (!hasAccess) {
            _nowPlaying.value = null
            _nowPlayingLoaded.value = true
            return
        }
        trackJob?.cancel()
        trackJob = viewModelScope.launch {
            nowPlayingRepository.requestListenerRebind()
            nowPlayingRepository.refresh()
            _nowPlayingLoaded.value = true
        }
    }

    fun openNotificationAccessSettings(): Boolean = nowPlayingRepository.openNotificationAccessSettings()

    fun updateRecommendationContext(input: MusicRecommendationInput) {
        if (input == lastContext) return
        lastContext = input
        recommendJob?.cancel()
        recommendJob = viewModelScope.launch {
            delay(400)
            val catalogSnapshot = catalog
            val (hasSignal, result) = withContext(Dispatchers.Default) {
                val enough = MusicRecommendationPolicy.hasEnoughSignal(input)
                enough to if (enough) {
                    MusicRecommendationPolicy.recommend(input, catalogSnapshot, limit = 3)
                } else {
                    emptyList()
                }
            }
            _canRecommend.value = hasSignal
            _recommendations.value = result
        }
    }

    fun searchManual(query: String, limit: Int = 20): List<SongCatalogEntry> =
        catalogRepository.search(query, limit)

    fun installedPlatforms(): List<MusicPlatform> = platformRegistry.installedPlatforms()

    fun openPlatform(platform: MusicPlatform, music: MemoryMusic?): String =
        platformRegistry.openWithFeedback(platform, music)

    fun recommendationAsMusic(song: SongCatalogEntry): MemoryMusic = MemoryMusic(
        title = song.title,
        artist = song.artist,
        platform = MusicPlatform.MANUAL,
        sourceKind = MusicSourceKind.RECOMMENDED
    )
}
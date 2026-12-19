package com.recallingmemories.ui.share

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.recallingmemories.data.repository.MemoryRepository
import com.recallingmemories.domain.mapper.MemoryMapper
import com.recallingmemories.domain.model.Memory
import com.recallingmemories.domain.model.ShareCardOptions
import com.recallingmemories.service.ShareCardRenderer
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

data class ShareComposerUiState(
    val memory: Memory? = null,
    val isMemoryLoaded: Boolean = false,
    val renderedImage: ByteArray? = null,
    val isRendering: Boolean = false,
    val renderFailed: Boolean = false
)

@HiltViewModel
class ShareComposerViewModel @Inject constructor(
    private val memoryRepository: MemoryRepository,
    private val shareCardRenderer: ShareCardRenderer
) : ViewModel() {

    private val _uiState = MutableStateFlow(ShareComposerUiState())
    val uiState: StateFlow<ShareComposerUiState> = _uiState.asStateFlow()

    // 保存当前渲染任务，快速切换模板/选项时取消上一个，避免回调乱序显示错卡。
    private var renderJob: Job? = null
    private var cachedMemoryId: String? = null
    private var cachedMemory: Memory? = null

    /** 加载记忆供分享选项（照片、人物）使用；从编辑页返回时 force = true 重新读取。 */
    fun prepare(memoryId: String, force: Boolean = false) {
        if (force) {
            cachedMemoryId = null
            cachedMemory = null
        }
        if (!force && cachedMemoryId == memoryId && cachedMemory != null) return
        viewModelScope.launch {
            val memory = loadMemory(memoryId, force = force)
            _uiState.update { it.copy(memory = memory, isMemoryLoaded = true) }
        }
    }

    fun renderCard(
        memoryId: String,
        template: ShareCardRenderer.Template,
        options: ShareCardOptions
    ) {
        renderJob?.cancel()
        renderJob = viewModelScope.launch {
            _uiState.update { it.copy(isRendering = true, renderFailed = false) }
            val image = try {
                val memory = loadMemory(memoryId, force = false)
                if (memory == null) {
                    null
                } else {
                    // 1080 宽位图绘制/压缩耗时较高，放到 Default 线程执行，避免阻塞主线程。
                    withContext(Dispatchers.Default) {
                        shareCardRenderer.render(memory, template, options)
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                null
            }
            _uiState.update {
                it.copy(
                    renderedImage = image,
                    isRendering = false,
                    renderFailed = image == null
                )
            }
        }
    }

    private suspend fun loadMemory(memoryId: String, force: Boolean): Memory? {
        if (!force && cachedMemoryId == memoryId && cachedMemory != null) {
            return cachedMemory
        }
        val memory = try {
            memoryRepository.getByIdWithRelations(memoryId)?.let { MemoryMapper.toDomain(it) }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            null
        }
        if (memory != null) {
            cachedMemoryId = memoryId
            cachedMemory = memory
        }
        return memory
    }
}
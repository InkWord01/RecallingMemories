package com.recallingmemories.ui.share

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.recallingmemories.data.repository.MemoryRepository
import com.recallingmemories.domain.mapper.MemoryMapper
import com.recallingmemories.service.ShareCardRenderer
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

@HiltViewModel
class ShareComposerViewModel @Inject constructor(
    private val memoryRepository: MemoryRepository,
    private val shareCardRenderer: ShareCardRenderer
) : ViewModel() {

    // 保存当前渲染任务，快速切换模板时取消上一个，避免回调乱序显示错卡。
    private var renderJob: Job? = null

    fun renderCard(
        memoryId: String,
        template: ShareCardRenderer.Template,
        onResult: (ByteArray?) -> Unit
    ) {
        renderJob?.cancel()
        renderJob = viewModelScope.launch {
            val image = try {
                val entity = memoryRepository.getByIdWithRelations(memoryId)
                if (entity == null) {
                    null
                } else {
                    val memory = MemoryMapper.toDomain(entity)
                    // 1080x1440 位图绘制/压缩耗时较高，放到 Default 线程执行，避免阻塞主线程。
                    withContext(Dispatchers.Default) {
                        shareCardRenderer.render(memory, template)
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                null
            }
            onResult(image)
        }
    }
}
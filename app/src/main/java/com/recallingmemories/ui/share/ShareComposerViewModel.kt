package com.recallingmemories.ui.share

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.recallingmemories.data.repository.MemoryRepository
import com.recallingmemories.domain.mapper.MemoryMapper
import com.recallingmemories.service.ShareCardRenderer
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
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
            val entity = memoryRepository.getByIdWithRelations(memoryId)
            entity?.let {
                val memory = MemoryMapper.toDomain(it)
                val image = shareCardRenderer.render(memory, template)
                onResult(image)
            }
        }
    }
}

package com.recallingmemories.domain.usecase

import com.recallingmemories.domain.model.Attachment
import com.recallingmemories.domain.model.ExportContentOptions
import com.recallingmemories.domain.model.ExportPreview
import com.recallingmemories.domain.model.Memory

/**
 * 导出内容过滤与附件相对路径归一化（纯 Kotlin，可在 JVM 单测中验证）。
 * 三种导出格式（Markdown/JSON/PDF）共用，确保取消勾选的内容不会出现在任何导出结果中。
 */
object ExportPolicy {
    const val FORMAT_VERSION = 1

    /** 按时间闭区间过滤导出记忆；起止任一为 null 表示该侧不限制，起止颠倒时自然为空。 */
    fun filterByDateRange(
        memories: List<Memory>,
        startInclusive: Long?,
        endInclusive: Long?
    ): List<Memory> = memories.filter { memory ->
        val time = memory.createdAt.time
        (startInclusive == null || time >= startInclusive) &&
            (endInclusive == null || time <= endInclusive)
    }

    /** 统计应用内容勾选、仅收藏与时间过滤后真正会导出的条目与附件数量。 */
    fun preview(memories: List<Memory>, options: ExportContentOptions): ExportPreview {
        val filtered = applyOptions(memories, options)
        return ExportPreview(
            memoryCount = filtered.size,
            favoriteCount = filtered.count { it.isFavorite },
            visualCount = filtered.sumOf { memory ->
                memory.attachments.count {
                    it.kind == Attachment.Kind.PHOTO ||
                        it.kind == Attachment.Kind.LIVE_PHOTO ||
                        it.kind == Attachment.Kind.VIDEO
                }
            },
            audioCount = filtered.sumOf { memory ->
                memory.attachments.count { it.kind == Attachment.Kind.AUDIO }
            },
            peopleMemoryCount = filtered.count { it.people.isNotEmpty() },
            locationMemoryCount = filtered.count {
                it.locationName != null || it.latitude != null || it.longitude != null
            }
        )
    }

    fun applyOptions(memories: List<Memory>, options: ExportContentOptions): List<Memory> =
        memories
            .let { list -> if (options.favoritesOnly) list.filter { it.isFavorite } else list }
            .sortedBy { it.createdAt.time }
            .map { memory ->
            val filteredAttachments = memory.attachments.filter { attachment ->
                when (attachment.kind) {
                    Attachment.Kind.PHOTO,
                    Attachment.Kind.LIVE_PHOTO,
                    Attachment.Kind.VIDEO -> options.includePhotos

                    Attachment.Kind.AUDIO -> options.includeAudio
                }
            }
            memory.copy(
                locationName = if (options.includeLocation) memory.locationName else null,
                latitude = if (options.includeLocation) memory.latitude else null,
                longitude = if (options.includeLocation) memory.longitude else null,
                people = if (options.includePeople) memory.people else emptyList(),
                attachments = filteredAttachments
            )
        }

    /** 可排入 PDF 照片网格的视觉附件（实况照片按静态图处理，视频不嵌入 PDF）。 */
    fun visualAttachments(memory: Memory): List<Attachment> =
        memory.attachments.filter {
            it.kind == Attachment.Kind.PHOTO || it.kind == Attachment.Kind.LIVE_PHOTO
        }

    fun audioAttachments(memory: Memory): List<Attachment> =
        memory.attachments.filter { it.kind == Attachment.Kind.AUDIO }

    fun videoAttachments(memory: Memory): List<Attachment> =
        memory.attachments.filter { it.kind == Attachment.Kind.VIDEO }

    /**
     * 把附件路径归一化为相对于应用 files 目录的路径（如 `Attachments/a.jpg`），
     * 避免把设备绝对路径写入 JSON；历史相对文件名自动补全 `Attachments/` 前缀。
     */
    fun relativeAttachmentPath(path: String, filesDir: String? = null): String {
        val normalized = path.trim().replace('\\', '/')
        if (normalized.isEmpty()) return ""
        if (normalized.startsWith("content://")) return normalized
        if (!normalized.startsWith("/")) {
            return if (normalized.startsWith("Attachments/")) normalized else "Attachments/${normalized.trimStart('/')}"
        }
        val base = filesDir?.replace('\\', '/')?.trimEnd('/').orEmpty()
        if (base.isNotEmpty() && normalized.startsWith("$base/")) {
            return normalized.removePrefix("$base/")
        }
        val filesMarker = "/files/"
        val index = normalized.indexOf(filesMarker)
        if (index >= 0) {
            return normalized.substring(index + filesMarker.length)
        }
        return normalized.substringAfterLast('/')
    }
}
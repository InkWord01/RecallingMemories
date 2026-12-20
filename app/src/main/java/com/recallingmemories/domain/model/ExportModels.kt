package com.recallingmemories.domain.model

/** 导出前可勾选的内容范围，所有导出格式统一生效。 */
data class ExportContentOptions(
    val includePhotos: Boolean = true,
    val includeAudio: Boolean = true,
    val includeLocation: Boolean = true,
    val includePeople: Boolean = true,
    /** 仅导出已收藏的记忆；默认导出全部记忆。 */
    val favoritesOnly: Boolean = false
) {
    val enabledSummary: String
        get() = buildList {
            if (includePhotos) add("照片/视频")
            if (includeAudio) add("语音")
            if (includeLocation) add("地点")
            if (includePeople) add("人物")
        }.joinToString("、").ifEmpty { "仅文字与标签" }
}

/** 导出前实时预览：按当前日期范围、收藏筛选与内容勾选计算实际将导出的数据量。 */
data class ExportPreview(
    val memoryCount: Int = 0,
    val favoriteCount: Int = 0,
    val visualCount: Int = 0,
    val audioCount: Int = 0,
    val peopleMemoryCount: Int = 0,
    val locationMemoryCount: Int = 0
)
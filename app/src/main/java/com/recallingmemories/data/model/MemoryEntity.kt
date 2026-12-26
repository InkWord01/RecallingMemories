package com.recallingmemories.data.model

import androidx.room.Entity
import androidx.room.PrimaryKey
import java.util.Date
import java.util.UUID

@Entity(tableName = "memories")
data class MemoryEntity(
    @PrimaryKey
    val id: String = UUID.randomUUID().toString(),
    val text: String = "",
    val createdAt: Long = Date().time,
    val locationName: String? = null,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val weatherIcon: String? = null,
    val moodTag: String? = null,
    val tags: String = "",
    /** 是否收藏（置顶展示在时光卡片的星标，并可在搜索中筛选）。 */
    val isFavorite: Boolean = false,
    /** 可选背景音乐元数据（v6 新增，均为可空列，旧记录不受影响）。 */
    val musicTitle: String? = null,
    val musicArtist: String? = null,
    val musicAlbum: String? = null,
    val musicPlatform: String? = null,
    val musicTrackId: String? = null,
    val musicArtworkPath: String? = null,
    val musicSourceKind: String? = null
)

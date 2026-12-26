package com.recallingmemories.service

import android.content.Context
import com.google.gson.Gson
import com.recallingmemories.domain.usecase.SongCatalogEntry
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/** 加载随 APK 打包的本地歌曲元数据目录（assets/music/catalog.json），供推荐与手动选歌使用。 */
@Singleton
class MusicCatalogRepository @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private data class CatalogFile(
        val version: Int = 1,
        val songs: List<SongCatalogEntry> = emptyList()
    )

    private val gson = Gson()

    val songs: List<SongCatalogEntry> by lazy { loadCatalog() }

    private fun loadCatalog(): List<SongCatalogEntry> {
        return runCatching {
            context.assets.open("music/catalog.json").bufferedReader(Charsets.UTF_8).use { reader ->
                gson.fromJson(reader, CatalogFile::class.java)?.songs.orEmpty()
            }
        }.getOrDefault(emptyList())
            .filter { it.id.isNotBlank() && it.title.isNotBlank() }
            .distinctBy { it.id }
    }

    /** 手动搜索：匹配歌名、歌手、主题与关键词；空查询返回目录前 [limit] 首。 */
    fun search(query: String, limit: Int = 20): List<SongCatalogEntry> {
        val keyword = query.trim().lowercase()
        if (keyword.isEmpty()) return songs.take(limit)
        return songs.asSequence().filter { song ->
            song.title.lowercase().contains(keyword) ||
                song.artist.lowercase().contains(keyword) ||
                song.themes.any { it.lowercase().contains(keyword) } ||
                song.keywords.any { it.lowercase().contains(keyword) }
        }.take(limit).toList()
    }
}
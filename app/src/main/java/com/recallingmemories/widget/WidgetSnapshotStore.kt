package com.recallingmemories.widget

import android.content.Context
import android.content.SharedPreferences
import com.recallingmemories.domain.model.Memory
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken

/**
 * Widget 快照存储。
 *
 * 不走 Hilt：Glance widget 在 provideGlance 里没有 Hilt 入口，需直接 new；
 * 为保持一致，WidgetSnapshotPublisher 也直接 new，避免一半注入一半手写的歧义。
 * - recent_memories：最新若干条记忆，供「快速记录」Widget 展示最近一条并进详情；
 * - on_this_day：按那年今日规则过滤出的回忆，供「那年今日」Widget 展示。
 */
class WidgetSnapshotStore(private val context: Context) {
    private val prefs: SharedPreferences by lazy {
        context.getSharedPreferences("widget_snapshot", Context.MODE_PRIVATE)
    }

    companion object {
        private const val KEY_SNAPSHOT = "recent_memories"
        private const val KEY_LATEST = "latest_memories"
        private const val KEY_LAST_UPDATED = "last_updated"
        private const val MAX_LATEST = 5
    }

    /** 兼容旧调用：同时用同一批数据更新两个快照。 */
    fun publishSnapshot(memories: List<Memory>) {
        publishSnapshot(onThisDay = memories, latest = memories)
    }

    /** 分别写入「那年今日」与「最新记忆」快照，并记录更新时间。 */
    fun publishSnapshot(onThisDay: List<Memory>, latest: List<Memory>) {
        val gson = Gson()
        prefs.edit()
            .putString(KEY_SNAPSHOT, gson.toJson(onThisDay.take(MAX_LATEST)))
            .putString(KEY_LATEST, gson.toJson(latest.sortedByDescending { it.createdAt }.take(MAX_LATEST)))
            .putLong(KEY_LAST_UPDATED, System.currentTimeMillis())
            .apply()
    }

    /** 那年今日回忆快照。 */
    fun getSnapshot(): List<Memory> = readList(KEY_SNAPSHOT)

    /** 最新记忆快照（按创建时间倒序，第一条即最近一条记忆）。 */
    fun getRecentMemories(): List<Memory> = readList(KEY_LATEST)

    private fun readList(key: String): List<Memory> {
        val json = prefs.getString(key, null) ?: return emptyList()
        return try {
            val gson = Gson()
            val type = object : TypeToken<List<Memory>>() {}.type
            val parsed: List<Memory>? = gson.fromJson(json, type)
            parsed ?: emptyList()
        } catch (e: Exception) {
            emptyList()
        }
    }

    fun getLastUpdated(): Long {
        return prefs.getLong(KEY_LAST_UPDATED, 0)
    }
}

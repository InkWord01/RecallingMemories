package com.recallingmemories.widget

import android.content.Context
import android.content.SharedPreferences
import com.recallingmemories.domain.model.Memory
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken

/**
 * Widget 快照存储。
 *
 * 不走 Hilt：Glance widget（OnThisDayWidget）在 provideGlance 里没有 Hilt 入口，
 * 需直接 new；为保持一致，WidgetSnapshotPublisher 也直接 new，避免一半注入一半手写的歧义。
 */
class WidgetSnapshotStore(private val context: Context) {
    private val prefs: SharedPreferences by lazy {
        context.getSharedPreferences("widget_snapshot", Context.MODE_PRIVATE)
    }

    companion object {
        private const val KEY_SNAPSHOT = "recent_memories"
        private const val KEY_LAST_UPDATED = "last_updated"
    }

    fun publishSnapshot(memories: List<Memory>) {
        val gson = Gson()
        val json = gson.toJson(memories.take(5))
        prefs.edit()
            .putString(KEY_SNAPSHOT, json)
            .putLong(KEY_LAST_UPDATED, System.currentTimeMillis())
            .apply()
    }

    fun getSnapshot(): List<Memory> {
        val json = prefs.getString(KEY_SNAPSHOT, null) ?: return emptyList()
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

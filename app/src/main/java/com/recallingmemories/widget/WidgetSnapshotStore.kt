package com.recallingmemories.widget

import android.content.Context
import android.content.SharedPreferences
import com.recallingmemories.domain.model.Memory
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class WidgetSnapshotStore @Inject constructor(
    @ApplicationContext private val context: Context
) {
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
            gson.fromJson(json, type)
        } catch (e: Exception) {
            emptyList()
        }
    }

    fun getLastUpdated(): Long {
        return prefs.getLong(KEY_LAST_UPDATED, 0)
    }
}

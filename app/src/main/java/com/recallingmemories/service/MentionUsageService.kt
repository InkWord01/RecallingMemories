package com.recallingmemories.service

import android.content.Context
import android.content.SharedPreferences
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import com.recallingmemories.domain.usecase.MentionPolicy
import com.recallingmemories.domain.usecase.MentionUsage
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

/**
 * @人名 使用统计本地持久化：记录每个人物的使用次数与最近一次使用时间，
 * 用于在输入 `@` 时默认展示「最近使用 + 高频出现」的前三个名字。
 */
@Singleton
class MentionUsageService @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val prefs: SharedPreferences by lazy {
        context.getSharedPreferences("mention_prefs", Context.MODE_PRIVATE)
    }

    private val gson = Gson()
    private val listType = object : TypeToken<List<MentionUsage>>() {}.type

    private val _usages = MutableStateFlow(readUsages())
    val usages: StateFlow<List<MentionUsage>> = _usages.asStateFlow()

    private fun readUsages(): List<MentionUsage> {
        val raw = prefs.getString(KEY_USAGES, null) ?: return emptyList()
        return runCatching {
            val parsed: List<MentionUsage>? = gson.fromJson(raw, listType)
            parsed.orEmpty()
                .filter { it.personId.isNotBlank() && it.useCount > 0 }
                .distinctBy { it.personId }
                .take(MentionPolicy.MAX_RECORDS)
        }.getOrDefault(emptyList())
    }

    /** 记录一次 @ 点选，同步更新内存状态并写入本地偏好。 */
    fun recordUse(personId: String, now: Long = System.currentTimeMillis()): List<MentionUsage> {
        val updated = MentionPolicy.recordUse(_usages.value, personId, now)
        prefs.edit().putString(KEY_USAGES, gson.toJson(updated)).apply()
        _usages.value = updated
        return updated
    }

    companion object {
        private const val KEY_USAGES = "mention_usages"
    }
}
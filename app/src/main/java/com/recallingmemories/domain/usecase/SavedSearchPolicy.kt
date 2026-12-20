package com.recallingmemories.domain.usecase

import com.recallingmemories.domain.model.SavedSearch

/** 「我的搜索」重命名校验：去空白、拒绝空名/重名/不存在条目，名称未变时原样返回。 */
object SavedSearchPolicy {

    fun normalizeName(raw: String): String? = raw.trim().takeIf { it.isNotEmpty() }

    fun rename(list: List<SavedSearch>, id: String, rawName: String): List<SavedSearch>? {
        val name = normalizeName(rawName) ?: return null
        val target = list.firstOrNull { it.id == id } ?: return null
        if (target.name == name) return list
        if (list.any { it.id != id && it.name == name }) return null
        return list.map { item -> if (item.id == id) item.copy(name = name) else item }
    }
}
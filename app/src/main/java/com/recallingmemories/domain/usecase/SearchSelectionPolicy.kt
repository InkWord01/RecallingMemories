package com.recallingmemories.domain.usecase

/** 搜索页多选批量操作的纯选择逻辑，便于 JVM 单测与避免 UI 中散落集合边界判断。 */
object SearchSelectionPolicy {
    fun toggle(selected: Set<String>, id: String): Set<String> =
        if (id in selected) selected - id else selected + id

    /** 搜索结果变化/删除后移除已不在当前结果中的选中项。 */
    fun prune(selected: Set<String>, visibleIds: Collection<String>): Set<String> {
        if (selected.isEmpty()) return emptySet()
        val visible = visibleIds.toSet()
        return selected.filterTo(LinkedHashSet()) { it in visible }
    }

    fun allSelected(selected: Set<String>, visibleIds: Collection<String>): Boolean {
        if (visibleIds.isEmpty()) return false
        return visibleIds.all { it in selected }
    }
}
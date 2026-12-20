package com.recallingmemories.domain.usecase

/** 记忆详情附件排序的纯逻辑（不依赖 Room，可 JVM 单测）。 */
object AttachmentOrderPolicy {
    /** 将 [fromIndex] 的元素移动到 [toIndex]，越界目标自动收敛到首尾，非法来源返回原列表。 */
    fun move(ids: List<String>, fromIndex: Int, toIndex: Int): List<String> {
        if (ids.size < 2 || fromIndex !in ids.indices) return ids
        val target = toIndex.coerceIn(0, ids.lastIndex)
        if (target == fromIndex) return ids
        val result = ids.toMutableList()
        val moved = result.removeAt(fromIndex)
        result.add(target, moved)
        return result
    }

    /**
     * 将一组已按时间升序排列的时间戳规范化为严格递增（重复/倒退时顺延 1ms），
     * 用于重排附件后写回 createdAt 并保持原有时间戳范围不变。
     */
    fun ascendingTimes(sortedTimes: List<Long>): List<Long> {
        if (sortedTimes.isEmpty()) return emptyList()
        val result = ArrayList<Long>(sortedTimes.size)
        var previous = Long.MIN_VALUE
        sortedTimes.forEach { time ->
            val normalized = if (time > previous) time else previous + 1
            result.add(normalized)
            previous = normalized
        }
        return result
    }
}
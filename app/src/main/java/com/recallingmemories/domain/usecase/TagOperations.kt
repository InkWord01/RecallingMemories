package com.recallingmemories.domain.usecase

import com.recallingmemories.domain.model.Memory

/** 标签及其关联的记忆条数。 */
data class TagUsage(
    val name: String,
    val count: Int
)

/**
 * 标签管理的纯计算逻辑：重命名、合并、删除、使用次数统计与记录页快捷标签排序。
 * 不依赖数据库与 Android API，方便单元测试覆盖标签去重、顺序保持等边界。
 */
object TagOperations {

    /** 标签名上限，与重命名/合并弹窗输入限制保持一致。 */
    const val MAX_TAG_LENGTH = 20

    /**
     * 规范化标签名：去除首尾空白，并把半角逗号替换为全角逗号（与 MemoryMapper 的存储编码保持一致，
     * 避免标签自身含分隔符破坏逗号分隔的 tags 列）。空白标签返回 null。
     */
    fun normalizeTag(raw: String): String? {
        val normalized = raw.trim().replace(",", "，")
        return normalized.takeIf { it.isNotBlank() }
    }

    /** 输入长度是否合法（规范化后的字符数不超过 [MAX_TAG_LENGTH]）。 */
    fun isValidNewName(raw: String): Boolean {
        val normalized = normalizeTag(raw) ?: return false
        return normalized.length <= MAX_TAG_LENGTH
    }

    /**
     * 把列表中的 [from] 替换为 [to] 并去重，保留其他标签的原始顺序。
     * 当 [to] 已存在时自动合并为一个标签，不丢失其他标签。
     */
    fun renameTag(tags: List<String>, from: String, to: String): List<String> {
        val target = normalizeTag(to) ?: return tags
        if (from == target) return tags
        val result = LinkedHashSet<String>()
        for (tag in tags) {
            result.add(if (tag == from) target else tag)
        }
        return result.toList()
    }

    /** 合并标签：语义与重命名一致，把 [source] 统一并入 [target] 并去重。 */
    fun mergeTag(tags: List<String>, source: String, target: String): List<String> {
        if (source == target) return tags
        return renameTag(tags, source, target)
    }

    /** 仅从标签列表中移除 [target]，不影响记忆本身与其他标签。 */
    fun removeTag(tags: List<String>, target: String): List<String> =
        tags.filterNot { it == target }

    /**
     * 统计所有标签的使用次数（同一条记忆内重复标签只计一次），按使用次数降序、名称升序返回。
     */
    fun extractUsage(memories: List<Memory>): List<TagUsage> {
        val counts = LinkedHashMap<String, Int>()
        memories.forEach { memory ->
            memory.tags.asSequence()
                .mapNotNull { normalizeTag(it) }
                .distinct()
                .forEach { tag -> counts[tag] = (counts[tag] ?: 0) + 1 }
        }
        return counts.map { TagUsage(name = it.key, count = it.value) }
            .sortedWith(compareByDescending<TagUsage> { it.count }.thenBy { it.name })
    }

    /**
     * 记录页标签区的快捷候选：置顶标签优先，其次补充默认标签；排除已选标签并限制总数。
     */
    fun quickTags(
        pinned: List<String>,
        defaults: List<String>,
        selected: List<String>,
        limit: Int = 8
    ): List<String> {
        if (limit <= 0) return emptyList()
        val selectedSet = selected.mapNotNull { normalizeTag(it) }.toSet()
        val result = LinkedHashSet<String>()
        (pinned + defaults).asSequence()
            .mapNotNull { normalizeTag(it) }
            .filter { it !in selectedSet }
            .forEach { tag ->
                if (result.size < limit) result.add(tag)
            }
        return result.toList()
    }
}
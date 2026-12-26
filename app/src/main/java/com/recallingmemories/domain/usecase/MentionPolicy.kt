package com.recallingmemories.domain.usecase

/**
 * 记录时 `@人名` 联想的纯逻辑：
 * - 从光标位置向前识别正在输入的 `@` 与查询词；
 * - 空查询时默认返回「最近使用 + 高频出现」的前 3 个名字，不足 3 个时用其他人物补齐；
 * - 输入查询词后按姓名匹配全部人物；
 * - 记录每次点选补全的使用次数与最近使用时间；
 * - 点选候选人后把 `@查询` 替换成 `@姓名` 并补一个空格。
 */
data class MentionUsage(
    val personId: String = "",
    val useCount: Int = 0,
    val lastUsedAt: Long = 0L
)

object MentionPolicy {
    const val DEFAULT_LIMIT = 3
    const val SEARCH_LIMIT = 8
    const val MAX_RECORDS = 200

    private const val DAY_MS = 24L * 60 * 60 * 1000
    private const val MAX_QUERY_LENGTH = 24

    /** 输入到这些字符后视为已经结束人名输入，不再弹出联想。 */
    private val QUERY_TERMINATORS = setOf(
        '，', '。', '！', '？', '、', '；', '：', ',', '.', '!', '?', ';', ':', ')', '）', ']', '】', '」', '』'
    )

    /** 光标前正在输入的 @：range 为 [start, endExclusive)，query 不含 @。 */
    data class ActiveMention(
        val start: Int,
        val endExclusive: Int,
        val query: String
    )

    data class Completion(
        val text: String,
        val cursor: Int
    )

    /**
     * 识别光标前是否处于 `@人名` 输入中。
     * 从光标向前扫描到最近的 `@`；遇到空白或结束标点则不触发。
     */
    fun findActiveMention(text: String, cursor: Int): ActiveMention? {
        val position = cursor.coerceIn(0, text.length)
        if (position == 0) return null
        var index = position - 1
        while (index >= 0) {
            val ch = text[index]
            if (ch == '@') {
                // 邮箱等 ASCII 字母数字后的 @ 不当作人物联想。
                if (index > 0) {
                    val previous = text[index - 1]
                    if (previous in 'a'..'z' || previous in 'A'..'Z' || previous in '0'..'9') return null
                }
                val query = text.substring(index + 1, position)
                if (query.length > MAX_QUERY_LENGTH) return null
                if (query.any { it in QUERY_TERMINATORS }) return null
                return ActiveMention(start = index, endExclusive = position, query = query)
            }
            if (ch.isWhitespace() || ch in QUERY_TERMINATORS) return null
            index--
        }
        return null
    }

    /**
     * 综合得分：使用次数 + 近期加成（1 天内 +3、7 天内 +2、30 天内 +1）。
     * 既让高频名字靠前，也让最近刚用过的名字能压过更早的同频名字。
     */
    fun combinedScore(usage: MentionUsage?, now: Long): Int {
        if (usage == null || usage.useCount <= 0) return 0
        val age = (now - usage.lastUsedAt).coerceAtLeast(0L)
        val recencyBonus = when {
            age <= DAY_MS -> 3
            age <= 7L * DAY_MS -> 2
            age <= 30L * DAY_MS -> 1
            else -> 0
        }
        return usage.useCount + recencyBonus
    }

    /**
     * 生成候选人物：
     * - 查询为空：按「最近使用 + 高频」排好已用过的人，再用其他人物按原顺序补足 3 个；
     * - 查询非空：按姓名忽略大小写包含匹配，同样优先展示用过的人，最多 8 个。
     */
    fun <T> suggest(
        people: List<T>,
        idOf: (T) -> String,
        nameOf: (T) -> String,
        usages: List<MentionUsage>,
        query: String,
        now: Long,
        limit: Int = if (query.isBlank()) DEFAULT_LIMIT else SEARCH_LIMIT
    ): List<T> {
        val keyword = query.trim()
        val candidates = if (keyword.isBlank()) {
            people
        } else {
            people.filter { nameOf(it).contains(keyword, ignoreCase = true) }
        }
        val usageById = usages.associateBy { it.personId }
        val (used, unused) = candidates.partition { person ->
            val usage = usageById[idOf(person)]
            usage != null && usage.useCount > 0
        }
        val rankedUsed = used.sortedWith(
            compareByDescending<T> { combinedScore(usageById[idOf(it)], now) }
                .thenByDescending { usageById[idOf(it)]?.lastUsedAt ?: 0L }
                .thenByDescending { usageById[idOf(it)]?.useCount ?: 0 }
                .thenBy { nameOf(it) }
        )
        return (rankedUsed + unused).take(limit.coerceAtLeast(0))
    }

    /** 记录一次 @ 点选：次数 +1，并更新最近使用时间。 */
    fun recordUse(existing: List<MentionUsage>, personId: String, now: Long): List<MentionUsage> {
        val id = personId.trim()
        if (id.isEmpty()) return existing
        val merged = LinkedHashMap<String, MentionUsage>()
        existing.forEach { usage ->
            if (usage.personId.isNotBlank()) merged[usage.personId] = usage
        }
        val previous = merged[id]
        merged[id] = MentionUsage(
            personId = id,
            useCount = (previous?.useCount ?: 0) + 1,
            lastUsedAt = now
        )
        return merged.values
            .sortedWith(
                compareByDescending<MentionUsage> { it.lastUsedAt }
                    .thenByDescending { it.useCount }
                    .thenBy { it.personId }
            )
            .take(MAX_RECORDS)
    }

    /** 把 `@查询` 补全为 `@姓名` 并保留一个分隔空格，返回新文本与新光标。 */
    fun complete(text: String, trigger: ActiveMention, personName: String): Completion {
        val name = personName.trim()
        if (name.isEmpty()) return Completion(text, trigger.endExclusive.coerceIn(0, text.length))
        val start = trigger.start.coerceIn(0, text.length)
        val end = trigger.endExclusive.coerceIn(start, text.length)
        val suffix = text.substring(end)
        val existingWhitespace = suffix.takeWhile { it.isWhitespace() }.length
        val appendedSpace = if (existingWhitespace == 0) " " else ""
        val replacement = "@$name$appendedSpace"
        val newText = text.replaceRange(start, end, replacement)
        val newCursor = (start + replacement.length + existingWhitespace).coerceAtMost(newText.length)
        return Completion(newText, newCursor)
    }
}
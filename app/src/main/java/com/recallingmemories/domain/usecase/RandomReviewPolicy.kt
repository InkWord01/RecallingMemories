package com.recallingmemories.domain.usecase

import kotlin.random.Random

/**
 * 随机回顾选条策略：多条记忆时排除上一次刚看过的 id，避免连续两次打开同一条；
 * 只有一条记忆时仍返回它，空列表返回 null。
 */
object RandomReviewPolicy {

    fun candidates(ids: List<String>, lastId: String?): List<String> {
        val unique = ids.distinct()
        if (unique.size <= 1 || lastId == null) return unique
        val filtered = unique.filter { it != lastId }
        return filtered.ifEmpty { unique }
    }

    fun pick(ids: List<String>, lastId: String?, random: Random = Random.Default): String? =
        candidates(ids, lastId).randomOrNull(random)
}
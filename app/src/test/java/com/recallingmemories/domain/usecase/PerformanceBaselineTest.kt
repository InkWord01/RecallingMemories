package com.recallingmemories.domain.usecase

import com.recallingmemories.domain.model.Attachment
import com.recallingmemories.domain.model.Memory
import com.recallingmemories.domain.model.SearchSortOrder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Date

/**
 * 大数据量纯逻辑基线：1 万条记忆的分组与搜索在 JVM 上应在宽松预算内完成，
 * 防止后续改动退化为明显的 O(n^2) 或重复对象分配。
 */
class PerformanceBaselineTest {

    private val baseMillis = 1_700_000_000_000L

    private fun dataset(): List<Memory> = (0 until 10_000).map { index ->
        Memory(
            text = buildString {
                append("第 $index 条记忆：")
                if (index % 7 == 0) append("去玄武湖旅行散步 ")
                append("今天也认真记录了生活与工作")
            },
            createdAt = Date(baseMillis + index * 3_600_000L),
            locationName = if (index % 3 == 0) "玄武湖" else null,
            moodTag = listOf("平静", "愉悦", "激动", "温柔")[index % 4],
            tags = listOf("生活", if (index % 5 == 0) "旅行" else "日常"),
            attachments = if (index % 4 == 0) {
                listOf(Attachment(kind = Attachment.Kind.PHOTO, path = "photo_$index.jpg"))
            } else {
                emptyList()
            }
        )
    }

    private fun measureMs(block: () -> Unit): Long {
        val start = System.nanoTime()
        block()
        return (System.nanoTime() - start) / 1_000_000L
    }

    @Test
    fun timelineGroupingHandlesTenThousandMemoriesWithinBudget() {
        val memories = dataset()
        val useCase = TimelineGroupingUseCase()
        repeat(2) { useCase(memories) }
        var total = 0
        val elapsed = measureMs {
            val groups = useCase(memories)
            total = groups.sumOf { it.items.size }
        }
        assertEquals(10_000, total)
        assertTrue("10k 分组耗时 ${elapsed}ms，超过 1500ms 预算", elapsed < 1_500L)
    }

    @Test
    fun searchHandlesTenThousandMemoriesWithCombinedFiltersWithinBudget() {
        val memories = dataset()
        val useCase = SearchMemoriesUseCase()
        val query = {
            useCase(
                memories = memories,
                keyword = "旅行",
                moodTags = setOf("平静", "愉悦"),
                requireAttachments = false,
                sortOrder = SearchSortOrder.RELEVANCE
            )
        }
        repeat(2) { query() }
        var resultSize = 0
        val elapsed = measureMs {
            resultSize = query().size
        }
        assertTrue(resultSize > 0)
        assertTrue("10k 搜索耗时 ${elapsed}ms，超过 1500ms 预算", elapsed < 1_500L)
    }
}

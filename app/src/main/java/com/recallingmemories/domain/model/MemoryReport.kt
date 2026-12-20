package com.recallingmemories.domain.model

enum class ReportPeriodType(val label: String) {
    MONTH("月度"),
    YEAR("年度")
}

/** 报告中的排行条目（标签 / 同行人物）。 */
data class ReportCountItem(
    val name: String,
    val count: Int
)

/** 报告情绪趋势节点：月度按天（slot=day-1），年度按月（slot=month-1）。 */
data class ReportMoodPoint(
    val slot: Int,
    val score: Int,
    val label: String,
    val count: Int
)

/** 报告照片墙里的一张代表照片，保留所属记忆 id 供页面点击跳转。 */
data class ReportPhoto(
    val path: String,
    val memoryId: String,
    val createdAtMillis: Long
)

/**
 * 只读回忆报告快照。由 [com.recallingmemories.domain.usecase.MemoryReportCalculator]
 * 在后台线程一次性计算生成，页面与长图导出都只读取这一份快照。
 */
data class MemoryReport(
    val periodType: ReportPeriodType,
    val year: Int,
    val month: Int? = null,
    val memoryCount: Int = 0,
    val activeDays: Int = 0,
    val photoCount: Int = 0,
    val audioCount: Int = 0,
    val activePeriodLabel: String? = null,
    val activePeriodRange: String? = null,
    val activePeriodShare: Int = 0,
    val topTags: List<ReportCountItem> = emptyList(),
    val topPeople: List<ReportCountItem> = emptyList(),
    /** 报告周期内有效天气码的出现次数排行（名称含 emoji 与中文标签）。 */
    val topWeather: List<ReportCountItem> = emptyList(),
    val moodPoints: List<ReportMoodPoint> = emptyList(),
    val moodAxisCount: Int = 0,
    val moodAverage: Int? = null,
    val moodTotalCount: Int = 0,
    val photos: List<ReportPhoto> = emptyList(),
    val summaryTitle: String = "",
    val summary: String = "",
    val periodTitle: String = ""
) {
    val isEmpty: Boolean get() = memoryCount == 0
}
package com.recallingmemories.domain.usecase

/** 地图打卡点标记的文案与相机策略，供 UI 与单元测试共用。 */
object MapMarkerPolicy {

    /** 标记内显示的打卡条数徽标：0 条不显示数字，超过 99 显示 99+。 */
    fun badgeText(count: Int): String = when {
        count <= 0 -> "·"
        count > 99 -> "99+"
        else -> count.toString()
    }

    /** 多个地点使用 bounds 自适应缩放；仅一个地点时直接聚焦到该点并固定缩放级别。 */
    fun shouldFitBounds(clusterCount: Int): Boolean = clusterCount >= 2

    /** 地图卡片标记第一行：优先显示地点名，地点为空时退回到记忆文字摘要。 */
    fun markerTitle(locationName: String?, memoryText: String): String {
        val title = locationName?.trim().orEmpty()
        if (title.isNotEmpty()) return title
        val snippet = collapseWhitespace(memoryText)
        return snippet.ifEmpty { "这里" }
    }

    /**
     * 地图卡片标记第二行：优先显示记忆文字摘要；同地点多条记忆时前缀打卡条数，
     * 没有文字时仍然给出可读的打卡说明，避免出现空白卡片。
     */
    fun markerSubtitle(memoryText: String, count: Int): String {
        val snippet = collapseWhitespace(memoryText)
        val countLabel = if (count > 1) "${count}条打卡" else ""
        return when {
            countLabel.isNotEmpty() && snippet.isNotEmpty() -> "$countLabel · $snippet"
            snippet.isNotEmpty() -> snippet
            countLabel.isNotEmpty() -> countLabel
            else -> "查看这条记忆"
        }
    }

    /** 没有照片时头像圆内显示的首字：按码点截取，避免把 emoji/生僻字截成半个字符。 */
    fun markerAvatarChar(title: String?): String {
        val cleaned = title?.trim().orEmpty()
        if (cleaned.isEmpty()) return "忆"
        val end = cleaned.offsetByCodePoints(0, 1)
        return cleaned.substring(0, end)
    }

    private fun collapseWhitespace(text: String): String =
        text.replace(Regex("\\s+"), " ").trim()

    const val SINGLE_POINT_ZOOM = 16.5f
}
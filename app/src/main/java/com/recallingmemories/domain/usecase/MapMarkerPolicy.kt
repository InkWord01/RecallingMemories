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

    const val SINGLE_POINT_ZOOM = 16.5f
}
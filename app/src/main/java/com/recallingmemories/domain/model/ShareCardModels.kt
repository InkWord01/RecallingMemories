package com.recallingmemories.domain.model

/** 分享卡片画幅，尺寸与 Canvas 渲染像素一一对应，避免不同比例导出时裁剪错位。 */
enum class ShareCardAspect(val width: Int, val height: Int, val label: String) {
    RATIO_3_4(1080, 1440, "3:4"),
    RATIO_9_16(1080, 1920, "9:16"),
    RATIO_1_1(1080, 1080, "1:1");

    val ratio: Float
        get() = width.toFloat() / height.toFloat()
}

/** 分享卡片日期显示样式。 */
enum class ShareDateStyle(val label: String) {
    YEAR_MONTH_DAY("年月日"),
    MONTH_DAY("月日"),
    YEAR_ONLY("仅年份")
}

/** 分享卡片自定义选项，默认值与旧版极简卡片保持一致。 */
data class ShareCardOptions(
    val aspect: ShareCardAspect = ShareCardAspect.RATIO_3_4,
    val hideLocation: Boolean = false,
    val hideWeather: Boolean = false,
    val hidePeople: Boolean = false,
    val hideSpecificTime: Boolean = false,
    val dateStyle: ShareDateStyle = ShareDateStyle.YEAR_MONTH_DAY,
    val showWatermark: Boolean = true,
    val usePhotoCover: Boolean = true,
    val coverPhotoId: String? = null
)
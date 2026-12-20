package com.recallingmemories.domain.usecase

import com.recallingmemories.domain.model.Attachment
import com.recallingmemories.domain.model.Memory
import com.recallingmemories.domain.model.Person
import com.recallingmemories.domain.model.ShareCardOptions
import com.recallingmemories.domain.model.ShareDateStyle
import com.recallingmemories.domain.model.WeatherOptions
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * 分享卡片内容计算（纯 Kotlin，可在 JVM 单测中验证隐私开关、日期格式与封面选择）。
 * 渲染器与界面预览都从这里取可见内容，确保关闭某项后确实不会出现在渲染结果中。
 */
object ShareCardPolicy {

    fun formatDate(date: Date, style: ShareDateStyle, hideSpecificTime: Boolean): String {
        val pattern = when (style) {
            ShareDateStyle.YEAR_ONLY -> "yyyy 年"
            ShareDateStyle.MONTH_DAY -> if (hideSpecificTime) "M 月 d 日" else "M 月 d 日 HH:mm"
            ShareDateStyle.YEAR_MONTH_DAY -> if (hideSpecificTime) "yyyy 年 M 月 d 日" else "yyyy 年 M 月 d 日 HH:mm"
        }
        return SimpleDateFormat(pattern, Locale.CHINA).format(date)
    }

    fun visibleLocation(memory: Memory, options: ShareCardOptions): String? {
        if (options.hideLocation) return null
        return memory.locationName?.trim()?.takeIf { it.isNotEmpty() }
    }

    fun visibleWeather(memory: Memory, options: ShareCardOptions): String? {
        if (options.hideWeather) return null
        return WeatherOptions.displayText(memory.weatherIcon)
    }

    /** 顶部元信息行：地点与天气合并展示以减少占行，未知天气码安全忽略。 */
    fun metaLine(memory: Memory, options: ShareCardOptions): String? {
        val location = visibleLocation(memory, options)
        val weather = visibleWeather(memory, options)
        return listOfNotNull(
            location?.let { "📍 $it" },
            weather
        ).joinToString(" · ").takeIf { it.isNotEmpty() }
    }

    fun visiblePeople(memory: Memory, options: ShareCardOptions): List<Person> {
        if (options.hidePeople) return emptyList()
        return memory.people.filter { it.name.trim().isNotEmpty() }
    }

    /** 可作为分享封面的照片附件（静态照片/实况照片），按拍摄时间升序。 */
    fun coverPhotos(memory: Memory): List<Attachment> =
        memory.attachments
            .filter { it.kind == Attachment.Kind.PHOTO || it.kind == Attachment.Kind.LIVE_PHOTO }
            .sortedBy { it.createdAt.time }

    fun coverPhoto(memory: Memory, options: ShareCardOptions): Attachment? {
        if (!options.usePhotoCover) return null
        val photos = coverPhotos(memory)
        if (photos.isEmpty()) return null
        val selectedId = options.coverPhotoId
        return if (selectedId != null) {
            photos.firstOrNull { it.id.toString() == selectedId } ?: photos.first()
        } else {
            photos.first()
        }
    }

    /** 渲染优先使用原图路径（画布 1080 宽足够清晰），缺失时回退缩略图。 */
    fun coverImagePath(attachment: Attachment?): String? = attachment?.let {
        it.path.trim().takeIf(String::isNotEmpty)
            ?: it.thumbnailPath?.trim()?.takeIf(String::isNotEmpty)
    }

    fun peopleSummary(people: List<Person>, maxNames: Int = 3): String {
        val names = people.map { it.name.trim() }.filter { it.isNotEmpty() }
        if (names.isEmpty()) return ""
        val shown = names.take(maxNames).joinToString("、")
        return if (names.size > maxNames) "与 $shown 等 ${names.size} 人" else "与 $shown"
    }
}
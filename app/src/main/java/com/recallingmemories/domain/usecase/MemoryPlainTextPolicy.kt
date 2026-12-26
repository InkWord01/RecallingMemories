package com.recallingmemories.domain.usecase

import com.recallingmemories.domain.model.Memory
import com.recallingmemories.domain.model.WeatherOptions
import java.text.SimpleDateFormat
import java.util.Locale

/** 把一条记忆格式化为可复制的纯文本：按日期、天气/心情、地点、人物、标签、正文顺序输出，忽略空白与未知天气。 */
object MemoryPlainTextPolicy {

    fun format(memory: Memory): String {
        val lines = mutableListOf<String>()
        lines += SimpleDateFormat("yyyy年M月d日 HH:mm", Locale.CHINA).format(memory.createdAt)
        val headerMeta = buildList {
            WeatherOptions.displayText(memory.weatherIcon)?.let { add("天气：$it") }
            memory.moodTag?.trim()?.takeIf { it.isNotEmpty() }?.let { add("心情：$it") }
        }
        if (headerMeta.isNotEmpty()) lines += headerMeta.joinToString(" · ")

        memory.locationName?.trim()?.takeIf { it.isNotEmpty() }?.let { lines += "地点：$it" }
        val people = memory.people
            .map { it.name.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
        if (people.isNotEmpty()) lines += "和谁在一起：${people.joinToString("、")}"
        val tags = memory.tags
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
        if (tags.isNotEmpty()) lines += tags.joinToString(" ") { "#$it" }

        val body = MarkdownFormat.plainText(memory.text).trim()
        if (body.isNotEmpty()) {
            lines += ""
            lines += body
        }
        return lines.joinToString("\n")
    }
}
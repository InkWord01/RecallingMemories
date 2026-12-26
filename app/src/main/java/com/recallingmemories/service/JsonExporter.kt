package com.recallingmemories.service

import com.recallingmemories.domain.model.Attachment
import com.recallingmemories.domain.model.ExportContentOptions
import com.recallingmemories.domain.model.Memory
import com.recallingmemories.domain.model.Person
import com.recallingmemories.domain.model.WeatherOptions
import com.recallingmemories.domain.usecase.ExportPolicy
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 结构化 JSON 导出（纯 Kotlin 实现，无 Android 依赖、无反射序列化）。
 * 包含记忆、人物、标签与附件相对路径，便于用户二次处理或迁移到其它工具。
 */
@Singleton
class JsonExporter @Inject constructor() {

    fun export(
        memories: List<Memory>,
        options: ExportContentOptions = ExportContentOptions(),
        filesDir: String? = null,
        exportedAt: Date = Date()
    ): String {
        val prepared = ExportPolicy.applyOptions(memories, options)
        val peopleById = LinkedHashMap<String, Person>()
        val tagCounts = LinkedHashMap<String, Int>()
        var mediaCount = 0
        var audioCount = 0
        prepared.forEach { memory ->
            memory.people.forEach { peopleById.putIfAbsent(it.id.toString(), it) }
            memory.tags.forEach { tag -> tagCounts[tag] = (tagCounts[tag] ?: 0) + 1 }
            memory.attachments.forEach { attachment ->
                if (attachment.kind == Attachment.Kind.AUDIO) audioCount++ else mediaCount++
            }
        }
        val people = peopleById.values.toList()
        val sortedTags = tagCounts.entries.sortedWith(
            compareByDescending<Map.Entry<String, Int>> { it.value }.thenBy { it.key }
        )
        val isoFormat = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ssXXX", Locale.CHINA).apply {
            timeZone = java.util.TimeZone.getDefault()
        }
        val dateFormat = SimpleDateFormat("yyyy-MM-dd", Locale.CHINA)

        return buildString {
            appendLine("{")
            appendLine("  \"formatVersion\": ${ExportPolicy.FORMAT_VERSION},")
            appendLine("  \"app\": ${jsonString("拾忆")},")
            appendLine("  \"exportedAt\": ${jsonString(isoFormat.format(exportedAt))},")
            appendLine("  \"options\": {")
            appendLine("    \"includePhotos\": ${options.includePhotos},")
            appendLine("    \"includeAudio\": ${options.includeAudio},")
            appendLine("    \"includeLocation\": ${options.includeLocation},")
            appendLine("    \"includePeople\": ${options.includePeople},")
            appendLine("    \"favoritesOnly\": ${options.favoritesOnly}")
            appendLine("  },")
            appendLine("  \"stats\": {")
            appendLine("    \"memoryCount\": ${prepared.size},")
            appendLine("    \"favoriteCount\": ${prepared.count { it.isFavorite }},")
            appendLine("    \"peopleCount\": ${people.size},")
            appendLine("    \"tagCount\": ${sortedTags.size},")
            appendLine("    \"photoCount\": $mediaCount,")
            appendLine("    \"audioCount\": $audioCount")
            appendLine("  },")
            if (prepared.isNotEmpty()) {
                appendLine("  \"dateRange\": {")
                appendLine("    \"from\": ${jsonString(dateFormat.format(prepared.first().createdAt))},")
                appendLine("    \"to\": ${jsonString(dateFormat.format(prepared.last().createdAt))}")
                appendLine("  },")
            } else {
                appendLine("  \"dateRange\": null,")
            }

            appendLine("  \"people\": [")
            people.forEachIndexed { index, person ->
                appendLine("    {")
                appendLine("      \"id\": ${jsonString(person.id.toString())},")
                appendLine("      \"name\": ${jsonString(person.name)},")
                appendLine("      \"relationship\": ${nullableJsonString(person.relationship)},")
                appendLine("      \"note\": ${nullableJsonString(person.note)}")
                append("    }")
                appendLine(if (index < people.lastIndex) "," else "")
            }
            appendLine("  ],")

            appendLine("  \"tags\": [")
            sortedTags.forEachIndexed { index, (name, count) ->
                append("    { \"name\": ${jsonString(name)}, \"count\": $count }")
                appendLine(if (index < sortedTags.lastIndex) "," else "")
            }
            appendLine("  ],")

            appendLine("  \"memories\": [")
            prepared.forEachIndexed { index, memory ->
                appendMemory(memory, isoFormat, filesDir, indent = "    ")
                appendLine(if (index < prepared.lastIndex) "," else "")
            }
            appendLine("  ]")
            append("}")
            appendLine()
        }
    }

    private fun StringBuilder.appendMemory(
        memory: Memory,
        isoFormat: SimpleDateFormat,
        filesDir: String?,
        indent: String
    ) {
        appendLine("$indent{")
        appendLine("$indent  \"id\": ${jsonString(memory.id.toString())},")
        appendLine("$indent  \"text\": ${jsonString(memory.text)},")
        appendLine("$indent  \"createdAt\": ${jsonString(isoFormat.format(memory.createdAt))},")
        appendLine("$indent  \"createdAtMillis\": ${memory.createdAt.time},")
        appendLine("$indent  \"moodTag\": ${nullableJsonString(memory.moodTag)},")
        val music = memory.music?.let { m ->
            buildString {
                append("{")
                append("\"title\": ${jsonString(m.title)}, ")
                append("\"artist\": ${jsonString(m.artist)}, ")
                append("\"album\": ${nullableJsonString(m.album)}, ")
                append("\"platform\": ${jsonString(m.platform.raw)}, ")
                append("\"trackId\": ${nullableJsonString(m.trackId)}, ")
                append("\"sourceKind\": ${jsonString(m.sourceKind.raw)}")
                append("}")
            }
        }
        appendLine("$indent  \"music\": ${music ?: "null"},")
        val weather = WeatherOptions.fromCode(memory.weatherIcon)?.let { option ->
            buildString {
                append("{")
                append("\"code\": ${jsonString(option.code)}, ")
                append("\"label\": ${jsonString(option.label)}")
                append("}")
            }
        }
        appendLine("$indent  \"weather\": ${weather ?: "null"},")
        appendLine("$indent  \"tags\": [${memory.tags.joinToString(", ") { jsonString(it) }}],")
        appendLine("$indent  \"isFavorite\": ${memory.isFavorite},")

        val location = memory.locationName?.let { name ->
            buildString {
                append("{")
                append("\"name\": ${jsonString(name)}")
                memory.latitude?.let { append(", \"latitude\": $it") }
                memory.longitude?.let { append(", \"longitude\": $it") }
                append("}")
            }
        }
        appendLine("$indent  \"location\": ${location ?: "null"},")

        appendLine("$indent  \"people\": [")
        memory.people.forEachIndexed { index, person ->
            append("$indent    { \"id\": ${jsonString(person.id.toString())}, \"name\": ${jsonString(person.name)} }")
            appendLine(if (index < memory.people.lastIndex) "," else "")
        }
        appendLine("$indent  ],")

        appendLine("$indent  \"attachments\": [")
        memory.attachments.forEachIndexed { index, attachment ->
            appendAttachment(attachment, isoFormat, filesDir, indent = "$indent    ")
            appendLine(if (index < memory.attachments.lastIndex) "," else "")
        }
        appendLine("$indent  ]")
        append("$indent}")
    }

    private fun StringBuilder.appendAttachment(
        attachment: Attachment,
        isoFormat: SimpleDateFormat,
        filesDir: String?,
        indent: String
    ) {
        val relativePath = ExportPolicy.relativeAttachmentPath(attachment.path, filesDir)
        val relativeThumb = attachment.thumbnailPath?.takeIf { it.isNotBlank() }?.let {
            ExportPolicy.relativeAttachmentPath(it, filesDir)
        }
        append(indent)
        append("{")
        append("\"id\": ${jsonString(attachment.id.toString())}, ")
        append("\"kind\": ${jsonString(attachment.kind.rawValue)}, ")
        append("\"relativePath\": ${jsonString(relativePath)}, ")
        append("\"thumbnailRelativePath\": ${nullableJsonString(relativeThumb)}, ")
        append("\"durationSeconds\": ${attachment.duration?.toString() ?: "null"}, ")
        append("\"createdAt\": ${jsonString(isoFormat.format(attachment.createdAt))}")
        append("}")
    }

    private fun nullableJsonString(value: String?): String =
        if (value == null) "null" else jsonString(value)

    private fun jsonString(value: String): String {
        val sb = StringBuilder(value.length + 2)
        sb.append('"')
        for (ch in value) {
            when (ch) {
                '\\' -> sb.append("\\\\")
                '"' -> sb.append("\\\"")
                '\n' -> sb.append("\\n")
                '\r' -> sb.append("\\r")
                '\t' -> sb.append("\\t")
                '\b' -> sb.append("\\b")
                '\u000C' -> sb.append("\\f")
                else -> if (ch < ' ') {
                    sb.append(String.format(Locale.US, "\\u%04x", ch.code))
                } else {
                    sb.append(ch)
                }
            }
        }
        sb.append('"')
        return sb.toString()
    }
}
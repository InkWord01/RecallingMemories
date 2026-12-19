package com.recallingmemories.service

import com.recallingmemories.domain.model.Memory
import java.text.SimpleDateFormat
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class MarkdownExporter @Inject constructor() {
    fun export(memories: List<Memory>): String {
        val sb = StringBuilder()
        sb.appendLine("# 拾忆记忆导出")
        sb.appendLine()

        val grouped = memories.groupBy { memory ->
            SimpleDateFormat("yyyy-MM-dd", Locale.CHINA).format(memory.createdAt)
        }

        for ((date, dayMemories) in grouped) {
            sb.appendLine("## $date")
            sb.appendLine()

            for (memory in dayMemories) {
                val time = SimpleDateFormat("HH:mm", Locale.CHINA).format(memory.createdAt)
                sb.appendLine("### $time")
                sb.appendLine()

                if (memory.text.isNotEmpty()) {
                    sb.appendLine(memory.text)
                    sb.appendLine()
                }

                memory.locationName?.let {
                    sb.appendLine("- 📍 $it")
                }

                if (memory.people.isNotEmpty()) {
                    val names = memory.people.joinToString("、") { it.name }
                    sb.appendLine("- 👥 $names")
                }

                if (memory.tags.isNotEmpty()) {
                    sb.appendLine("- 标签：${memory.tags.joinToString("、")}")
                }

                memory.moodTag?.let {
                    sb.appendLine("- $it")
                }

                sb.appendLine()
            }
        }

        return sb.toString()
    }
}

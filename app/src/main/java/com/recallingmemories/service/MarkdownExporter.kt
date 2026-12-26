package com.recallingmemories.service

import com.recallingmemories.domain.model.ExportContentOptions
import com.recallingmemories.domain.model.Memory
import com.recallingmemories.domain.model.WeatherOptions
import com.recallingmemories.domain.usecase.ExportPolicy
import com.recallingmemories.domain.usecase.VideoAttachmentPolicy
import java.text.SimpleDateFormat
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class MarkdownExporter @Inject constructor() {
    fun export(
        memories: List<Memory>,
        options: ExportContentOptions = ExportContentOptions()
    ): String {
        val prepared = ExportPolicy.applyOptions(memories, options)
        val sb = StringBuilder()
        sb.appendLine("# 拾忆记忆导出")
        sb.appendLine()
        sb.appendLine("> 导出时间：${SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.CHINA).format(java.util.Date())}")
        val favoriteCount = prepared.count { it.isFavorite }
        sb.appendLine("> 共 ${prepared.size} 条记忆" + if (favoriteCount > 0) "（其中收藏 $favoriteCount 条）" else "")
        sb.appendLine()

        val grouped = prepared.groupBy { memory ->
            SimpleDateFormat("yyyy-MM-dd", Locale.CHINA).format(memory.createdAt)
        }

        for ((date, dayMemories) in grouped) {
            sb.appendLine("## $date")
            sb.appendLine()

            for (memory in dayMemories) {
                val time = SimpleDateFormat("HH:mm", Locale.CHINA).format(memory.createdAt)
                sb.appendLine("### $time" + if (memory.isFavorite) " · ⭐ 收藏" else "")
                sb.appendLine()

                if (memory.text.isNotEmpty()) {
                    sb.appendLine(memory.text)
                    sb.appendLine()
                }

                WeatherOptions.fromCode(memory.weatherIcon)?.let {
                    sb.appendLine("- 天气：${it.displayText}")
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

                val photoCount = ExportPolicy.visualAttachments(memory).size
                if (photoCount > 0) {
                    sb.appendLine("- 照片：$photoCount 张")
                }
                val audioCount = ExportPolicy.audioAttachments(memory).size
                if (audioCount > 0) {
                    sb.appendLine("- 语音：$audioCount 段")
                }
                val videos = ExportPolicy.videoAttachments(memory)
                if (videos.isNotEmpty()) {
                    val totalMs = videos.sumOf { ((it.duration ?: 0.0) * 1000.0).toLong() }
                    val durationNote = if (totalMs > 0L) {
                        "（共约 ${VideoAttachmentPolicy.formatDuration(totalMs)}）"
                    } else ""
                    sb.appendLine("- 视频：${videos.size} 段$durationNote")
                }

                memory.music?.let { music ->
                    val line = listOf(music.title, music.artist)
                        .filter { it.isNotBlank() }
                        .joinToString(" - ")
                    val platform = music.platform
                        .takeIf { it != com.recallingmemories.domain.model.MusicPlatform.MANUAL }
                        ?.label
                    sb.appendLine("- 背景音乐：$line" + (platform?.let { "（$it）" } ?: ""))
                }

                memory.moodTag?.let {
                    sb.appendLine("- 心情：$it")
                }

                sb.appendLine()
            }
        }

        return sb.toString()
    }
}
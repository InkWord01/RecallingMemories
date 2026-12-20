package com.recallingmemories.domain.usecase

import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * 自动备份到指定文件夹的命名与轮换策略（纯逻辑，可 JVM 单测）。
 * 仅管理应用自己生成的文件名，绝不触碰用户放入同一文件夹的其他文件。
 */
object AutoBackupPolicy {
    const val PREFIX = "RecallingMemories_auto_"
    const val SUFFIX = ".zip"
    const val DEFAULT_KEEP_COUNT = 7

    private val NAME_REGEX = Regex("^RecallingMemories_auto_\\d{8}_\\d{6}\\.zip$")

    fun buildFileName(
        timestampMillis: Long,
        zone: ZoneId = ZoneId.systemDefault()
    ): String {
        val stamp = DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss", Locale.US)
            .format(Instant.ofEpochMilli(timestampMillis).atZone(zone))
        return "$PREFIX$stamp$SUFFIX"
    }

    fun isAutoBackupName(name: String): Boolean = NAME_REGEX.matches(name)

    /** 返回应删除的旧自动备份文件名；按时间戳文件名倒序保留最新 keepCount 份。 */
    fun obsoleteNames(
        existingNames: List<String>,
        keepCount: Int = DEFAULT_KEEP_COUNT
    ): List<String> {
        val autoNames = existingNames.filter(::isAutoBackupName).distinct().sortedDescending()
        return autoNames.drop(keepCount.coerceAtLeast(1))
    }
}
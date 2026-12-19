package com.recallingmemories.service

import java.io.File

/**
 * 备份恢复的安全校验纯逻辑：zip 路径穿越、条目/总大小限制、数据库校验和与文件头。
 */
object BackupValidationPolicy {
    const val MAX_ENTRIES = 20_000
    const val MAX_ENTRY_BYTES = 512L * 1024 * 1024
    const val MAX_TOTAL_BYTES = 2L * 1024 * 1024 * 1024
    const val SQLITE_HEADER = "SQLite format 3\u0000"

    /**
     * 解析 zip 条目在 staging 根目录下的安全落点；路径穿越或非法落点返回 null。
     */
    fun resolveSafeTarget(root: File, entryName: String): File? {
        if (entryName.isBlank()) return null
        val normalized = entryName.replace('\\', '/')
        if (normalized.startsWith("/") ||
            Regex("^[A-Za-z]:").containsMatchIn(normalized) ||
            normalized.split('/').any { it == ".." }
        ) {
            return null
        }
        val rootCanonical = root.canonicalPath
        val rootPrefix = rootCanonical + File.separator
        val target = File(root, normalized)
        val targetCanonical = target.canonicalPath
        return if (targetCanonical == rootCanonical || targetCanonical.startsWith(rootPrefix)) {
            target
        } else {
            null
        }
    }

    fun exceedsSizeLimit(entryBytes: Long, totalBytes: Long): Boolean =
        entryBytes > MAX_ENTRY_BYTES || totalBytes > MAX_TOTAL_BYTES

    fun checksumMatches(expectedSha: String, actualSha: String): Boolean =
        expectedSha.isBlank() || expectedSha.equals(actualSha, ignoreCase = true)

    fun hasValidSqliteHeader(header: ByteArray): Boolean =
        header.size >= 16 && String(header, 0, 16, Charsets.US_ASCII) == SQLITE_HEADER
}

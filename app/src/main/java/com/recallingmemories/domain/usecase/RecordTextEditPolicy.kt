package com.recallingmemories.domain.usecase

/** 记录页文本撤销历史的快照，文本与选区一起恢复，撤销后光标回到编辑前的位置。 */
data class RecordTextSnapshot(
    val text: String,
    val selectionStart: Int = text.length,
    val selectionEnd: Int = selectionStart
)

/**
 * 记录页文本编辑策略：
 * - 单字符输入/删除（按 Unicode 码点计数，兼容 emoji）归为连续打字，800ms 窗口内合并为一步撤销；
 * - 粘贴、格式化、模板、语音转写、@ 补全等一次改动多个字符的操作作为独立撤销步骤；
 * - 撤销栈上限 100 步，避免长文本输入占用过多内存。
 */
object RecordTextEditPolicy {
    const val TYPING_COALESCE_KEY = "typing"
    const val MAX_UNDO_STEPS = 100

    fun isContinuousTyping(oldText: String, newText: String): Boolean {
        if (oldText == newText) return false
        // 去掉公共前后缀后，仅剩一个码点的净增/净减才算单字符输入或删除；
        // 覆盖选区替换、粘贴多字符等非连续输入，避免与打字误合并成一步撤销。
        var prefix = 0
        val maxPrefix = minOf(oldText.length, newText.length)
        while (prefix < maxPrefix && oldText[prefix] == newText[prefix]) prefix++
        var oldEnd = oldText.length
        var newEnd = newText.length
        while (oldEnd > prefix && newEnd > prefix &&
            oldText[oldEnd - 1] == newText[newEnd - 1]
        ) {
            oldEnd--
            newEnd--
        }
        val oldRemaining = oldText.substring(prefix, oldEnd)
        val newRemaining = newText.substring(prefix, newEnd)
        val changedCodePoints =
            oldRemaining.codePointCount(0, oldRemaining.length) +
                newRemaining.codePointCount(0, newRemaining.length)
        return changedCodePoints == 1
    }

    fun coalesceKey(oldText: String, newText: String): String? =
        if (isContinuousTyping(oldText, newText)) TYPING_COALESCE_KEY else null
}
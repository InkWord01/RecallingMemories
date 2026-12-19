package com.recallingmemories.domain.usecase

/** 记录页保存校验与心情标签回退规则（纯逻辑，可单测）。 */
object RecordSavePolicy {
    fun canSave(text: String, hasAttachments: Boolean): Boolean =
        text.isNotBlank() || hasAttachments

    /** 优先使用用户选中的心情标签，否则按心情指数分段生成默认标签。 */
    fun deriveMoodTag(selectedMood: String?, score: Float): String {
        if (!selectedMood.isNullOrBlank()) return selectedMood
        return when {
            score < 20f -> "低落"
            score < 40f -> "忧郁"
            score < 60f -> "平静"
            score < 80f -> "舒畅"
            else -> "愉悦"
        }
    }
}

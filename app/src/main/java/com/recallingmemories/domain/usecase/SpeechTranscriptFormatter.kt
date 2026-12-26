package com.recallingmemories.domain.usecase

/**
 * 离线语音识别结果清洗：Vosk 中文模型输出的词之间常带空格（如「今天 天气 很 好」），
 * 写入中文记录时应去除汉字之间的空格，同时保留英文单词之间的空格。
 */
object SpeechTranscriptFormatter {
    fun normalize(raw: String): String {
        val tokens = raw.replace('\u3000', ' ')
            .trim()
            .split(Regex("\\s+"))
            .filter { it.isNotEmpty() }
        if (tokens.isEmpty()) return ""
        val sb = StringBuilder()
        for (token in tokens) {
            if (sb.isNotEmpty() && needsSpace(sb.last(), token.first())) {
                sb.append(' ')
            }
            sb.append(token)
        }
        return sb.toString().trim()
    }

    private fun needsSpace(previous: Char, next: Char): Boolean {
        if (isCjk(previous) || isCjk(next)) return false
        if (isCjkPunctuation(previous) || isCjkPunctuation(next)) return false
        return true
    }

    private fun isCjk(ch: Char): Boolean {
        val code = ch.code
        return code in 0x3400..0x9FFF ||
            code in 0xF900..0xFAFF ||
            code in 0x20000..0x2FA1F
    }

    private fun isCjkPunctuation(ch: Char): Boolean =
        ch in "，。！？、；：（）《》「」『』【】…—～·"
}
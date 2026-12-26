package com.recallingmemories.domain.usecase

/**
 * 记录页使用的轻量行内 Markdown：
 * - `**文字**` 加粗；
 * - `*文字*` 斜体；
 * - 行首 `- ` 在展示时画成圆点 `• `。
 *
 * 约定：标记跨行无效，粗体优先于斜体匹配；空标记对（`****` / `**`）不产生样式，
 * 但会在展示文本中隐藏，只在光标位于其中时让对应按钮高亮。
 * 这里只做纯文本解析与选区切换，不依赖 Compose，便于单测。
 */
object MarkdownFormat {

    enum class InlineStyle(val marker: String) {
        BOLD("**"),
        ITALIC("*")
    }

    /** 一段已配对的原始文本区间（不含两侧标记）。 */
    data class StyleSpan(
        val style: InlineStyle,
        val rawStart: Int,
        val rawEndExclusive: Int
    ) {
        val markerLength: Int get() = style.marker.length
    }

    /**
     * 解析结果：
     * - [display] 为隐藏标记后的展示文本；
     * - [spans] 使用原始文本坐标；
     * - `*DisplayRanges` 使用展示文本闭区间坐标（供富文本着色）；
     * - 两个映射数组长度分别为 raw.length + 1 与 display.length + 1，用于编辑器光标映射。
     */
    class Parsed(
        val raw: String,
        val display: String,
        val spans: List<StyleSpan>,
        val boldDisplayRanges: List<IntRange>,
        val italicDisplayRanges: List<IntRange>,
        val rawToDisplay: IntArray,
        val displayToRaw: IntArray
    )

    data class ToggleResult(
        val text: String,
        val selectionStart: Int,
        val selectionEnd: Int
    )

    private data class Token(val isStars: Boolean, val start: Int, val end: Int)

    private fun tokenize(line: String): List<Token> {
        val tokens = mutableListOf<Token>()
        var cursor = 0
        while (cursor < line.length) {
            val start = cursor
            if (line[cursor] == '*') {
                while (cursor < line.length && line[cursor] == '*') cursor++
            } else {
                while (cursor < line.length && line[cursor] != '*') cursor++
            }
            tokens.add(Token(line[start] == '*', start, cursor))
        }
        return tokens
    }

    fun parse(raw: String): Parsed {
        val hidden = BooleanArray(raw.length)
        val rawSpans = mutableListOf<StyleSpan>()

        var lineStart = 0
        while (lineStart <= raw.length) {
            val nextBreak = raw.indexOf('\n', lineStart)
            val lineEnd = if (nextBreak < 0) raw.length else nextBreak
            parseLine(raw.substring(lineStart, lineEnd), lineStart, hidden, rawSpans)
            if (nextBreak < 0) break
            lineStart = nextBreak + 1
        }

        val rawToDisplay = IntArray(raw.length + 1)
        val displayToRawKeep = IntArray(raw.length)
        val displayBuilder = StringBuilder(raw.length)
        for (index in raw.indices) {
            rawToDisplay[index] = displayBuilder.length
            if (hidden[index]) continue
            displayToRawKeep[displayBuilder.length] = index
            val isBulletDash = raw[index] == '-' &&
                index + 1 < raw.length &&
                raw[index + 1] == ' ' &&
                (index == 0 || raw[index - 1] == '\n')
            displayBuilder.append(if (isBulletDash) '•' else raw[index])
        }
        val displayLength = displayBuilder.length
        rawToDisplay[raw.length] = displayLength

        val emptySpans = rawSpans.filter { it.rawStart == it.rawEndExclusive }
        val displayToRaw = IntArray(displayLength + 1)
        if (displayLength == 0) {
            // 只有被隐藏的空标记对：把展示区唯一的光标位置映射到标记对中间。
            displayToRaw[0] = raw.length / 2
        } else {
            val firstVisibleRaw = displayToRawKeep[0]
            // 行首若紧跟空标记对，点按开头时直接进入这对标记中间。
            displayToRaw[0] = emptySpans.lastOrNull { it.rawStart <= firstVisibleRaw }?.rawStart
                ?: firstVisibleRaw
            for (displayIndex in 1 until displayLength) {
                // 行中落在下一可见字符之前（若前一段有闭标记则自动跳过）；
                // 若两者之间夹着空标记对，则直接进入标记对中间。
                val previousRaw = displayToRawKeep[displayIndex - 1]
                val nextRaw = displayToRawKeep[displayIndex]
                displayToRaw[displayIndex] = emptySpans
                    .firstOrNull { it.rawStart in (previousRaw + 1) until nextRaw }
                    ?.rawStart ?: nextRaw
            }
            // 末尾落在最后一个可见字符之后、闭标记之前，继续输入时仍是同一段样式。
            val endCandidate = (displayToRawKeep[displayLength - 1] + 1).coerceAtMost(raw.length)
            // 若末尾跟着空标记对，则进入标记对中间。
            displayToRaw[displayLength] = emptySpans.firstOrNull { it.rawStart >= endCandidate }?.rawStart
                ?: endCandidate
        }

        val boldRanges = mutableListOf<IntRange>()
        val italicRanges = mutableListOf<IntRange>()
        rawSpans.forEach { span ->
            val displayStart = rawToDisplay[span.rawStart]
            val displayEnd = displayStart + (span.rawEndExclusive - span.rawStart) - 1
            if (displayEnd >= displayStart) {
                when (span.style) {
                    InlineStyle.BOLD -> boldRanges.add(displayStart..displayEnd)
                    InlineStyle.ITALIC -> italicRanges.add(displayStart..displayEnd)
                }
            }
        }

        return Parsed(
            raw = raw,
            display = displayBuilder.toString(),
            spans = rawSpans,
            boldDisplayRanges = boldRanges,
            italicDisplayRanges = italicRanges,
            rawToDisplay = rawToDisplay,
            displayToRaw = displayToRaw
        )
    }

    /**
     * 解析单行：星号连续段（token）之间交替出现文字段，
     * 一段文字两侧的星号段可拆成「前一段的闭标记 + 后一段的开标记」，
     * 因此支持 `**粗体***斜体*`、`*斜体***粗体**` 这类相邻样式。
     * 无法闭合的双星号当作空斜体标记对隐藏；单个未配对星号与 3 枚以上的星号串保留为普通字符。
     */
    private fun parseLine(
        line: String,
        lineStart: Int,
        hidden: BooleanArray,
        rawSpans: MutableList<StyleSpan>
    ) {
        val tokens = tokenize(line)
        var openStyle: InlineStyle? = null
        var openMarkerStart = 0
        var openContentStart = 0
        var openContentEnd = 0

        fun hideRange(start: Int, length: Int) {
            for (offset in 0 until length) {
                val index = start + offset
                if (index in hidden.indices) hidden[index] = true
            }
        }

        fun rollbackUnclosed() {
            val style = openStyle ?: return
            if (style == InlineStyle.BOLD) {
                // 未闭合的 ** 视为点按 I 留下的空斜体标记对，隐藏并把光标位置留在中间。
                hideRange(openMarkerStart, 2)
                val middle = openMarkerStart + 1
                rawSpans.add(StyleSpan(InlineStyle.ITALIC, middle, middle))
            }
            // 单个未闭合的 * 保留为普通字符。
            openStyle = null
        }

        for (tokenIndex in tokens.indices) {
            val token = tokens[tokenIndex]
            if (!token.isStars) continue
            var remaining = token.end - token.start
            var remainingStart = token.start

            if (openStyle != null) {
                val style = openStyle!!
                val markerLength = style.marker.length
                if (remaining >= markerLength) {
                    val closerStart = lineStart + remainingStart
                    hideRange(openMarkerStart, markerLength)
                    hideRange(closerStart, markerLength)
                    rawSpans.add(StyleSpan(style, openContentStart, openContentEnd))
                    openStyle = null
                    remaining -= markerLength
                    remainingStart += markerLength
                } else {
                    rollbackUnclosed()
                }
            }

            if (openStyle != null || remaining <= 0) continue
            val hasFollowingText = tokenIndex + 1 < tokens.size && !tokens[tokenIndex + 1].isStars
            if (hasFollowingText) {
                when (remaining) {
                    1, 2 -> {
                        openStyle = if (remaining == 1) InlineStyle.ITALIC else InlineStyle.BOLD
                        openMarkerStart = lineStart + remainingStart
                        openContentStart = lineStart + tokens[tokenIndex + 1].start
                        openContentEnd = lineStart + tokens[tokenIndex + 1].end
                    }
                    // 3 枚及以上的星号串（如纯星号串）保留为普通字符，避免误配对。
                }
            } else {
                val globalStart = lineStart + remainingStart
                when (remaining) {
                    4 -> {
                        hideRange(globalStart, 4)
                        val middle = globalStart + 2
                        rawSpans.add(StyleSpan(InlineStyle.BOLD, middle, middle))
                    }
                    2 -> {
                        hideRange(globalStart, 2)
                        val middle = globalStart + 1
                        rawSpans.add(StyleSpan(InlineStyle.ITALIC, middle, middle))
                    }
                }
            }
        }
        if (openStyle != null) rollbackUnclosed()
    }

    /** 去掉标记后的纯文本，用于草稿摘要、分享等不需要样式的场景。 */
    fun plainText(raw: String): String = parse(raw).display

    /**
     * 点击 B / I 按钮时的选区切换：
     * - 已选中文字：若选区本身或紧邻两侧已有标记则取消标记，否则用成对标记包裹；
     * - 光标收起：若光标位于同类样式内或空标记对中间则取消，否则插入一对空标记并把光标放在中间。
     *
     * 返回值中的选区均基于新文本，可直接写入 TextFieldValue。
     */
    fun toggleInline(
        raw: String,
        selectionStart: Int,
        selectionEnd: Int,
        style: InlineStyle
    ): ToggleResult {
        val text = raw
        val marker = style.marker
        val markerLength = marker.length
        val start = minOf(selectionStart, selectionEnd).coerceIn(0, text.length)
        val end = maxOf(selectionStart, selectionEnd).coerceIn(0, text.length)

        if (start < end) {
            val selected = text.substring(start, end)
            // 1) 选中的就是含标记的完整片段：**文字** -> 文字
            if (selected.length > markerLength * 2 &&
                selected.startsWith(marker) &&
                selected.endsWith(marker)
            ) {
                val inner = selected.substring(markerLength, selected.length - markerLength)
                return ToggleResult(
                    text = text.replaceRange(start, end, inner),
                    selectionStart = start,
                    selectionEnd = start + inner.length
                )
            }
            // 2) 选区两侧紧邻着成对标记：**|文字|** -> 文字
            if (start >= markerLength &&
                end + markerLength <= text.length &&
                text.regionMatches(start - markerLength, marker, 0, markerLength) &&
                text.regionMatches(end, marker, 0, markerLength)
            ) {
                val before = text.substring(0, start - markerLength)
                val after = text.substring(end + markerLength)
                val inner = text.substring(start, end)
                return ToggleResult(
                    text = before + inner + after,
                    selectionStart = start - markerLength,
                    selectionEnd = end - markerLength
                )
            }
            // 3) 普通选区：用标记包裹并保持选区在文字上
            val wrapped = marker + selected + marker
            return ToggleResult(
                text = text.replaceRange(start, end, wrapped),
                selectionStart = start + markerLength,
                selectionEnd = end + markerLength
            )
        }

        val cursor = start
        // 光标正好在空标记对中间：**|** -> 移除
        if (isExactEmptyPair(text, cursor, marker)) {
            val newText = text.removeRange(cursor - markerLength, cursor + markerLength)
            return ToggleResult(newText, cursor - markerLength, cursor - markerLength)
        }

        val parsed = parse(text)
        val containing = parsed.spans.firstOrNull { span ->
            span.style == style && cursor >= span.rawStart && cursor <= span.rawEndExclusive
        }
        if (containing != null) {
            val markerStart = containing.rawStart - markerLength
            val closingStart = containing.rawEndExclusive
            val newText = text
                .removeRange(closingStart, closingStart + markerLength)
                .removeRange(markerStart, containing.rawStart)
            val newCursor = (cursor - markerLength).coerceIn(markerStart, newText.length)
            return ToggleResult(newText, newCursor, newCursor)
        }

        val inserted = marker + marker
        // 光标贴着另一种样式的边界时，把新空标记对放到那段样式之后，避免两组标记粘连破坏解析。
        val neighboringSpan = parsed.spans.firstOrNull { span ->
            span.style != style && (cursor == span.rawEndExclusive || cursor == span.rawStart)
        }
        val insertAt = if (neighboringSpan != null) {
            neighboringSpan.rawEndExclusive + neighboringSpan.style.marker.length
        } else {
            cursor
        }
        val newText = text.substring(0, insertAt) + inserted + text.substring(insertAt)
        val newCursor = insertAt + markerLength
        return ToggleResult(newText, newCursor, newCursor)
    }

    /** 当前光标/选区是否处于某个同类样式中，用于高亮工具栏按钮。 */
    fun isStyleActive(
        parsed: Parsed,
        selectionStart: Int,
        selectionEnd: Int,
        style: InlineStyle
    ): Boolean {
        val markerLength = style.marker.length
        val start = minOf(selectionStart, selectionEnd).coerceIn(0, parsed.raw.length)
        val end = maxOf(selectionStart, selectionEnd).coerceIn(0, parsed.raw.length)
        if (start == end) {
            return parsed.spans.any { span ->
                span.style == style && start >= span.rawStart && start <= span.rawEndExclusive
            }
        }
        return parsed.spans.any { span ->
            if (span.style != style) return@any false
            val exactContent = start == span.rawStart && end == span.rawEndExclusive
            val exactMarked = start == span.rawStart - markerLength &&
                end == span.rawEndExclusive + markerLength
            exactContent || exactMarked
        }
    }

    private fun isExactEmptyPair(text: String, cursor: Int, marker: String): Boolean {
        val length = marker.length
        if (cursor < length || cursor + length > text.length) return false
        if (!text.regionMatches(cursor - length, marker, 0, length)) return false
        if (!text.regionMatches(cursor, marker, 0, length)) return false
        // 避免把 *** 之类更长的星号串误判成一对空标记。
        if (cursor - length - 1 >= 0 && text[cursor - length - 1] == '*') return false
        if (cursor + length < text.length && text[cursor + length] == '*') return false
        return true
    }
}
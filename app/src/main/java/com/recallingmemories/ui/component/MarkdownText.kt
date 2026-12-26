package com.recallingmemories.ui.component

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import com.recallingmemories.domain.usecase.MarkdownFormat

/** 把轻量 Markdown 解析结果转成带样式的 [AnnotatedString]（不显示标记符）。 */
fun MarkdownFormat.Parsed.toAnnotatedString(): AnnotatedString = buildAnnotatedString {
    append(display)
    boldDisplayRanges.forEach { range ->
        if (range.last >= range.first) {
            addStyle(SpanStyle(fontWeight = FontWeight.Bold), range.first, range.last + 1)
        }
    }
    italicDisplayRanges.forEach { range ->
        if (range.last >= range.first) {
            addStyle(SpanStyle(fontStyle = FontStyle.Italic), range.first, range.last + 1)
        }
    }
}

/** 展示场景使用的富文本：记忆卡片、详情页、搜索结果等统一走这里，避免出现裸星号。 */
@Composable
fun rememberMarkdownText(text: String): AnnotatedString =
    remember(text) { MarkdownFormat.parse(text).toAnnotatedString() }

/**
 * 编辑场景使用的转换：隐藏 `**` / `*` 标记并在原位置显示加粗/斜体，
 * 同时把光标与选区在原始文本坐标和展示文本坐标之间双向映射。
 */
val MarkdownVisualTransformation: VisualTransformation = object : VisualTransformation {
    override fun filter(text: AnnotatedString): TransformedText {
        val parsed = MarkdownFormat.parse(text.text)
        val annotated = parsed.toAnnotatedString()
        val mapping = object : OffsetMapping {
            override fun originalToTransformed(offset: Int): Int =
                parsed.rawToDisplay[offset.coerceIn(0, parsed.raw.length)]

            override fun transformedToOriginal(offset: Int): Int =
                parsed.displayToRaw[offset.coerceIn(0, parsed.display.length)]
        }
        return TransformedText(annotated, mapping)
    }
}
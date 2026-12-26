package com.recallingmemories.domain.usecase

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MarkdownFormatTest {

    @Test
    fun parse_hidesBoldAndItalicMarkersAndKeepsPlainText() {
        val parsed = MarkdownFormat.parse("今天**很开心**，也有点*累*")
        assertEquals("今天很开心，也有点累", parsed.display)
        assertEquals(listOf(2..4), parsed.boldDisplayRanges)
        assertEquals(listOf(9..9), parsed.italicDisplayRanges)
    }

    @Test
    fun parse_doesNotFormatAcrossLines() {
        val parsed = MarkdownFormat.parse("*第一行\n第二行*")
        // 跨行不配对，单枚星号按原样保留。
        assertEquals("*第一行\n第二行*", parsed.display)
        assertTrue(parsed.italicDisplayRanges.isEmpty())
    }

    @Test
    fun parse_hidesEmptyPairsAndMapsCursorInsideThem() {
        val bold = MarkdownFormat.parse("和 ****")
        assertEquals("和 ", bold.display)
        assertTrue(bold.boldDisplayRanges.isEmpty())
        val boldSpan = bold.spans.single()
        assertEquals(MarkdownFormat.InlineStyle.BOLD, boldSpan.style)
        assertEquals(4, boldSpan.rawStart)
        assertEquals(4, boldSpan.rawEndExclusive)
        assertTrue(MarkdownFormat.isStyleActive(bold, 4, 4, MarkdownFormat.InlineStyle.BOLD))
        assertFalse(MarkdownFormat.isStyleActive(bold, 4, 4, MarkdownFormat.InlineStyle.ITALIC))
        assertEquals(2, bold.rawToDisplay[4])
        assertEquals(4, bold.displayToRaw[2])

        val onlyBold = MarkdownFormat.parse("****")
        assertEquals("", onlyBold.display)
        assertTrue(onlyBold.boldDisplayRanges.isEmpty())
        assertEquals(0, onlyBold.rawToDisplay[2])
        assertEquals(2, onlyBold.displayToRaw[0])

        val italic = MarkdownFormat.parse("你好**世界")
        assertEquals("你好世界", italic.display)
        assertEquals(MarkdownFormat.InlineStyle.ITALIC, italic.spans.single().style)
        assertEquals(3, italic.spans.single().rawStart)
        assertEquals(3, italic.spans.single().rawEndExclusive)
        assertTrue(MarkdownFormat.isStyleActive(italic, 3, 3, MarkdownFormat.InlineStyle.ITALIC))
        assertEquals(2, italic.rawToDisplay[3])
        assertEquals(3, italic.displayToRaw[2])
    }

    @Test
    fun parse_mapsDisplayEndBeforeTrailingMarkers() {
        val parsed = MarkdownFormat.parse("**粗体**")
        assertEquals("粗体", parsed.display)
        assertEquals(2, parsed.rawToDisplay[4])
        assertEquals(2, parsed.rawToDisplay[6])
        assertEquals(4, parsed.displayToRaw[2])
        assertTrue(MarkdownFormat.isStyleActive(parsed, 4, 4, MarkdownFormat.InlineStyle.BOLD))
    }

    @Test
    fun parse_convertsLeadingDashToListBullet() {
        val parsed = MarkdownFormat.parse("- 第一项\n- 第二项")
        assertEquals("• 第一项\n• 第二项", parsed.display)
    }

    @Test
    fun parse_mapsCursorBetweenRawAndDisplayOffsets() {
        val parsed = MarkdownFormat.parse("**粗体**后续")
        // 原文：0*,1*,2粗,3体,4*,5*,6后,7续；展示：粗 体 后 续
        assertEquals(0, parsed.rawToDisplay[2])
        assertEquals(2, parsed.rawToDisplay[4])
        assertEquals(2, parsed.rawToDisplay[5])
        assertEquals(2, parsed.rawToDisplay[6])
        assertEquals(6, parsed.displayToRaw[2])
        assertEquals(parsed.display.length, parsed.rawToDisplay[parsed.raw.length])
        assertEquals(parsed.raw.length, parsed.displayToRaw[parsed.display.length])
    }

    @Test
    fun toggleInline_wrapsAndUnwrapsSelection() {
        val wrapped = MarkdownFormat.toggleInline("今天很开心", 2, 4, MarkdownFormat.InlineStyle.BOLD)
        assertEquals("今天**很开**心", wrapped.text)
        assertEquals(4, wrapped.selectionStart)
        assertEquals(6, wrapped.selectionEnd)

        val unwrapped = MarkdownFormat.toggleInline(
            wrapped.text,
            wrapped.selectionStart,
            wrapped.selectionEnd,
            MarkdownFormat.InlineStyle.BOLD
        )
        assertEquals("今天很开心", unwrapped.text)
        assertEquals(2, unwrapped.selectionStart)
        assertEquals(4, unwrapped.selectionEnd)
    }

    @Test
    fun toggleInline_unwrapsWhenSelectionIncludesMarkers() {
        val result = MarkdownFormat.toggleInline("前**粗体**后", 1, 7, MarkdownFormat.InlineStyle.BOLD)
        assertEquals("前粗体后", result.text)
        assertEquals(1, result.selectionStart)
        assertEquals(3, result.selectionEnd)
    }

    @Test
    fun toggleInline_insertsEmptyPairAtCursorAndRemovesItOnSecondTap() {
        val inserted = MarkdownFormat.toggleInline("你好世界", 2, 2, MarkdownFormat.InlineStyle.ITALIC)
        assertEquals("你好**世界", inserted.text)
        assertEquals(3, inserted.selectionStart)
        assertEquals(3, inserted.selectionEnd)
        // 空斜体标记对在编辑框里不可见，但光标位于其中时斜体按钮应高亮。
        val parsedInserted = MarkdownFormat.parse(inserted.text)
        assertEquals("你好世界", parsedInserted.display)
        assertTrue(
            MarkdownFormat.isStyleActive(
                parsedInserted,
                inserted.selectionStart,
                inserted.selectionEnd,
                MarkdownFormat.InlineStyle.ITALIC
            )
        )

        val removed = MarkdownFormat.toggleInline(
            inserted.text,
            inserted.selectionStart,
            inserted.selectionEnd,
            MarkdownFormat.InlineStyle.ITALIC
        )
        assertEquals("你好世界", removed.text)
        assertEquals(2, removed.selectionStart)
        assertEquals(2, removed.selectionEnd)
    }

    @Test
    fun toggleInline_removesSurroundingMarkersWhenCursorInsideFormattedSpan() {
        val removed = MarkdownFormat.toggleInline("今天**很开**心", 4, 4, MarkdownFormat.InlineStyle.BOLD)
        assertEquals("今天很开心", removed.text)
        assertEquals(2, removed.selectionStart)
        assertEquals(2, removed.selectionEnd)
    }

    @Test
    fun toggleInline_italicWorksAfterTypingBetweenInsertedMarkers() {
        val inserted = MarkdownFormat.toggleInline("今天很开心", 2, 2, MarkdownFormat.InlineStyle.ITALIC)
        assertEquals("今天**很开心", inserted.text)
        assertEquals(3, inserted.selectionStart)

        // 在光标（两枚星号之间）输入「好」，形成 *好*。
        val typed = inserted.text.substring(0, inserted.selectionStart) + "好" +
            inserted.text.substring(inserted.selectionStart)
        val parsed = MarkdownFormat.parse(typed)
        assertEquals("今天好很开心", parsed.display)
        val cursor = inserted.selectionStart + 1
        assertTrue(MarkdownFormat.isStyleActive(parsed, cursor, cursor, MarkdownFormat.InlineStyle.ITALIC))

        val unwrapped = MarkdownFormat.toggleInline(typed, cursor, cursor, MarkdownFormat.InlineStyle.ITALIC)
        assertEquals("今天好很开心", unwrapped.text)
        assertEquals(3, unwrapped.selectionStart)
        assertEquals(3, unwrapped.selectionEnd)
    }

    @Test
    fun isStyleActive_reflectsCursorAndSelectionState() {
        val parsed = MarkdownFormat.parse("**粗体**和*斜体*")
        assertTrue(MarkdownFormat.isStyleActive(parsed, 3, 3, MarkdownFormat.InlineStyle.BOLD))
        assertFalse(MarkdownFormat.isStyleActive(parsed, 9, 9, MarkdownFormat.InlineStyle.BOLD))
        assertTrue(MarkdownFormat.isStyleActive(parsed, 9, 9, MarkdownFormat.InlineStyle.ITALIC))
        assertTrue(MarkdownFormat.isStyleActive(parsed, 2, 4, MarkdownFormat.InlineStyle.BOLD))
    }

    @Test
    fun parse_supportsAdjacentBoldAndItalicSpans() {
        val boldThenItalic = MarkdownFormat.parse("**重要***备注*")
        assertEquals("重要备注", boldThenItalic.display)
        assertEquals(listOf(0..1), boldThenItalic.boldDisplayRanges)
        assertEquals(listOf(2..3), boldThenItalic.italicDisplayRanges)

        val italicThenBold = MarkdownFormat.parse("*备注***重要**")
        assertEquals("备注重要", italicThenBold.display)
        assertEquals(listOf(0..1), italicThenBold.italicDisplayRanges)
        assertEquals(listOf(2..3), italicThenBold.boldDisplayRanges)

        val italicThenItalic = MarkdownFormat.parse("*甲**乙*")
        assertEquals("甲乙", italicThenItalic.display)
        assertEquals(listOf(0..0, 1..1), italicThenItalic.italicDisplayRanges)

        val boldThenBold = MarkdownFormat.parse("**甲****乙**")
        assertEquals("甲乙", boldThenBold.display)
        assertEquals(listOf(0..0, 1..1), boldThenBold.boldDisplayRanges)
    }

    @Test
    fun parse_keepsLongStarNoiseVisible() {
        val parsed = MarkdownFormat.parse("**********")
        assertEquals("**********", parsed.display)
        assertTrue(parsed.boldDisplayRanges.isEmpty())
        assertTrue(parsed.italicDisplayRanges.isEmpty())
    }

    @Test
    fun toggleInline_italicAfterBoldCreatesAdjacentStyleWithoutBreakingBold() {
        val boldInserted = MarkdownFormat.toggleInline("", 0, 0, MarkdownFormat.InlineStyle.BOLD)
        assertEquals("****", boldInserted.text)
        assertEquals(2, boldInserted.selectionStart)

        val typedBold = boldInserted.text.substring(0, 2) + "X" + boldInserted.text.substring(2)
        assertEquals("**X**", typedBold)
        val cursorAfterBold = 3

        val italicInserted = MarkdownFormat.toggleInline(
            typedBold,
            cursorAfterBold,
            cursorAfterBold,
            MarkdownFormat.InlineStyle.ITALIC
        )
        assertEquals("**X****", italicInserted.text)
        assertEquals(6, italicInserted.selectionStart)
        assertEquals(6, italicInserted.selectionEnd)

        val parsedInserted = MarkdownFormat.parse(italicInserted.text)
        assertEquals("X", parsedInserted.display)
        assertEquals(listOf(0..0), parsedInserted.boldDisplayRanges)
        assertTrue(
            MarkdownFormat.isStyleActive(
                parsedInserted,
                italicInserted.selectionStart,
                italicInserted.selectionEnd,
                MarkdownFormat.InlineStyle.ITALIC
            )
        )

        val typed = italicInserted.text.substring(0, 6) + "Y" + italicInserted.text.substring(6)
        assertEquals("**X***Y*", typed)
        val parsedTyped = MarkdownFormat.parse(typed)
        assertEquals("XY", parsedTyped.display)
        assertEquals(listOf(0..0), parsedTyped.boldDisplayRanges)
        assertEquals(listOf(1..1), parsedTyped.italicDisplayRanges)
        assertTrue(MarkdownFormat.isStyleActive(parsedTyped, 7, 7, MarkdownFormat.InlineStyle.ITALIC))
    }

    @Test
    fun plainText_removesMarkersForDraftPreview() {
        assertEquals("• 列表项 加粗 斜体", MarkdownFormat.plainText("- 列表项 **加粗** *斜体*"))
    }
}
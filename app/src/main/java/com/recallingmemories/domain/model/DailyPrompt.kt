package com.recallingmemories.domain.model

import java.time.LocalDate

/** 每日一问：按日期稳定轮换，同一天多次进入得到同一个问题。 */
data class DailyPrompt(
    val question: String,
    val hint: String = ""
)

/** 记录模板：插入正文中的空白处由用户继续补充。 */
data class RecordTemplate(
    val id: String,
    val emoji: String,
    val title: String,
    val description: String,
    val body: String,
    /** 正文中用来定位初始光标的锚点文本（锚点末尾即光标位置）。 */
    val cursorAnchor: String = ""
)

object DailyPromptProvider {

    const val TEMPLATE_DAILY_REVIEW = "daily_review"

    /** 轮换问题池：只写日常可回答的小问题，不制造压力。 */
    val prompts: List<DailyPrompt> = listOf(
        DailyPrompt("今天最想留住的一个瞬间是什么？", "哪怕只有几秒钟"),
        DailyPrompt("今天有什么小事让你嘴角上扬？", "越具体越好"),
        DailyPrompt("此刻最想感谢的人是谁？想对 TA 说什么？", "一句话也可以"),
        DailyPrompt("今天学到的一件小事是什么？", "可以是生活技巧，也可以是一个想法"),
        DailyPrompt("如果给今天起个标题，你会叫它什么？", "一个词或一句话都行"),
        DailyPrompt("今天最消耗你精力的事是什么？后来缓过来了吗？", "记录本身就是一种整理"),
        DailyPrompt("今天吃到的最好吃的一口是什么？", "味道、地点或一起吃饭的人"),
        DailyPrompt("今天有没有一个让你突然放松下来的时刻？", "当时在哪里、在做什么"),
        DailyPrompt("最近反复想起的一件往事是什么？", "它为什么又浮现在脑海里"),
        DailyPrompt("今天你为自己做的一件小事是什么？", "再小也值得记下"),
        DailyPrompt("此刻窗外是什么样子？", "天气、光线、声音都可以写"),
        DailyPrompt("今天和谁聊得最久？聊了些什么？", "记下对方说的一句话"),
        DailyPrompt("今天有什么让你觉得「还不错」的地方？", "不用很大，真实就好"),
        DailyPrompt("如果明天可以多出一小时，你想用来做什么？", "留给自己的小愿望"),
        DailyPrompt("今天走过的最喜欢的一段路是哪里？", "路上的风景或心情"),
        DailyPrompt("最近在单曲循环或反复想起的声音是什么？", "一首歌、一句话或一段环境声"),
        DailyPrompt("今天有没有什么话想说但没说出口？", "这里只写给自己看"),
        DailyPrompt("今天遇到的一个小麻烦是什么？后来怎么解决的？", "下次可以更从容一点"),
        DailyPrompt("最近让你感到期待的一件事是什么？", "倒计时里的那点光"),
        DailyPrompt("今天身体的感受怎么样？", "累了、轻松了，还是刚刚好"),
        DailyPrompt("今天有没有一个陌生人的善意瞬间？", "一个眼神、一次让路、一句提醒"),
        DailyPrompt("最近最想再去一次的地方是哪里？", "为什么想回去"),
        DailyPrompt("今天做的一个小决定是什么？", "当时是怎么想的"),
        DailyPrompt("此刻心里最真实的一句话是什么？", "不用修饰，直接写下来"),
        DailyPrompt("今天有什么颜色让你印象深刻？", "一件衣服、一片天空或一顿饭"),
        DailyPrompt("最近想对自己说的一句鼓励是什么？", "像对朋友那样说"),
        DailyPrompt("今天有没有一个瞬间让你觉得时间慢了下来？", "那一刻你在做什么"),
        DailyPrompt("最近哪件小事让你对明天多了一点好奇？", "顺着它多想一步"),
        DailyPrompt("今天闻到的、印象最深的一种气味是什么？", "饭香、雨味或熟悉的味道"),
        DailyPrompt("如果今天可以重来一个小片段，你会选哪里？", "不为懊悔，只为看清自己")
    )

    /** 预置记录模板：4 套主题，每套都留有可直接续写的空白结构。 */
    val templates: List<RecordTemplate> = listOf(
        RecordTemplate(
            id = "gratitude",
            emoji = "🌿",
            title = "感恩三件事",
            description = "记下今天值得感谢的三件小事",
            body = "今天想感谢的三件小事：\n1. \n2. \n3. ",
            cursorAnchor = "1. "
        ),
        RecordTemplate(
            id = TEMPLATE_DAILY_REVIEW,
            emoji = "📝",
            title = "今日复盘",
            description = "做得不错、可改进、明天想做",
            body = "今天做得不错的一件事：\n\n今天可以更好的一点：\n\n明天想做的一件事：\n",
            cursorAnchor = "今天做得不错的一件事：\n"
        ),
        RecordTemplate(
            id = "travel",
            emoji = "🧳",
            title = "旅行片段",
            description = "地点、画面与同行的人",
            body = "此刻在：\n\n最难忘的画面：\n\n同行的人：\n",
            cursorAnchor = "此刻在：\n"
        ),
        RecordTemplate(
            id = "together",
            emoji = "💞",
            title = "和 TA 的一天",
            description = "记下今天和 TA 的瞬间",
            body = "今天和 TA 一起：\n\n印象最深的瞬间：\n\n想对 TA 说：\n",
            cursorAnchor = "今天和 TA 一起：\n"
        )
    )

    fun promptForDate(date: LocalDate): DailyPrompt = promptForEpochDay(date.toEpochDay())

    fun promptForEpochDay(epochDay: Long): DailyPrompt {
        val index = Math.floorMod(epochDay, prompts.size.toLong()).toInt()
        return prompts[index]
    }

    fun templateById(id: String): RecordTemplate? =
        templates.firstOrNull { it.id == id }

    /** 模板初始光标位置：定位到 [RecordTemplate.cursorAnchor] 末尾，找不到则落在正文末尾。 */
    fun cursorOffset(template: RecordTemplate): Int {
        if (template.cursorAnchor.isEmpty()) return template.body.length
        val anchorStart = template.body.indexOf(template.cursorAnchor)
        return if (anchorStart >= 0) anchorStart + template.cursorAnchor.length else template.body.length
    }
}
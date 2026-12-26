package com.recallingmemories.domain.usecase

import com.recallingmemories.domain.model.WeatherOption
import com.recallingmemories.domain.model.WeatherOptions
import kotlin.math.abs

/** 本地曲目元数据：只包含歌名/歌手/主题/关键词与情绪节奏值，不含歌词与音频。 */
data class SongCatalogEntry(
    val id: String,
    val title: String,
    val artist: String,
    val themes: List<String> = emptyList(),
    val keywords: List<String> = emptyList(),
    val valence: Int = 50,
    val energy: Int = 50
)

data class MusicRecommendationInput(
    val text: String = "",
    val tags: List<String> = emptyList(),
    val moodPreset: String? = null,
    val moodScore: Float = 50f,
    val weatherCode: String? = null,
    val hourOfDay: Int? = null
)

data class SongRecommendation(
    val song: SongCatalogEntry,
    val score: Double,
    val reason: String
)

/**
 * 本地歌曲推荐引擎：纯规则、纯本地，不上传文字，不调用网络。
 *
 * 信号来源：正文关键词、用户标签、心情预设与心情分、天气、记录时间。
 * 同一输入始终得到稳定结果，并为每首歌生成可解释的推荐理由。
 */
object MusicRecommendationPolicy {
    val themes: List<String> = listOf(
        "治愈", "夜晚", "雨天", "怀旧", "青春", "旅行", "离别",
        "爱恋", "独处", "热血", "日常", "冬日", "夏日", "亲情", "友情", "文艺"
    )

    private val keywordThemes: Map<String, List<String>> = mapOf(
        "治愈" to listOf("治愈", "温暖", "安心", "放松", "休息", "疲惫", "很累", "好累", "累", "慢慢", "抱抱", "安慰", "阳光", "好起来"),
        "夜晚" to listOf("夜晚", "深夜", "凌晨", "晚安", "月亮", "星空", "星星", "失眠", "睡不着", "路灯", "夜里", "半夜"),
        "雨天" to listOf("下雨", "雨天", "小雨", "大雨", "淋雨", "雨伞", "潮湿", "阴天", "雨"),
        "怀旧" to listOf("以前", "曾经", "小时候", "回忆", "记得", "那年", "过去", "时光", "老歌", "怀念", "童年"),
        "青春" to listOf("青春", "学校", "教室", "同桌", "操场", "毕业", "少年", "学生", "考试", "大学", "校园", "初恋", "放学"),
        "旅行" to listOf("旅行", "出发", "路上", "海边", "远方", "火车", "飞机", "日落", "公路", "旅游", "风景", "自由", "爬山", "看海"),
        "离别" to listOf("离别", "分开", "分手", "告别", "离开", "再见", "想念", "思念", "想你", "失去", "舍不得", "回不去", "遗憾"),
        "爱恋" to listOf("喜欢", "恋爱", "心动", "在一起", "告白", "约会", "牵手", "拥抱", "可爱", "恋人", "甜蜜", "爱上"),
        "独处" to listOf("一个人", "独处", "孤独", "安静", "发呆", "咖啡", "房间", "窗外", "宅", "看书", "自己"),
        "热血" to listOf("激动", "兴奋", "成功", "胜利", "加油", "冲", "能量", "燃", "比赛", "奔跑", "努力", "奋斗", "目标", "突破", "热血"),
        "日常" to listOf("通勤", "地铁", "公交", "上班", "下班", "工作", "加班", "午饭", "午后", "散步", "买菜", "做饭", "日常", "周末"),
        "冬日" to listOf("冬天", "下雪", "雪", "很冷", "围巾", "热茶", "圣诞", "跨年", "暖炉", "冬日"),
        "夏日" to listOf("夏天", "炎热", "西瓜", "汽水", "蝉鸣", "暑假", "泳池", "冰棍", "夏日"),
        "亲情" to listOf("妈妈", "爸爸", "爸妈", "家人", "奶奶", "爷爷", "外婆", "外公", "团圆", "饭桌", "回家", "亲情"),
        "友情" to listOf("朋友", "同学", "闺蜜", "兄弟", "聚会", "一起", "聊天", "喝酒", "伙伴", "友情"),
        "文艺" to listOf("诗", "书", "电影", "手账", "日记", "思绪", "顿悟", "窗外", "安静", "日落", "文艺")
    )

    private val tagAliases: Map<String, List<String>> = mapOf(
        "午后" to listOf("日常", "文艺"),
        "深夜" to listOf("夜晚", "独处"),
        "夜晚" to listOf("夜晚"),
        "雨天" to listOf("雨天"),
        "通勤" to listOf("日常"),
        "周末" to listOf("日常", "治愈"),
        "清晨" to listOf("日常", "治愈"),
        "黄昏" to listOf("文艺", "怀旧"),
        "毕业" to listOf("青春", "离别", "怀旧"),
        "旅行" to listOf("旅行"),
        "生日" to listOf("友情", "日常", "爱恋"),
        "独处" to listOf("独处"),
        "想念" to listOf("离别", "怀旧", "夜晚")
    )

    fun hasEnoughSignal(input: MusicRecommendationInput): Boolean {
        val text = input.text.trim().lowercase()
        if (input.tags.any { it.isNotBlank() }) return true
        if (!input.moodPreset.isNullOrBlank()) return true
        if (abs(input.moodScore - 50f) >= 5f) return true
        if (text.length >= 8) return true
        return text.length >= 2 && keywordThemes.values.any { keywords -> keywords.any { text.contains(it) } }
    }

    fun recommend(
        input: MusicRecommendationInput,
        catalog: List<SongCatalogEntry>,
        limit: Int = 3
    ): List<SongRecommendation> {
        val maxCount = limit.coerceIn(1, 8)
        if (catalog.isEmpty()) return emptyList()
        if (!hasEnoughSignal(input)) return emptyList()

        val text = input.text.trim().lowercase()
        val themeWeights = LinkedHashMap<String, Double>()
        fun addTheme(theme: String, weight: Double) {
            if (weight <= 0.0 || theme !in themes) return
            themeWeights[theme] = (themeWeights[theme] ?: 0.0) + weight
        }

        val matchedKeywords = linkedSetOf<String>()
        for ((theme, keywords) in keywordThemes) {
            val hits = keywords.filter { text.contains(it) }
            if (hits.isNotEmpty()) {
                val longest = hits.maxByOrNull { it.length }
                if (longest != null && longest.length >= 2) matchedKeywords.add(longest)
                addTheme(theme, minOf(hits.size, 3) * 1.5)
            }
        }

        val normalizedTags = input.tags.map { it.trim() }.filter { it.isNotEmpty() }
        for (tag in normalizedTags) {
            if (tag in themes) {
                addTheme(tag, 3.0)
            } else {
                tagAliases[tag]?.forEach { addTheme(it, 1.8) }
            }
        }

        var moodLabel: String? = null
        var targetValence: Int? = null
        var targetEnergy: Int? = null
        val moodPreset = input.moodPreset?.trim().orEmpty()
        when {
            moodPreset.contains("顿悟") -> {
                moodLabel = "顿悟"
                addTheme("文艺", 2.6); addTheme("治愈", 1.0)
                targetValence = 58; targetEnergy = 34
            }
            moodPreset.contains("激动") -> {
                moodLabel = "激动"
                addTheme("热血", 3.0); addTheme("青春", 1.5)
                targetValence = 78; targetEnergy = 82
            }
            moodPreset.contains("平静") -> {
                moodLabel = "平静"
                addTheme("治愈", 2.4); addTheme("独处", 1.4); addTheme("夜晚", 1.0); addTheme("日常", 1.0)
                targetValence = 58; targetEnergy = 30
            }
            moodPreset.contains("怅然") -> {
                moodLabel = "怅然"
                addTheme("怀旧", 2.4); addTheme("离别", 1.5); addTheme("夜晚", 1.4); addTheme("独处", 1.0)
                targetValence = 34; targetEnergy = 34
            }
            moodPreset.contains("温柔") -> {
                moodLabel = "温柔"
                addTheme("爱恋", 1.8); addTheme("治愈", 2.0); addTheme("亲情", 1.0); addTheme("友情", 0.8)
                targetValence = 68; targetEnergy = 38
            }
        }
        if (moodLabel == null && abs(input.moodScore - 50f) >= 5f) {
            val score = input.moodScore
            when {
                score < 28f -> {
                    moodLabel = "低落"
                    addTheme("独处", 1.2); addTheme("治愈", 1.0); addTheme("夜晚", 0.8)
                    targetValence = 32; targetEnergy = 30
                }
                score < 45f -> {
                    moodLabel = "忧郁"
                    addTheme("怀旧", 1.0); addTheme("夜晚", 0.8)
                    targetValence = 42; targetEnergy = 36
                }
                score < 75f -> {
                    moodLabel = "平和"
                    addTheme("日常", 0.8); addTheme("治愈", 0.8)
                    targetValence = 60; targetEnergy = 38
                }
                else -> {
                    moodLabel = "愉悦"
                    addTheme("日常", 0.8); addTheme("青春", 0.8); addTheme("治愈", 0.5)
                    targetValence = 78; targetEnergy = 58
                }
            }
        }

        val weather = WeatherOptions.fromCode(input.weatherCode)
        val weatherSignal = weather?.let { option ->
            when (option) {
                WeatherOption.RAIN, WeatherOption.THUNDER -> { addTheme("雨天", 2.5); addTheme("独处", 0.8) }
                WeatherOption.SNOW -> { addTheme("冬日", 2.5); addTheme("治愈", 0.6) }
                WeatherOption.OVERCAST, WeatherOption.FOG -> { addTheme("文艺", 1.2); addTheme("独处", 1.0) }
                WeatherOption.WIND -> { addTheme("旅行", 1.2); addTheme("文艺", 0.4) }
                WeatherOption.SUNNY -> { addTheme("日常", 0.8); addTheme("治愈", 0.5) }
                WeatherOption.CLOUDY -> addTheme("日常", 0.5)
            }
            "天气 ${option.label}"
        }

        val timeSignal = input.hourOfDay?.let { rawHour ->
            val hour = rawHour.coerceIn(0, 23)
            when (hour) {
                in 22..23, in 0..4 -> { addTheme("夜晚", 1.5); addTheme("独处", 0.4); "深夜" }
                in 5..9 -> { addTheme("日常", 0.7); "清晨" }
                in 10..13 -> { addTheme("日常", 0.6); "午后" }
                in 14..17 -> { addTheme("文艺", 0.5); "下午" }
                else -> { addTheme("夜晚", 0.8); "傍晚" }
            }
        }

        val scoredList = catalog.map { song ->
            var score = 0.0
            val shared = song.themes
                .filter { themeWeights.containsKey(it) }
                .sortedWith(compareByDescending<String> { themeWeights[it] ?: 0.0 }.thenBy { it })
            val rawThemeScore = shared.sumOf { themeWeights[it] ?: 0.0 }
            score += if (rawThemeScore > 8.0) 8.0 + (rawThemeScore - 8.0) * 0.3 else rawThemeScore

            val songKeywordHits = song.keywords.filter { keyword ->
                keyword.isNotBlank() && text.contains(keyword.lowercase())
            }
            score += minOf(songKeywordHits.size, 2) * 1.2

            val exactTagKeywordHits = normalizedTags.filter { tag ->
                song.keywords.any { it.equals(tag, ignoreCase = true) }
            }
            score += minOf(exactTagKeywordHits.size, 2) * 1.0

            val mentioned = text.isNotEmpty() && (
                text.contains(song.title.lowercase()) ||
                    (song.artist.length >= 2 && text.contains(song.artist.lowercase()))
                )
            if (mentioned) score += 8.0

            if (targetValence != null && targetEnergy != null) {
                val similarity = 1.0 - (
                    abs(song.valence - targetValence) / 100.0 +
                        abs(song.energy - targetEnergy) / 100.0
                    ) / 2.0
                score += similarity.coerceIn(0.0, 1.0) * 2.4
            }
            val bestKeyword = songKeywordHits.maxByOrNull { it.length }?.takeIf { it.length >= 2 }
            ScoredSong(song, score, bestKeyword, mentioned, shared)
        }.sortedWith(
            compareByDescending<ScoredSong> { it.score }
                .thenBy { it.song.id }
        )

        val picked = ArrayList<ScoredSong>(maxCount)
        for (candidate in scoredList) {
            if (picked.size >= maxCount) break
            if (picked.none { it.song.artist.equals(candidate.song.artist, ignoreCase = true) }) {
                picked.add(candidate)
            }
        }
        if (picked.size < maxCount) {
            for (candidate in scoredList) {
                if (picked.size >= maxCount) break
                if (picked.none { it.song.id == candidate.song.id }) picked.add(candidate)
            }
        }

        return picked.map { item ->
            val reason = buildReason(
                item = item,
                normalizedTags = normalizedTags,
                moodLabel = moodLabel,
                weatherSignal = weatherSignal,
                timeSignal = timeSignal,
                matchedKeyword = item.matchedKeyword?.takeIf { it.length >= 2 } ?: matchedKeywords.firstOrNull(),
                themeWeights = themeWeights
            )
            SongRecommendation(song = item.song, score = item.score, reason = reason)
        }
    }

    private fun buildReason(
        item: ScoredSong,
        normalizedTags: List<String>,
        moodLabel: String?,
        weatherSignal: String?,
        timeSignal: String?,
        matchedKeyword: String?,
        themeWeights: Map<String, Double>
    ): String {
        if (item.mentioned) return "文字里提到了这首歌"
        val signals = mutableListOf<String>()
        normalizedTags.take(1).forEach { signals.add("标签「$it」") }
        moodLabel?.let { signals.add("心情 $it") }
        weatherSignal?.let { signals.add(it) }
        timeSignal?.let { signals.add(it) }
        matchedKeyword?.let { signals.add("文字里的「$it」") }
        val cueText = signals.distinct().take(3).joinToString(" · ")
        val shared = item.sharedThemes
            .sortedWith(compareByDescending<String> { themeWeights[it] ?: 0.0 }.thenBy { it })
            .take(2)
            .joinToString("、")
        return when {
            cueText.isNotBlank() && shared.isNotBlank() -> "$cueText → $shared"
            shared.isNotBlank() -> "贴合此刻的「$shared」氛围"
            cueText.isNotBlank() -> "$cueText · 节奏贴近此刻心情"
            else -> "贴合此刻的记录氛围"
        }
    }
}

/** 内部评分项。 */
private data class ScoredSong(
    val song: SongCatalogEntry,
    val score: Double,
    val matchedKeyword: String?,
    val mentioned: Boolean,
    val sharedThemes: List<String>
)
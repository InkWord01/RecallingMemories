package com.recallingmemories.domain.model

/**
 * 背景音乐关联的平台。四家音乐 App 的包名集中在这里，供安装检测、正在播放识别与外跳使用；
 * 不在 App 内播放或下载受版权保护的音频，只保存歌曲元数据并在需要时打开对应 App / 复制歌名。
 */
enum class MusicPlatform(
    val raw: String,
    val label: String,
    val shortLabel: String,
    val packageName: String
) {
    NETEASE("netease", "网易云音乐", "网易云", "com.netease.cloudmusic"),
    QQ("qq", "QQ音乐", "QQ音乐", "com.tencent.qqmusic"),
    KUGOU("kugou", "酷狗音乐", "酷狗", "com.kugou.android"),
    SODA("soda", "汽水音乐", "汽水", "com.luna.music"),
    MANUAL("manual", "手动选歌", "手动", "");

    companion object {
        /** 可联动的四家音乐 App（不含手动）。 */
        val streamingPlatforms: List<MusicPlatform> = listOf(NETEASE, QQ, KUGOU, SODA)

        fun fromRaw(raw: String?): MusicPlatform {
            val value = raw?.trim().orEmpty()
            if (value.isEmpty()) return MANUAL
            return entries.firstOrNull {
                it.raw.equals(value, ignoreCase = true) || it.name.equals(value, ignoreCase = true)
            } ?: MANUAL
        }

        fun fromPackage(packageName: String?): MusicPlatform? {
            val value = packageName?.trim().orEmpty()
            if (value.isEmpty()) return null
            return streamingPlatforms.firstOrNull { it.packageName == value }
        }
    }
}

/** 背景音乐的来源，用于卡片说明与推荐统计。 */
enum class MusicSourceKind(val raw: String, val label: String) {
    NOW_PLAYING("now_playing", "正在播放"),
    RECOMMENDED("recommended", "本地推荐"),
    MANUAL("manual", "手动选择");

    companion object {
        fun fromRaw(raw: String?): MusicSourceKind {
            val value = raw?.trim().orEmpty()
            return entries.firstOrNull {
                it.raw.equals(value, ignoreCase = true) || it.name.equals(value, ignoreCase = true)
            } ?: MANUAL
        }
    }
}

/** 记录关联的背景音乐元数据（可选字段；不包含音频文件）。 */
data class MemoryMusic(
    val title: String,
    val artist: String = "",
    val album: String? = null,
    val platform: MusicPlatform = MusicPlatform.MANUAL,
    val trackId: String? = null,
    /** 应用私有目录下的封面缓存文件名（不是绝对路径，便于备份迁移）。 */
    val artworkPath: String? = null,
    val sourceKind: MusicSourceKind = MusicSourceKind.MANUAL
) {
    /** 用于复制到剪贴板 / 在音乐 App 内搜索的文本。 */
    fun searchQuery(): String = listOf(title.trim(), artist.trim())
        .filter { it.isNotEmpty() }
        .joinToString(" ")

    /** 单行展示文案，例如「晴天 - 周杰伦」。 */
    fun displayLine(): String = listOf(title.trim(), artist.trim())
        .filter { it.isNotEmpty() }
        .joinToString(" - ")
}

/**
 * 解析手动输入的歌曲信息：支持「歌名 - 歌手」「歌名—歌手」「歌名 – 歌手」；
 * 没有分隔符时整段作为歌名，不猜测歌手。
 */
object MusicManualInputParser {
    private val separators = listOf(" - ", " – ", " — ", "—", " -", "- ")

    fun parse(raw: String): MemoryMusic? {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return null
        for (separator in separators) {
            val index = trimmed.indexOf(separator)
            if (index > 0) {
                val title = trimmed.substring(0, index).trim()
                val artist = trimmed.substring(index + separator.length).trim()
                if (title.isNotEmpty()) {
                    return MemoryMusic(
                        title = title.take(80),
                        artist = artist.take(80),
                        platform = MusicPlatform.MANUAL,
                        sourceKind = MusicSourceKind.MANUAL
                    )
                }
            }
        }
        return MemoryMusic(
            title = trimmed.take(80),
            platform = MusicPlatform.MANUAL,
            sourceKind = MusicSourceKind.MANUAL
        )
    }
}
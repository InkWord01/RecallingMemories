package com.recallingmemories.ui.music

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.recallingmemories.domain.model.MemoryMusic
import com.recallingmemories.domain.model.MusicManualInputParser
import com.recallingmemories.domain.model.MusicPlatform
import com.recallingmemories.domain.model.MusicSourceKind
import com.recallingmemories.domain.usecase.MusicRecommendationInput
import com.recallingmemories.domain.usecase.SongCatalogEntry
import com.recallingmemories.domain.usecase.SongRecommendation
import com.recallingmemories.ui.theme.AppRadius

/**
 * 记录页背景音乐选择面板：
 * 正在播放（系统媒体会话）/ 根据当前文字本地推荐 / 手动选歌 / 四家音乐 App 入口。
 * 不新增记录页整行高度，面板完成后只回传一首可选的 [MemoryMusic]。
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun MusicPickerSheet(
    selectedMusic: MemoryMusic?,
    draftText: String,
    tags: List<String>,
    moodPreset: String?,
    moodScore: Float,
    weatherCode: String?,
    hourOfDay: Int?,
    onSelectMusic: (MemoryMusic) -> Unit,
    onRemoveMusic: () -> Unit,
    onDismiss: () -> Unit,
    viewModel: MusicPickerViewModel = hiltViewModel()
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val nowPlaying by viewModel.nowPlaying.collectAsState()
    val hasAccess by viewModel.hasNotificationAccess.collectAsState()
    val loaded by viewModel.nowPlayingLoaded.collectAsState()
    val recommendations by viewModel.recommendations.collectAsState()
    val canRecommend by viewModel.canRecommend.collectAsState()

    var manualQuery by rememberSaveable { mutableStateOf("") }
    var installedPlatforms by remember { mutableStateOf(emptySet<MusicPlatform>()) }
    var platformPickerMusic by remember { mutableStateOf<MemoryMusic?>(null) }
    val manualResults = remember(manualQuery) {
        viewModel.searchManual(manualQuery, if (manualQuery.isBlank()) 6 else 20)
    }

    LaunchedEffect(Unit) {
        installedPlatforms = viewModel.installedPlatforms().toSet()
        viewModel.refreshNowPlaying()
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshNowPlaying()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(draftText, tags, moodPreset, moodScore, weatherCode, hourOfDay) {
        viewModel.updateRecommendationContext(
            MusicRecommendationInput(
                text = draftText,
                tags = tags,
                moodPreset = moodPreset,
                moodScore = moodScore,
                weatherCode = weatherCode,
                hourOfDay = hourOfDay
            )
        )
    }

    fun selectAndClose(music: MemoryMusic) {
        onSelectMusic(music)
        onDismiss()
    }

    fun showToast(message: String) {
        Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.background
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .imePadding()
                .navigationBarsPadding(),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Column {
                    Text(
                        text = "背景音乐",
                        fontSize = 20.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "可选 · 记录此刻在听什么；只在本地保存歌曲信息，不内嵌播放完整歌曲。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (selectedMusic != null) {
                item {
                    MusicSummaryCard(
                        music = selectedMusic,
                        actionLabel = "移除",
                        onAction = {
                            onRemoveMusic()
                            onDismiss()
                        }
                    )
                }
            }

            // 1. 正在播放
            item {
                SectionTitle(
                    title = "正在播放",
                    subtitle = "从网易云 / QQ音乐 / 酷狗 / 汽水音乐的系统媒体会话读取"
                )
            }
            item {
                when {
                    !hasAccess -> NowPlayingPermissionCard(
                        onOpenSettings = {
                            if (!viewModel.openNotificationAccessSettings()) {
                                showToast("无法打开通知使用权设置，请到系统设置中手动开启")
                            }
                        }
                    )
                    nowPlaying != null -> {
                        val track = nowPlaying!!
                        val music = track.toMemoryMusic()
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(AppRadius.card),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    MusicCover(artworkPath = track.artworkPath, size = 48.dp)
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = track.title,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Medium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = listOfNotNull(
                                                track.artist.takeIf { it.isNotBlank() },
                                                track.platform.label,
                                                if (track.isPlaying) "播放中" else "已暂停"
                                            ).joinToString(" · "),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    IconButton(
                                        onClick = { viewModel.refreshNowPlaying() },
                                        modifier = Modifier.size(42.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.Refresh,
                                            contentDescription = "刷新正在播放",
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.height(6.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Button(
                                        onClick = { selectAndClose(music) },
                                        shape = RoundedCornerShape(AppRadius.chip),
                                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
                                        modifier = Modifier.heightIn(min = 44.dp)
                                    ) {
                                        Text("设为背景音乐", fontSize = 13.sp)
                                    }
                                    TextButton(
                                        onClick = { platformPickerMusic = music },
                                        modifier = Modifier.heightIn(min = 44.dp)
                                    ) {
                                        Text("去 App 听", fontSize = 13.sp)
                                    }
                                }
                            }
                        }
                    }
                    !loaded -> Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "正在读取正在播放…",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    else -> NowPlayingEmptyCard(
                        onRefresh = { viewModel.refreshNowPlaying() }
                    )
                }
            }

            // 2. 本地推荐
            item {
                SectionTitle(
                    title = "为这段文字推荐",
                    subtitle = "只在本机分析文字、标签、心情、天气与时间，不上传内容"
                )
            }
            if (!canRecommend) {
                item {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(AppRadius.card),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Text(
                            text = "多写几句，或选个心情、标签，再来推荐合适此刻的歌。",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(14.dp)
                        )
                    }
                }
            } else {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        recommendations.forEach { recommendation ->
                            RecommendationCard(
                                recommendation = recommendation,
                                isSelected = selectedMusic?.title == recommendation.song.title &&
                                    selectedMusic?.artist == recommendation.song.artist,
                                onSelect = {
                                    selectAndClose(viewModel.recommendationAsMusic(recommendation.song))
                                },
                                onOpenPlatform = {
                                    platformPickerMusic = viewModel.recommendationAsMusic(recommendation.song)
                                }
                            )
                        }
                    }
                }
            }

            // 3. 手动选歌
            item {
                SectionTitle(
                    title = "手动选歌",
                    subtitle = "搜索本地曲目，或直接输入歌名 /「歌名 - 歌手」"
                )
            }
            item {
                OutlinedTextField(
                    value = manualQuery,
                    onValueChange = { manualQuery = it },
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = { Text("搜索歌名或歌手，例如：晴天、周杰伦") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp)
                )
            }
            if (manualQuery.isNotBlank() && manualResults.isEmpty()) {
                item {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(AppRadius.card),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Text(
                                text = "本地曲库里没有「${manualQuery.trim()}」",
                                style = MaterialTheme.typography.bodyMedium
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            TextButton(
                                onClick = {
                                    MusicManualInputParser.parse(manualQuery)?.let { selectAndClose(it) }
                                },
                                modifier = Modifier.heightIn(min = 44.dp)
                            ) {
                                Text("用「${manualQuery.trim()}」作为背景音乐")
                            }
                        }
                    }
                }
            }
            item {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (manualQuery.isBlank() && manualResults.isNotEmpty()) {
                        Text(
                            text = "曲目示例",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    manualResults.forEach { song ->
                        ManualSongRow(
                            song = song,
                            selected = selectedMusic?.title == song.title && selectedMusic?.artist == song.artist,
                            onSelect = {
                                selectAndClose(
                                    MemoryMusic(
                                        title = song.title,
                                        artist = song.artist,
                                        platform = MusicPlatform.MANUAL,
                                        sourceKind = MusicSourceKind.MANUAL
                                    )
                                )
                            }
                        )
                    }
                }
            }

            // 4. 四家音乐 App 入口
            item {
                SectionTitle(
                    title = "音乐 App",
                    subtitle = "点击直接打开；未安装会提示，不影响背景音乐保存"
                )
            }
            item {
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    MusicPlatform.streamingPlatforms.forEach { platform ->
                        val installed = platform in installedPlatforms
                        Surface(
                            onClick = {
                                showToast(viewModel.openPlatform(platform, null))
                            },
                            shape = RoundedCornerShape(AppRadius.chip),
                            color = if (installed) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                            },
                            modifier = Modifier.heightIn(min = 44.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.MusicNote,
                                    contentDescription = null,
                                    tint = if (installed) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(5.dp))
                                Text(
                                    text = platform.shortLabel + if (installed) "" else "（未安装）",
                                    fontSize = 12.sp,
                                    color = if (installed) MaterialTheme.colorScheme.onPrimaryContainer
                                    else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    platformPickerMusic?.let { music ->
        PlatformChooserDialog(
            music = music,
            installedPlatforms = installedPlatforms.toList(),
            onSelect = { platform ->
                platformPickerMusic = null
                showToast(viewModel.openPlatform(platform, music))
            },
            onCopyOnly = {
                platformPickerMusic = null
                showToast(viewModel.openPlatform(MusicPlatform.MANUAL, music))
            },
            onDismiss = { platformPickerMusic = null }
        )
    }
}

@Composable
private fun SectionTitle(title: String, subtitle: String) {
    Column {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onBackground
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = subtitle,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun NowPlayingPermissionCard(onOpenSettings: () -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(AppRadius.card),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(
                text = "开启「读取正在播放」后，可一键关联当前歌曲",
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "只会读取网易云音乐、QQ音乐、酷狗音乐、汽水音乐正在播放的歌名、歌手与封面，不读取任何通知内容；不开启也可以在下方手动选歌。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedButton(
                onClick = onOpenSettings,
                shape = RoundedCornerShape(AppRadius.chip),
                modifier = Modifier.heightIn(min = 44.dp)
            ) {
                Text("去开启通知使用权", fontSize = 13.sp)
            }
        }
    }
}

@Composable
private fun NowPlayingEmptyCard(onRefresh: () -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(AppRadius.card),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(
                text = "还没有检测到正在播放的歌曲",
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "先在网易云音乐、QQ音乐、酷狗音乐或汽水音乐里播放一首歌，再回来刷新；也可以直接在下方手动选歌。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedButton(
                onClick = onRefresh,
                shape = RoundedCornerShape(AppRadius.chip),
                modifier = Modifier.heightIn(min = 44.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.Refresh,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(5.dp))
                Text("刷新正在播放", fontSize = 13.sp)
            }
        }
    }
}

@Composable
private fun RecommendationCard(
    recommendation: SongRecommendation,
    isSelected: Boolean,
    onSelect: () -> Unit,
    onOpenPlatform: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(AppRadius.card),
        color = if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
        else MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            MusicCover(artworkPath = null, size = 44.dp)
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = recommendation.song.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = recommendation.song.artist,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = recommendation.reason,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(
                        onClick = onSelect,
                        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp),
                        modifier = Modifier.heightIn(min = 44.dp)
                    ) {
                        Text(if (isSelected) "已选为背景音乐" else "设为背景音乐", fontSize = 12.sp)
                    }
                    TextButton(
                        onClick = onOpenPlatform,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                        modifier = Modifier.heightIn(min = 44.dp)
                    ) {
                        Text("去 App 听", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

@Composable
private fun ManualSongRow(
    song: SongCatalogEntry,
    selected: Boolean,
    onSelect: () -> Unit
) {
    Surface(
        onClick = onSelect,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp),
        shape = RoundedCornerShape(AppRadius.chip),
        color = if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
        else MaterialTheme.colorScheme.surface
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = song.title,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = listOf(song.artist, song.themes.take(2).joinToString(" / "))
                        .filter { it.isNotBlank() }
                        .joinToString(" · "),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = if (selected) "已选" else "选这首",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary
            )
        }
    }
}
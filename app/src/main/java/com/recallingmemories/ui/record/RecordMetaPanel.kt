package com.recallingmemories.ui.record

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AddPhotoAlternate
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material.icons.outlined.Videocam
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.recallingmemories.data.model.PersonEntity
import com.recallingmemories.domain.model.Attachment
import com.recallingmemories.service.AttachmentStore
import com.recallingmemories.ui.component.AvatarView
import com.recallingmemories.ui.component.MoodSlider
import com.recallingmemories.ui.component.PhotoThumbnail
import com.recallingmemories.ui.component.VideoThumbnail
import com.recallingmemories.ui.component.WeatherSelector
import com.recallingmemories.ui.theme.AppRadius

/**
 * 记录页单屏「补充信息」面板：把人物、标签、心情、天气与附件压缩进一张纸面卡片，
 * 所有字段无需纵向滚动即可直接点选；已选内容与快捷选项平铺展示，复杂选项仍走既有弹窗/底部面板。
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RecordMetaPanel(
    modifier: Modifier = Modifier,
    selectedPeople: List<PersonEntity>,
    onRemovePerson: (PersonEntity) -> Unit,
    onOpenPeoplePicker: () -> Unit,
    tags: List<String>,
    pinnedTags: Set<String>,
    quickTagCandidates: List<String>,
    onRemoveTag: (String) -> Unit,
    onAddTag: (String) -> Unit,
    onOpenAddTagSheet: () -> Unit,
    moodOptions: List<String>,
    selectedMood: String?,
    moodScore: Float,
    onToggleMood: (String) -> Unit,
    onMoodScoreChanged: (Float) -> Unit,
    weatherCode: String?,
    weatherSource: WeatherSource,
    isWeatherLoading: Boolean,
    onToggleWeather: (String?) -> Unit,
    onRequestAutoWeather: () -> Unit,
    attachments: List<Attachment>,
    onAttachmentClick: (Attachment) -> Unit,
    onRemoveAttachment: (Attachment) -> Unit,
    onCameraClick: () -> Unit,
    onPhotoClick: () -> Unit,
    onAudioRecordClick: () -> Unit,
    onSpeechClick: () -> Unit,
    onVideoRecordClick: () -> Unit,
    onVideoPickClick: () -> Unit
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(AppRadius.card),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            PeopleRow(
                selectedPeople = selectedPeople,
                onRemovePerson = onRemovePerson,
                onOpenPeoplePicker = onOpenPeoplePicker
            )

            TagsRow(
                tags = tags,
                pinnedTags = pinnedTags,
                quickTagCandidates = quickTagCandidates,
                onRemoveTag = onRemoveTag,
                onAddTag = onAddTag,
                onOpenAddTagSheet = onOpenAddTagSheet
            )

            MoodBlock(
                moodOptions = moodOptions,
                selectedMood = selectedMood,
                moodScore = moodScore,
                onToggleMood = onToggleMood,
                onMoodScoreChanged = onMoodScoreChanged
            )

            WeatherBlock(
                selectedCode = weatherCode,
                weatherSource = weatherSource,
                isLoading = isWeatherLoading,
                onToggle = onToggleWeather,
                onRequestAutoWeather = onRequestAutoWeather
            )

            AttachmentBlock(
                attachments = attachments,
                onAttachmentClick = onAttachmentClick,
                onRemoveAttachment = onRemoveAttachment,
                onCameraClick = onCameraClick,
                onPhotoClick = onPhotoClick,
                onAudioRecordClick = onAudioRecordClick,
                onSpeechClick = onSpeechClick,
                onVideoRecordClick = onVideoRecordClick,
                onVideoPickClick = onVideoPickClick
            )
        }
    }
}

@Composable
private fun MetaLabel(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        modifier = modifier.width(32.dp),
        style = MaterialTheme.typography.labelMedium,
        fontWeight = FontWeight.Medium,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PeopleRow(
    selectedPeople: List<PersonEntity>,
    onRemovePerson: (PersonEntity) -> Unit,
    onOpenPeoplePicker: () -> Unit
) {
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
        MetaLabel("人物", Modifier.padding(top = 10.dp))
        FlowRow(
            modifier = Modifier.weight(1f),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            selectedPeople.forEach { person ->
                Box(
                    modifier = Modifier
                        .heightIn(min = 36.dp)
                        .clip(RoundedCornerShape(AppRadius.chip))
                        .background(MaterialTheme.colorScheme.primaryContainer)
                        .clickable { onRemovePerson(person) }
                        .padding(horizontal = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        AvatarView(
                            name = person.name,
                            imagePath = person.avatarPath,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = person.name,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            fontSize = 12.sp,
                            lineHeight = 16.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1
                        )
                        Spacer(modifier = Modifier.width(2.dp))
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = "移除 ${person.name}",
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(12.dp)
                        )
                    }
                }
            }
            MetaChip(
                text = "人物",
                onClick = onOpenPeoplePicker,
                leadingIcon = Icons.Outlined.Add
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TagsRow(
    tags: List<String>,
    pinnedTags: Set<String>,
    quickTagCandidates: List<String>,
    onRemoveTag: (String) -> Unit,
    onAddTag: (String) -> Unit,
    onOpenAddTagSheet: () -> Unit
) {
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
        MetaLabel("标签", Modifier.padding(top = 10.dp))
        FlowRow(
            modifier = Modifier.weight(1f),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            tags.forEach { tag ->
                MetaChip(
                    text = tag,
                    onClick = { onRemoveTag(tag) },
                    selected = true,
                    trailingClose = true
                )
            }
            quickTagCandidates.forEach { tag ->
                MetaChip(
                    text = tag,
                    onClick = { onAddTag(tag) },
                    selected = false,
                    pinned = tag in pinnedTags
                )
            }
            MetaChip(
                text = "标签",
                onClick = onOpenAddTagSheet,
                leadingIcon = Icons.Outlined.Add
            )
        }
    }
}

@Composable
private fun MetaChip(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    pinned: Boolean = false,
    leadingIcon: ImageVector? = null,
    trailingClose: Boolean = false
) {
    val shape = RoundedCornerShape(AppRadius.chip)
    val containerColor = if (selected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent
    val contentColor = if (selected) {
        MaterialTheme.colorScheme.onPrimaryContainer
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }
    val borderColor = if (selected) {
        MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
    } else {
        MaterialTheme.colorScheme.outlineVariant
    }
    Box(
        modifier = modifier
            .heightIn(min = 36.dp)
            .clip(shape)
            .background(containerColor)
            .border(1.dp, borderColor, shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (pinned) {
                Icon(
                    imageVector = Icons.Outlined.Star,
                    contentDescription = "已置顶",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(12.dp)
                )
                Spacer(modifier = Modifier.width(3.dp))
            }
            if (leadingIcon != null) {
                Icon(
                    imageVector = leadingIcon,
                    contentDescription = null,
                    tint = contentColor,
                    modifier = Modifier.size(14.dp)
                )
                Spacer(modifier = Modifier.width(2.dp))
            }
            Text(
                text = text,
                color = contentColor,
                fontSize = 12.sp,
                lineHeight = 16.sp,
                fontWeight = if (selected) FontWeight.Medium else FontWeight.Normal,
                maxLines = 1
            )
            if (trailingClose) {
                Spacer(modifier = Modifier.width(2.dp))
                Icon(
                    imageVector = Icons.Filled.Close,
                    contentDescription = "移除 $text",
                    tint = contentColor,
                    modifier = Modifier.size(12.dp)
                )
            }
        }
    }
}

@Composable
private fun MoodBlock(
    moodOptions: List<String>,
    selectedMood: String?,
    moodScore: Float,
    onToggleMood: (String) -> Unit,
    onMoodScoreChanged: (Float) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            MetaLabel("心情")
            Row(
                modifier = Modifier.weight(1f),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                moodOptions.forEach { mood ->
                    val selected = selectedMood == mood
                    val (glyph, label) = remember(mood) { splitMoodGlyph(mood) }
                    val shape = RoundedCornerShape(AppRadius.chip)
                    val contentColor = if (selected) {
                        MaterialTheme.colorScheme.onPrimaryContainer
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    }
                    val borderColor = if (selected) {
                        MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
                    } else {
                        MaterialTheme.colorScheme.outlineVariant
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 36.dp)
                            .clip(shape)
                            .background(
                                if (selected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent
                            )
                            .border(1.dp, borderColor, shape)
                            .clickable { onToggleMood(mood) }
                            .padding(horizontal = 2.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (glyph.isNotEmpty()) {
                                Text(
                                    text = glyph,
                                    fontSize = 11.sp,
                                    lineHeight = 14.sp,
                                    maxLines = 1
                                )
                                Spacer(modifier = Modifier.width(1.dp))
                            }
                            Text(
                                text = label,
                                color = contentColor,
                                fontSize = 11.sp,
                                lineHeight = 14.sp,
                                fontWeight = if (selected) FontWeight.Medium else FontWeight.Normal,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }
            }
        }
        MoodSlider(
            moodScore = moodScore,
            onMoodChanged = onMoodScoreChanged,
            compact = true
        )
    }
}

/** 把 "💡顿悟" 拆成 emoji 字形与文字两部分，紧凑胶囊内分别控制字号与间距。 */
private fun splitMoodGlyph(mood: String): Pair<String, String> {
    if (mood.isEmpty()) return "" to ""
    val firstCodePoint = mood.codePointAt(0)
    if (firstCodePoint <= 0x2000) return "" to mood
    val glyphEnd = Character.charCount(firstCodePoint)
    return mood.substring(0, glyphEnd) to mood.substring(glyphEnd)
}

@Composable
private fun WeatherBlock(
    selectedCode: String?,
    weatherSource: WeatherSource,
    isLoading: Boolean,
    onToggle: (String?) -> Unit,
    onRequestAutoWeather: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            MetaLabel("天气")
            val statusText = when {
                isLoading -> "正在获取本机天气…"
                weatherSource == WeatherSource.AUTO -> "已按定位获取"
                weatherSource == WeatherSource.MANUAL -> "已手动选择"
                else -> "未选择"
            }
            Text(
                text = statusText,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            if (isLoading) {
                CircularProgressIndicator(
                    modifier = Modifier.size(14.dp),
                    strokeWidth = 1.5.dp,
                    color = MaterialTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.width(4.dp))
            } else {
                Text(
                    text = if (weatherSource == WeatherSource.AUTO) "刷新" else "自动获取",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .clip(RoundedCornerShape(AppRadius.chip))
                        .clickable(onClick = onRequestAutoWeather)
                        .padding(horizontal = 6.dp, vertical = 6.dp)
                )
            }
        }
        WeatherSelector(
            selectedCode = selectedCode,
            onToggle = onToggle,
            compact = true
        )
    }
}

@Composable
private fun AttachmentBlock(
    attachments: List<Attachment>,
    onAttachmentClick: (Attachment) -> Unit,
    onRemoveAttachment: (Attachment) -> Unit,
    onCameraClick: () -> Unit,
    onPhotoClick: () -> Unit,
    onAudioRecordClick: () -> Unit,
    onSpeechClick: () -> Unit,
    onVideoRecordClick: () -> Unit,
    onVideoPickClick: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            MetaLabel("附件")
            if (attachments.isEmpty()) {
                Text(
                    text = "照片、录音、视频或听写",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
            } else {
                Text(
                    text = "已添加 ${attachments.size} 项",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    modifier = Modifier.padding(end = 6.dp)
                )
                AttachmentStrip(
                    attachments = attachments,
                    onAttachmentClick = onAttachmentClick,
                    onRemoveAttachment = onRemoveAttachment,
                    modifier = Modifier.weight(1f)
                )
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            CompactAttachmentAction(
                icon = Icons.Outlined.CameraAlt,
                title = "拍照",
                onClick = onCameraClick,
                modifier = Modifier.weight(1f)
            )
            CompactAttachmentAction(
                icon = Icons.Outlined.AddPhotoAlternate,
                title = "照片",
                onClick = onPhotoClick,
                modifier = Modifier.weight(1f)
            )
            CompactAttachmentAction(
                icon = Icons.Outlined.GraphicEq,
                title = "录音",
                onClick = onAudioRecordClick,
                modifier = Modifier.weight(1f)
            )
            CompactAttachmentAction(
                icon = Icons.Outlined.Mic,
                title = "转文字",
                onClick = onSpeechClick,
                modifier = Modifier.weight(1f)
            )
            CompactAttachmentAction(
                icon = Icons.Outlined.Videocam,
                title = "录像",
                onClick = onVideoRecordClick,
                modifier = Modifier.weight(1f)
            )
            CompactAttachmentAction(
                icon = Icons.Outlined.VideoLibrary,
                title = "视频",
                onClick = onVideoPickClick,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun CompactAttachmentAction(
    icon: ImageVector,
    title: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        modifier = modifier.heightIn(min = 48.dp),
        shape = RoundedCornerShape(AppRadius.chip),
        color = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 7.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp)
            )
            Text(
                text = title,
                fontSize = 11.sp,
                lineHeight = 14.sp,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

@Composable
private fun AttachmentStrip(
    attachments: List<Attachment>,
    onAttachmentClick: (Attachment) -> Unit,
    onRemoveAttachment: (Attachment) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        attachments.forEach { attachment ->
            val file = remember(attachment.path) { AttachmentStore.resolveFile(attachment.path) }
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .clickable { onAttachmentClick(attachment) },
                contentAlignment = Alignment.Center
            ) {
                when (attachment.kind) {
                    Attachment.Kind.PHOTO, Attachment.Kind.LIVE_PHOTO -> {
                        if (file.exists()) {
                            PhotoThumbnail(
                                path = attachment.path,
                                thumbnailPath = attachment.thumbnailPath,
                                contentDescription = null,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }
                    Attachment.Kind.VIDEO -> {
                        VideoThumbnail(
                            attachment = attachment,
                            modifier = Modifier.matchParentSize(),
                            showDuration = false
                        )
                    }
                    Attachment.Kind.AUDIO -> {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Mic,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "语音",
                                fontSize = 8.sp,
                                lineHeight = 10.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
                Surface(
                    onClick = { onRemoveAttachment(attachment) },
                    shape = CircleShape,
                    color = Color(0xCC000000),
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .size(18.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = "删除附件",
                            tint = Color.White,
                            modifier = Modifier.size(10.dp)
                        )
                    }
                }
            }
        }
    }
}
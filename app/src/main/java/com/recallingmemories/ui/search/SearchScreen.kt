package com.recallingmemories.ui.search

import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import coil.compose.AsyncImage
import com.recallingmemories.domain.model.Attachment
import com.recallingmemories.domain.model.Memory
import com.recallingmemories.domain.model.Person
import com.recallingmemories.domain.model.SavedSearch
import com.recallingmemories.domain.model.SearchDatePreset
import com.recallingmemories.domain.model.SearchFilters
import com.recallingmemories.domain.model.SearchSortOrder
import com.recallingmemories.domain.model.WeatherOption
import com.recallingmemories.domain.model.WeatherOptions
import com.recallingmemories.domain.usecase.MarkdownFormat
import com.recallingmemories.domain.usecase.SearchHighlightPolicy
import com.recallingmemories.domain.usecase.SearchSelectionPolicy
import com.recallingmemories.service.AttachmentStore
import com.recallingmemories.ui.component.PhotoThumbnail
import com.recallingmemories.ui.component.EmptyStateView
import com.recallingmemories.ui.component.recappBackground
import com.recallingmemories.ui.theme.AppRadius
import java.text.SimpleDateFormat
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SearchScreen(
    onBackClick: () -> Unit = {},
    onMemoryClick: (String) -> Unit = {},
    initialFavoritesOnly: Boolean = false,
    viewModel: SearchViewModel = hiltViewModel()
) {
    LaunchedEffect(initialFavoritesOnly) {
        if (initialFavoritesOnly) viewModel.setFavoritesOnly(true)
    }
    val query by viewModel.keyword.collectAsState()
    val results by viewModel.results.collectAsState()
    val hasSearched by viewModel.hasSearched.collectAsState()
    val filters by viewModel.filters.collectAsState()
    val sortOrder by viewModel.sortOrder.collectAsState()
    val moodOptions by viewModel.moodOptions.collectAsState()
    val weatherOptions by viewModel.weatherOptions.collectAsState()
    val peopleOptions by viewModel.peopleOptions.collectAsState()
    val tagOptions by viewModel.tagOptions.collectAsState()
    val history by viewModel.history.collectAsState()
    val savedSearches by viewModel.savedSearches.collectAsState()
    val selectionMode by viewModel.selectionMode.collectAsState()
    val selectedIds by viewModel.selectedIds.collectAsState()
    val allVisibleSelected = SearchSelectionPolicy.allSelected(
        selected = selectedIds,
        visibleIds = results.map { it.id.toString() }
    )
    val allSelectedFavorite = SearchSelectionPolicy.allFavorite(
        selected = selectedIds,
        favoriteIds = results.filter { it.isFavorite }.map { it.id.toString() }.toSet()
    )
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current

    var showSaveDialog by rememberSaveable { mutableStateOf(false) }
    var showClearHistoryConfirm by rememberSaveable { mutableStateOf(false) }
    var showBatchDeleteConfirm by rememberSaveable { mutableStateOf(false) }
    var showBatchTagDialog by rememberSaveable { mutableStateOf(false) }
    var pendingRenameSavedSearch by remember { mutableStateOf<SavedSearch?>(null) }

    val hasConditions = query.isNotBlank() || filters.isActive
    val isFavoritesEntry = initialFavoritesOnly && filters.favoritesOnly && query.isBlank()
    val defaultSaveName = remember(query, filters) {
        val keyword = query.trim()
        when {
            keyword.isNotEmpty() -> keyword.take(20)
            filters.moodTags.isNotEmpty() -> filters.moodTags.joinToString("、").take(20)
            filters.weatherCodes.isNotEmpty() -> {
                val labels = filters.weatherCodes.mapNotNull { WeatherOptions.fromCode(it)?.label }
                "天气 · ${labels.joinToString("、")}".take(20)
            }
            filters.tags.isNotEmpty() -> "标签 · ${filters.tags.joinToString("、")}".take(20)
            filters.requireAttachments -> "含照片的搜索"
            filters.requireLocation -> "有地点的搜索"
            filters.favoritesOnly -> "我的收藏"
            filters.datePreset != SearchDatePreset.ALL -> filters.datePreset.label
            else -> "我的搜索"
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    if (selectionMode) {
                        Text(
                            text = "已选 ${selectedIds.size} 条",
                            style = MaterialTheme.typography.titleMedium
                        )
                    } else {
                        Text(if (isFavoritesEntry) "我的收藏" else "搜索")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                ),
                navigationIcon = {
                    IconButton(onClick = {
                        if (selectionMode) viewModel.exitSelectionMode() else onBackClick()
                    }) {
                        Icon(
                            imageVector = if (selectionMode) Icons.Default.Close else Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = if (selectionMode) "退出多选" else "返回"
                        )
                    }
                },
                actions = {
                    if (selectionMode) {
                        TextButton(onClick = viewModel::toggleSelectAllVisible) {
                            Text(if (allVisibleSelected) "取消全选" else "全选")
                        }
                        IconButton(
                            onClick = {
                                val favorite = !allSelectedFavorite
                                viewModel.setFavoriteSelected(favorite) { success, updated ->
                                    val message = when {
                                        !success -> "操作失败，请重试"
                                        updated == 0 -> if (favorite) "所选记忆已全部收藏" else "所选记忆均未收藏"
                                        favorite -> "已收藏 $updated 条记忆"
                                        else -> "已取消收藏 $updated 条记忆"
                                    }
                                    Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
                                }
                            },
                            enabled = selectedIds.isNotEmpty()
                        ) {
                            Icon(
                                imageVector = if (allSelectedFavorite) Icons.Default.Star else Icons.Default.StarBorder,
                                contentDescription = if (allSelectedFavorite) "取消收藏所选" else "收藏所选"
                            )
                        }
                        TextButton(
                            onClick = { showBatchTagDialog = true },
                            enabled = selectedIds.isNotEmpty()
                        ) {
                            Text("加标签")
                        }
                        IconButton(
                            onClick = { showBatchDeleteConfirm = true },
                            enabled = selectedIds.isNotEmpty()
                        ) {
                            Icon(Icons.Default.DeleteOutline, contentDescription = "批量删除")
                        }
                    } else if (hasSearched && results.isNotEmpty()) {
                        TextButton(onClick = viewModel::enterSelectionMode) {
                            Text("多选")
                        }
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .recappBackground()
                .padding(innerPadding)
        ) {
            OutlinedTextField(
                value = query,
                onValueChange = viewModel::search,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                placeholder = { Text("搜索文字、地点、人物、标签、天气") },
                leadingIcon = {
                    Icon(Icons.Default.Search, contentDescription = null)
                },
                trailingIcon = {
                    if (query.isNotEmpty()) {
                        IconButton(onClick = { viewModel.search("") }) {
                            Icon(Icons.Default.Clear, contentDescription = "清除")
                        }
                    }
                },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = {
                    viewModel.submitSearch()
                    focusManager.clearFocus()
                }),
                singleLine = true,
                shape = MaterialTheme.shapes.medium
            )

            SearchFilterBar(
                filters = filters,
                moodOptions = moodOptions,
                weatherOptions = weatherOptions,
                peopleOptions = peopleOptions,
                tagOptions = tagOptions,
                onToggleAttachments = viewModel::toggleAttachments,
                onToggleLocation = viewModel::toggleLocation,
                onToggleFavorites = viewModel::toggleFavoritesOnly,
                onToggleDatePreset = viewModel::toggleDatePreset,
                onToggleMood = viewModel::toggleMood,
                onToggleWeather = viewModel::toggleWeather,
                onTogglePerson = viewModel::togglePerson,
                onToggleTag = viewModel::toggleTag,
                onClearFilters = viewModel::clearFilters
            )

            if (hasConditions) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "可保存为「我的搜索」，下次一键复用",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(
                        onClick = { showSaveDialog = true },
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.BookmarkAdd,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("保存搜索")
                    }
                }
            }

            when {
                hasSearched && results.isNotEmpty() -> {
                    Column(modifier = Modifier.weight(1f)) {
                        SearchSortBar(
                            sortOrder = sortOrder,
                            onSortChange = viewModel::setSortOrder
                        )
                        Text(
                            text = buildString {
                                append("找到 ${results.size} 条记忆")
                                if (filters.activeCount > 0) append(" · 已筛选 ${filters.activeCount} 项")
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(start = 20.dp, top = 2.dp, bottom = 6.dp)
                        )
                        LazyColumn(modifier = Modifier.fillMaxSize()) {
                            items(results, key = { it.id }) { memory ->
                                val id = memory.id.toString()
                                SearchResultRow(
                                    memory = memory,
                                    keyword = query,
                                    selectedTags = filters.tags,
                                    selectedMoods = filters.moodTags,
                                    selectedPersonIds = filters.personIds,
                                    selectionMode = selectionMode,
                                    selected = id in selectedIds,
                                    onClick = {
                                        if (selectionMode) {
                                            viewModel.toggleSelection(id)
                                        } else {
                                            viewModel.recordCurrentKeyword()
                                            onMemoryClick(id)
                                        }
                                    },
                                    onToggleSelect = { viewModel.toggleSelection(id) }
                                )
                                HorizontalDivider(
                                    modifier = Modifier.padding(horizontal = 16.dp),
                                    color = MaterialTheme.colorScheme.outline.copy(alpha = 0.16f)
                                )
                            }
                            item { Spacer(modifier = Modifier.height(24.dp)) }
                        }
                    }
                }

                hasSearched -> {
                    EmptyStateView(
                        icon = Icons.Default.Star,
                        title = if (isFavoritesEntry) "还没有收藏的记忆" else "没有找到相关记忆",
                        message = if (isFavoritesEntry) {
                            "在记忆详情右上角点击星标，就能把值得反复回味的瞬间收藏到这里"
                        } else if (filters.isActive) {
                            "换个关键词，或清除部分筛选条件再试试"
                        } else {
                            "换个关键词试试，或检查是否输入了错别字"
                        },
                        secondaryActionLabel = if (hasConditions) "清空全部条件" else null,
                        onSecondaryAction = if (hasConditions) viewModel::clearAllConditions else null,
                        modifier = Modifier.weight(1f)
                    )
                }

                hasConditions -> {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(26.dp))
                    }
                }

                else -> {
                    SearchDiscoveryView(
                        history = history,
                        savedSearches = savedSearches,
                        peopleOptions = peopleOptions,
                        onApplyKeyword = viewModel::applyRecentKeyword,
                        onRemoveHistory = viewModel::removeHistory,
                        onClearHistoryRequest = { showClearHistoryConfirm = true },
                        onApplySavedSearch = viewModel::applySavedSearch,
                        onRenameSavedSearch = { saved -> pendingRenameSavedSearch = saved },
                        onDeleteSavedSearch = { saved ->
                            viewModel.deleteSavedSearch(saved.id)
                            Toast.makeText(context, "已删除我的搜索「${saved.name}」", Toast.LENGTH_SHORT).show()
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }

    if (showSaveDialog) {
        SaveSearchDialog(
            defaultName = defaultSaveName,
            onDismiss = { showSaveDialog = false },
            onConfirm = { name ->
                showSaveDialog = false
                viewModel.saveCurrentSearch(name) { ok ->
                    Toast.makeText(
                        context,
                        if (ok) "已保存我的搜索「$name」" else "保存失败，请检查搜索条件",
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }
        )
    }

    pendingRenameSavedSearch?.let { saved ->
        RenameSavedSearchDialog(
            saved = saved,
            onDismiss = { pendingRenameSavedSearch = null },
            onConfirm = { newName ->
                pendingRenameSavedSearch = null
                val trimmed = newName.trim()
                viewModel.renameSavedSearch(saved.id, trimmed) { ok ->
                    Toast.makeText(
                        context,
                        if (ok) "已重命名为「$trimmed」" else "重命名失败：名称为空或已存在同名搜索",
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }
        )
    }

    if (showClearHistoryConfirm) {
        AlertDialog(
            onDismissRequest = { showClearHistoryConfirm = false },
            title = { Text("清空搜索历史") },
            text = { Text("确定清空全部最近搜索关键词吗？清空后不可恢复。") },
            confirmButton = {
                TextButton(onClick = {
                    showClearHistoryConfirm = false
                    viewModel.clearHistory()
                    Toast.makeText(context, "已清空搜索历史", Toast.LENGTH_SHORT).show()
                }) {
                    Text("清空", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearHistoryConfirm = false }) {
                    Text("取消")
                }
            }
        )
    }

    if (showBatchDeleteConfirm) {
        val count = selectedIds.size
        AlertDialog(
            onDismissRequest = { showBatchDeleteConfirm = false },
            title = { Text("删除已选的 $count 条记忆？") },
            text = { Text("将同时删除这些记忆的附件文件，删除后无法恢复。") },
            confirmButton = {
                TextButton(onClick = {
                    showBatchDeleteConfirm = false
                    viewModel.deleteSelected { deleted ->
                        Toast.makeText(context, "已删除 $deleted 条记忆", Toast.LENGTH_SHORT).show()
                    }
                }) {
                    Text("删除", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showBatchDeleteConfirm = false }) {
                    Text("取消")
                }
            }
        )
    }

    if (showBatchTagDialog) {
        var batchTag by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showBatchTagDialog = false },
            title = { Text("为已选记忆添加标签") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "共 ${selectedIds.size} 条记忆，将追加同一个标签（已包含该标签的记忆不会重复添加）。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = batchTag,
                        onValueChange = { batchTag = it },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        placeholder = { Text("输入标签名") }
                    )
                }
            },
            confirmButton = {
                TextButton(
                    enabled = batchTag.isNotBlank(),
                    onClick = {
                        val tag = batchTag.trim()
                        showBatchTagDialog = false
                        viewModel.addTagToSelected(tag) { success, updated ->
                            val message = when {
                                !success -> "添加标签失败，请重试"
                                updated == 0 -> "所选记忆已包含标签「$tag」"
                                else -> "已为 $updated 条记忆添加标签「$tag」"
                            }
                            Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
                        }
                    }
                ) {
                    Text("添加")
                }
            },
            dismissButton = {
                TextButton(onClick = { showBatchTagDialog = false }) {
                    Text("取消")
                }
            }
        )
    }
}

@Composable
private fun SearchFilterBar(
    filters: SearchFilters,
    moodOptions: List<String>,
    weatherOptions: List<WeatherOption>,
    peopleOptions: List<Person>,
    tagOptions: List<String>,
    onToggleAttachments: () -> Unit,
    onToggleLocation: () -> Unit,
    onToggleFavorites: () -> Unit,
    onToggleDatePreset: (SearchDatePreset) -> Unit,
    onToggleMood: (String) -> Unit,
    onToggleWeather: (String) -> Unit,
    onTogglePerson: (String) -> Unit,
    onToggleTag: (String) -> Unit,
    onClearFilters: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 2.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            SearchFilterChip(
                selected = filters.requireAttachments,
                label = "含照片",
                onClick = onToggleAttachments
            )
            SearchFilterChip(
                selected = filters.requireLocation,
                label = "有地点",
                onClick = onToggleLocation
            )
            SearchFilterChip(
                selected = filters.favoritesOnly,
                label = "仅收藏",
                onClick = onToggleFavorites
            )
            listOf(
                SearchDatePreset.LAST_7_DAYS,
                SearchDatePreset.LAST_30_DAYS,
                SearchDatePreset.THIS_MONTH,
                SearchDatePreset.THIS_YEAR
            ).forEach { preset ->
                SearchFilterChip(
                    selected = filters.datePreset == preset,
                    label = preset.label,
                    onClick = { onToggleDatePreset(preset) }
                )
            }
            if (filters.isActive) {
                Text(
                    text = "已选 ${filters.activeCount} 项",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
                TextButton(onClick = onClearFilters) {
                    Text("清除筛选")
                }
            }
        }

        if (moodOptions.isNotEmpty() || weatherOptions.isNotEmpty() || peopleOptions.isNotEmpty() || tagOptions.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                weatherOptions.forEach { weather ->
                    SearchFilterChip(
                        selected = filters.weatherCodes.contains(weather.code),
                        label = "${weather.emoji} ${weather.label}",
                        onClick = { onToggleWeather(weather.code) }
                    )
                }
                tagOptions.forEach { tag ->
                    SearchFilterChip(
                        selected = filters.tags.contains(tag),
                        label = "标签 · $tag",
                        onClick = { onToggleTag(tag) }
                    )
                }
                moodOptions.forEach { mood ->
                    SearchFilterChip(
                        selected = filters.moodTags.contains(mood),
                        label = mood,
                        onClick = { onToggleMood(mood) }
                    )
                }
                peopleOptions.forEach { person ->
                    val id = person.id.toString()
                    SearchFilterChip(
                        selected = filters.personIds.contains(id),
                        label = "人物 · ${person.name}",
                        onClick = { onTogglePerson(id) }
                    )
                }
            }
        }
    }
}

@Composable
private fun SearchFilterChip(
    selected: Boolean,
    label: String,
    onClick: () -> Unit
) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(label) },
        leadingIcon = if (selected) {
            {
                Icon(
                    imageVector = Icons.Default.Check,
                    contentDescription = null,
                    modifier = Modifier.size(FilterChipDefaults.IconSize)
                )
            }
        } else {
            null
        }
    )
}

@Composable
private fun SearchSortBar(
    sortOrder: SearchSortOrder,
    onSortChange: (SearchSortOrder) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "排序",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        listOf(
            SearchSortOrder.NEWEST,
            SearchSortOrder.FAVORITES_FIRST,
            SearchSortOrder.OLDEST,
            SearchSortOrder.MOST_ATTACHMENTS
        ).forEach { option ->
            FilterChip(
                selected = sortOrder == option,
                onClick = { onSortChange(option) },
                label = { Text(option.label) }
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SearchDiscoveryView(
    history: List<String>,
    savedSearches: List<SavedSearch>,
    peopleOptions: List<Person>,
    onApplyKeyword: (String) -> Unit,
    onRemoveHistory: (String) -> Unit,
    onClearHistoryRequest: () -> Unit,
    onApplySavedSearch: (SavedSearch) -> Unit,
    onRenameSavedSearch: (SavedSearch) -> Unit,
    onDeleteSavedSearch: (SavedSearch) -> Unit,
    modifier: Modifier = Modifier
) {
    if (history.isEmpty() && savedSearches.isEmpty()) {
        EmptyStateView(
            icon = Icons.Default.Search,
            title = "搜索拾忆",
            message = "输入关键词，或点上方筛选按心情、人物、地点与时间找回记忆；搜索过的关键词与常用条件会保存在这里",
            modifier = modifier.fillMaxWidth()
        )
        return
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp)
    ) {
        if (history.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "最近搜索",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f)
                )
                TextButton(
                    onClick = onClearHistoryRequest,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.DeleteOutline,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("清空")
                }
            }
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                history.forEach { keyword ->
                    HistoryChip(
                        keyword = keyword,
                        onApply = { onApplyKeyword(keyword) },
                        onRemove = { onRemoveHistory(keyword) }
                    )
                }
            }
            Spacer(modifier = Modifier.height(20.dp))
        }

        if (savedSearches.isNotEmpty()) {
            Text(
                text = "我的搜索",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(bottom = 8.dp)
            )
            savedSearches.forEach { saved ->
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 8.dp)
                        .clickable { onApplySavedSearch(saved) }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 14.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Bookmark,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = saved.name,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = savedSearchSummary(saved, peopleOptions),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        IconButton(onClick = { onRenameSavedSearch(saved) }) {
                            Icon(
                                imageVector = Icons.Default.Edit,
                                contentDescription = "重命名我的搜索",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        IconButton(onClick = { onDeleteSavedSearch(saved) }) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "删除我的搜索",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }
        Spacer(modifier = Modifier.height(20.dp))
    }
}

@Composable
private fun HistoryChip(
    keyword: String,
    onApply: () -> Unit,
    onRemove: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(AppRadius.chip),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = keyword,
                modifier = Modifier
                    .clickable(onClick = onApply)
                    .padding(start = 12.dp, top = 14.dp, bottom = 14.dp, end = 2.dp),
                fontSize = 13.sp,
                color = MaterialTheme.colorScheme.onSurface
            )
            IconButton(
                onClick = onRemove,
                modifier = Modifier.size(48.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = "删除搜索记录",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

@Composable
private fun SaveSearchDialog(
    defaultName: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var name by remember(defaultName) { mutableStateOf(defaultName) }
    val trimmed = name.trim()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("保存为我的搜索") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "保存当前关键词、筛选条件与排序方式，下次可一键复用；同名会覆盖原有搜索。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    singleLine = true,
                    label = { Text("名称") },
                    placeholder = { Text("例如：带照片的旅行") },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            TextButton(
                enabled = trimmed.isNotEmpty(),
                onClick = { onConfirm(trimmed) }
            ) {
                Text("保存")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("取消")
            }
        }
    )
}

@Composable
private fun RenameSavedSearchDialog(
    saved: SavedSearch,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var name by remember(saved.id) { mutableStateOf(saved.name) }
    val trimmed = name.trim()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("重命名我的搜索") },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                singleLine = true,
                label = { Text("名称") },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            TextButton(
                enabled = trimmed.isNotEmpty(),
                onClick = { onConfirm(trimmed) }
            ) {
                Text("保存")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("取消")
            }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SearchResultRow(
    memory: Memory,
    keyword: String,
    selectedTags: Set<String> = emptySet(),
    selectedMoods: Set<String> = emptySet(),
    selectedPersonIds: Set<String> = emptySet(),
    selectionMode: Boolean = false,
    selected: Boolean = false,
    onClick: () -> Unit,
    onToggleSelect: () -> Unit = {}
) {
    val photo = remember(memory.attachments) {
        memory.attachments
            .sortedBy { it.createdAt.time }
            .firstOrNull { it.kind == Attachment.Kind.PHOTO || it.kind == Attachment.Kind.LIVE_PHOTO }
    }
    val photoCount = memory.attachments.count {
        it.kind == Attachment.Kind.PHOTO || it.kind == Attachment.Kind.LIVE_PHOTO
    }
    val audioCount = memory.attachments.count { it.kind == Attachment.Kind.AUDIO }
    val imagePath = photo?.let { it.thumbnailPath?.takeIf(String::isNotBlank) ?: it.path }.orEmpty()

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (selectionMode) {
            Checkbox(
                checked = selected,
                onCheckedChange = { onToggleSelect() },
                modifier = Modifier.align(Alignment.CenterVertically)
            )
        }
        if (photo != null && imagePath.isNotBlank()) {
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f))
            ) {
                if (photo.path.startsWith("content://")) {
                    val imageModel = remember(photo.path) { Uri.parse(photo.path) }
                    AsyncImage(
                        model = imageModel,
                        contentDescription = "记忆照片",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    PhotoThumbnail(
                        path = photo.path,
                        thumbnailPath = photo.thumbnailPath,
                        contentDescription = "记忆照片",
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
        }

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = highlightKeyword(
                    text = MarkdownFormat.plainText(memory.text).ifEmpty { "无文字内容" },
                    keyword = keyword,
                    highlightColor = MaterialTheme.colorScheme.primary,
                    highlightBackground = MaterialTheme.colorScheme.primaryContainer
                ),
                style = MaterialTheme.typography.bodyLarge,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
                color = MaterialTheme.colorScheme.onSurface
            )

            Spacer(modifier = Modifier.height(4.dp))

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val dateFormat = SimpleDateFormat("yyyy/M/d HH:mm", Locale.CHINA)
                Text(
                    text = dateFormat.format(memory.createdAt),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                if (memory.isFavorite) {
                    Icon(
                        imageVector = Icons.Default.Star,
                        contentDescription = "已收藏",
                        modifier = Modifier.size(12.dp),
                        tint = MaterialTheme.colorScheme.primary
                    )
                }

                memory.locationName?.let { location ->
                    Text(
                        text = "·",
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Icon(
                        imageVector = Icons.Default.LocationOn,
                        contentDescription = null,
                        modifier = Modifier.size(12.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = highlightKeyword(
                            text = location,
                            keyword = keyword,
                            highlightColor = MaterialTheme.colorScheme.primary,
                            highlightBackground = MaterialTheme.colorScheme.primaryContainer
                        ),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                }

                WeatherOptions.displayText(memory.weatherIcon)?.let { weather ->
                    Text(
                        text = highlightKeyword(
                            text = weather,
                            keyword = keyword,
                            highlightColor = MaterialTheme.colorScheme.primary,
                            highlightBackground = MaterialTheme.colorScheme.primaryContainer
                        ),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                }

                memory.moodTag?.let { mood ->
                    val moodMatched = mood in selectedMoods
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = if (moodMatched) {
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f)
                        } else {
                            Color.Transparent
                        }
                    ) {
                        Text(
                            text = highlightKeyword(
                                text = mood,
                                keyword = keyword,
                                highlightColor = MaterialTheme.colorScheme.primary,
                                highlightBackground = MaterialTheme.colorScheme.primaryContainer
                            ),
                            style = MaterialTheme.typography.labelMedium,
                            maxLines = 1
                        )
                    }
                }
            }

            if (memory.tags.isNotEmpty() || memory.people.isNotEmpty()) {
                Spacer(modifier = Modifier.height(6.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    memory.tags.forEach { tag ->
                        ResultMetaChip(
                            label = "# $tag",
                            rawText = tag,
                            active = tag in selectedTags,
                            keyword = keyword
                        )
                    }
                    memory.people.forEach { person ->
                        ResultMetaChip(
                            label = "人物 · ${person.name}",
                            rawText = person.name,
                            active = person.id.toString() in selectedPersonIds,
                            keyword = keyword
                        )
                    }
                }
            }

            if (photoCount > 0 || audioCount > 0) {
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (photoCount > 0) {
                        AttachmentCountBadge(
                            icon = Icons.Default.PhotoLibrary,
                            label = "照片 $photoCount"
                        )
                    }
                    if (audioCount > 0) {
                        AttachmentCountBadge(
                            icon = Icons.Default.GraphicEq,
                            label = "语音 $audioCount"
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ResultMetaChip(
    label: String,
    rawText: String,
    active: Boolean,
    keyword: String
) {
    val keywordMatched = SearchHighlightPolicy.matches(rawText, keyword)
    val matched = active || keywordMatched
    val primary = MaterialTheme.colorScheme.primary
    val container = MaterialTheme.colorScheme.primaryContainer
    Surface(
        shape = RoundedCornerShape(6.dp),
        color = if (matched) container.copy(alpha = 0.6f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
        contentColor = if (matched) primary else MaterialTheme.colorScheme.onSurfaceVariant
    ) {
        Text(
            text = if (keywordMatched) {
                highlightKeyword(
                    text = label,
                    keyword = keyword,
                    highlightColor = primary,
                    highlightBackground = container
                )
            } else {
                AnnotatedString(label)
            },
            style = MaterialTheme.typography.labelSmall,
            fontSize = 10.sp,
            fontWeight = if (matched) FontWeight.Medium else FontWeight.Normal,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
        )
    }
}

@Composable
private fun AttachmentCountBadge(
    icon: ImageVector,
    label: String
) {
    Surface(
        shape = RoundedCornerShape(6.dp),
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
        contentColor = MaterialTheme.colorScheme.primary
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(3.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(12.dp)
            )
            Text(
                text = label,
                fontSize = 10.sp,
                fontWeight = FontWeight.Medium
            )
        }
    }
}

private fun savedSearchSummary(saved: SavedSearch, people: List<Person>): String {
    val parts = buildList {
        if (saved.keyword.isNotBlank()) add("关键词「${saved.keyword}」")
        if (saved.filters.moodTags.isNotEmpty()) {
            add("心情 ${saved.filters.moodTags.joinToString("、")}")
        }
        if (saved.filters.personIds.isNotEmpty()) {
            val names = saved.filters.personIds.mapNotNull { id ->
                people.firstOrNull { it.id.toString() == id }?.name
            }
            add(if (names.isEmpty()) "人物 ${saved.filters.personIds.size} 位" else "人物 ${names.joinToString("、")}")
        }
        if (saved.filters.tags.isNotEmpty()) {
            add("标签 ${saved.filters.tags.joinToString("、")}")
        }
        if (saved.filters.weatherCodes.isNotEmpty()) {
            val labels = saved.filters.weatherCodes.mapNotNull { WeatherOptions.fromCode(it)?.label }
            if (labels.isNotEmpty()) add("天气 ${labels.joinToString("、")}")
        }
        if (saved.filters.requireAttachments) add("含照片")
        if (saved.filters.requireLocation) add("有地点")
        if (saved.filters.favoritesOnly) add("仅收藏")
        if (saved.filters.datePreset != SearchDatePreset.ALL) add(saved.filters.datePreset.label)
        add(saved.sortOrder.label)
    }
    return parts.joinToString(" · ")
}

/**
 * 把文本中出现的 [keyword]（大小写不敏感）高亮为粗体+主色，便于在搜索结果里定位命中。
 * keyword 为空或未命中时返回原文本。
 */
private fun highlightKeyword(
    text: String,
    keyword: String,
    highlightColor: Color,
    highlightBackground: Color
): AnnotatedString {
    val ranges = SearchHighlightPolicy.matchRanges(text, keyword)
    if (ranges.isEmpty()) return AnnotatedString(text)
    return buildAnnotatedString {
        var cursor = 0
        ranges.forEach { range ->
            if (range.first > cursor) {
                append(text.substring(cursor, range.first))
            }
            withStyle(
                SpanStyle(
                    color = highlightColor,
                    fontWeight = FontWeight.Bold,
                    background = highlightBackground
                )
            ) {
                append(text.substring(range.first, range.last + 1))
            }
            cursor = range.last + 1
        }
        if (cursor < text.length) {
            append(text.substring(cursor))
        }
    }
}
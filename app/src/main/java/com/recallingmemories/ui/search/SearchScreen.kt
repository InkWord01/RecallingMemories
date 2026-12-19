package com.recallingmemories.ui.search

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.recallingmemories.domain.model.Memory
import com.recallingmemories.ui.component.EmptyStateView
import com.recallingmemories.ui.component.recappBackground
import java.text.SimpleDateFormat
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SearchScreen(
    onBackClick: () -> Unit = {},
    onMemoryClick: (String) -> Unit = {},
    viewModel: SearchViewModel = hiltViewModel()
) {
    var query by rememberSaveable { mutableStateOf("") }
    val results by viewModel.results.collectAsState()
    val hasSearched by viewModel.hasSearched.collectAsState()
    val filters by viewModel.filters.collectAsState()
    val moodOptions by viewModel.moodOptions.collectAsState()
    val peopleOptions by viewModel.peopleOptions.collectAsState()

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text("搜索") },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                ),
                navigationIcon = {
                    IconButton(onClick = onBackClick) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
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
                onValueChange = {
                    query = it
                    viewModel.search(it)
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                placeholder = { Text("搜索文字、地点、人物、标签") },
                leadingIcon = {
                    Icon(Icons.Default.Search, contentDescription = null)
                },
                trailingIcon = {
                    if (query.isNotEmpty()) {
                        IconButton(onClick = {
                            query = ""
                            viewModel.search("")
                        }) {
                            Icon(Icons.Default.Clear, contentDescription = "清除")
                        }
                    }
                },
                singleLine = true,
                shape = MaterialTheme.shapes.medium
            )

            SearchFilterBar(
                filters = filters,
                moodOptions = moodOptions,
                peopleOptions = peopleOptions,
                onToggleAttachments = viewModel::toggleAttachments,
                onToggleLocation = viewModel::toggleLocation,
                onToggleDatePreset = viewModel::toggleDatePreset,
                onToggleMood = viewModel::toggleMood,
                onTogglePerson = viewModel::togglePerson,
                onClearFilters = viewModel::clearFilters
            )

            if (results.isEmpty()) {
                EmptyStateView(
                    icon = Icons.Default.Search,
                    title = if (hasSearched) "没有找到相关记忆" else "搜索拾忆",
                    message = if (hasSearched) {
                        if (filters.isActive) "换个关键词，或清除部分筛选条件再试试" else "换个关键词试试，或检查是否输入了错别字"
                    } else {
                        "输入关键词，或点上方筛选按心情、人物、地点与时间找回记忆"
                    },
                    secondaryActionLabel = if (hasSearched && filters.isActive) "清除全部筛选" else null,
                    onSecondaryAction = if (hasSearched && filters.isActive) viewModel::clearFilters else null,
                    modifier = Modifier.weight(1f)
                )
            } else {
                Text(
                    text = buildString {
                        append("找到 ${results.size} 条记忆")
                        if (filters.activeCount > 0) append(" · 已筛选 ${filters.activeCount} 项")
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 20.dp, bottom = 6.dp)
                )
                LazyColumn(
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(results) { memory ->
                        SearchResultRow(
                            memory = memory,
                            keyword = query,
                            onClick = { onMemoryClick(memory.id.toString()) }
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
    }
}

@Composable
private fun SearchFilterBar(
    filters: SearchFilters,
    moodOptions: List<String>,
    peopleOptions: List<com.recallingmemories.domain.model.Person>,
    onToggleAttachments: () -> Unit,
    onToggleLocation: () -> Unit,
    onToggleDatePreset: (SearchDatePreset) -> Unit,
    onToggleMood: (String) -> Unit,
    onTogglePerson: (String) -> Unit,
    onClearFilters: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 10.dp),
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
            listOf(
                SearchDatePreset.LAST_7_DAYS,
                SearchDatePreset.LAST_30_DAYS,
                SearchDatePreset.THIS_YEAR
            ).forEach { preset ->
                SearchFilterChip(
                    selected = filters.datePreset == preset,
                    label = preset.label,
                    onClick = { onToggleDatePreset(preset) }
                )
            }
            if (filters.isActive) {
                TextButton(onClick = onClearFilters) {
                    Text("清除 ${filters.activeCount} 项")
                }
            }
        }

        if (moodOptions.isNotEmpty() || peopleOptions.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                moodOptions.forEach { mood ->
                    SearchFilterChip(
                        selected = filters.moodTag == mood,
                        label = mood,
                        onClick = { onToggleMood(mood) }
                    )
                }
                peopleOptions.forEach { person ->
                    val id = person.id.toString()
                    SearchFilterChip(
                        selected = filters.personId == id,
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
private fun SearchResultRow(
    memory: Memory,
    keyword: String,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        Text(
            text = highlightKeyword(
                text = memory.text.ifEmpty { "无文字内容" },
                keyword = keyword,
                highlightColor = MaterialTheme.colorScheme.primary,
                highlightBackground = MaterialTheme.colorScheme.primaryContainer
            ),
            style = MaterialTheme.typography.bodyLarge,
            maxLines = 3,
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

            memory.locationName?.let { location ->
                Text(
                    text = "·",
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Icon(
                    imageVector = Icons.Default.LocationOn,
                    contentDescription = null,
                    modifier = Modifier.height(12.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = location,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            memory.moodTag?.let {
                Text(text = it, style = MaterialTheme.typography.labelMedium)
            }
        }
    }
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
    if (keyword.isBlank()) return AnnotatedString(text)
    return buildAnnotatedString {
        val lowerText = text.lowercase()
        val lowerKeyword = keyword.lowercase()
        var start = 0
        while (start < text.length) {
            val idx = lowerText.indexOf(lowerKeyword, start)
            if (idx < 0) {
                append(text.substring(start))
                break
            }
            append(text.substring(start, idx))
            withStyle(
                SpanStyle(
                    color = highlightColor,
                    fontWeight = FontWeight.Bold,
                    background = highlightBackground
                )
            ) {
                append(text.substring(idx, idx + keyword.length))
            }
            start = idx + keyword.length
        }
    }
}

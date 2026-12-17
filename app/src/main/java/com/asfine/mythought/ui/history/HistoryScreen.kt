package com.asfine.mythought.ui.history

import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.*
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.asfine.mythought.core.jakartaNow
import com.asfine.mythought.core.toJakartaDateTimeOrNull
import com.asfine.mythought.data.model.Thought
import com.asfine.mythought.ui.components.*
import java.time.format.DateTimeFormatter
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HistoryScreen(
    thoughts: List<Thought>,
    searchQuery: String,
    selectedTag: String?,
    availableTags: List<String>,
    isLoadingTags: Boolean,
    tagsError: String?,
    onSearchChange: (String) -> Unit,
    onTagSelected: (String?) -> Unit,
    onResetFilters: () -> Unit,
    onRetryTags: () -> Unit,
    isRefreshing: Boolean,
    isLoadingMore: Boolean,
    hasMore: Boolean,
    errorMessage: String?,
    onLoadMore: () -> Unit,
    onRefresh: () -> Unit,
    onThoughtClick: (Thought) -> Unit
) {
    val keyboard = LocalSoftwareKeyboardController.current
    val hasFilters = searchQuery.isNotBlank() || selectedTag != null
    var expandedHeader by rememberSaveable(searchQuery, selectedTag) { mutableStateOf<String?>(null) }
    var collapsedHeaders by rememberSaveable(searchQuery, selectedTag) { mutableStateOf(emptyList<String>()) }
    val today = jakartaNow().toLocalDate()
    val grouped = thoughts.groupBy { thought ->
        val date = thought.createdAt.toJakartaDateTimeOrNull()?.toLocalDate()
        when (date) {
            null -> "Tanggal tidak valid"
            today -> "Hari Ini"
            today.minusDays(1) -> "Kemarin"
            else -> date.format(DateTimeFormatter.ofPattern("dd MMMM yyyy", Locale.forLanguageTag("id-ID")))
        }
    }
    val filterTags = (availableTags + listOfNotNull(selectedTag)).distinct().sorted()
    Scaffold(contentWindowInsets = WindowInsets.safeDrawing, topBar = {
        Column(Modifier.contentWidth()) {
            AppTopBar(title = "Riwayat", subtitle = if (hasFilters) "${thoughts.size} hasil dimuat" else "${thoughts.size} catatan dimuat")
            OutlinedTextField(
                value = searchQuery,
                onValueChange = onSearchChange,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                label = { Text("Cari isi catatan") },
                singleLine = true,
                leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { onSearchChange("") }) {
                            Icon(Icons.Outlined.Close, contentDescription = "Hapus pencarian")
                        }
                    }
                },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { keyboard?.hide() })
            )
            if (filterTags.isNotEmpty()) {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(top = 8.dp)
                ) {
                    item("all_tags") {
                        FilterChip(modifier = Modifier.heightIn(min = 48.dp), selected = selectedTag == null, onClick = { keyboard?.hide(); onTagSelected(null) },
                            label = { Text("Semua tag") })
                    }
                    items(filterTags, key = { it }) { tag ->
                        FilterChip(
                            modifier = Modifier.heightIn(min = 48.dp).semantics { contentDescription = "Filter tag $tag" },
                            selected = selectedTag == tag,
                            onClick = { keyboard?.hide(); onTagSelected(if (selectedTag == tag) null else tag) },
                            label = { Text("#$tag") }
                        )
                    }
                }
            }
            if (isLoadingTags && filterTags.isEmpty()) {
                Text("Memuat tag...", modifier = Modifier.padding(horizontal = 16.dp),
                    style = MaterialTheme.typography.bodySmall)
            }
            if (tagsError != null) {
                TextButton(modifier = Modifier.padding(horizontal = 16.dp).heightIn(min = 48.dp), onClick = onRetryTags) { Text("$tagsError Coba lagi") }
            }
            Spacer(Modifier.height(8.dp))
        }
    }) { padding ->
        PullToRefreshBox(
            modifier = Modifier.padding(padding).consumeWindowInsets(padding).fillMaxSize(),
            state = rememberPullToRefreshState(),
            isRefreshing = isRefreshing,
            onRefresh = onRefresh
        ) {
            if (thoughts.isEmpty() && (isRefreshing || errorMessage != null)) {
                RequestStatus(isRefreshing, errorMessage, onRefresh)
            } else {
                LazyColumn(
                    modifier = Modifier.contentWidth().fillMaxHeight(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (errorMessage != null) {
                        item("error") {
                            Text(errorMessage, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(16.dp))
                            TextButton(onClick = onRefresh) { Text("Coba lagi") }
                        }
                    }
                    if (thoughts.isEmpty()) {
                        item("empty") {
                            Box(
                                modifier = Modifier.fillParentMaxSize(),
                                contentAlignment = Alignment.Center
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    if (hasFilters) {
                                        EmptyState("Tidak ada hasil.", "Coba kata kunci atau tag lain.")
                                        Spacer(Modifier.height(16.dp))
                                        OutlinedButton(onClick = { keyboard?.hide(); onResetFilters() }) { Text("Reset filter") }
                                    } else EmptyState()
                                }
                            }
                        }
                    }
                    grouped.forEach { (header, entries) ->
                        val expanded = if (hasFilters) header !in collapsedHeaders else expandedHeader == header
                        item("header_$header") {
                            ExpandableDateHeader(
                                title = header, count = entries.size, expanded = expanded,
                                onClick = {
                                    if (hasFilters) {
                                        collapsedHeaders = if (expanded) collapsedHeaders + header else collapsedHeaders - header
                                    } else expandedHeader = if (expanded) null else header
                                }
                            )
                        }
                        if (expanded) {
                            items(entries, key = { "thought_${it.id}" }) { thought ->
                                TimelineItem(thought = thought, onClick = { onThoughtClick(thought) })
                            }
                        }
                    }
                    if (hasMore && thoughts.isNotEmpty()) {
                        item("load_more") {
                            OutlinedButton(
                                enabled = !isRefreshing && !isLoadingMore,
                                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                                onClick = onLoadMore
                            ) { Text(if (isLoadingMore) "Memuat..." else "Muat catatan berikutnya") }
                        }
                    }
                }
            }
        }
    }
}

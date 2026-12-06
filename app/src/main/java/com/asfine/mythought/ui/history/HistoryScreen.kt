package com.asfine.mythought.ui.history

import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
    isRefreshing: Boolean,
    isLoadingMore: Boolean,
    hasMore: Boolean,
    errorMessage: String?,
    onLoadMore: () -> Unit,
    onRefresh: () -> Unit,
    onThoughtClick: (Thought) -> Unit
) {
    var expandedHeader by rememberSaveable { mutableStateOf<String?>(null) }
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
    Scaffold(topBar = {
        AppTopBar(title = "Riwayat", subtitle = "${thoughts.size} catatan dimuat")
    }) { padding ->
        PullToRefreshBox(
            modifier = Modifier.padding(padding).fillMaxSize(),
            state = rememberPullToRefreshState(),
            isRefreshing = isRefreshing,
            onRefresh = onRefresh
        ) {
            if (thoughts.isEmpty() && (isRefreshing || errorMessage != null)) {
                RequestStatus(isRefreshing, errorMessage, onRefresh)
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = 24.dp)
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
                                modifier = Modifier.fillParentMaxSize().padding(24.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                EmptyState()
                            }
                        }
                    }
                    grouped.forEach { (header, entries) ->
                        item("header_$header") {
                            ExpandableDateHeader(
                                title = header, count = entries.size,
                                expanded = expandedHeader == header,
                                onClick = { expandedHeader = if (expandedHeader == header) null else header }
                            )
                        }
                        if (expandedHeader == header) {
                            items(entries, key = { "thought_${it.id}" }) { thought ->
                                TimelineItem(thought = thought, onClick = { onThoughtClick(thought) })
                            }
                        }
                    }
                    if (hasMore && thoughts.isNotEmpty()) {
                        item("load_more") {
                            OutlinedButton(
                                enabled = !isRefreshing && !isLoadingMore,
                                modifier = Modifier.fillMaxWidth().padding(16.dp),
                                onClick = onLoadMore
                            ) { Text(if (isLoadingMore) "Memuat..." else "Muat catatan berikutnya") }
                        }
                    }
                }
            }
        }
    }
}

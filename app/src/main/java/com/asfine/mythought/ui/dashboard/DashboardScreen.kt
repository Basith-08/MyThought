package com.asfine.mythought.ui.dashboard

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.TextSnippet
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.asfine.mythought.R
import com.asfine.mythought.data.model.DashboardSummary
import com.asfine.mythought.data.model.Thought
import com.asfine.mythought.ui.components.*
import com.asfine.mythought.ui.dashboard.components.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DashboardScreen(
    summary: DashboardSummary,
    errorMessage: String?,
    isRefreshing: Boolean,
    onRefresh: () -> Unit,
    onWrite: () -> Unit,
    onHistory: () -> Unit,
    onThoughtClick: (Thought) -> Unit,
    onReflection: () -> Unit = {}
) {
    val refreshState = rememberPullToRefreshState()
    Scaffold(topBar = {
        AppTopBar(title = "Dashboard", subtitle = "Selamat datang kembali 👋")
    }) { padding ->
        PullToRefreshBox(
            modifier = Modifier.fillMaxSize().padding(padding).consumeWindowInsets(padding),
            state = refreshState, isRefreshing = isRefreshing, onRefresh = onRefresh
        ) {
            LazyColumn(
                modifier = Modifier.contentWidth().fillMaxHeight(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                if (errorMessage != null) {
                    item { Text(errorMessage, color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodyMedium) }
                }
                item {
                    val titles = listOf("Catatan", "Hari Ini", "Hari Aktif", "Total Kata")
                    val values = listOf(summary.totalThoughts, summary.todayThoughts, summary.activeDays, summary.totalWords)
                    val icons = listOf(Icons.Outlined.Description, Icons.Outlined.Today,
                        Icons.Outlined.LocalFireDepartment, Icons.AutoMirrored.Outlined.TextSnippet)
                    ResponsiveCardGroup(count = 4, maxColumns = 4) { index, modifier ->
                        DashboardCard(modifier, titles[index], values[index].toString(), icons[index])
                    }
                }
                item { WeeklyChartCard(summary.weeklyActivity) }
                item {
                    OutlinedButton(onClick = onReflection,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                        Text(stringResource(R.string.reflection_title))
                    }
                }
                item { WeeklyMoodCard(summary.moodSummary) }
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text("Quick Action", style = MaterialTheme.typography.titleMedium)
                        ResponsiveCardGroup(count = 2) { index, modifier ->
                            if (index == 0) QuickActionCard(modifier, "Tulis", Icons.Outlined.EditNote, onWrite)
                            else QuickActionCard(modifier, "Riwayat", Icons.Outlined.History, onHistory)
                        }
                    }
                }
                if (summary.recentThoughts.isEmpty()) {
                    item { EmptyState() }
                } else {
                    items(summary.recentThoughts, key = { it.id }) { thought ->
                        RecentThoughtCard(thought) { onThoughtClick(thought) }
                    }
                }
            }
        }
    }
}

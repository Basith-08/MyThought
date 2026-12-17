package com.asfine.mythought.ui.dashboard.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.asfine.mythought.data.model.WeeklyActivity
import com.asfine.mythought.ui.components.JournalCard

@Composable
fun WeeklyChartCard(weeklyActivity: List<WeeklyActivity>) {
    val maxValue = (weeklyActivity.maxOfOrNull { it.total } ?: 1).coerceAtLeast(1)
    JournalCard(Modifier.fillMaxWidth()) {
        Column(Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Text("Aktivitas 7 Hari", style = MaterialTheme.typography.titleMedium)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.Bottom) {
                weeklyActivity.forEach { activity ->
                    Column(
                        Modifier.weight(1f).semantics(mergeDescendants = true) {
                            contentDescription = "${activity.day}: ${activity.total} catatan"
                        },
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(activity.total.toString(), style = MaterialTheme.typography.labelSmall,
                            maxLines = 1, overflow = TextOverflow.Ellipsis)
                        // This bounded plot area encodes data; text and cards remain content-sized.
                        Box(Modifier.fillMaxWidth().height(96.dp), contentAlignment = Alignment.BottomCenter) {
                            Box(Modifier.fillMaxWidth(0.55f).widthIn(max = 32.dp)
                                .fillMaxHeight((activity.total.toFloat() / maxValue).coerceAtLeast(0.04f))
                                .background(
                                    if (activity.total > 0) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.outlineVariant,
                                    RoundedCornerShape(4.dp)))
                        }
                        Text(activity.day, style = MaterialTheme.typography.labelSmall,
                            maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }
}

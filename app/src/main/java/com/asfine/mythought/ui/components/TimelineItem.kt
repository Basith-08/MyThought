package com.asfine.mythought.ui.components

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.asfine.mythought.data.model.Thought
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun TimelineItem(thought: Thought, onClick: () -> Unit) {
    val zone = ZoneId.of("Asia/Jakarta")
    val time = try {
        OffsetDateTime.parse(thought.createdAt).atZoneSameInstant(zone)
            .format(DateTimeFormatter.ofPattern("HH:mm 'WIB'", Locale.forLanguageTag("id-ID")))
    } catch (_: Exception) { "--:--" }
    JournalCard(modifier = Modifier.fillMaxWidth(), onClick = onClick) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Outlined.Schedule, contentDescription = null, modifier = Modifier.size(20.dp))
                Text(time, style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary)
            }
            Text(thought.content, style = MaterialTheme.typography.bodyLarge,
                maxLines = 4, overflow = TextOverflow.Ellipsis)
            thought.mood?.let { MoodLabel(it) }
            ThoughtTagList(thought.tags)
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) { SaveStatus(thought) }
        }
    }
}

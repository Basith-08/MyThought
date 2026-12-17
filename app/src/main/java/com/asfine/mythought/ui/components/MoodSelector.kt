package com.asfine.mythought.ui.components

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.asfine.mythought.data.model.Mood

@Composable
fun MoodSelector(selected: Mood?, onSelect: (Mood?) -> Unit, enabled: Boolean = true) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Mood (opsional)", style = MaterialTheme.typography.titleSmall)
        WrappingRow(Modifier.fillMaxWidth()) {
            (listOf<Mood?>(null) + Mood.entries).forEach { mood ->
                FilterChip(
                    selected = selected == mood,
                    onClick = { onSelect(mood) },
                    enabled = enabled,
                    modifier = Modifier.heightIn(min = 48.dp).semantics {
                        contentDescription = "Mood ${mood?.label ?: "Tanpa mood"}"
                    },
                    label = { Text(mood?.let { "${it.emoji} ${it.label}" } ?: "Tanpa mood",
                        maxLines = 2, overflow = TextOverflow.Ellipsis) }
                )
            }
        }
    }
}

@Composable
fun MoodLabel(mood: Mood) {
    Text("${mood.emoji} ${mood.label}", style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.primary, maxLines = 2, overflow = TextOverflow.Ellipsis,
        modifier = Modifier.semantics { contentDescription = "Mood ${mood.label}" })
}

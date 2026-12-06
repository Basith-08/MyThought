package com.asfine.mythought.ui.components

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.asfine.mythought.data.model.Mood

@Composable
fun MoodSelector(selected: Mood?, onSelect: (Mood?) -> Unit, enabled: Boolean = true) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Mood (opsional)", style = MaterialTheme.typography.titleSmall)
        (listOf<Mood?>(null) + Mood.entries).chunked(2).forEach { options ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                options.forEach { mood ->
                    FilterChip(
                        selected = selected == mood,
                        onClick = { onSelect(mood) },
                        enabled = enabled,
                        modifier = Modifier.weight(1f).semantics {
                            contentDescription = "Mood ${mood?.label ?: "Tanpa mood"}"
                        },
                        label = { Text(mood?.let { "${it.emoji} ${it.label}" } ?: "Tanpa mood") }
                    )
                }
            }
        }
    }
}

@Composable
fun MoodLabel(mood: Mood) {
    Text(
        "${mood.emoji} ${mood.label}",
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.semantics { contentDescription = "Mood ${mood.label}" }
    )
}

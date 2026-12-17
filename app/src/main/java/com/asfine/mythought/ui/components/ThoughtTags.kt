package com.asfine.mythought.ui.components

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.text.style.TextOverflow
import com.asfine.mythought.core.ThoughtTags

@Composable
fun TagEditor(value: String, onValueChange: (String) -> Unit, enabled: Boolean) {
    val error = ThoughtTags.error(ThoughtTags.parse(value))
    OutlinedTextField(
        value = value,
        onValueChange = { if (it.length <= 500) onValueChange(it) },
        enabled = enabled,
        modifier = Modifier.fillMaxWidth(),
        label = { Text("Tag (opsional)") },
        placeholder = { Text("pekerjaan, keluarga, ide baru") },
        supportingText = { Text(error ?: "Pisahkan dengan koma · maksimal 5 tag, 24 karakter per tag") },
        isError = error != null,
        maxLines = 3
    )
}

@Composable
fun ThoughtTagList(tags: List<String>) {
    if (tags.isEmpty()) return
    Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        tags.forEach { tag ->
            Surface(
                shape = MaterialTheme.shapes.small,
                color = MaterialTheme.colorScheme.secondaryContainer
            ) {
                Text("#$tag", modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    style = MaterialTheme.typography.labelMedium, maxLines = 1,
                    overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

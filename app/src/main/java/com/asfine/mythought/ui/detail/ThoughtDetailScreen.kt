package com.asfine.mythought.ui.detail

import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.asfine.mythought.core.toJakartaDateTimeOrNull
import com.asfine.mythought.data.model.Thought
import com.asfine.mythought.data.model.Mood
import com.asfine.mythought.ui.components.MoodSelector
import com.asfine.mythought.ui.components.MoodLabel
import com.asfine.mythought.ui.components.AppTopBar
import com.asfine.mythought.ui.components.contentWidth
import com.asfine.mythought.ui.components.TagEditor
import com.asfine.mythought.ui.components.ThoughtTagList
import com.asfine.mythought.core.ThoughtTags
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun ThoughtDetailScreen(
    thought: Thought,
    isSaving: Boolean,
    isDeleting: Boolean,
    errorMessage: String?,
    onUpdate: (String, List<String>, Mood?, () -> Unit) -> Unit,
    onDelete: () -> Unit,
    onEditRequest: (() -> Unit)? = null
) {
    val date = thought.createdAt.toJakartaDateTimeOrNull()
    var isEditing by rememberSaveable(thought.id) { mutableStateOf(false) }
    var content by rememberSaveable(thought.id) { mutableStateOf(thought.content) }
    var tagsText by rememberSaveable(thought.id) { mutableStateOf(thought.tags.joinToString(", ")) }
    var mood by rememberSaveable(thought.id) { mutableStateOf(thought.mood) }
    var confirmDelete by rememberSaveable(thought.id) { mutableStateOf(false) }
    val isBusy = isSaving || isDeleting

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { if (!isBusy) confirmDelete = false },
            title = { Text("Hapus catatan?") },
            text = { Text(errorMessage ?: "Catatan yang dihapus tidak dapat dikembalikan.") },
            confirmButton = {
                TextButton(modifier = Modifier.heightIn(min = 48.dp), enabled = !isBusy, onClick = onDelete) {
                    Text(if (isDeleting) "Menghapus..." else "Hapus")
                }
            },
            dismissButton = {
                TextButton(modifier = Modifier.heightIn(min = 48.dp), enabled = !isBusy, onClick = { confirmDelete = false }) { Text("Batal") }
            }
        )
    }

    Scaffold(topBar = {
        AppTopBar(
            title = "Catatan",
            subtitle = date?.format(DateTimeFormatter.ofPattern(
                "EEEE, dd MMM yyyy • HH:mm", Locale.forLanguageTag("id-ID")
            )) ?: "Tanggal tidak valid"
        )
    }) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).consumeWindowInsets(padding).imePadding().contentWidth()
            .verticalScroll(rememberScrollState()).padding(16.dp)) {
            com.asfine.mythought.ui.components.SaveStatus(thought, isSaving)
            Spacer(Modifier.height(12.dp))
            if (isEditing) {
                OutlinedTextField(
                    value = content,
                    onValueChange = { if (it.length <= 5000) content = it },
                    enabled = !isBusy,
                    modifier = Modifier.fillMaxWidth().semantics { contentDescription = "Isi catatan" },
                    minLines = 10,
                    supportingText = { Text("${content.length} / 5000 karakter") }
                )
                Spacer(Modifier.height(12.dp))
                TagEditor(tagsText, { tagsText = it }, enabled = !isBusy)
                Spacer(Modifier.height(12.dp))
                MoodSelector(mood, { mood = it }, enabled = !isBusy)
            } else {
                Text(thought.content, style = MaterialTheme.typography.bodyLarge)
                Spacer(Modifier.height(12.dp))
                ThoughtTagList(thought.tags)
                thought.mood?.let {
                    Spacer(Modifier.height(12.dp))
                    MoodLabel(it)
                }
            }
            if (errorMessage != null) {
                Spacer(Modifier.height(12.dp))
                Text(errorMessage, color = MaterialTheme.colorScheme.error)
            }
            Spacer(Modifier.height(24.dp))
            if (isEditing) {
                Button(
                    enabled = !isBusy && content.isNotBlank() && ThoughtTags.error(ThoughtTags.parse(tagsText)) == null,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                    onClick = { onUpdate(content, ThoughtTags.parse(tagsText), mood) { isEditing = false } }
                ) { Text(if (isSaving) "Menyimpan..." else "Simpan") }
                Spacer(Modifier.height(12.dp))
                OutlinedButton(
                    enabled = !isBusy, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                    onClick = { content = thought.content; tagsText = thought.tags.joinToString(", "); mood = thought.mood; isEditing = false }
                ) { Text("Batal") }
            } else {
                OutlinedButton(
                    enabled = !isBusy, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                    onClick = { if(onEditRequest != null) onEditRequest() else { content = thought.content; tagsText = thought.tags.joinToString(", "); mood = thought.mood; isEditing = true } }
                ) { Text("Edit") }
            }
            Spacer(Modifier.height(12.dp))
            Button(
                enabled = !isBusy,
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                onClick = { confirmDelete = true }
            ) { Text(if (isDeleting) "Menghapus..." else "Hapus") }
        }
    }
}

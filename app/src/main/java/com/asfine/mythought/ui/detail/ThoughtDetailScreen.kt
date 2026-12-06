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
import com.asfine.mythought.ui.components.AppTopBar
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun ThoughtDetailScreen(
    thought: Thought,
    isSaving: Boolean,
    isDeleting: Boolean,
    errorMessage: String?,
    onUpdate: (String, () -> Unit) -> Unit,
    onDelete: () -> Unit
) {
    val date = thought.createdAt.toJakartaDateTimeOrNull()
    var isEditing by rememberSaveable(thought.id) { mutableStateOf(false) }
    var content by rememberSaveable(thought.id) { mutableStateOf(thought.content) }
    var confirmDelete by rememberSaveable(thought.id) { mutableStateOf(false) }
    val isBusy = isSaving || isDeleting

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { if (!isBusy) confirmDelete = false },
            title = { Text("Hapus catatan?") },
            text = { Text(errorMessage ?: "Catatan yang dihapus tidak dapat dikembalikan.") },
            confirmButton = {
                TextButton(enabled = !isBusy, onClick = onDelete) {
                    Text(if (isDeleting) "Menghapus..." else "Hapus")
                }
            },
            dismissButton = {
                TextButton(enabled = !isBusy, onClick = { confirmDelete = false }) { Text("Batal") }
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
        Column(Modifier.padding(padding).padding(20.dp).verticalScroll(rememberScrollState())) {
            if (isEditing) {
                OutlinedTextField(
                    value = content,
                    onValueChange = { if (it.length <= 5000) content = it },
                    enabled = !isBusy,
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 10,
                    supportingText = { Text("${content.length} / 5000 karakter") }
                )
            } else {
                Text(thought.content, style = MaterialTheme.typography.bodyLarge)
            }
            if (errorMessage != null) {
                Spacer(Modifier.height(12.dp))
                Text(errorMessage, color = MaterialTheme.colorScheme.error)
            }
            Spacer(Modifier.height(24.dp))
            if (isEditing) {
                Button(
                    enabled = !isBusy && content.isNotBlank(),
                    modifier = Modifier.fillMaxWidth(),
                    onClick = { onUpdate(content) { isEditing = false } }
                ) { Text(if (isSaving) "Menyimpan..." else "Simpan") }
                OutlinedButton(
                    enabled = !isBusy, modifier = Modifier.fillMaxWidth(),
                    onClick = { content = thought.content; isEditing = false }
                ) { Text("Batal") }
            } else {
                OutlinedButton(
                    enabled = !isBusy, modifier = Modifier.fillMaxWidth(),
                    onClick = { content = thought.content; isEditing = true }
                ) { Text("Edit") }
            }
            Spacer(Modifier.height(12.dp))
            Button(
                enabled = !isBusy,
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                onClick = { confirmDelete = true }
            ) { Text(if (isDeleting) "Menghapus..." else "Hapus") }
        }
    }
}

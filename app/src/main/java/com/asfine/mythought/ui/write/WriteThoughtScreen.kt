package com.asfine.mythought.ui.write

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.asfine.mythought.core.ThoughtTags
import com.asfine.mythought.core.jakartaNow
import com.asfine.mythought.data.model.Mood
import com.asfine.mythought.ui.components.AppTopBar
import com.asfine.mythought.ui.components.MoodSelector
import com.asfine.mythought.ui.components.PrimaryButton
import com.asfine.mythought.ui.components.TagEditor
import com.asfine.mythought.ui.components.contentWidth
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun WriteThoughtScreen(
    content: String,
    onContentChange: (String) -> Unit,
    tagsText: String,
    onTagsChange: (String) -> Unit,
    mood: Mood?,
    onMoodChange: (Mood?) -> Unit,
    isDraftLoaded: Boolean,
    onRetryDraft: () -> Unit,
    isSaving: Boolean,
    errorMessage: String?,
    onClearError: () -> Unit,
    onSave: (String, List<String>, Mood?) -> Unit
) {

    val dateFormatter = remember {
        DateTimeFormatter.ofPattern(
            "EEEE, dd MMMM yyyy",
            Locale.forLanguageTag("id-ID")
        )
    }

    val timeFormatter = remember {
        DateTimeFormatter.ofPattern("HH:mm")
    }

    Scaffold(

        topBar = {

            AppTopBar(
                title = "MyThought",
                subtitle = "Apa yang sedang kamu pikirkan hari ini?"
            )

        }

    ) { padding ->

        Column(

            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .consumeWindowInsets(padding)
                .imePadding()
                .contentWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)

        ) {

            Spacer(Modifier.height(12.dp))

            Text(
                text = "Hari ini",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )

            Spacer(Modifier.height(4.dp))

            Text(
                text = jakartaNow().format(dateFormatter),
                style = MaterialTheme.typography.bodyMedium
            )

            Text(
                text = jakartaNow().format(timeFormatter) + " WIB",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(Modifier.height(16.dp))

            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.large,
                tonalElevation = 1.dp,
                shadowElevation = 1.dp
            ) {

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 240.dp)
                        .padding(16.dp)
                ) {

                    if (content.isBlank()) {

                        Text(
                            text = "Tulis apa pun...\n\nTidak ada yang akan menghakimi pikiranmu.",
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                    }

                    BasicTextField(

                        value = content,
                        enabled = isDraftLoaded && !isSaving,

                        onValueChange = {
                            onClearError()

                            if (it.length <= 5000)
                                onContentChange(it)

                        },

                        modifier = Modifier.fillMaxWidth().heightIn(min = 208.dp).semantics { contentDescription = "Isi catatan" },

                        textStyle = MaterialTheme.typography.bodyLarge.copy(
                            color = MaterialTheme.colorScheme.onSurface
                        ),

                        cursorBrush = SolidColor(
                            MaterialTheme.colorScheme.primary
                        )

                    )

                }

            }

            Spacer(Modifier.height(8.dp))

            Text(
                text = "${content.length} / 5000 karakter",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(Modifier.height(12.dp))
            TagEditor(tagsText, onTagsChange, enabled = isDraftLoaded && !isSaving)
            Spacer(Modifier.height(12.dp))
            MoodSelector(mood, onMoodChange, enabled = isDraftLoaded && !isSaving)

            if (!errorMessage.isNullOrBlank()) {
                Spacer(Modifier.height(12.dp))
                Text(
                    text = errorMessage,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error
                )
            }

            Spacer(Modifier.height(24.dp))

            if (!isDraftLoaded) {
                PrimaryButton(text = "Muat ulang draft", onClick = onRetryDraft)
                Spacer(Modifier.height(12.dp))
            }
            PrimaryButton(

                text = if (isSaving) "Menyimpan..." else "Simpan Pikiran",

                enabled = isDraftLoaded && content.isNotBlank() && !isSaving && ThoughtTags.error(ThoughtTags.parse(tagsText)) == null,

                onClick = {
                    onClearError()

                    onSave(content, ThoughtTags.parse(tagsText), mood)

                }

            )

            Spacer(Modifier.height(32.dp))

        }

    }

}
package com.asfine.mythought.ui.write

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.stringArrayResource
import com.asfine.mythought.data.local.EditorSession
import com.asfine.mythought.data.local.JournalStore
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.asfine.mythought.R
import com.asfine.mythought.core.*
import com.asfine.mythought.data.JournalGraph
import com.asfine.mythought.data.local.EditorSessions
import com.asfine.mythought.data.model.*
import com.asfine.mythought.ui.components.*
import kotlinx.coroutines.launch

class JournalEditorViewModel(private val owner: String, private val slot: String) : ViewModel() {
    // Navigation can restore this VM after a note was deleted or a writing session finished.
    val session get() = EditorSessions.get(owner,slot)
}

@Composable
fun JournalEditorRoute(owner: String, slot: String, sessionOverride: EditorSession? = null,
    storeOverride: JournalStore = JournalGraph.store, onExit: () -> Unit) {
    val session = sessionOverride ?: viewModel<JournalEditorViewModel>(key="editor:$slot",factory=viewModelFactory {
        initializer { JournalEditorViewModel(owner,slot) }
    }).session
    val state by session.state.collectAsState()
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val settings = remember { AppSettingsStore(context.applicationContext) }
    val prompts by settings.promptsEnabled.collectAsState(initial=false)
    var note by remember { mutableStateOf<Thought?>(null) }
    var finishing by remember { mutableStateOf(false) }
    var preferenceFailed by remember { mutableStateOf(false) }
    var validation by remember { mutableStateOf(false) }
    LaunchedEffect(owner,state.buffer.id) {
        storeOverride.changes.collect {
            note = storeOverride.all(owner).firstOrNull { it.note.id == state.buffer.id && !it.deleted }?.visible()
        }
    }
    val leave: () -> Unit = {
        if(!state.loaded) onExit()
        else if(!finishing) {
            finishing=true
            scope.launch {
                if(session.flush()) onExit()
                finishing=false
            }
        }
    }
    BackHandler(onBack=leave)
    Scaffold(
        contentWindowInsets=WindowInsets.safeDrawing,
        topBar={ AppTopBar(title=stringResource(R.string.editor_title),subtitle="") }
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).consumeWindowInsets(padding)
            .contentWidth().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement=Arrangement.spacedBy(12.dp)) {
            TextButton(modifier=Modifier.heightIn(min=48.dp),enabled=!finishing,onClick=leave) { Text(stringResource(R.string.editor_leave)) }
            SaveStatus(note,state.saving,state.failed,loading=!state.loaded)
            if(state.failed) {
                TextButton(modifier=Modifier.heightIn(min=48.dp),onClick={ if(!state.loaded) session.retryLoad() else scope.launch { session.flush() } }) { Text(stringResource(R.string.retry_local)) }
            }
            val buffer = state.buffer
            if(slot == "new" && prompts && buffer.content.isEmpty() && !buffer.promptDismissed && state.loaded) {
                JournalCard(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp),verticalArrangement=Arrangement.spacedBy(8.dp)) {
                        Text(stringArrayResource(R.array.opening_questions)[buffer.promptIndex.coerceIn(0,2)])
                        TextButton(modifier=Modifier.heightIn(min=48.dp),onClick={ session.change { it.copy(promptDismissed=true) } }) {
                            Text(stringResource(R.string.dismiss_prompt))
                        }
                        TextButton(modifier=Modifier.heightIn(min=48.dp),onClick={ JournalGraph.scope.launch {
                            try { settings.setPromptsEnabled(false); preferenceFailed=false }
                            catch (_: Exception) { preferenceFailed=true }
                        } }) {
                            Text(stringResource(R.string.disable_prompts))
                        }
                    }
                }
            }
            if(preferenceFailed) Text(stringResource(R.string.preference_save_failed),color=MaterialTheme.colorScheme.error)
            val description = stringResource(R.string.editor_content)
            OutlinedTextField(
                value=buffer.content,
                onValueChange={ value ->
                    if(value.length <= 5000) session.change {
                        it.copy(content=value,promptDismissed=it.promptDismissed || value.isNotEmpty())
                    }
                },
                enabled=state.loaded && !finishing,
                placeholder={ Text(stringResource(R.string.editor_hint)) },
                minLines=10, modifier=Modifier.fillMaxWidth().semantics { contentDescription=description },
                supportingText={ Text(stringResource(R.string.editor_count,buffer.content.length)) }
            )
            TagEditor(buffer.tagsText,{ value -> if(value.length <= 500) session.change { it.copy(tagsText=value) } },
                enabled=state.loaded && !finishing)
            MoodSelector(Mood.fromCode(buffer.moodCode),{ mood -> session.change { it.copy(moodCode=mood?.code) } },
                enabled=state.loaded && !finishing)
            if(validation) Text(stringResource(R.string.editor_validation),color=MaterialTheme.colorScheme.error)
            Button(enabled=state.loaded && !finishing,modifier=Modifier.fillMaxWidth().heightIn(min=48.dp),onClick={
                validation = ThoughtContent.error(buffer.content) != null ||
                    ThoughtTags.error(ThoughtTags.parse(buffer.tagsText)) != null
                if(!validation) {
                    finishing=true
                    scope.launch {
                        if(session.flush(finish=true)) {
                            EditorSessions.finished(owner,slot)
                            onExit()
                        }
                        finishing=false
                    }
                }
            }) { Text(stringResource(R.string.editor_done)) }
            Spacer(Modifier.height(24.dp))
        }
    }
}

package com.asfine.mythought.ui.dashboard

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.asfine.mythought.R
import com.asfine.mythought.data.JournalGraph
import com.asfine.mythought.data.local.*
import com.asfine.mythought.ui.components.*
import java.time.*
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.delay

@Composable
fun ReflectionScreen(owner: String, source: com.asfine.mythought.data.repository.ThoughtRepository = JournalGraph.repository(owner), onThought: (String) -> Unit) {
    var offset by rememberSaveable { mutableIntStateOf(0) }
    var now by remember { mutableStateOf(Instant.now()) }
    var summary by remember { mutableStateOf<WeekReflection?>(null) }
    var failed by remember { mutableStateOf(false) }
    var retry by remember { mutableIntStateOf(0) }
    val zone = ZoneId.systemDefault()
    LaunchedEffect(Unit) { while(true) { now=Instant.now(); delay(60_000) } }
    val date = now.atZone(zone).toLocalDate().plusWeeks(offset.toLong())
    LaunchedEffect(owner,date,zone,retry) {
        source.changes.collect {
            try {
                summary=weekReflection(source.allNotes(),date,zone)
                failed=false
            } catch (_: Exception) { failed=true }
        }
    }
    val formatter = remember { DateTimeFormatter.ofPattern("d MMM yyyy",Locale.forLanguageTag("id")) }
    Scaffold(topBar={ AppTopBar(stringResource(R.string.reflection_title),"") }) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).consumeWindowInsets(padding)
            .contentWidth().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement=Arrangement.spacedBy(16.dp)) {
            TextButton(modifier=Modifier.heightIn(min=48.dp),onClick={ offset-- }) { Text(stringResource(R.string.reflection_previous)) }
            if(offset != 0) TextButton(modifier=Modifier.heightIn(min=48.dp),onClick={ offset=0 }) { Text(stringResource(R.string.reflection_current)) }
            if(failed) {
                Text(stringResource(R.string.reflection_error))
                TextButton(modifier=Modifier.heightIn(min=48.dp),onClick={ retry++ }) { Text(stringResource(R.string.retry_local)) }
            }
            summary?.let { week ->
                Text(stringResource(R.string.reflection_range,week.start.format(formatter),week.end.format(formatter)),
                    style=MaterialTheme.typography.titleMedium)
                Text(stringResource(R.string.reflection_zone,zone.id),style=MaterialTheme.typography.bodySmall)
                Text(stringResource(R.string.reflection_totals,week.total,week.writingDays))
                if(week.total == 0) Text(stringResource(R.string.reflection_empty))
                else {
                    week.moods.filter { it.total > 0 }.forEach {
                        Text(stringResource(R.string.reflection_mood_count,"${it.mood.emoji} ${it.mood.label}",it.total))
                    }
                    Text(stringResource(R.string.reflection_unrated,week.total-week.moods.sumOf { it.total }))
                    Text(stringResource(R.string.reflection_selected),style=MaterialTheme.typography.titleSmall)
                    week.selected.forEach { note ->
                        JournalCard(modifier=Modifier.fillMaxWidth(),onClick={ onThought(note.id) }) {
                            Column(Modifier.padding(16.dp),verticalArrangement=Arrangement.spacedBy(8.dp)) {
                                Text(thoughtDate(note,zone)?.format(formatter).orEmpty(),style=MaterialTheme.typography.labelLarge)
                                Text(note.content,style=MaterialTheme.typography.bodyLarge,maxLines=3,overflow=TextOverflow.Ellipsis)
                                note.mood?.let { MoodLabel(it) }
                                SaveStatus(note)
                            }
                        }
                    }
                }
                HorizontalDivider()
                Text(stringResource(R.string.reflection_question),style=MaterialTheme.typography.bodyLarge)
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

package com.asfine.mythought.ui.components

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.asfine.mythought.R
import com.asfine.mythought.core.AppSettingsStore
import com.asfine.mythought.data.JournalGraph
import kotlinx.coroutines.flow.catch

@Composable
fun InitialCacheStatus(owner: String) {
    val context=LocalContext.current
    val status=remember(owner) {
        AppSettingsStore(context.applicationContext).journalHydrated(owner).catch { emit(false) }
    }
    val hydrated by status.collectAsState(initial=false)
    if(!hydrated) Surface(color=MaterialTheme.colorScheme.surfaceContainer) {
        Column(Modifier.statusBarsPadding().contentWidth().padding(horizontal=16.dp,vertical=8.dp)) {
            Text(stringResource(R.string.initial_cache),style=MaterialTheme.typography.bodySmall)
            TextButton(modifier=Modifier.heightIn(min=48.dp),onClick={ JournalGraph.schedule(owner) }) { Text(stringResource(R.string.retry_sync)) }
        }
    }
}

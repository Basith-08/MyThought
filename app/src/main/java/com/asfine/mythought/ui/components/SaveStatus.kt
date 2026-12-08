package com.asfine.mythought.ui.components

import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.asfine.mythought.R
import com.asfine.mythought.data.model.Thought

@Composable
fun SaveStatus(note: Thought?, saving: Boolean = false, failed: Boolean = false, loading: Boolean = false) {
    Text(stringResource(when {
        failed -> R.string.save_failed
        loading -> R.string.loading_local
        saving -> R.string.save_pending
        else -> R.string.saved_device
    }), style=MaterialTheme.typography.bodySmall,
        color=if(failed) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant)
    if(!loading && !saving && !failed && note != null) {
        Text(stringResource(when(note.syncState) {
            "SYNCED" -> R.string.sync_done
            "SYNCING" -> R.string.sync_active
            "ERROR" -> R.string.sync_failed
            else -> R.string.sync_pending
        }), style=MaterialTheme.typography.bodySmall)
        if(note.conflictCopy) Text(stringResource(R.string.conflict_copy),style=MaterialTheme.typography.labelSmall)
    }
}

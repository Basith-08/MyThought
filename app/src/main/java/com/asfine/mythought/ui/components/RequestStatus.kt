package com.asfine.mythought.ui.components

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp

@Composable
fun RequestStatus(isLoading: Boolean, error: String?, onRetry: () -> Unit) {
    CenteredContent(maxWidth = 600.dp) {
        if (isLoading) CircularProgressIndicator(Modifier.size(32.dp))
        else {
            Text(error ?: "Data belum tersedia.", textAlign = TextAlign.Center,
                style = MaterialTheme.typography.bodyMedium)
            Spacer(Modifier.height(16.dp))
            Button(onClick = onRetry, modifier = Modifier.heightIn(min = 48.dp)) { Text("Coba lagi") }
        }
    }
}

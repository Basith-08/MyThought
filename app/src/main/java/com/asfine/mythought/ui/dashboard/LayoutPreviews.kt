package com.asfine.mythought.ui.dashboard

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import com.asfine.mythought.data.local.localDashboard
import com.asfine.mythought.data.model.Mood
import com.asfine.mythought.data.model.Thought
import com.asfine.mythought.navigation.Screen
import com.asfine.mythought.ui.components.AdaptiveNavigationScaffold
import com.asfine.mythought.ui.theme.MyThoughtTheme
import java.time.LocalDate
import java.time.ZoneId

@Preview(name = "Compact phone", widthDp = 320, heightDp = 720, showBackground = true)
@Preview(name = "Large text", widthDp = 360, heightDp = 800, fontScale = 2f, showBackground = true)
@Preview(name = "Tablet", widthDp = 1024, heightDp = 900, showBackground = true)
@Preview(name = "Landscape", widthDp = 720, heightDp = 360, showBackground = true)
@Preview(name = "Dark phone", widthDp = 360, heightDp = 800, uiMode = 0x20, showBackground = true)
@Composable
fun DashboardLayoutPreview() {
    val zone = ZoneId.of("Asia/Jakarta")
    val today = LocalDate.of(2026, 12, 18)
    val notes = (0..6).map { index ->
        Thought(index.toString(),
            "Hari ini aku meluangkan waktu untuk menulis dan melihat kembali perjalanan minggu ini.",
            today.minusDays(index.toLong()).atStartOfDay(zone).toInstant().toString(),
            listOf("refleksi"), Mood.entries[index % Mood.entries.size])
    }
    MyThoughtTheme(dynamicColor = false) {
        AdaptiveNavigationScaffold(Screen.Dashboard.route, {}, topBar = {}) { padding ->
            Box(Modifier.padding(padding).consumeWindowInsets(padding)) {
                DashboardScreen(localDashboard(notes, today, zone), null, false, {}, {}, {}, {})
            }
        }
    }
}

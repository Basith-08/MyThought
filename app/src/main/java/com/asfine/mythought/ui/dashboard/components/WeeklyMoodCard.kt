package com.asfine.mythought.ui.dashboard.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.Alignment
import com.asfine.mythought.ui.components.JournalCard
import com.asfine.mythought.data.model.Mood
import com.asfine.mythought.data.model.MoodSummary
import com.asfine.mythought.data.model.mostFrequentMoods
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun WeeklyMoodCard(summary: MoodSummary) {
    JournalCard(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Mood 7 Hari", style = MaterialTheme.typography.titleMedium)
            Text(
                androidx.compose.ui.res.stringResource(com.asfine.mythought.R.string.weekly_local_description),
                style = MaterialTheme.typography.bodySmall
            )
            if (summary.days.isNotEmpty()) {
                Text(
                    "${formatMoodDate(summary.days.first().date)} – ${formatMoodDate(summary.days.last().date)}",
                    style = MaterialTheme.typography.labelLarge
                )
            }
            Text("${summary.total} catatan dengan mood • ${summary.unrated} tanpa mood")
            if (summary.total == 0) {
                Text("Belum ada mood dalam 7 hari ini. Pilih mood saat menulis catatan.")
            } else {
                val frequent = mostFrequentMoods(summary.counts)
                if (frequent.isNotEmpty()) {
                    Text("Paling sering: ${frequent.joinToString { it.label }}")
                }
                Row(Modifier.fillMaxWidth().height(12.dp)) {
                    Mood.entries.forEach { mood ->
                        val total = summary.counts.firstOrNull { it.mood == mood }?.total ?: 0
                        if (total > 0) {
                            Box(Modifier.weight(total.toFloat()).fillMaxHeight().background(moodColor(mood)))
                        }
                    }
                }
                Mood.entries.forEach { mood ->
                    val total = summary.counts.firstOrNull { it.mood == mood }?.total ?: 0
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        Text("${mood.emoji} ${mood.label}", Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                        Text("${total} catatan", style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
            if (summary.days.isNotEmpty()) {
                HorizontalDivider()
                Text("Per hari", style = MaterialTheme.typography.titleSmall)
                summary.days.forEach { day ->
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(formatMoodDate(day.date), style = MaterialTheme.typography.labelLarge)
                        val frequent = mostFrequentMoods(day.counts)
                        Text(
                            if (day.total == 0) "Belum ada mood"
                            else "${day.total} catatan • ${frequent.joinToString { it.label }}",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }
            Text("Setiap catatan dihitung sekali. Catatan tanpa mood tidak masuk distribusi.",
                style = MaterialTheme.typography.bodySmall)
        }
    }
}

private fun formatMoodDate(date: String): String = runCatching {
    LocalDate.parse(date).format(
        DateTimeFormatter.ofPattern("EEE, d MMM", Locale.forLanguageTag("id-ID"))
    )
}.getOrDefault(date)

@Composable
private fun moodColor(mood: Mood) = when (mood) {
    Mood.VERY_LOW -> MaterialTheme.colorScheme.error
    Mood.LOW -> MaterialTheme.colorScheme.tertiary
    Mood.NEUTRAL -> MaterialTheme.colorScheme.onSurfaceVariant
    Mood.GOOD -> MaterialTheme.colorScheme.secondary
    Mood.GREAT -> MaterialTheme.colorScheme.primary
}

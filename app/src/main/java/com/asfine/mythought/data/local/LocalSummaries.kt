package com.asfine.mythought.data.local

import com.asfine.mythought.data.model.*
import java.time.*
import java.time.temporal.TemporalAdjusters

data class WeekReflection(
    val start: LocalDate, val end: LocalDate, val total: Int,
    val writingDays: Int, val moods: List<MoodCount>, val selected: List<Thought>
)

// Supabase returns numeric offsets (+00:00). Instant.parse on older Android
// rejects those, silently dropping synced notes from every date-based summary.
fun thoughtDate(note: Thought, zone: ZoneId): LocalDate? =
    runCatching { OffsetDateTime.parse(note.createdAt).atZoneSameInstant(zone).toLocalDate() }.getOrNull()

fun weekReflection(notes: List<Thought>, date: LocalDate, zone: ZoneId): WeekReflection {
    val start = date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
    val end = start.plusDays(6)
    val own = notes.filter { thoughtDate(it,zone)?.let { day -> day >= start && day <= end } == true }
    val sorted = own.sortedWith(compareByDescending<Thought> { it.createdAt }.thenBy { it.id })
    return WeekReflection(start,end,own.size,own.mapNotNull { thoughtDate(it,zone) }.distinct().size,
        Mood.entries.map { mood -> MoodCount(mood, own.count { it.mood == mood }) }, sorted.take(3))
}

fun localDashboard(notes: List<Thought>, today: LocalDate, zone: ZoneId): DashboardSummary {
    val dated = notes.mapNotNull { note -> thoughtDate(note,zone)?.let { note to it } }
    val days = (6 downTo 0).map { today.minusDays(it.toLong()) }
    val weekly = dated.filter { it.second in days }.map { it.first }
    return DashboardSummary(notes.size, dated.count { it.second == today },
        dated.map { it.second }.distinct().size,
        notes.sumOf { it.content.trim().split(Regex("\\s+")).count(String::isNotBlank) },
        days.map { day -> WeeklyActivity(day.dayOfWeek.getDisplayName(java.time.format.TextStyle.SHORT,java.util.Locale.forLanguageTag("id")),dated.count { it.second == day }) },
        notes.sortedWith(compareByDescending<Thought> { it.createdAt }.thenBy { it.id }).take(3),
        MoodSummary(weekly.count { it.mood != null },weekly.count { it.mood == null },
            Mood.entries.map { mood -> MoodCount(mood,weekly.count { it.mood == mood }) },
            days.map { day ->
                val entries = dated.filter { it.second == day }.map { it.first }
                MoodDay(day.toString(),entries.count { it.mood != null },
                    Mood.entries.map { mood -> MoodCount(mood,entries.count { it.mood == mood }) })
            }))
}

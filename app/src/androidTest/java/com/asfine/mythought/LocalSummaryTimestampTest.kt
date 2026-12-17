package com.asfine.mythought

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.asfine.mythought.data.local.localDashboard
import com.asfine.mythought.data.local.thoughtDate
import com.asfine.mythought.data.local.weekReflection
import com.asfine.mythought.data.model.Mood
import com.asfine.mythought.data.model.Thought
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate
import java.time.ZoneId

@RunWith(AndroidJUnit4::class)
class LocalSummaryTimestampTest {
    @Test fun offsetsRespectLocalDayAndSevenDayBoundaries() {
        val zone = ZoneId.of("Asia/Jakarta")
        val today = LocalDate.parse("2026-12-18")
        fun note(id: String, time: String) = Thought(id, "Test entry", time, mood = Mood.GREAT)
        val notes = listOf(
            note("before", "2026-12-11T16:59:59.999999+00:00"),
            note("first", "2026-12-11T17:00:00+00:00"),
            note("today", "2026-12-18T00:00:00+07:00"),
            note("tomorrow", "2026-12-19T00:00:00+07:00"),
            note("invalid", "invalid")
        )
        val summary = localDashboard(notes, today, zone)
        assertEquals(2, summary.weeklyActivity.sumOf { it.total })
        assertEquals(2, summary.moodSummary.total)
        assertEquals(1, summary.todayThoughts)
        assertEquals(4, summary.activeDays)
        assertNull(thoughtDate(notes.last(), zone))
        assertEquals(today.minusDays(1), thoughtDate(notes[2], ZoneId.of("UTC")))
    }

    @Test fun syncedPostgresTimestampCountsInDashboardAndReflection() {
        val zone = ZoneId.of("Asia/Jakarta")
        val today = LocalDate.parse("2026-12-18")
        val synced = Thought("synced", "Test entry", "2026-12-17T18:02:03.123456+00:00", mood = Mood.GOOD)
        val local = synced.copy(id = "local", createdAt = "2026-12-17T18:02:03.123456Z")

        assertEquals(today, thoughtDate(synced, zone))
        assertEquals(localDashboard(listOf(local), today, zone).copy(recentThoughts = listOf(synced)),
            localDashboard(listOf(synced), today, zone))
        val dashboard = localDashboard(listOf(synced), today, zone)
        assertEquals(1, dashboard.todayThoughts)
        assertEquals(1, dashboard.weeklyActivity.sumOf { it.total })
        assertEquals(1, dashboard.moodSummary.total)
        assertEquals(1, weekReflection(listOf(synced), today, zone).total)
    }
}

package com.asfine.mythought

import com.asfine.mythought.data.local.*
import com.asfine.mythought.data.model.*
import com.asfine.mythought.reminders.*
import java.time.*
import org.junit.Assert.*
import org.junit.Test

class ReflectionAndReminderTest {
    @Test fun weekUsesLocalMondayAcrossYearAndExcludesOutsideDates() {
        val zone=ZoneId.of("Asia/Jakarta")
        val notes=listOf(
            Thought("a","Sunday UTC, Monday local","2026-12-27T17:00:00Z",mood=Mood.GOOD),
            Thought("b","Last second Sunday","2027-01-03T16:59:59Z",mood=Mood.LOW),
            Thought("c","Next Monday","2027-01-03T17:00:00Z"),
            Thought("d","Previous Sunday","2026-12-27T16:59:59Z")
        )
        val summary=weekReflection(notes,LocalDate.parse("2027-01-01"),zone)
        assertEquals(LocalDate.parse("2026-12-28"),summary.start)
        assertEquals(LocalDate.parse("2027-01-03"),summary.end)
        assertEquals(2,summary.total)
        assertEquals(2,summary.writingDays)
        assertEquals(listOf("b","a"),summary.selected.map { it.id })
        assertEquals(1,summary.moods.single { it.mood == Mood.GOOD }.total)
        assertEquals(summary,weekReflection(notes.reversed(),LocalDate.parse("2027-01-01"),zone))
    }
    @Test fun reflectionSupportsEmptyUnratedAndDeterministicThreeNotes() {
        val date=LocalDate.parse("2026-12-09")
        val zone=ZoneId.of("UTC")
        assertEquals(0,weekReflection(emptyList(),date,zone).total)
        val notes=(1..5).map { Thought("$it","Entry","2026-12-09T00:00:00Z") }
        val summary=weekReflection(notes,date,zone)
        assertEquals(1,summary.writingDays)
        assertEquals(0,summary.moods.sumOf { it.total })
        assertEquals(listOf("1","2","3"),summary.selected.map { it.id })
    }
    @Test fun sameInstantCanBelongToDifferentLocalWeeks() {
        val notes=listOf(Thought("a","Entry","2026-12-06T23:30:00Z"))
        val date=LocalDate.parse("2026-12-07")
        assertEquals(1,weekReflection(notes,date,ZoneId.of("Asia/Tokyo")).total)
        assertEquals(0,weekReflection(notes,date,ZoneId.of("America/Los_Angeles")).total)
    }
    @Test fun remindersAreOptInAndAlwaysChooseAFutureSelectedDay() {
        val now=Instant.parse("2026-12-09T13:00:00Z") // Wednesday 20:00 Jakarta
        val zone=ZoneId.of("Asia/Jakarta")
        assertNull(nextReminder(ReminderConfig(),now,zone))
        assertEquals(Instant.parse("2026-12-10T13:00:00Z"),nextReminder(ReminderConfig(enabled=true),now,zone))
        val custom=ReminderConfig(enabled=true,hour=8,minute=15,days=setOf(1,5))
        assertEquals(Instant.parse("2026-12-11T01:15:00Z"),nextReminder(custom,now,zone))
        assertNull(nextReminder(custom.copy(days=emptySet()),now,zone))
    }
    @Test fun daylightSavingGapsAndTimezoneChangesUseWallClockTime() {
        val c=ReminderConfig(enabled=true,hour=2,minute=30)
        val now=Instant.parse("2027-03-14T05:00:00Z")
        assertEquals(Instant.parse("2027-03-14T07:30:00Z"),nextReminder(c,now,ZoneId.of("America/New_York")))
        val tokyo=nextReminder(c,now,ZoneId.of("Asia/Tokyo"))!!
        assertEquals(2,tokyo.atZone(ZoneId.of("Asia/Tokyo")).hour)
        assertTrue(tokyo > now)
    }
}

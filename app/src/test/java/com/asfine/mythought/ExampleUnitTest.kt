package com.asfine.mythought

import com.asfine.mythought.core.ThoughtContent
import com.asfine.mythought.core.jakartaNow
import com.asfine.mythought.core.toJakartaDateTimeOrNull
import org.junit.Assert.*
import org.junit.Test
import java.time.Clock
import java.time.Instant
import java.time.ZoneId

class ExampleUnitTest {
    @Test fun contentRejectsWhitespaceAndOverLimit() {
        listOf("", " ", "\t\n", "a".repeat(5001)).forEach {
            assertNotNull(ThoughtContent.error(it))
        }
        assertNull(ThoughtContent.error("a".repeat(5000)))
        assertNull(ThoughtContent.error("Catatan pertama"))
    }

    @Test fun dayBoundaryUsesJakartaEvenWhenDeviceIsElsewhere() {
        val clock = Clock.fixed(Instant.parse("2026-12-06T18:00:00Z"), ZoneId.of("America/New_York"))
        assertEquals("2026-12-07", jakartaNow(clock).toLocalDate().toString())
        assertEquals(1, jakartaNow(clock).hour)
    }

    @Test fun invalidTimestampsDoNotCrashAndOffsetsPreserveInstant() {
        assertNull("not-a-date".toJakartaDateTimeOrNull())
        assertEquals("2026-12-07", "2026-12-06T18:00:00Z".toJakartaDateTimeOrNull()!!.toLocalDate().toString())
    }
}

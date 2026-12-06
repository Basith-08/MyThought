package com.asfine.mythought

import com.asfine.mythought.core.ThoughtTags
import com.asfine.mythought.data.model.Thought
import kotlinx.serialization.json.Json
import kotlinx.serialization.decodeFromString
import org.junit.Assert.*
import org.junit.Test

class ThoughtTagsTest {
    @Test fun normalizesCaseWhitespaceAndDuplicates() {
        assertEquals(listOf("pekerjaan", "ide baru"), ThoughtTags.parse(" Pekerjaan, ide   baru,PEKERJAAN, "))
        assertNull(ThoughtTags.error(emptyList()))
        assertNull(ThoughtTags.error(listOf("kerja-2", "ide_baru", "refleksi diri")))
    }

    @Test fun rejectsTooManyLongOrInvalidTags() {
        assertNotNull(ThoughtTags.error(listOf("a","b","c","d","e","f")))
        assertNotNull(ThoughtTags.error(listOf("a".repeat(25))))
        assertNotNull(ThoughtTags.error(listOf("#pribadi")))
        assertNotNull(ThoughtTags.error(listOf("ide!")))
        assertNull(ThoughtTags.error(listOf("a".repeat(24))))
    }

    @Test fun oldNotesWithoutTagsRemainReadable() {
        val old = Json.decodeFromString<Thought>(
            """{"id":"one","content":"lama","created_at":"2026-12-07T00:00:00Z"}"""
        )
        assertTrue(old.tags.isEmpty())
        val current = Json.decodeFromString<Thought>(
            """{"id":"one","content":"baru","created_at":"2026-12-07T00:00:00Z","tags":["ide"]}"""
        )
        assertEquals(listOf("ide"), current.tags)
    }
}

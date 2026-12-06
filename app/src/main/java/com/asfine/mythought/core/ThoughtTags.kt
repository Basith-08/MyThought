package com.asfine.mythought.core

import java.util.Locale

object ThoughtTags {
    const val MAX_TAGS = 5
    const val MAX_TAG_LENGTH = 24
    const val MAX_QUERY_LENGTH = 200
    private val whitespace = Regex("\\s+")
    private val allowed = Regex("""[\p{L}\p{N}][\p{L}\p{N} _-]*""")

    fun normalize(tags: List<String>): List<String> =
        tags.map { it.trim().replace(whitespace, " ").lowercase(Locale.ROOT) }
            .filter(String::isNotEmpty).distinct()

    fun parse(text: String): List<String> = normalize(text.split(','))

    fun error(tags: List<String>): String? {
        val normalized = normalize(tags)
        return when {
            normalized.size > MAX_TAGS -> "Maksimal $MAX_TAGS tag per catatan."
            normalized.any { it.length > MAX_TAG_LENGTH } -> "Setiap tag maksimal $MAX_TAG_LENGTH karakter."
            normalized.any { !allowed.matches(it) } -> "Tag harus diawali huruf/angka; gunakan huruf, angka, spasi, - atau _."
            else -> null
        }
    }

    fun requireValid(tags: List<String>): List<String> {
        require(error(tags) == null) { error(tags).orEmpty() }
        return normalize(tags)
    }
}

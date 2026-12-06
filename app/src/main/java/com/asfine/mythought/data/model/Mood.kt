package com.asfine.mythought.data.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
enum class Mood(val code: String, val label: String, val emoji: String) {
    @SerialName("very_low") VERY_LOW("very_low", "Sangat sedih", "😞"),
    @SerialName("low") LOW("low", "Sedih", "😔"),
    @SerialName("neutral") NEUTRAL("neutral", "Biasa", "😐"),
    @SerialName("good") GOOD("good", "Senang", "🙂"),
    @SerialName("great") GREAT("great", "Sangat senang", "😄");

    companion object {
        fun fromCode(code: String?): Mood? = entries.firstOrNull { it.code == code }
    }
}

@Serializable
data class MoodCount(val mood: Mood, val total: Int)

@Serializable
data class MoodDay(val date: String, val total: Int = 0, val counts: List<MoodCount> = emptyList())

@Serializable
data class MoodSummary(
    val total: Int = 0,
    val unrated: Int = 0,
    val counts: List<MoodCount> = emptyList(),
    val days: List<MoodDay> = emptyList()
)

fun mostFrequentMoods(counts: List<MoodCount>): List<Mood> {
    val maximum = counts.maxOfOrNull { it.total } ?: return emptyList()
    if (maximum <= 0) return emptyList()
    return Mood.entries.filter { mood -> counts.any { it.mood == mood && it.total == maximum } }
}

package com.asfine.mythought.data.model

@kotlinx.serialization.Serializable
data class WeeklyActivity(
    val day: String,
    val total: Int
)
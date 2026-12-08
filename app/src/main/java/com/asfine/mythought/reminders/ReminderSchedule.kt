package com.asfine.mythought.reminders

import java.time.*
import kotlinx.serialization.Serializable

@Serializable
data class ReminderConfig(
    val enabled: Boolean = false, val hour: Int = 20, val minute: Int = 0,
    val days: Set<Int> = (1..7).toSet(),
    val generation: String = java.util.UUID.randomUUID().toString(),
    val next: Long = 0, val delivered: Long = 0,
    val permissionAsked: Boolean = false
) {
    fun valid() = hour in 0..23 && minute in 0..59 && days.isNotEmpty() && days.all { it in 1..7 }
}
fun nextReminder(config: ReminderConfig, now: Instant, zone: ZoneId): Instant? {
    if(!config.enabled || !config.valid()) return null
    val today = now.atZone(zone).toLocalDate()
    return (0..7).map { today.plusDays(it.toLong()) }
        .filter { it.dayOfWeek.value in config.days }
        .map { it.atTime(config.hour,config.minute).atZone(zone).toInstant() }
        .firstOrNull { it > now }
}

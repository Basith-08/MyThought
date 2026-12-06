package com.asfine.mythought.data.repository

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/** Invalidation signals only; this object never holds account data. */
object ThoughtChanges {
    private val revision = MutableStateFlow(0L)
    val changes = revision.asStateFlow()
    fun notifyChanged() { revision.update { it + 1 } }
}

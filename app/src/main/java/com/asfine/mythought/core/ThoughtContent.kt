package com.asfine.mythought.core

object ThoughtContent {
    const val MAX_LENGTH = 5000
    fun error(content: String): String? = when {
        content.isBlank() -> "Isi catatan tidak boleh kosong."
        content.length > MAX_LENGTH -> "Isi catatan maksimal $MAX_LENGTH karakter."
        else -> null
    }

    fun requireValid(content: String) {
        require(error(content) == null) { error(content).orEmpty() }
    }
}

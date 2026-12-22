package com.naac.downloader.domain.model

object SharedFileNameSanitizer {
    private val unsafeCharacters = Regex("[\\\\/\\u0000-\\u001F\\u007F]")

    fun sanitize(value: String): String {
        val sanitized = value
            .replace(unsafeCharacters, "_")
            .trim()
            .trim('.')
        return sanitized.ifBlank { "archivo-compartido" }
    }
}

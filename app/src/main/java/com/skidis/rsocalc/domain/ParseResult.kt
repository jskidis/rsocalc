package com.skidis.rsocalc.domain

/**
 * Placeholder sealed result type for pure-Kotlin domain modeling.
 * Zero `android.*` imports are permitted in this package.
 */
sealed interface ParseResult<out T> {
    data class Success<T>(val value: T) : ParseResult<T>
    data class Failure(val reason: String) : ParseResult<Nothing>
}

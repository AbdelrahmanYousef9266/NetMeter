package com.teckflame.netmeter.core.domain.result

/**
 * Result type for expected outcomes crossing layer boundaries.
 * Expected failures are values, not exceptions (System Architecture, error handling).
 */
sealed interface DomainResult<out T> {
    data class Success<out T>(val value: T) : DomainResult<T>

    data class Failure(val error: DomainError) : DomainResult<Nothing>
}

/** Expected failure reasons. Extended as data sources are added. */
sealed interface DomainError {
    /** The requested data could not be provided. */
    data object DataUnavailable : DomainError

    /** A special access the data needs is not granted, for example Usage Access (ADR-0013). */
    data object AccessNotGranted : DomainError
}

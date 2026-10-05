package com.teckflame.netmeter.core.domain.model.network

/**
 * A value that the platform may or may not provide (NFR-COMPAT-004). The UI shows [Unavailable] values with
 * a one-sentence reason instead of leaving them blank or guessing.
 */
sealed interface Fact<out T> {
    data class Known<out T>(val value: T) : Fact<T>

    data class Unavailable(val reason: UnavailableReason) : Fact<Nothing>
}

/** Why a [Fact] has no value. */
sealed interface UnavailableReason {
    /** Android only provides the value from [apiLevel] on. */
    data class RequiresAndroidApi(val apiLevel: Int) : UnavailableReason

    /** The device or Android did not provide the value, or reported it as unknown. */
    data object NotProvided : UnavailableReason
}

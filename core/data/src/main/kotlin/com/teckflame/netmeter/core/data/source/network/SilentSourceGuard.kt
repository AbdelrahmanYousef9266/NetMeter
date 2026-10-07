package com.teckflame.netmeter.core.data.source.network

import kotlinx.coroutines.delay

/**
 * Sends the values of one network callback source, and makes sure the source reports *something* after it registers
 * (RISK-032).
 *
 * **The race.** A source reads the current state (for example `activeNetwork`) to decide whether to report "none" up
 * front, and then registers its callback. Android processes the registration a little later. If the network it saw is
 * torn down in between (Wi-Fi or mobile data disconnecting), the source does not report "none", and the callback
 * gets nothing because the network is already gone. The source then stays silent, and `combine` in
 * ObserveNetworkStatusUseCase emits no status at all: the Network screen and the dashboard card stay on Loading.
 * Seen on the API 29 and 33 CI emulators (V0.3 Test Plan, 2026-10-07).
 *
 * **The check.** [settle] runs after registration: up to [MAX_SETTLE_CHECKS] times, [REGISTRATION_SETTLE_MILLIS]
 * apart, it sends [none] if nothing has been sent yet and [noMatchingNetwork] confirms there is no matching network.
 * It stops as soon as anything has been sent (the up-front "none" or a callback value). It runs inside the source's
 * `callbackFlow`, so it is cancelled with the callback when the last collector leaves (NFR-BATTERY-001).
 *
 * Sending and the check share one lock, so "none" can never overtake a callback value sent at the same moment.
 */
internal class SilentSourceGuard<T>(private val sendToCollector: (T) -> Unit) {
    private val lock = Any()
    private var sentAnything = false

    /** Sends [value]; used for the up-front value and for every callback value. */
    fun send(value: T) {
        synchronized(lock) {
            sentAnything = true
            sendToCollector(value)
        }
    }

    /** The post-registration check described in the class documentation. */
    suspend fun settle(none: T, noMatchingNetwork: () -> Boolean) {
        repeat(MAX_SETTLE_CHECKS) {
            if (hasSentAnything()) return
            delay(REGISTRATION_SETTLE_MILLIS)
            val sentNone = synchronized(lock) {
                val silent = !sentAnything && noMatchingNetwork()
                if (silent) send(none)
                silent
            }
            if (sentNone) return
        }
    }

    private fun hasSentAnything(): Boolean = synchronized(lock) { sentAnything }

    companion object {
        /** Time for Android to process a registration before the state is checked again. */
        const val REGISTRATION_SETTLE_MILLIS = 1_000L

        /** Checks after registration; a network still being torn down at one check is usually gone by the next. */
        const val MAX_SETTLE_CHECKS = 3
    }
}

package com.teckflame.netmeter.core.data.time

import android.os.SystemClock
import com.teckflame.netmeter.core.domain.time.Clock
import java.time.Instant
import java.time.ZoneId
import javax.inject.Inject

/**
 * [Clock] over the device clocks. `elapsedRealtime` counts deep sleep and is never adjusted, so measured intervals
 * are exact.
 */
internal class AndroidClock @Inject constructor() : Clock {
    override fun elapsedRealtimeMillis(): Long = SystemClock.elapsedRealtime()

    override fun now(): Instant = Instant.now()

    override fun zone(): ZoneId = ZoneId.systemDefault()
}

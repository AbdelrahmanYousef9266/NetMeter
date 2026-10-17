package com.teckflame.netmeter.core.data.time

import android.os.Trace
import com.teckflame.netmeter.core.domain.time.ScanTrace
import java.util.concurrent.atomic.AtomicInteger
import javax.inject.Inject

/**
 * [ScanTrace] over Android's async trace sections (V0.95 step 4, OD-105): async because a scan's coroutine can resume
 * on another thread between two laps, and a plain `Trace.beginSection` must end on the thread that began it. Framework
 * API only (API 29+), no library. With tracing off ([Trace.isEnabled] false, as always outside a `perfetto` capture)
 * nothing is recorded and no cookie is drawn. Section names are the fixed `ScanSections` strings.
 */
internal class AndroidScanTrace @Inject constructor() : ScanTrace {
    private val cookies = AtomicInteger()

    override fun begin(section: String): Int {
        if (!Trace.isEnabled()) return NOT_TRACED
        val cookie = cookies.incrementAndGet()
        Trace.beginAsyncSection(section, cookie)
        return cookie
    }

    override fun end(section: String, cookie: Int) {
        if (cookie == NOT_TRACED) return
        Trace.endAsyncSection(section, cookie)
    }

    private companion object {
        const val NOT_TRACED = 0
    }
}

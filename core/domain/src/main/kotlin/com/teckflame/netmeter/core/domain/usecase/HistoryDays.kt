package com.teckflame.netmeter.core.domain.usecase

import com.teckflame.netmeter.core.domain.model.traffic.TimeInterval
import com.teckflame.netmeter.core.domain.time.Clock
import java.time.LocalDate
import java.time.ZoneId

/** Today's local date in the [Clock]'s current zone. */
internal fun Clock.today(): LocalDate = now().atZone(zone()).toLocalDate()

/**
 * The time range of this local day in [zone]: from its real start of day to the next day's start, so 23 or 25
 * hours on daylight-saving change days. Never a fixed 24 hours.
 */
internal fun LocalDate.interval(zone: ZoneId): TimeInterval =
    TimeInterval(atStartOfDay(zone).toInstant(), plusDays(1).atStartOfDay(zone).toInstant())

/** The days from this one to [last], inclusive. */
internal fun LocalDate.through(last: LocalDate): Sequence<LocalDate> =
    generateSequence(this) { it.plusDays(1) }.takeWhile { !it.isAfter(last) }

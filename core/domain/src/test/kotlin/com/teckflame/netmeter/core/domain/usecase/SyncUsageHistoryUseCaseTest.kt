package com.teckflame.netmeter.core.domain.usecase

import com.teckflame.netmeter.core.domain.model.history.AppCategory
import com.teckflame.netmeter.core.domain.model.history.AppKey
import com.teckflame.netmeter.core.domain.model.history.CopiedRange
import com.teckflame.netmeter.core.domain.model.history.HistorySettings
import com.teckflame.netmeter.core.domain.model.history.RetentionPeriod
import com.teckflame.netmeter.core.domain.model.traffic.AppIdentity
import com.teckflame.netmeter.core.domain.model.traffic.ByteCounts
import com.teckflame.netmeter.core.domain.model.traffic.DeviceUsage
import com.teckflame.netmeter.core.domain.model.traffic.TimeInterval
import com.teckflame.netmeter.core.domain.model.traffic.UidUsage
import com.teckflame.netmeter.core.domain.model.traffic.UsageAccess
import com.teckflame.netmeter.core.domain.model.traffic.UsageNetwork
import com.teckflame.netmeter.core.domain.model.traffic.UsageState
import com.teckflame.netmeter.core.domain.result.DomainError
import com.teckflame.netmeter.core.domain.result.DomainResult
import com.teckflame.netmeter.core.testing.repository.FakeAppUsageRepository
import com.teckflame.netmeter.core.testing.repository.FakeFindingMarkRepository
import com.teckflame.netmeter.core.testing.repository.FakeHistorySettingsRepository
import com.teckflame.netmeter.core.testing.repository.FakeUsageHistoryRepository
import com.teckflame.netmeter.core.testing.time.FakeClock
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZoneOffset

/**
 * TC-V04-002, -003, -004, -009 at domain level (FR-TRAFFIC-006, -007, FR-APP-005, OD-033, OD-037, OD-039; V0.4 Plan
 * §1.4). Android's records are simulated per hour from a start instant, so day lengths (DST), Android's partial
 * earliest day, and time-zone changes follow from real time arithmetic.
 */
class SyncUsageHistoryUseCaseTest {
    private val clock = FakeClock(now = at("2026-10-07T12:00", NEW_YORK), zone = NEW_YORK)
    private val android = AndroidRecords(perAppFrom = at("2026-06-24T10:00", NEW_YORK))
    private val records = FakeAppUsageRepository().apply {
        identities = mapOf(
            BROWSER_UID to AppIdentity.App(BROWSER, "Browser"),
            SYSTEM_UID to AppIdentity.SystemComponent,
        )
        uidUsageFor = android::uidUsage
        deviceUsageFor = android::deviceUsage
    }
    private val history = FakeUsageHistoryRepository()
    private val settings = FakeHistorySettingsRepository()
    private val purge = PurgeExpiredHistoryUseCase(history, settings, clock)
    private val sync = SyncUsageHistoryUseCase(records, history, settings, purge, clock)

    @Test
    fun firstRunCopiesTheWindowUpToYesterdayAndNeverToday() = runTest {
        val result = sync() as HistorySyncResult.Done

        val today = LocalDate.of(2026, 10, 7)
        assertEquals(today.minusDays(90), history.storedDays.first())
        assertEquals(today.minusDays(1), history.storedDays.last())
        assertEquals(90, history.storedDays.size)
        assertEquals(CopiedRange(today.minusDays(90), today.minusDays(1)), settings.value.copied)
        assertEquals(emptyList<LocalDate>(), result.skippedEarliest)
    }

    @Test
    fun storedDayHoldsPerAppAndDeviceRowsWithoutUid() = runTest {
        sync()

        val day = history.record(LocalDate.of(2026, 10, 6))!!
        val browserWifi = day.apps.single { it.app == AppKey.Package(BROWSER) && it.network == UsageNetwork.WIFI }
        assertEquals(ByteCounts(1_000L * 24, 10L * 24), browserWifi.foreground)
        assertEquals(ByteCounts.ZERO, browserWifi.background)
        val system = day.apps.single {
            it.app == AppKey.Category(AppCategory.SYSTEM_COMPONENT) && it.network == UsageNetwork.WIFI
        }
        assertEquals(ByteCounts(100L * 24, 1L * 24), system.background)
        assertEquals(setOf(UsageNetwork.WIFI, UsageNetwork.MOBILE), day.device.map { it.network }.toSet())
    }

    @Test
    fun unknownUidIsStoredAsOtherApp() = runTest {
        records.identities = emptyMap()

        sync()

        val keys = history.record(LocalDate.of(2026, 10, 6))!!.apps.map { it.app }.toSet()
        assertEquals(setOf(AppKey.Category(AppCategory.NOT_VISIBLE)), keys)
    }

    /** Probe P8: Android's earliest per-app day is partial, so it is skipped; earlier device-only days too. */
    @Test
    fun androidsEarliestPartialDayIsNeverStored() = runTest {
        settings.update { it.copy(retention = RetentionPeriod.DAYS_365) }

        val result = sync() as HistorySyncResult.Done

        assertEquals(listOf(LocalDate.of(2026, 6, 24)), result.skippedEarliest)
        assertEquals(LocalDate.of(2026, 6, 25), history.storedDays.first())
        assertEquals(LocalDate.of(2026, 10, 6), history.storedDays.last())
        assertEquals(CopiedRange(LocalDate.of(2025, 10, 7), LocalDate.of(2026, 10, 6)), settings.value.copied)
    }

    /** Conservative: a block whose first day is Android's first day is skipped even if that day was complete. */
    @Test
    fun blockStartingExactlyWhereAndroidBeginsSkipsThatDay() = runTest {
        android.perAppFrom = at("2026-07-09T00:00", NEW_YORK) // = today − 90, the window start

        val result = sync() as HistorySyncResult.Done

        assertEquals(listOf(LocalDate.of(2026, 7, 9)), result.skippedEarliest)
        assertEquals(LocalDate.of(2026, 7, 10), history.storedDays.first())
    }

    @Test
    fun secondRunTheSameDayChangesNothing() = runTest {
        sync()
        val writes = history.writes
        val queries = records.queries

        val result = sync()

        assertEquals(HistorySyncResult.Done(emptyList(), emptyList()), result)
        assertEquals(writes, history.writes)
        assertEquals(queries, records.queries)
    }

    @Test
    fun nextDayCopiesOnlyYesterdayWithoutCheckingTheDayBefore() = runTest {
        sync()
        val queries = records.queries
        clock.now = clock.now.plus(Duration.ofDays(1))

        val result = sync() as HistorySyncResult.Done

        assertEquals(listOf(LocalDate.of(2026, 10, 7)), result.stored)
        assertEquals("one per-app and one device query", queries + 2, records.queries)
        assertEquals(LocalDate.of(2026, 7, 10), history.storedDays.first()) // the 90-day window moved on
    }

    @Test
    fun interruptedRunIsCompletedNotDuplicated() = runTest {
        android.failOn = LocalDate.of(2026, 9, 1).atStartOfDay(NEW_YORK).toInstant()

        val first = sync()

        assertTrue(first is HistorySyncResult.Interrupted)
        assertEquals(LocalDate.of(2026, 8, 31), history.storedDays.last())
        assertNull("progress is saved per completed block only", settings.value.copied)

        android.failOn = null
        sync()

        assertEquals(90, history.storedDays.size)
        val rewritten = history.record(LocalDate.of(2026, 8, 31))!!
        assertEquals(4, rewritten.apps.size) // replaced, not added to: browser Wi-Fi + mobile, system Wi-Fi + mobile
        val browserWifi = rewritten.apps.single { it.app == AppKey.Package(BROWSER) && it.network == UsageNetwork.WIFI }
        assertEquals(ByteCounts(24_000, 240), browserWifi.foreground)
    }

    @Test
    fun usageAccessOffCopiesNothingButKeepsStoredDays() = runTest {
        sync()
        val stored = history.storedDays
        records.access = UsageAccess.NOT_GRANTED
        clock.now = clock.now.plus(Duration.ofDays(1))

        assertEquals(HistorySyncResult.NotGranted, sync())
        assertEquals(stored.drop(1), history.storedDays) // only the purge ran
    }

    @Test
    fun accessLostDuringTheCopyStopsIt() = runTest {
        android.failOn = LocalDate.of(2026, 9, 1).atStartOfDay(NEW_YORK).toInstant()
        android.failure = DomainError.AccessNotGranted

        assertEquals(HistorySyncResult.NotGranted, sync())
    }

    @Test
    fun missingDeviceTotalsStillStoreTheApps() = runTest {
        records.deviceUsageFor = { DomainResult.Failure(DomainError.DataUnavailable) }

        sync()

        val day = history.record(LocalDate.of(2026, 10, 6))!!
        assertTrue(day.apps.isNotEmpty())
        assertEquals(emptyList<Any>(), day.device)
    }

    /** TC-V04-003: the real day in New York, 25 hours on 2026-11-01 and 23 hours on 2027-03-14. */
    @Test
    fun daylightSavingDaysUseTheZonesRealStartOfDay() = runTest {
        clock.now = at("2027-03-20T12:00", NEW_YORK)
        android.perAppFrom = at("2026-01-01T00:00", NEW_YORK)
        settings.update { it.copy(retention = RetentionPeriod.DAYS_365) }

        sync()

        assertEquals(1_000L * 25, wifiForegroundOf(LocalDate.of(2026, 11, 1)))
        assertEquals(1_000L * 23, wifiForegroundOf(LocalDate.of(2027, 3, 14)))
        assertEquals(1_000L * 24, wifiForegroundOf(LocalDate.of(2026, 11, 2)))
        assertTrue(
            TimeInterval(Instant.parse("2026-11-01T04:00:00Z"), Instant.parse("2026-11-02T05:00:00Z")) in
                records.queriedIntervals,
        )
        assertTrue(
            TimeInterval(Instant.parse("2027-03-14T05:00:00Z"), Instant.parse("2027-03-15T04:00:00Z")) in
                records.queriedIntervals,
        )
    }

    /** TC-V04-003: zones whose midnight is not on a 2-hour boundary (RISK-039). */
    @Test
    fun dayRangesInUtcMinus5AndKolkataStartAtLocalMidnight() {
        val day = LocalDate.of(2026, 10, 6)
        assertEquals(
            TimeInterval(Instant.parse("2026-10-06T05:00:00Z"), Instant.parse("2026-10-07T05:00:00Z")),
            day.interval(ZoneOffset.ofHours(-5)),
        )
        assertEquals(
            TimeInterval(Instant.parse("2026-10-05T18:30:00Z"), Instant.parse("2026-10-06T18:30:00Z")),
            day.interval(KOLKATA),
        )
    }

    @Test
    fun copyInKolkataQueriesKolkataDays() = runTest {
        clock.zone = KOLKATA
        clock.now = at("2026-10-07T12:00", KOLKATA)

        sync()

        assertEquals(
            TimeInterval(Instant.parse("2026-10-05T18:30:00Z"), Instant.parse("2026-10-06T18:30:00Z")),
            records.queriedIntervals.last { it.start.isBefore(Instant.parse("2026-10-06T00:00:00Z")) },
        )
        assertEquals(LocalDate.of(2026, 10, 6), history.storedDays.last())
    }

    /**
     * Time-zone change between opens: days are keyed by the local date at copy time, so moving east (New York →
     * Kolkata) continues with the next dates, and moving back west copies no recent date again. Moving west also
     * moves "today", and with it the start of the retention window, back one day: the day purged at the Kolkata
     * open is inside retention again and is copied once (Android still has it). No date is stored twice or
     * skipped; the hours around the change may overlap or be missing (RISK-039).
     */
    @Test
    fun timeZoneChangeNeitherDuplicatesNorSkipsDates() = runTest {
        sync() // New York, today 10-07: through 10-06

        clock.zone = KOLKATA
        clock.now = Instant.parse("2026-10-08T20:00:00Z") // Kolkata 10-09 01:30
        val east = sync() as HistorySyncResult.Done
        assertEquals(listOf(LocalDate.of(2026, 10, 7), LocalDate.of(2026, 10, 8)), east.stored)

        clock.zone = NEW_YORK
        clock.now = Instant.parse("2026-10-09T03:00:00Z") // New York 10-08 23:00
        val west = sync() as HistorySyncResult.Done
        assertEquals(listOf(LocalDate.of(2026, 7, 10)), west.stored) // the window's old end, not a recent date
        assertEquals(LocalDate.of(2026, 10, 8), history.storedDays.last())

        val days = history.storedDays
        assertEquals(days.distinct(), days)
        assertEquals("contiguous", days.first().through(days.last()).toList(), days)
    }

    /** TC-V04-009 (domain): after delete all, nothing on or before the deletion date is copied back. */
    @Test
    fun deleteAllThenCopyNeverBringsBackDeletedDays() = runTest {
        sync()
        DeleteAllDataUseCase(history, settings, FakeFindingMarkRepository(), clock)()

        assertEquals(emptyList<LocalDate>(), history.storedDays)
        assertEquals(HistorySettings(historyStart = clock.now), settings.value)
        assertEquals(HistorySyncResult.Done(emptyList(), emptyList()), sync()) // same day

        clock.now = clock.now.plus(Duration.ofDays(1)) // 10-08: yesterday is the deletion day itself
        assertEquals(HistorySyncResult.Done(emptyList(), emptyList()), sync())

        clock.now = clock.now.plus(Duration.ofDays(1)) // 10-09
        sync()
        assertEquals(listOf(LocalDate.of(2026, 10, 8)), history.storedDays)
    }

    /**
     * Crash after the cutoff write: the settings already hold the cutoff (and defaults), but the history was not yet
     * deleted. The next open removes every day on or before the cutoff and copies none of them back, even before
     * Usage Access is checked.
     */
    @Test
    fun deleteAllInterruptedAfterTheCutoffWriteIsFinishedByTheNextOpen() = runTest {
        sync()
        history.failNextDeleteAll = IllegalStateException("process killed")
        val deleteAll = DeleteAllDataUseCase(history, settings, FakeFindingMarkRepository(), clock)

        val crash = runCatching { deleteAll() }

        assertTrue(crash.isFailure)
        assertEquals(HistorySettings(historyStart = clock.now), settings.value)
        assertEquals(90, history.storedDays.size) // history rows still present

        records.access = UsageAccess.NOT_GRANTED
        assertEquals(HistorySyncResult.NotGranted, sync())
        assertEquals(emptyList<LocalDate>(), history.storedDays)

        records.access = UsageAccess.GRANTED
        clock.now = clock.now.plus(Duration.ofDays(1))
        assertEquals(HistorySyncResult.Done(emptyList(), emptyList()), sync())
        assertEquals(emptyList<LocalDate>(), history.storedDays)
    }

    /** Crash before the cutoff write: nothing has changed, and delete all can be retried. */
    @Test
    fun deleteAllInterruptedBeforeTheCutoffWriteChangesNothingAndCanBeRetried() = runTest {
        sync()
        val before = settings.value
        val stored = history.storedDays
        settings.failNextUpdate = IllegalStateException("process killed")
        val deleteAll = DeleteAllDataUseCase(history, settings, FakeFindingMarkRepository(), clock)

        val crash = runCatching { deleteAll() }

        assertTrue(crash.isFailure)
        assertEquals(before, settings.value)
        assertEquals(stored, history.storedDays)

        deleteAll()

        assertEquals(HistorySettings(historyStart = clock.now), settings.value)
        assertEquals(emptyList<LocalDate>(), history.storedDays)
    }

    @Test
    fun cutoffSurvivesALongerRetention() = runTest {
        sync()
        DeleteAllDataUseCase(history, settings, FakeFindingMarkRepository(), clock)()
        SetRetentionUseCase(settings, purge)(RetentionPeriod.DAYS_365)
        clock.now = clock.now.plus(Duration.ofDays(3))

        sync()

        assertEquals(LocalDate.of(2026, 10, 8), history.storedDays.first())
        assertEquals(RetentionPeriod.DAYS_365, settings.value.retention)
    }

    /** TC-V04-004: 90 → 30 deletes older days at once; the copied range starts at the new first kept day. */
    @Test
    fun shorterRetentionDeletesOlderDaysAtOnce() = runTest {
        sync()

        SetRetentionUseCase(settings, purge)(RetentionPeriod.DAYS_30)

        assertEquals(LocalDate.of(2026, 9, 7), history.storedDays.first())
        assertEquals(30, history.storedDays.size)
        assertEquals(CopiedRange(LocalDate.of(2026, 9, 7), LocalDate.of(2026, 10, 6)), settings.value.copied)
    }

    /**
     * Rule: lengthening retention (30 → 365) brings back purged days only if Android still has them, they are after
     * the history-start cutoff, and the earliest-day rule accepts them. Here Android has per-app data from
     * 2026-06-24 (partial), so 2026-06-25 to 2026-09-06 come back and nothing older.
     */
    @Test
    fun longerRetentionRecopiesOnlyWhatAndroidStillHas() = runTest {
        sync()
        SetRetentionUseCase(settings, purge)(RetentionPeriod.DAYS_30)

        SetRetentionUseCase(settings, purge)(RetentionPeriod.DAYS_365)
        val result = sync() as HistorySyncResult.Done

        assertEquals(listOf(LocalDate.of(2026, 6, 24)), result.skippedEarliest)
        assertEquals(LocalDate.of(2026, 6, 25), history.storedDays.first())
        assertEquals(LocalDate.of(2026, 10, 6), history.storedDays.last())
        assertEquals(CopiedRange(LocalDate.of(2025, 10, 7), LocalDate.of(2026, 10, 6)), settings.value.copied)
    }

    @Test
    fun purgeDropsACopiedRangeThatIsEntirelyTooOld() = runTest {
        settings.update { it.copy(copied = CopiedRange(LocalDate.of(2026, 1, 1), LocalDate.of(2026, 1, 31))) }

        purge()

        assertNull(settings.value.copied)
    }

    private fun wifiForegroundOf(day: LocalDate): Long = history.record(day)!!.apps
        .single { it.app == AppKey.Package(BROWSER) && it.network == UsageNetwork.WIFI }
        .foreground.downloadBytes

    /**
     * Android's records: per hour, the browser uses 1 000/10 bytes on Wi-Fi in the foreground and 50/5 on mobile
     * data in the background, and the system 100/1 on Wi-Fi and 20/2 on mobile in the background, from [perAppFrom].
     * Whole-device totals exist from [deviceFrom]. A query whose interval contains [failOn] fails with [failure].
     */
    private class AndroidRecords(
        var perAppFrom: Instant,
        var deviceFrom: Instant = Instant.parse("2025-01-01T00:00:00Z"),
    ) {
        var failOn: Instant? = null
        var failure: DomainError = DomainError.DataUnavailable

        fun uidUsage(interval: TimeInterval): DomainResult<List<UidUsage>> {
            val h = hours(interval, perAppFrom)
            val rows = if (h == 0L) {
                emptyList()
            } else {
                listOf(
                    UidUsage(BROWSER_UID, UsageNetwork.WIFI, UsageState.FOREGROUND, ByteCounts(1_000 * h, 10 * h)),
                    UidUsage(BROWSER_UID, UsageNetwork.MOBILE, UsageState.BACKGROUND, ByteCounts(50 * h, 5 * h)),
                    UidUsage(SYSTEM_UID, UsageNetwork.WIFI, UsageState.BACKGROUND, ByteCounts(100 * h, 1 * h)),
                    UidUsage(SYSTEM_UID, UsageNetwork.MOBILE, UsageState.BACKGROUND, ByteCounts(20 * h, 2 * h)),
                )
            }
            return failure(interval) ?: DomainResult.Success(rows)
        }

        fun deviceUsage(interval: TimeInterval): DomainResult<DeviceUsage> {
            val h = hours(interval, deviceFrom)
            val usage = DeviceUsage(wifi = ByteCounts(1_200 * h, 12 * h), mobile = ByteCounts(80 * h, 8 * h))
            return failure(interval) ?: DomainResult.Success(usage)
        }

        private fun failure(interval: TimeInterval): DomainResult.Failure? {
            val at = failOn
            val inside = at != null && !at.isBefore(interval.start) && at.isBefore(interval.end)
            return if (inside) DomainResult.Failure(failure) else null
        }

        private fun hours(interval: TimeInterval, from: Instant): Long {
            val start = maxOf(interval.start, from)
            return if (start.isBefore(interval.end)) Duration.between(start, interval.end).toHours() else 0
        }
    }

    private companion object {
        val NEW_YORK: ZoneId = ZoneId.of("America/New_York")
        val KOLKATA: ZoneId = ZoneId.of("Asia/Kolkata")
        const val BROWSER = "com.example.browser"
        const val BROWSER_UID = 10_123
        const val SYSTEM_UID = 1_000

        fun at(local: String, zone: ZoneId): Instant = LocalDateTime.parse(local).atZone(zone).toInstant()
    }
}

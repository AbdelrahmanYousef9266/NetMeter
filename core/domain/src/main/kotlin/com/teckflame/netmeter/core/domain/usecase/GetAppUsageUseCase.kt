package com.teckflame.netmeter.core.domain.usecase

import com.teckflame.netmeter.core.domain.model.network.Fact
import com.teckflame.netmeter.core.domain.model.network.UnavailableReason
import com.teckflame.netmeter.core.domain.model.traffic.AppIdentity
import com.teckflame.netmeter.core.domain.model.traffic.AppUsageResult
import com.teckflame.netmeter.core.domain.model.traffic.AppUsageRow
import com.teckflame.netmeter.core.domain.model.traffic.DeviceUsage
import com.teckflame.netmeter.core.domain.model.traffic.UidUsage
import com.teckflame.netmeter.core.domain.model.traffic.UsageAccess
import com.teckflame.netmeter.core.domain.model.traffic.UsageNetwork
import com.teckflame.netmeter.core.domain.model.traffic.UsageRange
import com.teckflame.netmeter.core.domain.model.traffic.UsageSplit
import com.teckflame.netmeter.core.domain.model.traffic.UsageState
import com.teckflame.netmeter.core.domain.repository.AppUsageRepository
import com.teckflame.netmeter.core.domain.result.DomainError
import com.teckflame.netmeter.core.domain.result.DomainResult
import com.teckflame.netmeter.core.domain.time.Clock
import javax.inject.Inject

/**
 * Per-app data usage for the App usage screen (FR-TRAFFIC-003, -004, -005, -009).
 *
 * Logic (ADR-0002 amendment):
 * - Usage Access is checked first; without it nothing is queried ([AppUsageResult.NotGranted]). Access revoked
 *   between the check and the query also gives [AppUsageResult.NotGranted].
 * - The [UsageRange] is resolved with the [Clock]'s current time and time zone.
 * - Records are merged per UID into Wi-Fi / mobile × foreground / background.
 * - UIDs are identified, and every category (System component, Removed app, Hotspot / tethering, Other app) is
 *   combined into one row; named apps keep one row each.
 * - Rows without usage are left out; rows are sorted by total, largest first, then by name.
 * - Whole-device usage is optional: if Android cannot provide it, the rows are still shown.
 */
class GetAppUsageUseCase @Inject constructor(private val repository: AppUsageRepository, private val clock: Clock) {
    suspend operator fun invoke(range: UsageRange): AppUsageResult {
        if (repository.usageAccess() != UsageAccess.GRANTED) return AppUsageResult.NotGranted
        val interval = range.interval(clock.now(), clock.zone())
        return when (val usage = repository.uidUsage(interval)) {
            is DomainResult.Failure -> failure(usage.error)

            is DomainResult.Success -> AppUsageResult.Report(
                range = range,
                interval = interval,
                rows = rows(usage.value),
                device = when (val device = repository.deviceUsage(interval)) {
                    is DomainResult.Success -> Fact.Known(device.value)
                    is DomainResult.Failure -> DEVICE_UNAVAILABLE
                },
            )
        }
    }

    private suspend fun rows(usage: List<UidUsage>): List<AppUsageRow> {
        val perUid: Map<Int, UsageSplit> = usage.groupBy { it.uid }
            .mapValues { (_, records) -> records.fold(UsageSplit()) { split, record -> split + split(record) } }
        val identities = repository.identify(perUid.keys)
        return perUid.entries
            .groupBy(keySelector = { identities[it.key] ?: AppIdentity.NotVisible }, valueTransform = { it.value })
            .map { (identity, splits) -> AppUsageRow(identity, splits.reduce(UsageSplit::plus), splits.size) }
            .filter { it.usage.total.totalBytes > 0 }
            .sortedWith(compareByDescending<AppUsageRow> { it.usage.total.totalBytes }.thenBy { it.sortName() })
    }

    private fun split(record: UidUsage): UsageSplit = when (record.network) {
        UsageNetwork.WIFI -> when (record.state) {
            UsageState.FOREGROUND -> UsageSplit(wifiForeground = record.bytes)
            UsageState.BACKGROUND -> UsageSplit(wifiBackground = record.bytes)
        }

        UsageNetwork.MOBILE -> when (record.state) {
            UsageState.FOREGROUND -> UsageSplit(mobileForeground = record.bytes)
            UsageState.BACKGROUND -> UsageSplit(mobileBackground = record.bytes)
        }
    }

    private fun failure(error: DomainError): AppUsageResult =
        if (error == DomainError.AccessNotGranted) AppUsageResult.NotGranted else AppUsageResult.Unavailable

    private fun AppUsageRow.sortName(): String = when (val identity = identity) {
        is AppIdentity.App -> identity.label.lowercase()
        else -> identity.toString()
    }

    private companion object {
        val DEVICE_UNAVAILABLE: Fact<DeviceUsage> = Fact.Unavailable(UnavailableReason.NotProvided)
    }
}

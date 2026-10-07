package com.teckflame.netmeter.core.data.repository

import com.teckflame.netmeter.core.data.source.usage.AppIdentityDataSource
import com.teckflame.netmeter.core.data.source.usage.NetworkStatsDataSource
import com.teckflame.netmeter.core.data.source.usage.UsageAccessDataSource
import com.teckflame.netmeter.core.data.source.usage.UsageMappers
import com.teckflame.netmeter.core.domain.dispatcher.IoDispatcher
import com.teckflame.netmeter.core.domain.model.traffic.AppIdentity
import com.teckflame.netmeter.core.domain.model.traffic.ByteCounts
import com.teckflame.netmeter.core.domain.model.traffic.DeviceUsage
import com.teckflame.netmeter.core.domain.model.traffic.TimeInterval
import com.teckflame.netmeter.core.domain.model.traffic.UidUsage
import com.teckflame.netmeter.core.domain.model.traffic.UsageAccess
import com.teckflame.netmeter.core.domain.model.traffic.UsageNetwork
import com.teckflame.netmeter.core.domain.repository.AppUsageRepository
import com.teckflame.netmeter.core.domain.result.DomainError
import com.teckflame.netmeter.core.domain.result.DomainResult
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import javax.inject.Inject

/**
 * [AppUsageRepository] over `NetworkStatsManager`, `AppOpsManager`, and `PackageManager` (FR-TRAFFIC-003..005,
 * -009, ADR-0013). One-shot queries on the I/O dispatcher, made only when a screen asks; nothing is shared, kept,
 * stored, or logged. Without Usage Access, Android 16 returns only NetMeter's own usage instead of throwing (probe P1
 * and P5, 2026-10-06), so callers check [usageAccess] first (GetAppUsageUseCase does). A `SecurityException`, which
 * the reference documents and other versions may throw, is [DomainError.AccessNotGranted]; any other platform
 * failure is [DomainError.DataUnavailable].
 */
internal class DefaultAppUsageRepository @Inject constructor(
    private val networkStats: NetworkStatsDataSource,
    private val usageAccess: UsageAccessDataSource,
    private val appIdentity: AppIdentityDataSource,
    @param:IoDispatcher private val ioDispatcher: CoroutineDispatcher,
) : AppUsageRepository {
    override suspend fun usageAccess(): UsageAccess = withContext(ioDispatcher) {
        UsageMappers.usageAccess(usageAccess.appOpMode(), usageAccess::permissionGranted)
    }

    override suspend fun uidUsage(interval: TimeInterval): DomainResult<List<UidUsage>> = query {
        UsageNetwork.entries.flatMap { network ->
            networkStats.querySummary(UsageMappers.networkType(network), interval.startMillis, interval.endMillis)
                .map { UsageMappers.toDomain(it, network) }
        }
    }

    override suspend fun deviceUsage(interval: TimeInterval): DomainResult<DeviceUsage> = query {
        fun total(network: UsageNetwork): ByteCounts = networkStats
            .querySummaryForDevice(UsageMappers.networkType(network), interval.startMillis, interval.endMillis)
            ?.let { UsageMappers.toDomain(it, network).bytes }
            ?: ByteCounts.ZERO
        DeviceUsage(wifi = total(UsageNetwork.WIFI), mobile = total(UsageNetwork.MOBILE))
    }

    override suspend fun identify(uids: Set<Int>): Map<Int, AppIdentity> = withContext(ioDispatcher) {
        uids.associateWith { uid ->
            UsageMappers.categoryOf(uid) ?: UsageMappers.appIdentity(appIdentity.packagesForUid(uid))
        }
    }

    // Expected platform failures become values (System Architecture, error handling); cancellation is rethrown.
    @Suppress("TooGenericExceptionCaught", "SwallowedException")
    private suspend fun <T> query(block: () -> T): DomainResult<T> = withContext(ioDispatcher) {
        try {
            DomainResult.Success(block())
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (denied: SecurityException) {
            DomainResult.Failure(DomainError.AccessNotGranted)
        } catch (error: Exception) {
            DomainResult.Failure(DomainError.DataUnavailable)
        }
    }

    private val TimeInterval.startMillis: Long get() = start.toEpochMilli()
    private val TimeInterval.endMillis: Long get() = end.toEpochMilli()
}

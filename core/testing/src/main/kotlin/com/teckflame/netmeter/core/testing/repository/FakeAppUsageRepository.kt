package com.teckflame.netmeter.core.testing.repository

import com.teckflame.netmeter.core.domain.model.traffic.AppIdentity
import com.teckflame.netmeter.core.domain.model.traffic.ByteCounts
import com.teckflame.netmeter.core.domain.model.traffic.DeviceUsage
import com.teckflame.netmeter.core.domain.model.traffic.TimeInterval
import com.teckflame.netmeter.core.domain.model.traffic.UidUsage
import com.teckflame.netmeter.core.domain.model.traffic.UsageAccess
import com.teckflame.netmeter.core.domain.repository.AppUsageRepository
import com.teckflame.netmeter.core.domain.result.DomainResult

/**
 * Test double for [AppUsageRepository]. Tests set the answers; [queries] counts usage queries and
 * [queriedIntervals] records their intervals, so tests can check that nothing is queried without Usage Access.
 */
class FakeAppUsageRepository : AppUsageRepository {
    var access: UsageAccess = UsageAccess.GRANTED

    /** When set, [usageAccess] throws it, the way a platform error would. */
    var accessFailure: Throwable? = null

    /** When set, [usageAccess] waits for it, so tests can hold a caller (for example a running history copy). */
    var accessGate: kotlinx.coroutines.CompletableDeferred<Unit>? = null
    var uidUsage: DomainResult<List<UidUsage>> = DomainResult.Success(emptyList())
    var deviceUsage: DomainResult<DeviceUsage> = DomainResult.Success(DeviceUsage(ByteCounts.ZERO, ByteCounts.ZERO))
    var identities: Map<Int, AppIdentity> = emptyMap()

    /** When set, answers [uidUsage] per interval instead of [uidUsage] (history copy tests). */
    var uidUsageFor: ((TimeInterval) -> DomainResult<List<UidUsage>>)? = null

    /** When set, answers [deviceUsage] per interval instead of [deviceUsage]. */
    var deviceUsageFor: ((TimeInterval) -> DomainResult<DeviceUsage>)? = null

    var accessChecks = 0
        private set
    var queries = 0
        private set
    val queriedIntervals = mutableListOf<TimeInterval>()

    override suspend fun usageAccess(): UsageAccess {
        accessChecks++
        accessGate?.await()
        accessFailure?.let { throw it }
        return access
    }

    override suspend fun uidUsage(interval: TimeInterval): DomainResult<List<UidUsage>> {
        queries++
        queriedIntervals += interval
        return uidUsageFor?.invoke(interval) ?: uidUsage
    }

    override suspend fun deviceUsage(interval: TimeInterval): DomainResult<DeviceUsage> {
        queries++
        return deviceUsageFor?.invoke(interval) ?: deviceUsage
    }

    override suspend fun identify(uids: Set<Int>): Map<Int, AppIdentity> = identities.filterKeys { it in uids }
}

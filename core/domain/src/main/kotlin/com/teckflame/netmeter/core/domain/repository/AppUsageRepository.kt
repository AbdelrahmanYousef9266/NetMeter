package com.teckflame.netmeter.core.domain.repository

import com.teckflame.netmeter.core.domain.model.traffic.AppIdentity
import com.teckflame.netmeter.core.domain.model.traffic.DeviceUsage
import com.teckflame.netmeter.core.domain.model.traffic.TimeInterval
import com.teckflame.netmeter.core.domain.model.traffic.UidUsage
import com.teckflame.netmeter.core.domain.model.traffic.UsageAccess
import com.teckflame.netmeter.core.domain.result.DomainResult

/**
 * Per-app data usage that Android records (`NetworkStatsManager`, Usage Access; ADR-0013). Implemented in
 * `:core:data`. Every call is a one-shot query made only when a screen asks for it; nothing runs in the background
 * and nothing is stored (FR-TRAFFIC-003, NFR-BATTERY-001).
 */
interface AppUsageRepository {
    suspend fun usageAccess(): UsageAccess

    /**
     * Usage per UID, network type, and state for [interval], for the current Android user.
     * Fails with `DomainError.AccessNotGranted` when Usage Access is missing.
     */
    suspend fun uidUsage(interval: TimeInterval): DomainResult<List<UidUsage>>

    /** Whole-device usage for [interval]. Fails with `DomainError.AccessNotGranted` when Usage Access is missing. */
    suspend fun deviceUsage(interval: TimeInterval): DomainResult<DeviceUsage>

    /** Who each UID belongs to (FR-TRAFFIC-009). */
    suspend fun identify(uids: Set<Int>): Map<Int, AppIdentity>
}

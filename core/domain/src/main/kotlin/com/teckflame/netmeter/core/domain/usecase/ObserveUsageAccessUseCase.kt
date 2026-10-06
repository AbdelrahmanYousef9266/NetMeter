package com.teckflame.netmeter.core.domain.usecase

import com.teckflame.netmeter.core.domain.model.traffic.UsageAccess
import com.teckflame.netmeter.core.domain.repository.AppUsageRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import javax.inject.Inject

/**
 * Whether Usage Access is granted, for the Traffic and App usage screens (FR-TRAFFIC-005, NFR-PERM-003).
 *
 * Logic (ADR-0002 amendment):
 * - Android does not notify NetMeter when the user changes the setting, and NetMeter registers no listener
 *   (NFR-BATTERY-001). So access is checked once for each element of [visible], which the screen emits every time
 *   it becomes visible, including after returning from Android's settings.
 * - Only changes are emitted.
 * - A failed check counts as not granted, so per-app data is never shown on an uncertain answer.
 */
class ObserveUsageAccessUseCase @Inject constructor(private val repository: AppUsageRepository) {
    operator fun invoke(visible: Flow<Unit>): Flow<UsageAccess> = visible
        .map { check() }
        .distinctUntilChanged()

    // Any platform failure means "not granted" (documented above); cancellation is rethrown.
    @Suppress("TooGenericExceptionCaught", "SwallowedException")
    private suspend fun check(): UsageAccess = try {
        repository.usageAccess()
    } catch (cancellation: CancellationException) {
        throw cancellation
    } catch (error: Exception) {
        UsageAccess.NOT_GRANTED
    }
}

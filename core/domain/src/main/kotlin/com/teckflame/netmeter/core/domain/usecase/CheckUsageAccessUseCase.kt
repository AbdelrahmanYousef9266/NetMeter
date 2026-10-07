package com.teckflame.netmeter.core.domain.usecase

import com.teckflame.netmeter.core.domain.model.traffic.UsageAccess
import com.teckflame.netmeter.core.domain.repository.AppUsageRepository
import kotlinx.coroutines.CancellationException
import javax.inject.Inject

/**
 * One check of Usage Access (FR-TRAFFIC-005, NFR-PERM-003).
 *
 * Logic (ADR-0002 amendment): a failed check counts as not granted, so per-app data is never shown, and the
 * restricted-settings help never offered, on an uncertain answer. Cancellation is rethrown.
 */
class CheckUsageAccessUseCase @Inject constructor(private val repository: AppUsageRepository) {
    // Any platform failure means "not granted" (documented above).
    @Suppress("TooGenericExceptionCaught", "SwallowedException")
    suspend operator fun invoke(): UsageAccess = try {
        repository.usageAccess()
    } catch (cancellation: CancellationException) {
        throw cancellation
    } catch (error: Exception) {
        UsageAccess.NOT_GRANTED
    }
}

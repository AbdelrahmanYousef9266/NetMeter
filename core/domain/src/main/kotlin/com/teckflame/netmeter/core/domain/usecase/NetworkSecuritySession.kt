package com.teckflame.netmeter.core.domain.usecase

import com.teckflame.netmeter.core.domain.model.networksecurity.NetworkSecurityCheck
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.onEach
import javax.inject.Inject
import javax.inject.Singleton

/**
 * The last Network Security check of this process (V0.6 Plan §7, OD-059), for the dashboard card, like
 * [AppScanSession] for App Security. Nothing here reads Android by itself: the Network Security screen collects
 * [checks] while it is visible, and each check it shows becomes [latest]. The dashboard only reads [latest], so it
 * never registers a network callback (NFR-BATTERY-001). Kept in memory only, never stored; it holds enums and
 * booleans, no network identity (OD-057).
 */
@Singleton
class NetworkSecuritySession @Inject constructor(private val observe: ObserveNetworkSecurityUseCase) {
    private val latestCheck = MutableStateFlow<NetworkSecurityCheck?>(null)

    /** The check the Network Security screen showed last in this process; null before it was first opened. */
    val latest: StateFlow<NetworkSecurityCheck?> = latestCheck.asStateFlow()

    /** [ObserveNetworkSecurityUseCase]: reads Android only while collected; every check also becomes [latest]. */
    fun checks(): Flow<NetworkSecurityCheck> = observe().onEach { latestCheck.value = it }
}

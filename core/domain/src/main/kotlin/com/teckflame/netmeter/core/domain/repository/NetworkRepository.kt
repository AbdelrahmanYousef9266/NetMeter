package com.teckflame.netmeter.core.domain.repository

import com.teckflame.netmeter.core.domain.model.network.DefaultNetwork
import com.teckflame.netmeter.core.domain.model.network.WifiConnection
import kotlinx.coroutines.flow.Flow

/**
 * Live network facts from the platform. Implemented in `:core:data`. Each flow listens to Android only while it
 * is collected, and stops listening when collection stops (FR-NET-006, NFR-BATTERY-001).
 */
interface NetworkRepository {
    /** The default network, or `null` when there is none. */
    fun defaultNetwork(): Flow<DefaultNetwork?>

    /** The connected Wi-Fi network, or `null` when Wi-Fi is not connected or Android provides no details. */
    fun wifiConnection(): Flow<WifiConnection?>

    fun airplaneMode(): Flow<Boolean>
}

package com.teckflame.netmeter.core.domain.repository

import com.teckflame.netmeter.core.domain.model.networksecurity.NetworkSecuritySnapshot
import kotlinx.coroutines.flow.Flow

/**
 * The connected Wi-Fi network's security facts (FR-NETSEC-001, -002; V0.6 Plan §3, §6); implemented in `:core:data`
 * (V0.6 build step 6) with a callback for the Wi-Fi transport and no location flag. Like [NetworkRepository], it
 * listens to Android **only while collected** and unregisters when collection stops: no worker, alarm, receiver, or
 * service (NFR-BATTERY-001, TC-V03-011). Nothing is stored or logged (OD-059).
 */
interface NetworkSecuritySource {
    /** The current snapshot, then a new one whenever it changes, for as long as it is collected. */
    fun snapshots(): Flow<NetworkSecuritySnapshot>
}

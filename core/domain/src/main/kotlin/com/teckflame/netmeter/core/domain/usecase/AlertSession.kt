package com.teckflame.netmeter.core.domain.usecase

import com.teckflame.netmeter.core.domain.model.alerts.SecurityAlerts
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import javax.inject.Inject
import javax.inject.Singleton

/**
 * The alerts of this process (V0.7 Plan §6, §8; OD-072): the last app scan ([AppScanSession]) and the last network
 * check ([NetworkSecuritySession]) combined. **Reads only:** it never starts a scan or a network check. The alert
 * center starts both while it is visible (through the same sessions as App Security and Network Security); the
 * dashboard card only reads [latest]. Kept in memory only, never stored (OD-071).
 */
@Singleton
class AlertSession @Inject constructor(
    appScanSession: AppScanSession,
    networkSecuritySession: NetworkSecuritySession,
) {
    /** The alerts of the last checks, or null before either check has run in this process. */
    val latest: Flow<SecurityAlerts?> =
        combine(appScanSession.latest, networkSecuritySession.latest) { scan, check -> SecurityAlerts.of(scan, check) }
}

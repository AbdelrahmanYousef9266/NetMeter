package com.teckflame.netmeter.feature.networksecurity

import androidx.annotation.StringRes
import com.teckflame.netmeter.core.findingui.network.FindingItem

/**
 * UI state of Network Security (UI-SCR-050). [expandedFindings] (rule ids) and [limitsExpanded] are kept in the
 * ViewModel's saved state, so they survive recreation and process death (TC-V06-008).
 */
internal data class NetworkSecurityUiState(
    val content: NetworkSecurityContent = NetworkSecurityContent.Loading,
    val expandedFindings: Set<String> = emptySet(),
    val limitsExpanded: Boolean = true,
)

internal sealed interface NetworkSecurityContent {
    data object Loading : NetworkSecurityContent

    data object Error : NetworkSecurityContent

    /** No Wi-Fi network: [noNetwork] when there is no network at all. No facts and no findings. */
    data class NotOnWifi(val noNetwork: Boolean) : NetworkSecurityContent

    /** The connected Wi-Fi network: its facts and the findings NS-01..NS-04. */
    data class Wifi(val facts: List<FactRow>, val findings: List<FindingItem>) : NetworkSecurityContent
}

/**
 * One fact: a label, its value, an optional [note] below it (why it isn't available), and [opensNetwork] for the
 * proxy row when a proxy is set: "See it on the Network screen" (the host is shown there, never here).
 */
internal data class FactRow(
    @param:StringRes val label: Int,
    @param:StringRes val value: Int,
    @param:StringRes val note: Int? = null,
    val opensNetwork: Boolean = false,
)

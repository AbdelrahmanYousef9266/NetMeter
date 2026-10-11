package com.teckflame.netmeter.feature.networksecurity

import androidx.annotation.StringRes
import com.teckflame.netmeter.core.domain.model.finding.UserAction
import java.time.Instant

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

/** One evidence item: [text] with an optional resource [argument], where it came from, and when. */
internal data class EvidenceLine(
    @param:StringRes val text: Int,
    @param:StringRes val argument: Int?,
    @param:StringRes val source: Int,
    val checkedAt: Instant,
)

/** One finding in words, in the V0.5 finding-detail order (UI-SCR-031); no mark or dismiss (OD-059). */
internal data class FindingItem(
    val ruleId: String,
    @param:StringRes val title: Int,
    @param:StringRes val label: Int,
    @param:StringRes val summary: Int,
    @param:StringRes val why: Int,
    val evidence: List<EvidenceLine>,
    @param:StringRes val doesNotShow: Int,
    val actions: List<UserAction>,
)

package com.teckflame.netmeter.feature.network

import androidx.annotation.StringRes

/** UI state of the Network screen (UI-SCR-010). */
internal sealed interface NetworkUiState {
    data object Loading : NetworkUiState

    data class Disconnected(val airplaneModeOn: Boolean) : NetworkUiState

    data class Connected(val sections: List<NetworkSection>) : NetworkUiState

    data object Error : NetworkUiState
}

/**
 * One titled section of the screen.
 *
 * @property note shown above the rows, for example the VPN note on Addresses.
 * @property showNetworkNameExplanation shows why the network name is not shown and the Wi-Fi settings button.
 * @property showNetworkSecurityLink shows the link to Network Security (V0.6, plan §7) in the Wi-Fi section.
 */
internal data class NetworkSection(
    @param:StringRes val title: Int,
    val rows: List<NetworkRow>,
    val note: UiText? = null,
    val showNetworkNameExplanation: Boolean = false,
    val showNetworkSecurityLink: Boolean = false,
)

/** A labelled value. Several [values] are shown one per line, for example DNS servers. */
internal data class NetworkRow(@param:StringRes val label: Int, val values: List<UiText>) {
    constructor(@StringRes label: Int, value: UiText) : this(label, listOf(value))
}

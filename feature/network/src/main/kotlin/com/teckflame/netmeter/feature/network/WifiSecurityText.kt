package com.teckflame.netmeter.feature.network

import com.teckflame.netmeter.core.domain.model.network.WifiSecurity

/** The security type as a fact, named as Android's settings name it. No assessment in V0.2 (FR-NET-004). */
internal fun WifiSecurity.toText(): UiText = text(
    when (this) {
        WifiSecurity.OPEN -> R.string.feature_network_security_open
        WifiSecurity.ENHANCED_OPEN -> R.string.feature_network_security_enhanced_open
        WifiSecurity.WEP -> R.string.feature_network_security_wep
        WifiSecurity.WPA_PERSONAL -> R.string.feature_network_security_wpa_personal
        WifiSecurity.WPA3_PERSONAL -> R.string.feature_network_security_wpa3_personal
        WifiSecurity.WPA_ENTERPRISE -> R.string.feature_network_security_wpa_enterprise
        WifiSecurity.WPA3_ENTERPRISE -> R.string.feature_network_security_wpa3_enterprise
        WifiSecurity.WPA3_ENTERPRISE_192_BIT -> R.string.feature_network_security_wpa3_enterprise_192
        WifiSecurity.WAPI_PERSONAL -> R.string.feature_network_security_wapi_personal
        WifiSecurity.WAPI_ENTERPRISE -> R.string.feature_network_security_wapi_enterprise
        WifiSecurity.PASSPOINT -> R.string.feature_network_security_passpoint
        WifiSecurity.OSEN -> R.string.feature_network_security_osen
        WifiSecurity.DPP -> R.string.feature_network_security_dpp
    },
)

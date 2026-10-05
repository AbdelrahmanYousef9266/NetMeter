package com.teckflame.netmeter.feature.network

import com.teckflame.netmeter.core.domain.model.network.ConnectionType
import com.teckflame.netmeter.core.domain.model.network.Fact
import com.teckflame.netmeter.core.domain.model.network.PrivateDns
import com.teckflame.netmeter.core.domain.model.network.SignalQuality
import com.teckflame.netmeter.core.domain.model.network.UnavailableReason
import com.teckflame.netmeter.core.domain.model.network.WifiBand
import com.teckflame.netmeter.core.domain.model.network.WifiStandard

/* Text for single network values (UI-SCR-010). Pure mapping from domain values to string resources. */

/** The value of a [Fact], or the one-sentence reason it is unavailable (NFR-COMPAT-004). */
internal fun <T> Fact<T>.toText(known: (T) -> UiText): UiText = when (this) {
    is Fact.Known -> known(value)
    is Fact.Unavailable -> reason.toText()
}

internal fun UnavailableReason.toText(): UiText = when (this) {
    UnavailableReason.NotProvided -> text(R.string.feature_network_not_provided)
    is UnavailableReason.RequiresAndroidApi -> requiresAndroid(apiLevel)
}

/** "Not available on Android 10" (API 30 values) or "Not available on Android 10 and 11" (API 31 values). */
private fun requiresAndroid(apiLevel: Int): UiText {
    val olderVersions = (MIN_SUPPORTED_API until apiLevel).mapNotNull(ANDROID_VERSIONS::get)
    return when (olderVersions.size) {
        1 -> text(R.string.feature_network_requires_android_one, olderVersions[0])
        2 -> text(R.string.feature_network_requires_android_two, olderVersions[0], olderVersions[1])
        else -> text(R.string.feature_network_requires_newer_android)
    }
}

internal fun ConnectionType.toText(): UiText = text(
    when (this) {
        ConnectionType.WIFI -> R.string.feature_network_type_wifi
        ConnectionType.CELLULAR -> R.string.feature_network_type_mobile
        ConnectionType.ETHERNET -> R.string.feature_network_type_ethernet
        ConnectionType.VPN -> R.string.feature_network_type_vpn
        ConnectionType.OTHER -> R.string.feature_network_type_other
    },
)

internal fun yesNo(value: Boolean): UiText = text(
    if (value) R.string.feature_network_yes else R.string.feature_network_no,
)

internal fun SignalQuality.toText(): UiText = text(
    when (this) {
        SignalQuality.EXCELLENT -> R.string.feature_network_signal_excellent
        SignalQuality.GOOD -> R.string.feature_network_signal_good
        SignalQuality.FAIR -> R.string.feature_network_signal_fair
        SignalQuality.WEAK -> R.string.feature_network_signal_weak
    },
)

internal fun WifiBand.toText(): UiText = text(
    when (this) {
        WifiBand.GHZ_2_4 -> R.string.feature_network_band_2_4
        WifiBand.GHZ_5 -> R.string.feature_network_band_5
        WifiBand.GHZ_6 -> R.string.feature_network_band_6
        WifiBand.GHZ_60 -> R.string.feature_network_band_60
    },
)

internal fun WifiStandard.toText(): UiText = text(
    when (this) {
        WifiStandard.LEGACY -> R.string.feature_network_standard_legacy
        WifiStandard.WIFI_4 -> R.string.feature_network_standard_wifi_4
        WifiStandard.WIFI_5 -> R.string.feature_network_standard_wifi_5
        WifiStandard.WIFI_6 -> R.string.feature_network_standard_wifi_6
        WifiStandard.WIFI_7 -> R.string.feature_network_standard_wifi_7
        WifiStandard.WIGIG -> R.string.feature_network_standard_wigig
    },
)

internal fun PrivateDns.toText(): UiText = when (this) {
    is PrivateDns.Strict -> text(R.string.feature_network_private_dns_strict, hostname)
    PrivateDns.Automatic -> text(R.string.feature_network_private_dns_automatic)
    PrivateDns.NotInUse -> text(R.string.feature_network_private_dns_not_in_use)
}

private const val MIN_SUPPORTED_API = 29

/** Android version of each API level NetMeter supports below the newest gated values. */
private val ANDROID_VERSIONS = mapOf(
    29 to "10",
    30 to "11",
    31 to "12",
    32 to "12L",
    33 to "13",
    34 to "14",
    35 to "15",
)

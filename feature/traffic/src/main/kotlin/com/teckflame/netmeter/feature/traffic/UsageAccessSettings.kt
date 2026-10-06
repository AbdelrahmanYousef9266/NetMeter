package com.teckflame.netmeter.feature.traffic

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings

/**
 * Intents to Android's settings for Usage Access (FR-TRAFFIC-005, SEC-CTRL-008: documented actions only).
 * Tried in order until one opens: NetMeter's own Usage Access page, the Usage Access list, NetMeter's App info.
 * `ACTION_USAGE_ACCESS_SETTINGS` "may not exist" on some devices (Android reference), so each is guarded. Started
 * directly rather than resolved first, because resolving would need extra package visibility (ADR-0013).
 * Verified on the Galaxy S22 Ultra (probe P2): per-app → AppUsageAccessSettingsActivity.
 */
internal fun usageAccessSettingsIntents(packageName: String): List<Intent> = listOf(
    Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS, packageUri(packageName)),
    Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS),
    appInfoIntent(packageName),
)

internal fun appInfoIntent(packageName: String): Intent =
    Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, packageUri(packageName))

/** Starts the first intent that has an activity. Returns false if none has; the screen's text says the path. */
internal fun Context.startFirst(intents: List<Intent>): Boolean = intents.any { intent ->
    try {
        startActivity(intent)
        true
    } catch (_: ActivityNotFoundException) {
        false
    }
}

private fun packageUri(packageName: String): Uri = Uri.fromParts("package", packageName, null)

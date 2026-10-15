package com.teckflame.netmeter.feature.privacy

import com.teckflame.netmeter.core.domain.model.appsecurity.CapabilityView
import com.teckflame.netmeter.core.domain.model.appsecurity.PermissionGroup
import com.teckflame.netmeter.core.domain.model.appsecurity.ScannedApp
import com.teckflame.netmeter.core.domain.model.appsecurity.SpecialAccess
import com.teckflame.netmeter.core.findingui.app.UiPlural
import com.teckflame.netmeter.core.findingui.app.UiText

/** Where the current scan stands (OD-047, RISK-050): the last result stays on screen while a new scan runs. */
internal data class ScanProgress(val checking: Boolean = false, val failed: Boolean = false)

/** What a screen shows of a scan: nothing yet (loading or failed), or a result with the scan's progress. */
internal sealed interface ScanContent<out T> {
    data object Loading : ScanContent<Nothing>

    data object Error : ScanContent<Nothing>

    data class Result<T>(val value: T, val progress: ScanProgress) : ScanContent<T>
}

/** One row of the capability view: a special access or a runtime-permission group (FR-PRIVACY-001, OD-048). */
internal sealed interface Capability {
    /** Stable key for the route and saved state ("special:OVERLAY", "permission:CAMERA"). */
    val key: String

    data class Special(val access: SpecialAccess) : Capability {
        override val key: String get() = "$SPECIAL${access.name}"
    }

    data class Permission(val group: PermissionGroup) : Capability {
        override val key: String get() = "$PERMISSION${group.name}"
    }

    companion object {
        private const val SPECIAL = "special:"
        private const val PERMISSION = "permission:"

        fun fromKey(key: String): Capability? = when {
            key.startsWith(SPECIAL) ->
                SpecialAccess.entries.firstOrNull { it.name == key.removePrefix(SPECIAL) }?.let(::Special)

            key.startsWith(PERMISSION) ->
                PermissionGroup.entries.firstOrNull { it.name == key.removePrefix(PERMISSION) }?.let(::Permission)

            else -> null
        }
    }
}

/** One row: the capability, how many apps are allowed it, and whether Android let NetMeter read it. */
internal data class CapabilityRow(val capability: Capability, val count: Int, val readable: Boolean = true)

/**
 * UI-SCR-040's two groups; [privacyDashboardHint] is the header's second sentence (Android 12 and later).
 * [correlationStatus] (V0.7 step 10, plan §3.4): why NetMeter did not compare what apps can do with the data they
 * used (no Usage Access, not enough or unreadable history), or null when it did; never "nothing found" for these.
 * [learningStatus] (V0.9 step 8, RISK-068): how many apps are still learning their baseline, or null when none is.
 */
internal data class PrivacyOverview(
    val specialAccess: List<CapabilityRow>,
    val permissions: List<CapabilityRow>,
    val privacyDashboardHint: Boolean,
    val correlationStatus: UiText? = null,
    val learningStatus: UiPlural? = null,
)

/** UI-SCR-040 state. The card's expanded state survives recreation and process death. */
internal data class PrivacyUiState(
    val content: ScanContent<PrivacyOverview> = ScanContent.Loading,
    val limitsExpanded: Boolean = true,
)

/** API levels at which groups appear (Android's own permission model). */
private const val API_31 = 31
private const val API_33 = 33

/**
 * Whether a permission group is a row on [sdkInt] (UI/UX spec §3d: "rows shown only where the API level has the
 * permission"): Nearby devices from Android 12; Photos and videos, Music and audio, and Notifications from
 * Android 13; Files below Android 13 (it no longer grants media access there). Background location is never its
 * own row: it is noted on the Location list.
 */
internal fun PermissionGroup.isRowOn(sdkInt: Int): Boolean = when (this) {
    PermissionGroup.BACKGROUND_LOCATION -> false

    PermissionGroup.NEARBY_DEVICES -> sdkInt >= API_31

    PermissionGroup.PHOTOS_AND_VIDEOS, PermissionGroup.MUSIC_AND_AUDIO, PermissionGroup.NOTIFICATIONS ->
        sdkInt >= API_33

    PermissionGroup.FILES -> sdkInt < API_33

    else -> true
}

/** The capability view as UI-SCR-040's rows, in the order of plan §8 and the UI/UX spec. */
internal fun CapabilityView.toOverview(sdkInt: Int): PrivacyOverview = PrivacyOverview(
    specialAccess = specialAccess.map { CapabilityRow(Capability.Special(it.access), it.apps.size, it.readable) },
    permissions = PermissionGroup.entries.filter { it.isRowOn(sdkInt) }.map { group ->
        CapabilityRow(Capability.Permission(group), appsOf(Capability.Permission(group)).all.size)
    },
    privacyDashboardHint = sdkInt >= API_31,
)

/** One app in a capability's list; [inBackground]: allowed location in the background (Location list only). */
internal data class CapabilityApp(val packageName: String, val inBackground: Boolean = false)

/** The apps allowed one capability: user-installed first, pre-installed apps in their own section. */
internal data class CapabilityApps(
    val capability: Capability,
    val readable: Boolean,
    val apps: List<CapabilityApp>,
    val preinstalled: List<CapabilityApp>,
) {
    val all: List<CapabilityApp> get() = apps + preinstalled
}

/** The apps of [capability]. Location includes apps allowed it only in the background, marked as such. */
internal fun CapabilityView.appsOf(capability: Capability): CapabilityApps {
    val (allowed, readable) = when (capability) {
        is Capability.Special -> specialAccess.first { it.access == capability.access }.let { it.apps to it.readable }
        is Capability.Permission -> appsOfGroup(capability.group) to true
    }
    val background = appsOfGroup(PermissionGroup.BACKGROUND_LOCATION).map { it.app.packageName }.toSet()
    val isLocation = capability == Capability.Permission(PermissionGroup.LOCATION)
    val apps = allowed.sortedBy { it.app.packageName }.map { scanned ->
        scanned.app.preinstalled to
            CapabilityApp(scanned.app.packageName, inBackground = isLocation && scanned.app.packageName in background)
    }
    return CapabilityApps(
        capability = capability,
        readable = readable,
        apps = apps.filterNot { it.first }.map { it.second },
        preinstalled = apps.filter { it.first }.map { it.second },
    )
}

private fun CapabilityView.appsOfGroup(group: PermissionGroup): List<ScannedApp> {
    val direct = permissions.first { it.group == group }.apps
    if (group != PermissionGroup.LOCATION) return direct
    val inBackground = permissions.first { it.group == PermissionGroup.BACKGROUND_LOCATION }.apps
    return (direct + inBackground).distinctBy { it.app.packageName }
}

/** UI-SCR-040 capability list state; the pre-installed section's state survives process death. */
internal data class CapabilityAppsUiState(
    val content: ScanContent<CapabilityApps> = ScanContent.Loading,
    val preinstalledExpanded: Boolean = false,
)

/** The capability list's user events. */
internal data class CapabilityAppsActions(
    val onNavigateUp: () -> Unit = {},
    val onCheckAgain: () -> Unit = {},
    val onOpenSettings: () -> Unit = {},
    val onTogglePreinstalled: () -> Unit = {},
    val onOpenApp: (packageName: String) -> Unit = {},
)

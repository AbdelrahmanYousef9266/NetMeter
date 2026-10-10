package com.teckflame.netmeter.feature.privacy

import com.teckflame.netmeter.core.domain.appsecurity.InstallSourceClassifier
import com.teckflame.netmeter.core.domain.model.appsecurity.AccessState
import com.teckflame.netmeter.core.domain.model.appsecurity.AppScan
import com.teckflame.netmeter.core.domain.model.appsecurity.CapabilityView
import com.teckflame.netmeter.core.domain.model.appsecurity.InstalledApp
import com.teckflame.netmeter.core.domain.model.appsecurity.InstallerInfo
import com.teckflame.netmeter.core.domain.model.appsecurity.ScannedApp
import com.teckflame.netmeter.core.domain.model.appsecurity.SpecialAccess
import com.teckflame.netmeter.core.domain.usecase.GetCapabilityViewUseCase
import java.time.Instant

/** Fixed capability data for the screen tests (`:core:testing` is for JVM tests only). */
internal object PrivacyFixtures {
    private val scanTime: Instant = Instant.parse("2026-10-10T12:00:00Z")
    private val fromPlay = InstallerInfo("com.android.vending", "com.android.vending", null, true)

    private fun app(
        packageName: String,
        states: Map<SpecialAccess, AccessState>,
        granted: Set<String> = emptySet(),
        preinstalled: Boolean = false,
    ): ScannedApp {
        val app = InstalledApp(
            packageName = packageName,
            uid = 10_300,
            preinstalled = preinstalled,
            installer = fromPlay,
            signerDigests = listOf("ab".repeat(32)),
            targetSdk = 35,
            debuggable = false,
            grantedPermissions = granted,
            specialAccess = states,
            monitoringTool = null,
            firstInstalled = scanTime,
            lastUpdated = scanTime,
        )
        return ScannedApp(app, InstallSourceClassifier.classify(app), emptyList())
    }

    private fun states(vararg pairs: Pair<SpecialAccess, AccessState>): Map<SpecialAccess, AccessState> =
        SpecialAccess.entries.associateWith { AccessState.OFF } + pairs

    /**
     * Reader: accessibility turned on, overlay allowed through "default" with the permission (OD-054), location in
     * the background. System: pre-installed, accessibility and camera. Install unknown apps cannot be read.
     */
    val view: CapabilityView = GetCapabilityViewUseCase()(
        AppScan(
            scanTime,
            listOf(
                app(
                    "com.example.reader",
                    states(
                        SpecialAccess.ACCESSIBILITY to AccessState.ON,
                        SpecialAccess.OVERLAY to AccessState.DEFAULT_WITH_PERMISSION,
                        SpecialAccess.INSTALL_UNKNOWN_APPS to AccessState.NOT_AVAILABLE,
                    ),
                    granted = setOf(
                        "android.permission.ACCESS_FINE_LOCATION",
                        "android.permission.ACCESS_BACKGROUND_LOCATION",
                    ),
                ),
                app(
                    "com.example.system",
                    states(
                        SpecialAccess.ACCESSIBILITY to AccessState.ON,
                        SpecialAccess.INSTALL_UNKNOWN_APPS to AccessState.NOT_AVAILABLE,
                    ),
                    granted = setOf("android.permission.CAMERA"),
                    preinstalled = true,
                ),
            ),
            coreComponentsLeftOut = 3,
        ),
    )

    val names = PrivacyLookups(label = { "Name of $it" }, icon = { _, _ -> null })
}

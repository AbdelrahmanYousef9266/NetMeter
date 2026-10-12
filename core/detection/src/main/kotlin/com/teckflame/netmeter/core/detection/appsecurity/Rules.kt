package com.teckflame.netmeter.core.detection.appsecurity

import com.teckflame.netmeter.core.domain.model.appsecurity.InstallSource
import com.teckflame.netmeter.core.domain.model.appsecurity.InstallSourceCategory
import com.teckflame.netmeter.core.domain.model.appsecurity.InstalledApp
import com.teckflame.netmeter.core.domain.model.appsecurity.SpecialAccess
import com.teckflame.netmeter.core.domain.model.finding.Classification
import com.teckflame.netmeter.core.domain.model.finding.Finding
import com.teckflame.netmeter.core.domain.model.finding.UserAction
import java.time.Instant

/*
 * Rules R-01..R-09 (V0.5 Plan §4.2, OD-044, OD-053). Only SIDELOADED counts as "not from an app store"; RESTORED
 * and UNKNOWN never do. Each rule's known false-positive cases are in its tests (AppSecurityRulesTest).
 */

/** R-01: sideloaded, accessibility turned on, and notification access or device admin: "Review recommended". */
internal object R01 : AppSecurityRule {
    override val id = "R-01"

    override val version = 1

    override fun evaluate(app: InstalledApp, source: InstallSource, scannedAt: Instant): Finding? {
        if (!app.isHighRiskCombination(source)) return null
        val e = AppEvidence(app, source, scannedAt)
        val evidence = listOfNotNull(e.accessibility, e.notificationAccess, e.deviceAdmin, e.installSource)
        val listener = app.isOn(SpecialAccess.NOTIFICATION_ACCESS)
        val with = when {
            listener && app.isOn(SpecialAccess.DEVICE_ADMIN) -> "both"
            listener -> "notification_access"
            else -> "device_admin"
        }
        val actions = listOfNotNull(
            UserAction.ACCESSIBILITY_SETTINGS,
            UserAction.NOTIFICATION_ACCESS_SETTINGS.takeIf { listener },
            UserAction.APP_INFO,
        )
        val text = explanation(this, app, WHY_COMBINATION, actions, "with" to with)
        return ruleFinding(this, app, Classification.SUSPICIOUS, evidence, text, scannedAt)
    }
}

/** R-02: sideloaded with accessibility turned on, without the R-01 combination. */
internal object R02 : AppSecurityRule {
    override val id = "R-02"

    override val version = 1

    override fun evaluate(app: InstalledApp, source: InstallSource, scannedAt: Instant): Finding? {
        val applies = !app.preinstalled &&
            source.category == InstallSourceCategory.SIDELOADED &&
            app.isOn(SpecialAccess.ACCESSIBILITY) &&
            !app.isHighRiskCombination(source)
        if (!applies) return null
        val e = AppEvidence(app, source, scannedAt)
        val actions = listOf(UserAction.ACCESSIBILITY_SETTINGS, UserAction.APP_INFO)
        val text = explanation(this, app, WHY_CAPABILITY, actions)
        return informational(this, app, listOfNotNull(e.accessibility, e.installSource), text, scannedAt)
    }
}

/** R-03: accessibility turned on, any install source other than sideloaded; the explanation names the source. */
internal object R03 : AppSecurityRule {
    override val id = "R-03"

    override val version = 1

    override fun evaluate(app: InstalledApp, source: InstallSource, scannedAt: Instant): Finding? {
        if (!app.isOn(SpecialAccess.ACCESSIBILITY) || source.category == InstallSourceCategory.SIDELOADED) return null
        val e = AppEvidence(app, source, scannedAt)
        val actions = listOf(UserAction.ACCESSIBILITY_SETTINGS)
        val text = explanation(this, app, WHY_CAPABILITY, actions, "source" to source.category.name)
        return informational(this, app, listOfNotNull(e.accessibility, e.installSource), text, scannedAt)
    }
}

/** R-04: notification access turned on, unless R-01 already reports it. */
internal object R04 : AppSecurityRule {
    override val id = "R-04"

    override val version = 1

    override fun evaluate(app: InstalledApp, source: InstallSource, scannedAt: Instant): Finding? {
        if (!app.isOn(SpecialAccess.NOTIFICATION_ACCESS) || app.isHighRiskCombination(source)) return null
        val evidence = listOfNotNull(AppEvidence(app, source, scannedAt).notificationAccess)
        val text = explanation(this, app, WHY_CAPABILITY, listOf(UserAction.NOTIFICATION_ACCESS_SETTINGS))
        return informational(this, app, evidence, text, scannedAt)
    }
}

/** R-05: an active device admin that is not pre-installed, unless R-01 already reports it. */
internal object R05 : AppSecurityRule {
    override val id = "R-05"

    override val version = 1

    override fun evaluate(app: InstalledApp, source: InstallSource, scannedAt: Instant): Finding? {
        val applies = !app.preinstalled && app.isOn(SpecialAccess.DEVICE_ADMIN) && !app.isHighRiskCombination(source)
        if (!applies) return null
        val evidence = listOfNotNull(AppEvidence(app, source, scannedAt).deviceAdmin)
        val text = explanation(this, app, WHY_CAPABILITY, listOf(UserAction.APP_INFO))
        return informational(this, app, evidence, text, scannedAt)
    }
}

/** R-06: built for an Android version older than Android 6 (target SDK below 23, OD-055), not pre-installed. */
internal object R06 : AppSecurityRule {
    override val id = "R-06"

    override val version = 1

    override fun evaluate(app: InstalledApp, source: InstallSource, scannedAt: Instant): Finding? {
        if (app.preinstalled || app.targetSdk >= AppSecurityRules.OLD_TARGET_SDK_BELOW) return null
        val sdk = "targetSdk" to "${app.targetSdk}"
        val text = explanation(this, app, WHY_CAPABILITY, listOf(UserAction.APP_INFO), sdk)
        return informational(this, app, listOf(AppEvidence(app, source, scannedAt).targetSdk), text, scannedAt)
    }
}

/** R-07: allowed to install other apps, not pre-installed. Not evaluated when NetMeter cannot read it. */
internal object R07 : AppSecurityRule {
    override val id = "R-07"

    override val version = 1

    override fun evaluate(app: InstalledApp, source: InstallSource, scannedAt: Instant): Finding? {
        if (app.preinstalled || !app.isOn(SpecialAccess.INSTALL_UNKNOWN_APPS)) return null
        val evidence = listOfNotNull(AppEvidence(app, source, scannedAt).installUnknownApps)
        val text = explanation(this, app, WHY_CAPABILITY, listOf(UserAction.INSTALL_UNKNOWN_APPS_SETTINGS))
        return informational(this, app, evidence, text, scannedAt)
    }
}

/** R-08: a debuggable (test) build, not pre-installed. */
internal object R08 : AppSecurityRule {
    override val id = "R-08"

    override val version = 1

    override fun evaluate(app: InstalledApp, source: InstallSource, scannedAt: Instant): Finding? {
        if (app.preinstalled || !app.debuggable) return null
        val text = explanation(this, app, WHY_CAPABILITY, listOf(UserAction.APP_INFO))
        return informational(this, app, listOf(AppEvidence(app, source, scannedAt).debuggable), text, scannedAt)
    }
}

/** R-09: the app declares itself a monitoring tool (`isMonitoringTool` in `<application>`, probe P14). */
internal object R09 : AppSecurityRule {
    override val id = "R-09"

    override val version = 1

    override fun evaluate(app: InstalledApp, source: InstallSource, scannedAt: Instant): Finding? {
        val value = app.monitoringTool?.takeIf { it.isNotBlank() } ?: return null
        val evidence = listOfNotNull(AppEvidence(app, source, scannedAt).monitoringTool)
        val text = explanation(this, app, WHY_CAPABILITY, listOf(UserAction.APP_INFO), "value" to value)
        return informational(this, app, evidence, text, scannedAt)
    }
}

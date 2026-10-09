package com.teckflame.netmeter.core.domain.appsecurity

import com.teckflame.netmeter.core.domain.model.appsecurity.InstallSource
import com.teckflame.netmeter.core.domain.model.appsecurity.InstallSourceCategory
import com.teckflame.netmeter.core.domain.model.appsecurity.InstalledApp
import com.teckflame.netmeter.core.domain.model.appsecurity.InstallerInfo
import com.teckflame.netmeter.core.domain.model.appsecurity.PackageSource

/**
 * Install-source categories (OD-053, V0.5 Plan §4.1), decided in this order:
 * 1. [InstallSourceCategory.PREINSTALLED_OR_OEM]: the app itself is pre-installed.
 * 2. [InstallSourceCategory.WEB_APP]: a web app (`org.chromium.webapk.*`) or installed by a browser on [BROWSERS].
 * 3. [InstallSourceCategory.APP_STORE]: installed by a store on [APP_STORES].
 * 4. [InstallSourceCategory.RESTORED]: installed by a backup or transfer app on [RESTORE_APPS]; also when the app
 *    was originally sideloaded, because the original source is unknown.
 * 5. [InstallSourceCategory.SIDELOADED]: the package installer, adb (initiated by the shell), a local or downloaded
 *    file, or an installer that is a visible, user-installed app.
 * 6. [InstallSourceCategory.PREINSTALLED_OR_OEM]: an installer that is itself pre-installed (phone maker, carrier).
 * 7. [InstallSourceCategory.UNKNOWN]: anything else, including no installer, a hidden installer, or a package source
 *    of "store" without a visible store. **Ambiguous input is UNKNOWN, never SIDELOADED, never APP_STORE.**
 *
 * The lists are part of rule-set version 1; changing them changes the rule-set version.
 */
object InstallSourceClassifier {
    /** Google Play, Galaxy Store, Amazon Appstore, AppGallery, F-Droid. */
    val APP_STORES = setOf(
        "com.android.vending",
        "com.sec.android.app.samsungapps",
        "com.amazon.venezia",
        "com.huawei.appmarket",
        "org.fdroid.fdroid",
    )

    /** Samsung Smart Switch, Google's restore after setup. */
    val RESTORE_APPS = setOf("com.sec.android.easyMover", "com.google.android.apps.restore")

    /** Browsers that install web apps (Chrome, Chrome Beta, Samsung Internet, Edge, Firefox). */
    val BROWSERS = setOf(
        "com.android.chrome",
        "com.chrome.beta",
        "com.sec.android.app.sbrowser",
        "com.microsoft.emmx",
        "org.mozilla.firefox",
    )

    /** Android's package installer (install from a file). */
    val PACKAGE_INSTALLERS = setOf("com.google.android.packageinstaller", "com.android.packageinstaller")

    /** `adb install` is initiated by the shell. */
    const val SHELL = "com.android.shell"

    /** Package-name prefix of web apps installed by Chromium-based browsers (WebAPK). */
    const val WEB_APK_PREFIX = "org.chromium.webapk."

    fun classify(app: InstalledApp): InstallSource = classify(app.packageName, app.preinstalled, app.installer)

    fun classify(packageName: String, preinstalled: Boolean, installer: InstallerInfo): InstallSource {
        val by = installer.installingPackage
        return InstallSource(category(packageName, preinstalled, installer), by)
    }

    private fun category(packageName: String, preinstalled: Boolean, installer: InstallerInfo) = when {
        preinstalled -> InstallSourceCategory.PREINSTALLED_OR_OEM

        packageName.startsWith(WEB_APK_PREFIX) || installer.installingPackage in BROWSERS ->
            InstallSourceCategory.WEB_APP

        installer.installingPackage in APP_STORES -> InstallSourceCategory.APP_STORE

        installer.installingPackage in RESTORE_APPS -> InstallSourceCategory.RESTORED

        isSideloaded(installer) -> InstallSourceCategory.SIDELOADED

        installer.installingPackage != null && installer.installerPreinstalled == true ->
            InstallSourceCategory.PREINSTALLED_OR_OEM

        else -> InstallSourceCategory.UNKNOWN
    }

    /** Only clear signs of an install from a file or another app; nothing ambiguous. */
    private fun isSideloaded(installer: InstallerInfo): Boolean = installer.installingPackage in PACKAGE_INSTALLERS ||
        installer.installingPackage == SHELL ||
        installer.initiatingPackage == SHELL ||
        installer.packageSource == PackageSource.LOCAL_FILE ||
        installer.packageSource == PackageSource.DOWNLOADED_FILE ||
        (installer.installingPackage != null && installer.installerPreinstalled == false)
}

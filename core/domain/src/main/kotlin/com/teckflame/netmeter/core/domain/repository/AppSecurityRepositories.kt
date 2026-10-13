package com.teckflame.netmeter.core.domain.repository

import com.teckflame.netmeter.core.domain.model.appsecurity.AppInventory
import com.teckflame.netmeter.core.domain.model.appsecurity.FindingMark
import com.teckflame.netmeter.core.domain.model.appsecurity.InstalledApp

/**
 * The installed apps NetMeter can see (FR-APPSEC-001, -002; ADR-0015), read on demand at each scan; implemented in
 * `:core:data` (V0.5 build step 8). Nothing is cached between scans, logged, or stored (PRIV-CTRL-014).
 */
interface InstalledAppsRepository {
    /** NetMeter's own package name: no rule is evaluated for it (developer builds are installed by adb). */
    val ownPackageName: String

    /**
     * Apps visible through NetMeter's `<queries>`, with the fields of the V0.5 Plan §2. A special access Android does
     * not let NetMeter read is `NOT_AVAILABLE`, never guessed. Throws if the package list itself cannot be read.
     * Android's core components (UID below 10 000) may be included; [inventory] separates them.
     */
    suspend fun installedApps(): List<InstalledApp>

    /**
     * What the scan uses (V0.5 step 13b, RISK-050): the visible apps without Android's core components, and how many
     * core components were left out. The default separates them from [installedApps]; the data layer overrides it
     * to leave core components out **before** their per-package reads, which gives the same result faster, and
     * reports the package list's names and the apps it couldn't read fully (V0.7 step 11c).
     */
    suspend fun inventory(): AppInventory {
        val all = installedApps()
        val (core, apps) = all.partition { it.isCoreComponent }
        return AppInventory(apps, core.size, listedPackages = all.map { it.packageName }.toSet())
    }
}

/**
 * The user's "reviewed" / "dismissed" marks (OD-046), the only app-security data NetMeter stores; Room in a later
 * build step. Delete all removes them (FR-APP-005).
 */
interface FindingMarkRepository {
    suspend fun marks(): List<FindingMark>

    /** Stores [mark], replacing any mark for the same finding. */
    suspend fun save(mark: FindingMark)

    suspend fun remove(findingIds: Collection<String>)

    /** "Reset reviewed findings" and delete all. */
    suspend fun removeAll()
}

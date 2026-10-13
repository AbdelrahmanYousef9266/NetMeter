package com.teckflame.netmeter.core.testing.repository

import com.teckflame.netmeter.core.domain.model.appsecurity.AppInventory
import com.teckflame.netmeter.core.domain.model.appsecurity.FindingMark
import com.teckflame.netmeter.core.domain.model.appsecurity.InstalledApp
import com.teckflame.netmeter.core.domain.repository.FindingMarkRepository
import com.teckflame.netmeter.core.domain.repository.InstalledAppsRepository
import com.teckflame.netmeter.core.testing.appsecurity.AppSecurityTestData

/**
 * In-memory [InstalledAppsRepository]: tests set [apps]; [scans] counts reads (each scan reads again). V0.7 step 11c:
 * [listedWithoutInfo] are packages in the package list without package information at that moment (not in [apps]),
 * [readFailures] apps of [apps] whose access read failed in this scan.
 */
class FakeInstalledAppsRepository(
    var apps: List<InstalledApp> = emptyList(),
    override val ownPackageName: String = AppSecurityTestData.NETMETER,
) : InstalledAppsRepository {
    /** When set, the next read throws it, the way an unreadable package list would. */
    var failNextRead: Throwable? = null

    var listedWithoutInfo: Set<String> = emptySet()

    var readFailures: Set<String> = emptySet()

    var scans = 0
        private set

    override suspend fun inventory(): AppInventory {
        val all = installedApps()
        val (core, visible) = all.partition { it.isCoreComponent }
        return AppInventory(
            apps = visible,
            coreComponentsLeftOut = core.size,
            listedPackages = all.map { it.packageName }.toSet() + listedWithoutInfo,
            incompletePackages = listedWithoutInfo + readFailures,
        )
    }

    override suspend fun installedApps(): List<InstalledApp> {
        scans++
        failNextRead?.let {
            failNextRead = null
            throw it
        }
        return apps
    }
}

/** In-memory [FindingMarkRepository] with the Room contract: one mark per finding id. */
class FakeFindingMarkRepository(initial: List<FindingMark> = emptyList()) : FindingMarkRepository {
    private val stored = initial.associateBy { it.findingId }.toMutableMap()

    /** Stored marks, by finding id. */
    val current: Map<String, FindingMark> get() = stored.toMap()

    override suspend fun marks(): List<FindingMark> = stored.values.toList()

    override suspend fun save(mark: FindingMark) {
        stored[mark.findingId] = mark
    }

    override suspend fun remove(findingIds: Collection<String>) {
        findingIds.forEach { stored.remove(it) }
    }

    override suspend fun removeAll() {
        stored.clear()
    }
}

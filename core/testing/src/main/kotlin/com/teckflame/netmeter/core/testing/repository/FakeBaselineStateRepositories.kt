package com.teckflame.netmeter.core.testing.repository

import com.teckflame.netmeter.core.domain.model.baseline.BaselineAnchor
import com.teckflame.netmeter.core.domain.repository.AlertsVisitRepository
import com.teckflame.netmeter.core.domain.repository.BaselineAnchorRepository
import com.teckflame.netmeter.core.domain.repository.HistorySettingsRepository
import com.teckflame.netmeter.core.domain.repository.SeenFindingRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import java.time.Instant

/** In-memory [BaselineAnchorRepository] (V0.9, schema 4): one anchor per package, a save replaces it. */
class FakeBaselineAnchorRepository(initial: List<BaselineAnchor> = emptyList()) : BaselineAnchorRepository {
    private val stored = initial.associateBy { it.packageName }.toSortedMap()

    val current: List<BaselineAnchor> get() = stored.values.toList()

    override suspend fun anchors(): List<BaselineAnchor> = current

    /** How many [save] calls were made (a scan writes its anchors in one). */
    var saves = 0
        private set

    override suspend fun save(anchors: Collection<BaselineAnchor>) {
        saves++
        anchors.forEach { stored[it.packageName] = it }
    }

    override suspend fun remove(packageNames: Collection<String>) {
        packageNames.forEach { stored.remove(it) }
    }

    fun clear() = stored.clear()
}

/** In-memory [SeenFindingRepository] (V0.9, schema 4): an id already stored keeps its first-seen time. */
class FakeSeenFindingRepository(initial: Map<String, Instant> = emptyMap()) : SeenFindingRepository {
    private val stored = initial.toSortedMap()

    val current: Map<String, Instant> get() = stored.toMap()

    override suspend fun firstSeen(): Map<String, Instant> = current

    override suspend fun add(firstSeen: Map<String, Instant>) {
        firstSeen.forEach { (id, at) -> stored.putIfAbsent(id, at) }
    }

    override suspend fun remove(findingIds: Collection<String>) {
        findingIds.forEach { stored.remove(it) }
    }

    fun clear() = stored.clear()
}

/** [AlertsVisitRepository] over a settings fake, as the data layer keeps it in the settings DataStore. */
class FakeAlertsVisitRepository(private val settings: HistorySettingsRepository = FakeHistorySettingsRepository()) :
    AlertsVisitRepository {
    override suspend fun lastVisit(): Instant? = settings.current().alertsLastVisit

    override fun lastVisits(): Flow<Instant?> = settings.settings().map { it.alertsLastVisit }.distinctUntilChanged()

    override suspend fun setLastVisit(at: Instant) = settings.update { it.copy(alertsLastVisit = at) }
}

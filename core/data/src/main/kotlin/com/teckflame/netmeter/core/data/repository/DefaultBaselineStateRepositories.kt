package com.teckflame.netmeter.core.data.repository

import com.teckflame.netmeter.core.database.BaselineAnchorEntity
import com.teckflame.netmeter.core.database.BaselineStateDao
import com.teckflame.netmeter.core.database.SeenFindingEntity
import com.teckflame.netmeter.core.domain.dispatcher.IoDispatcher
import com.teckflame.netmeter.core.domain.model.baseline.AnchorReason
import com.teckflame.netmeter.core.domain.model.baseline.BaselineAnchor
import com.teckflame.netmeter.core.domain.model.history.AppKey
import com.teckflame.netmeter.core.domain.repository.AlertsVisitRepository
import com.teckflame.netmeter.core.domain.repository.BaselineAnchorRepository
import com.teckflame.netmeter.core.domain.repository.HistorySettingsRepository
import com.teckflame.netmeter.core.domain.repository.SeenFindingRepository
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.LocalDate
import java.util.Locale
import javax.inject.Inject

/**
 * The baseline anchors in Room (schema 4, OD-093), keyed by the history's app key (`pkg:<package name>`). A row this
 * version cannot read back (another key format, an unknown reason) is ignored, so it can never move a baseline.
 * Nothing is logged.
 */
internal class DefaultBaselineAnchorRepository @Inject constructor(
    private val dao: BaselineStateDao,
    @param:IoDispatcher private val ioDispatcher: CoroutineDispatcher,
) : BaselineAnchorRepository {
    override suspend fun anchors(): List<BaselineAnchor> = withContext(ioDispatcher) {
        dao.anchors().mapNotNull { row ->
            val name = HistoryMappers.packageName(row.appKey)
            val reason = AnchorReason.entries.firstOrNull { it.stored() == row.reason }
            if (name == null || reason == null) {
                null
            } else {
                BaselineAnchor(name, LocalDate.ofEpochDay(row.anchorDay), row.signerDigest, reason)
            }
        }
    }

    override suspend fun save(anchors: Collection<BaselineAnchor>) = withContext(ioDispatcher) {
        dao.saveAnchors(
            anchors.map { anchor ->
                BaselineAnchorEntity(
                    appKey = HistoryMappers.appKey(AppKey.Package(anchor.packageName)),
                    anchorDay = anchor.day.toEpochDay(),
                    signerDigest = anchor.signerDigest,
                    reason = anchor.reason.stored(),
                )
            },
        )
    }

    override suspend fun remove(packageNames: Collection<String>) = withContext(ioDispatcher) {
        // SQLite limits the number of bound parameters; chunks keep any number safe.
        packageNames.distinct().map { HistoryMappers.appKey(AppKey.Package(it)) }
            .chunked(MAX_IDS_PER_DELETE).forEach { dao.removeAnchors(it) }
    }

    /** `first`, `reset`, `signer` (OD-093). */
    private fun AnchorReason.stored(): String = name.lowercase(Locale.ROOT)
}

/** The digest's first-seen times in Room (schema 4, OD-096), keyed by finding id. Nothing is logged. */
internal class DefaultSeenFindingRepository @Inject constructor(
    private val dao: BaselineStateDao,
    @param:IoDispatcher private val ioDispatcher: CoroutineDispatcher,
) : SeenFindingRepository {
    override suspend fun firstSeen(): Map<String, Instant> = withContext(ioDispatcher) {
        dao.seen().associate { it.findingId to Instant.ofEpochMilli(it.firstSeen) }
    }

    override suspend fun add(firstSeen: Map<String, Instant>) = withContext(ioDispatcher) {
        dao.addSeen(firstSeen.map { (id, at) -> SeenFindingEntity(id, at.toEpochMilli()) })
    }

    override suspend fun remove(findingIds: Collection<String>) = withContext(ioDispatcher) {
        findingIds.distinct().chunked(MAX_IDS_PER_DELETE).forEach { dao.removeSeen(it) }
    }
}

/**
 * The last visit of Security Alerts (OD-096), the value `alerts_last_visit_epoch_millis` of the one settings
 * DataStore ([SettingsDataStoreHolder]), read and written through [HistorySettingsRepository] like every setting.
 */
internal class DefaultAlertsVisitRepository @Inject constructor(private val settings: HistorySettingsRepository) :
    AlertsVisitRepository {
    override suspend fun lastVisit(): Instant? = settings.current().alertsLastVisit

    override fun lastVisits(): Flow<Instant?> = settings.settings().map { it.alertsLastVisit }.distinctUntilChanged()

    override suspend fun setLastVisit(at: Instant) = settings.update { it.copy(alertsLastVisit = at) }
}

private const val MAX_IDS_PER_DELETE = 500

package com.teckflame.netmeter.core.data.repository

import com.teckflame.netmeter.core.database.AppDailyUsageEntity
import com.teckflame.netmeter.core.database.BaselineDao
import com.teckflame.netmeter.core.database.BaselineStateDao
import com.teckflame.netmeter.core.database.DeviceDailyUsageEntity
import com.teckflame.netmeter.core.database.HistoryDao
import com.teckflame.netmeter.core.database.NetMeterDatabase
import com.teckflame.netmeter.core.domain.dispatcher.IoDispatcher
import com.teckflame.netmeter.core.domain.model.baseline.AppDaySent
import com.teckflame.netmeter.core.domain.model.history.AppCategory
import com.teckflame.netmeter.core.domain.model.history.AppKey
import com.teckflame.netmeter.core.domain.model.history.DailyAppUsage
import com.teckflame.netmeter.core.domain.model.history.DailyDeviceUsage
import com.teckflame.netmeter.core.domain.model.history.DayRecord
import com.teckflame.netmeter.core.domain.model.traffic.ByteCounts
import com.teckflame.netmeter.core.domain.model.traffic.UsageNetwork
import com.teckflame.netmeter.core.domain.repository.UsageHistoryRepository
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.util.concurrent.atomic.AtomicBoolean
import javax.inject.Inject

/**
 * [UsageHistoryRepository] over Room (`:core:database`, ADR-0014). Every call runs on the I/O dispatcher (Room also
 * runs its queries there). Nothing is logged (OD-038).
 */
internal class DefaultUsageHistoryRepository @Inject constructor(
    private val database: NetMeterDatabase,
    private val dao: HistoryDao,
    private val baselineDao: BaselineDao,
    private val baselineStateDao: BaselineStateDao,
    @param:IoDispatcher private val ioDispatcher: CoroutineDispatcher,
) : UsageHistoryRepository {
    override suspend fun replaceDay(record: DayRecord) = withContext(ioDispatcher) {
        val day = record.day.toEpochDay()
        dao.replaceDay(day, record.apps.map(HistoryMappers::toEntity), record.device.map(HistoryMappers::toEntity))
    }

    // True at process start, so the first purge also finishes an erase that an earlier process could not finish.
    private val erasePending = AtomicBoolean(true)

    /**
     * Retention purge (PRIV-CTRL-005): deletes the rows (secure_delete overwrites them with zeros), then truncates
     * the WAL so no earlier version of them stays in `-wal`. A truncation blocked by a reader never undoes the purge;
     * it is retried at the next purge (the next open, and once at every process start).
     */
    override suspend fun deleteBefore(day: LocalDate) = withContext(ioDispatcher) {
        val deleted = dao.deleteBefore(day.toEpochDay())
        if (deleted > 0 || erasePending.get()) erasePending.set(!database.truncateWal())
    }

    /**
     * Deletes every row, then erases the deleted data from the files (VACUUM, WAL truncated to 0 bytes). V0.9: the
     * baseline anchors and first-seen times (schema 4) are deleted with it, before the erase. Interrupted between the
     * two deletes, the remaining rows go at the next Delete all (the cutoff is already written, OD-037).
     */
    override suspend fun deleteAll() = withContext(ioDispatcher) {
        dao.deleteAll()
        baselineStateDao.deleteAll()
        database.eraseDeletedData()
    }

    override suspend fun appUsage(from: LocalDate, toExclusive: LocalDate): List<DailyAppUsage> =
        withContext(ioDispatcher) {
            dao.appUsage(from.toEpochDay(), toExclusive.toEpochDay()).mapNotNull(HistoryMappers::toDomain)
        }

    override suspend fun deviceUsage(from: LocalDate, toExclusive: LocalDate): List<DailyDeviceUsage> =
        withContext(ioDispatcher) {
            dao.deviceUsage(from.toEpochDay(), toExclusive.toEpochDay()).mapNotNull(HistoryMappers::toDomain)
        }

    override fun firstStoredDay(): Flow<LocalDate?> =
        dao.firstDay().map { day -> day?.let(LocalDate::ofEpochDay) }.flowOn(ioDispatcher)

    /** V0.9: one grouped query (summed over networks, package rows only); a key that cannot be read back is skipped. */
    override suspend fun backgroundSentPerDay(from: LocalDate, toExclusive: LocalDate): List<AppDaySent> =
        withContext(ioDispatcher) {
            baselineDao.backgroundSentPerDay(from.toEpochDay(), toExclusive.toEpochDay()).mapNotNull { row ->
                HistoryMappers.packageName(row.appKey)?.let { AppDaySent(it, row.day, row.sent) }
            }
        }

    override suspend fun firstStoredDayPerApp(toExclusive: LocalDate): Map<String, Long> = withContext(ioDispatcher) {
        baselineDao.firstDayPerApp(toExclusive.toEpochDay())
            .mapNotNull { row -> HistoryMappers.packageName(row.appKey)?.let { it to row.firstDay } }
            .toMap()
    }
}

/**
 * Mapping between stored rows and domain history. App keys are stored as `pkg:<package name>` or
 * `cat:<category>`; networks as 0 Wi-Fi, 1 mobile data. A row that cannot be read back (unknown key prefix,
 * category, or network) is skipped rather than shown wrongly.
 */
internal object HistoryMappers {
    private const val PACKAGE_PREFIX = "pkg:"
    private const val CATEGORY_PREFIX = "cat:"
    private const val WIFI = 0
    private const val MOBILE = 1

    fun appKey(key: AppKey): String = when (key) {
        is AppKey.Package -> PACKAGE_PREFIX + key.packageName
        is AppKey.Category -> CATEGORY_PREFIX + key.category.name
    }

    fun appKey(stored: String): AppKey? = when {
        stored.startsWith(PACKAGE_PREFIX) ->
            stored.removePrefix(PACKAGE_PREFIX).takeIf { it.isNotEmpty() }?.let(AppKey::Package)

        stored.startsWith(CATEGORY_PREFIX) ->
            AppCategory.entries.firstOrNull { it.name == stored.removePrefix(CATEGORY_PREFIX) }?.let(AppKey::Category)

        else -> null
    }

    /** The package name of a stored `pkg:` key, or null for a category or an unreadable key. */
    fun packageName(stored: String): String? = (appKey(stored) as? AppKey.Package)?.packageName

    fun network(network: UsageNetwork): Int = when (network) {
        UsageNetwork.WIFI -> WIFI
        UsageNetwork.MOBILE -> MOBILE
    }

    fun network(stored: Int): UsageNetwork? = when (stored) {
        WIFI -> UsageNetwork.WIFI
        MOBILE -> UsageNetwork.MOBILE
        else -> null
    }

    fun toEntity(row: DailyAppUsage) = AppDailyUsageEntity(
        day = row.day.toEpochDay(),
        appKey = appKey(row.app),
        network = network(row.network),
        foregroundReceived = row.foreground.downloadBytes,
        foregroundSent = row.foreground.uploadBytes,
        backgroundReceived = row.background.downloadBytes,
        backgroundSent = row.background.uploadBytes,
    )

    fun toEntity(row: DailyDeviceUsage) = DeviceDailyUsageEntity(
        day = row.day.toEpochDay(),
        network = network(row.network),
        received = row.bytes.downloadBytes,
        sent = row.bytes.uploadBytes,
    )

    fun toDomain(row: AppDailyUsageEntity): DailyAppUsage? {
        val key = appKey(row.appKey)
        val network = network(row.network)
        return if (key == null || network == null) {
            null
        } else {
            DailyAppUsage(
                day = LocalDate.ofEpochDay(row.day),
                app = key,
                network = network,
                foreground = ByteCounts(row.foregroundReceived, row.foregroundSent),
                background = ByteCounts(row.backgroundReceived, row.backgroundSent),
            )
        }
    }

    fun toDomain(row: DeviceDailyUsageEntity): DailyDeviceUsage? = network(row.network)?.let { network ->
        DailyDeviceUsage(LocalDate.ofEpochDay(row.day), network, ByteCounts(row.received, row.sent))
    }
}

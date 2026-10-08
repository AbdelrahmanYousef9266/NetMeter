package com.teckflame.netmeter.core.database

import android.content.Context
import androidx.room3.Database
import androidx.room3.Room
import androidx.room3.RoomDatabase
import androidx.room3.migration.Migration
import androidx.room3.useWriterConnection
import androidx.sqlite.driver.AndroidSQLiteDriver
import kotlinx.coroutines.delay
import kotlin.coroutines.CoroutineContext

/**
 * NetMeter's database (CMP-DATABASE, ADR-0014): the file [NAME] in the app's private `databases/` directory
 * (credential-encrypted storage, excluded from backup and device transfer, PRIV-CTRL-003), with SQLite's `-wal` and
 * `-shm` files next to it. Android's framework SQLite through [AndroidSQLiteDriver]; no native library.
 *
 * Schema rules (Testing Strategy §8): schemas are exported to `core/database/schemas/` and committed; each version
 * adds a migration to [MIGRATIONS] with a migration test; no destructive migration (PRIV-CTRL-013); never
 * multi-instance invalidation (SEC-CTRL-018).
 */
@Database(
    entities = [AppDailyUsageEntity::class, DeviceDailyUsageEntity::class],
    version = NetMeterDatabase.VERSION,
    exportSchema = true,
)
abstract class NetMeterDatabase : RoomDatabase() {
    abstract fun historyDao(): HistoryDao

    /**
     * After delete all (FR-APP-005, PRIV-CTRL-005, OD-037): leaves no deleted data in the files. `VACUUM` rebuilds
     * the database without the freed pages; `PRAGMA wal_checkpoint(TRUNCATE)` then copies everything into
     * [NAME] and truncates the `-wal` file to 0 bytes. The files themselves remain. Runs on the writer connection,
     * outside any transaction (`VACUUM` cannot run inside one). A checkpoint that a reader blocks is retried;
     * if it stays blocked, this throws and delete all reports a failure.
     */
    suspend fun eraseDeletedData() {
        useWriterConnection { connection ->
            connection.usePrepared("VACUUM") { it.step() }
            repeat(CHECKPOINT_ATTEMPTS) { attempt ->
                // Result row: busy (1 if a reader blocked it), WAL frames, frames checkpointed.
                val busy = connection.usePrepared("PRAGMA wal_checkpoint(TRUNCATE)") {
                    it.step()
                    it.getLong(0) != 0L
                }
                if (!busy) return@useWriterConnection
                if (attempt < CHECKPOINT_ATTEMPTS - 1) delay(CHECKPOINT_RETRY_MILLIS)
            }
            error("The WAL checkpoint stayed blocked")
        }
    }

    companion object {
        /** The database file name, in `Context.getDatabasePath`. */
        const val NAME = "netmeter.db"

        /** The current schema version; `schemas/.../<VERSION>.json` must exist and be committed. */
        const val VERSION = 1

        private const val CHECKPOINT_ATTEMPTS = 5
        private const val CHECKPOINT_RETRY_MILLIS = 50L

        /** Every migration, oldest first. Version 1 has none. */
        val MIGRATIONS: List<Migration> = emptyList()

        /**
         * Builds the database. [queryContext] is where Room runs every query and transaction (the I/O dispatcher),
         * so callers on the main thread only suspend. [name] is [NAME] in the app; tests may use their own file.
         */
        fun build(context: Context, queryContext: CoroutineContext, name: String = NAME): NetMeterDatabase =
            Room.databaseBuilder<NetMeterDatabase>(context, name)
                .setDriver(AndroidSQLiteDriver())
                .setQueryCoroutineContext(queryContext)
                .addMigrations(*MIGRATIONS.toTypedArray())
                .build()
    }
}

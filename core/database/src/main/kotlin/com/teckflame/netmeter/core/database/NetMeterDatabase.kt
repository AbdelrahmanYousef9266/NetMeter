package com.teckflame.netmeter.core.database

import android.content.Context
import androidx.room3.Database
import androidx.room3.Room
import androidx.room3.RoomDatabase
import androidx.room3.migration.Migration
import androidx.room3.useWriterConnection
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.driver.AndroidSQLiteDriver
import androidx.sqlite.execSQL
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
     * the database without the freed pages; [truncateWal] then copies everything into [NAME] and truncates the
     * `-wal` file to 0 bytes. The files themselves remain. Runs on the writer connection, outside any transaction
     * (`VACUUM` cannot run inside one). If the checkpoint stays blocked, this throws and delete all reports a failure.
     */
    suspend fun eraseDeletedData() {
        useWriterConnection { connection -> connection.usePrepared("VACUUM") { it.step() } }
        check(truncateWal()) { "The WAL checkpoint stayed blocked" }
    }

    /**
     * `PRAGMA wal_checkpoint(TRUNCATE)`: copies every page in the write-ahead log into [NAME] and truncates the
     * `-wal` file to 0 bytes, so earlier versions of changed or deleted rows are gone from it (PRIV-CTRL-005).
     * A checkpoint that a reader blocks is retried; returns false if it stayed blocked (nothing is lost: the data
     * stays committed, only the erase is incomplete).
     */
    suspend fun truncateWal(): Boolean = useWriterConnection { connection ->
        repeat(CHECKPOINT_ATTEMPTS) { attempt ->
            // Result row: busy (1 if a reader blocked it), WAL frames, frames checkpointed.
            val busy = connection.usePrepared("PRAGMA wal_checkpoint(TRUNCATE)") {
                it.step()
                it.getLong(0) != 0L
            }
            if (!busy) return@useWriterConnection true
            if (attempt < CHECKPOINT_ATTEMPTS - 1) delay(CHECKPOINT_RETRY_MILLIS)
        }
        false
    }

    companion object {
        /** The database file name, in `Context.getDatabasePath`. */
        const val NAME = "netmeter.db"

        /** The current schema version; `schemas/.../<VERSION>.json` must exist and be committed. */
        const val VERSION = 1

        private const val CHECKPOINT_ATTEMPTS = 5
        private const val CHECKPOINT_RETRY_MILLIS = 50L

        /**
         * PRIV-CTRL-005: `PRAGMA secure_delete = ON` when the database opens, so SQLite overwrites deleted rows and
         * freed pages with zeros instead of leaving them in the file. With [AndroidSQLiteDriver], Room opens exactly
         * one connection (the driver has its own pool), and every write runs on Android's primary connection,
         * where this setting is made; `DeleteAllErasesDataTest` reads it back through the writer connection.
         */
        private val SecureDelete = object : Callback() {
            override suspend fun onOpen(connection: SQLiteConnection) {
                connection.execSQL("PRAGMA secure_delete = ON")
            }
        }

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
                .addCallback(SecureDelete)
                .build()
    }
}

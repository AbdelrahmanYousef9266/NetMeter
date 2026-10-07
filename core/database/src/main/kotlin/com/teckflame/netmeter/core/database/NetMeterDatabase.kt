package com.teckflame.netmeter.core.database

import android.content.Context
import androidx.room3.Database
import androidx.room3.Room
import androidx.room3.RoomDatabase
import androidx.room3.migration.Migration
import androidx.sqlite.driver.AndroidSQLiteDriver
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

    companion object {
        /** The database file name, in `Context.getDatabasePath`. */
        const val NAME = "netmeter.db"

        /** The current schema version; `schemas/.../<VERSION>.json` must exist and be committed. */
        const val VERSION = 1

        /** Every migration, oldest first. Version 1 has none. */
        val MIGRATIONS: List<Migration> = emptyList()

        /**
         * Builds the database. [queryContext] is where Room runs every query and transaction (the I/O dispatcher),
         * so callers on the main thread only suspend.
         */
        fun build(context: Context, queryContext: CoroutineContext): NetMeterDatabase =
            Room.databaseBuilder<NetMeterDatabase>(context, NAME)
                .setDriver(AndroidSQLiteDriver())
                .setQueryCoroutineContext(queryContext)
                .addMigrations(*MIGRATIONS.toTypedArray())
                .build()
    }
}

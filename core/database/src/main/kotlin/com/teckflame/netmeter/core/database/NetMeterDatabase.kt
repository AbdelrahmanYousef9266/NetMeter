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
    entities = [
        AppDailyUsageEntity::class,
        DeviceDailyUsageEntity::class,
        FindingMarkEntity::class,
        BaselineAnchorEntity::class,
        SeenFindingEntity::class,
    ],
    version = NetMeterDatabase.VERSION,
    exportSchema = true,
)
abstract class NetMeterDatabase : RoomDatabase() {
    abstract fun historyDao(): HistoryDao

    /** V0.9: the baseline's read-only queries over the history tables (no schema change). */
    abstract fun baselineDao(): BaselineDao

    /** Finding marks (schema version 2, OD-046; two columns added in version 3, OD-071). */
    abstract fun findingMarkDao(): FindingMarkDao

    /** Baseline anchors and first-seen times (schema version 4, V0.9, OD-093, OD-096). */
    abstract fun baselineStateDao(): BaselineStateDao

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

        /**
         * The current schema version; `schemas/.../<VERSION>.json` must exist and be committed. Version 2 (V0.5)
         * adds the finding-marks table ([MIGRATION_1_2]); version 3 (V0.7) adds two columns to it ([MIGRATION_2_3]);
         * version 4 (V0.9) adds `baseline_anchor` and `seen_finding` ([MIGRATION_3_4]).
         */
        const val VERSION = 5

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

        /**
         * 1 → 2 (V0.5, OD-046): adds the empty `finding_acknowledgement` table; the history tables are not touched.
         * Hand-written, so the change is reviewed in code; the SQL is the one Room exports in `schemas/.../2.json`
         * (`DatabaseMigrationTest` validates the result against it).
         */
        val MIGRATION_1_2: Migration = object : Migration(1, 2) {
            override suspend fun migrate(connection: SQLiteConnection) {
                connection.execSQL(
                    "CREATE TABLE IF NOT EXISTS `finding_acknowledgement` (`finding_id` TEXT NOT NULL, " +
                        "`status` INTEGER NOT NULL, `signer_digest` TEXT NOT NULL, " +
                        "`evidence_fingerprint` TEXT NOT NULL, `marked_on` INTEGER NOT NULL, " +
                        "PRIMARY KEY(`finding_id`))",
                )
            }
        }

        /**
         * 2 → 3 (V0.7, OD-071, RISK-057): adds the nullable columns `classification` and `evidence_kinds` to
         * `finding_acknowledgement`. Additive only: no row and no other column changes, and every existing mark gets
         * null in both ("marked before V0.7": it keeps applying while its fingerprint matches; "what changed since
         * you marked it" is omitted for it). The history tables are not touched. SQL as in `schemas/.../3.json`.
         */
        val MIGRATION_2_3: Migration = object : Migration(2, 3) {
            override suspend fun migrate(connection: SQLiteConnection) {
                connection.execSQL("ALTER TABLE `finding_acknowledgement` ADD COLUMN `classification` TEXT")
                connection.execSQL("ALTER TABLE `finding_acknowledgement` ADD COLUMN `evidence_kinds` TEXT")
            }
        }

        /**
         * 3 → 4 (V0.9, OD-093, OD-096): adds the empty tables `baseline_anchor` and `seen_finding`. Additive only: no
         * existing table, column, or row changes. SQL as in `schemas/.../4.json`.
         */
        val MIGRATION_3_4: Migration = object : Migration(3, 4) {
            override suspend fun migrate(connection: SQLiteConnection) {
                connection.execSQL(
                    "CREATE TABLE IF NOT EXISTS `baseline_anchor` (`app_key` TEXT NOT NULL, " +
                        "`anchor_day` INTEGER NOT NULL, `signer_digest` TEXT, `reason` TEXT NOT NULL, " +
                        "PRIMARY KEY(`app_key`))",
                )
                connection.execSQL(
                    "CREATE TABLE IF NOT EXISTS `seen_finding` (`finding_id` TEXT NOT NULL, " +
                        "`first_seen_epoch_millis` INTEGER NOT NULL, PRIMARY KEY(`finding_id`))",
                )
            }
        }

        /** Every migration, oldest first. */
        val MIGRATIONS: List<Migration> = listOf(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4)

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

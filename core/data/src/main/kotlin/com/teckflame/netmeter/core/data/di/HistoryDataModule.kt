package com.teckflame.netmeter.core.data.di

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.preferencesDataStoreFile
import com.teckflame.netmeter.core.data.repository.DefaultHistorySettingsRepository
import com.teckflame.netmeter.core.data.repository.DefaultUiHintsRepository
import com.teckflame.netmeter.core.data.repository.DefaultUsageHistoryRepository
import com.teckflame.netmeter.core.data.repository.SettingsDataStoreHolder
import com.teckflame.netmeter.core.data.repository.WalTruncation
import com.teckflame.netmeter.core.data.repository.createHistorySettingsDataStore
import com.teckflame.netmeter.core.database.BaselineDao
import com.teckflame.netmeter.core.database.BaselineStateDao
import com.teckflame.netmeter.core.database.FindingMarkDao
import com.teckflame.netmeter.core.database.HistoryDao
import com.teckflame.netmeter.core.database.NetMeterDatabase
import com.teckflame.netmeter.core.domain.dispatcher.IoDispatcher
import com.teckflame.netmeter.core.domain.repository.HistorySettingsRepository
import com.teckflame.netmeter.core.domain.repository.UiHintsRepository
import com.teckflame.netmeter.core.domain.repository.UsageHistoryRepository
import com.teckflame.netmeter.core.domain.time.Clock
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import javax.inject.Singleton

/**
 * V0.4 history and settings (ADR-0014): one Room database and one DataStore for the whole process. Neither opens
 * its file when created; the first query or read does, on the I/O dispatcher.
 */
@Module
@InstallIn(SingletonComponent::class)
internal abstract class HistoryDataModule {
    @Binds
    @Singleton
    abstract fun bindUsageHistoryRepository(repository: DefaultUsageHistoryRepository): UsageHistoryRepository

    @Binds
    @Singleton
    abstract fun bindHistorySettingsRepository(repository: DefaultHistorySettingsRepository): HistorySettingsRepository

    /** V0.96 (UX-06, UX-07): UI-only values in the same settings DataStore. */
    @Binds
    @Singleton
    abstract fun bindUiHintsRepository(repository: DefaultUiHintsRepository): UiHintsRepository

    companion object {
        @Provides
        @Singleton
        fun provideDatabase(
            @ApplicationContext context: Context,
            @IoDispatcher ioDispatcher: CoroutineDispatcher,
        ): NetMeterDatabase = NetMeterDatabase.build(context, ioDispatcher)

        @Provides
        fun provideHistoryDao(database: NetMeterDatabase): HistoryDao = database.historyDao()

        /** V0.9: the baseline's daily sums and first days, read from the same history tables. */
        @Provides
        fun provideBaselineDao(database: NetMeterDatabase): BaselineDao = database.baselineDao()

        /** V0.9 (schema 4): baseline anchors and first-seen times, in the same file, so Delete all erases them. */
        @Provides
        fun provideBaselineStateDao(database: NetMeterDatabase): BaselineStateDao = database.baselineStateDao()

        /** Finding marks (V0.5, OD-046): the same database file as the history, so Delete all erases both. */
        @Provides
        fun provideFindingMarkDao(database: NetMeterDatabase): FindingMarkDao = database.findingMarkDao()

        /** The WAL truncation after "Reset reviewed findings" (V0.5 step 9b, PRIV-CTRL-005). */
        @Provides
        fun provideWalTruncation(database: NetMeterDatabase): WalTruncation = WalTruncation { database.truncateWal() }

        /**
         * The only settings DataStore: two instances on one file would corrupt it. One per process
         * ([SettingsDataStoreHolder], V0.7 step 11d), also when Hilt builds the singleton component again (tests).
         */
        @Provides
        @Singleton
        fun provideSettingsDataStore(
            @ApplicationContext context: Context,
            @IoDispatcher ioDispatcher: CoroutineDispatcher,
            clock: Clock,
        ): DataStore<Preferences> {
            val file = context.preferencesDataStoreFile(DefaultHistorySettingsRepository.DATASTORE_NAME)
            return SettingsDataStoreHolder.getOrCreate(file) {
                val scope = CoroutineScope(SupervisorJob() + ioDispatcher)
                createHistorySettingsDataStore(scope = scope, now = clock::now) { file }
            }
        }
    }
}

package com.teckflame.netmeter.core.data.di

import com.teckflame.netmeter.core.data.repository.DefaultBackgroundHistorySource
import com.teckflame.netmeter.core.data.repository.DefaultBaselineHistorySource
import com.teckflame.netmeter.core.data.repository.DefaultCoveredRangeSource
import com.teckflame.netmeter.core.data.repository.DefaultFindingMarkRepository
import com.teckflame.netmeter.core.data.repository.DefaultInstalledAppsRepository
import com.teckflame.netmeter.core.data.source.appsecurity.AndroidPackageInventorySource
import com.teckflame.netmeter.core.data.source.appsecurity.AndroidSpecialAccessSource
import com.teckflame.netmeter.core.data.source.appsecurity.PackageInventorySource
import com.teckflame.netmeter.core.data.source.appsecurity.SpecialAccessSource
import com.teckflame.netmeter.core.domain.repository.FindingMarkRepository
import com.teckflame.netmeter.core.domain.repository.InstalledAppsRepository
import com.teckflame.netmeter.core.domain.rules.BackgroundHistorySource
import com.teckflame.netmeter.core.domain.rules.BaselineHistorySource
import com.teckflame.netmeter.core.domain.rules.CoveredRangeSource
import com.teckflame.netmeter.core.domain.usecase.AppScanSession
import com.teckflame.netmeter.core.domain.usecase.InMemoryScanReset
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

/**
 * Binds the V0.5 app-scanner data layer (ADR-0015): installed apps (step 8), finding marks in Room (step 9), and the
 * in-memory scan that Delete all forgets (step 12).
 */
@Module
@InstallIn(SingletonComponent::class)
internal abstract class AppSecurityDataModule {
    @Binds
    abstract fun bindInstalledAppsRepository(repository: DefaultInstalledAppsRepository): InstalledAppsRepository

    @Binds
    abstract fun bindFindingMarkRepository(repository: DefaultFindingMarkRepository): FindingMarkRepository

    /** V0.7 (step 8): the stored background history the correlation rules read. */
    @Binds
    abstract fun bindBackgroundHistorySource(source: DefaultBackgroundHistorySource): BackgroundHistorySource

    /** V0.9 (step 5): the stored daily sums and the covered range B-01 reads (used by the scan from step 7). */
    @Binds
    abstract fun bindBaselineHistorySource(source: DefaultBaselineHistorySource): BaselineHistorySource

    @Binds
    abstract fun bindCoveredRangeSource(source: DefaultCoveredRangeSource): CoveredRangeSource

    @Binds
    abstract fun bindPackageInventorySource(source: AndroidPackageInventorySource): PackageInventorySource

    @Binds
    abstract fun bindSpecialAccessSource(source: AndroidSpecialAccessSource): SpecialAccessSource

    /** Delete all forgets the process's in-memory scan (V0.5 step 12). */
    @Binds
    abstract fun bindInMemoryScanReset(session: AppScanSession): InMemoryScanReset
}

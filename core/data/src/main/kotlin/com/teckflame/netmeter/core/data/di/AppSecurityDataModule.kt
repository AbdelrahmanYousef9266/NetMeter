package com.teckflame.netmeter.core.data.di

import com.teckflame.netmeter.core.data.repository.DefaultInstalledAppsRepository
import com.teckflame.netmeter.core.data.source.appsecurity.AndroidPackageInventorySource
import com.teckflame.netmeter.core.data.source.appsecurity.AndroidSpecialAccessSource
import com.teckflame.netmeter.core.data.source.appsecurity.PackageInventorySource
import com.teckflame.netmeter.core.data.source.appsecurity.SpecialAccessSource
import com.teckflame.netmeter.core.domain.repository.InstalledAppsRepository
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

/**
 * Binds the V0.5 app-scanner data layer (ADR-0015). The finding-mark repository is bound with its Room storage in
 * V0.5 build step 9 (RISK-049), not here.
 */
@Module
@InstallIn(SingletonComponent::class)
internal abstract class AppSecurityDataModule {
    @Binds
    abstract fun bindInstalledAppsRepository(repository: DefaultInstalledAppsRepository): InstalledAppsRepository

    @Binds
    abstract fun bindPackageInventorySource(source: AndroidPackageInventorySource): PackageInventorySource

    @Binds
    abstract fun bindSpecialAccessSource(source: AndroidSpecialAccessSource): SpecialAccessSource
}

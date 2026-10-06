package com.teckflame.netmeter.core.data.di

import com.teckflame.netmeter.core.data.repository.DefaultAppUsageRepository
import com.teckflame.netmeter.core.data.repository.DefaultTrafficRepository
import com.teckflame.netmeter.core.data.source.traffic.AndroidTrafficStatsDataSource
import com.teckflame.netmeter.core.data.source.traffic.TrafficStatsDataSource
import com.teckflame.netmeter.core.data.source.usage.AndroidAppIdentityDataSource
import com.teckflame.netmeter.core.data.source.usage.AndroidNetworkStatsDataSource
import com.teckflame.netmeter.core.data.source.usage.AndroidUsageAccessDataSource
import com.teckflame.netmeter.core.data.source.usage.AppIdentityDataSource
import com.teckflame.netmeter.core.data.source.usage.NetworkStatsDataSource
import com.teckflame.netmeter.core.data.source.usage.UsageAccessDataSource
import com.teckflame.netmeter.core.data.time.AndroidClock
import com.teckflame.netmeter.core.domain.repository.AppUsageRepository
import com.teckflame.netmeter.core.domain.repository.TrafficRepository
import com.teckflame.netmeter.core.domain.time.Clock
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

/** Binds the V0.3 traffic and per-app usage implementations, and the [Clock] (ADR-0003, ADR-0013). */
@Module
@InstallIn(SingletonComponent::class)
internal abstract class TrafficDataModule {
    @Binds
    @Singleton
    abstract fun bindTrafficRepository(repository: DefaultTrafficRepository): TrafficRepository

    @Binds
    abstract fun bindTrafficStatsDataSource(source: AndroidTrafficStatsDataSource): TrafficStatsDataSource

    @Binds
    abstract fun bindClock(clock: AndroidClock): Clock

    @Binds
    abstract fun bindAppUsageRepository(repository: DefaultAppUsageRepository): AppUsageRepository

    @Binds
    abstract fun bindNetworkStatsDataSource(source: AndroidNetworkStatsDataSource): NetworkStatsDataSource

    @Binds
    abstract fun bindUsageAccessDataSource(source: AndroidUsageAccessDataSource): UsageAccessDataSource

    @Binds
    abstract fun bindAppIdentityDataSource(source: AndroidAppIdentityDataSource): AppIdentityDataSource
}

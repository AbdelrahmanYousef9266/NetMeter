package com.teckflame.netmeter.core.data.di

import com.teckflame.netmeter.core.data.repository.DefaultDashboardRepository
import com.teckflame.netmeter.core.domain.repository.DashboardRepository
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

/** Binds repository implementations to their domain interfaces (ADR-0003). */
@Module
@InstallIn(SingletonComponent::class)
internal abstract class DataModule {
    @Binds
    @Singleton
    abstract fun bindDashboardRepository(repository: DefaultDashboardRepository): DashboardRepository
}

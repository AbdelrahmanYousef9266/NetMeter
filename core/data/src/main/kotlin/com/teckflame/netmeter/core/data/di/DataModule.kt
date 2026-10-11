package com.teckflame.netmeter.core.data.di

import com.teckflame.netmeter.core.data.repository.DefaultDashboardRepository
import com.teckflame.netmeter.core.data.repository.DefaultNetworkRepository
import com.teckflame.netmeter.core.data.source.network.AndroidConnectivityDataSource
import com.teckflame.netmeter.core.data.source.network.AndroidDeviceStateDataSource
import com.teckflame.netmeter.core.data.source.network.AndroidWifiDataSource
import com.teckflame.netmeter.core.data.source.network.ConnectivityDataSource
import com.teckflame.netmeter.core.data.source.network.DeviceStateDataSource
import com.teckflame.netmeter.core.data.source.network.WifiDataSource
import com.teckflame.netmeter.core.data.source.networksecurity.AndroidNetworkSecurityPlatform
import com.teckflame.netmeter.core.data.source.networksecurity.DefaultNetworkSecuritySource
import com.teckflame.netmeter.core.data.source.networksecurity.NetworkSecurityPlatform
import com.teckflame.netmeter.core.domain.repository.DashboardRepository
import com.teckflame.netmeter.core.domain.repository.NetworkRepository
import com.teckflame.netmeter.core.domain.repository.NetworkSecuritySource
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

/** Binds repository and data-source implementations to their interfaces (ADR-0003). */
@Module
@InstallIn(SingletonComponent::class)
internal abstract class DataModule {
    @Binds
    @Singleton
    abstract fun bindDashboardRepository(repository: DefaultDashboardRepository): DashboardRepository

    @Binds
    @Singleton
    abstract fun bindNetworkRepository(repository: DefaultNetworkRepository): NetworkRepository

    @Binds
    abstract fun bindConnectivityDataSource(source: AndroidConnectivityDataSource): ConnectivityDataSource

    @Binds
    abstract fun bindWifiDataSource(source: AndroidWifiDataSource): WifiDataSource

    @Binds
    abstract fun bindDeviceStateDataSource(source: AndroidDeviceStateDataSource): DeviceStateDataSource

    /** V0.6 step 6: Network Security (FR-NETSEC-001, -002). One shared pair of callbacks for all collectors. */
    @Binds
    @Singleton
    abstract fun bindNetworkSecuritySource(source: DefaultNetworkSecuritySource): NetworkSecuritySource

    @Binds
    abstract fun bindNetworkSecurityPlatform(platform: AndroidNetworkSecurityPlatform): NetworkSecurityPlatform
}

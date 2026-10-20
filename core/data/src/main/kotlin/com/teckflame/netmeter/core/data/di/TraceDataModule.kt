package com.teckflame.netmeter.core.data.di

import com.teckflame.netmeter.core.data.time.AndroidScanTrace
import com.teckflame.netmeter.core.domain.time.ScanTrace
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

/** Binds the app scan's trace sections (V0.95 step 4, OD-105): Android's async trace sections, inert unless traced. */
@Module
@InstallIn(SingletonComponent::class)
internal abstract class TraceDataModule {
    @Binds
    @Singleton
    abstract fun bindScanTrace(trace: AndroidScanTrace): ScanTrace
}

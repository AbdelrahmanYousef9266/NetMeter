package com.teckflame.netmeter.core.data.di

import com.teckflame.netmeter.core.data.repository.DefaultAlertsVisitRepository
import com.teckflame.netmeter.core.data.repository.DefaultBaselineAnchorRepository
import com.teckflame.netmeter.core.data.repository.DefaultBaselineHistorySource
import com.teckflame.netmeter.core.data.repository.DefaultCoveredRangeSource
import com.teckflame.netmeter.core.data.repository.DefaultSeenFindingRepository
import com.teckflame.netmeter.core.domain.repository.AlertsVisitRepository
import com.teckflame.netmeter.core.domain.repository.BaselineAnchorRepository
import com.teckflame.netmeter.core.domain.repository.SeenFindingRepository
import com.teckflame.netmeter.core.domain.rules.BaselineHistorySource
import com.teckflame.netmeter.core.domain.rules.CoveredRangeSource
import com.teckflame.netmeter.core.domain.usecase.BaselineScan
import com.teckflame.netmeter.core.domain.usecase.ScanBaseline
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

/**
 * Binds the V0.9 baseline data layer (moved out of [AppSecurityDataModule] in step 7): the stored daily sums and the
 * covered range B-01 reads (step 5), the anchors, first-seen times, and the last visit (step 6, schema 4), and the
 * app scan's baseline part (step 7).
 */
@Module
@InstallIn(SingletonComponent::class)
internal abstract class BaselineDataModule {
    @Binds
    abstract fun bindBaselineHistorySource(source: DefaultBaselineHistorySource): BaselineHistorySource

    @Binds
    abstract fun bindCoveredRangeSource(source: DefaultCoveredRangeSource): CoveredRangeSource

    @Binds
    abstract fun bindBaselineAnchorRepository(repository: DefaultBaselineAnchorRepository): BaselineAnchorRepository

    @Binds
    abstract fun bindSeenFindingRepository(repository: DefaultSeenFindingRepository): SeenFindingRepository

    /** Used from step 8 (Security Alerts); nothing writes it before. */
    @Binds
    abstract fun bindAlertsVisitRepository(repository: DefaultAlertsVisitRepository): AlertsVisitRepository

    @Binds
    abstract fun bindScanBaseline(scan: BaselineScan): ScanBaseline
}

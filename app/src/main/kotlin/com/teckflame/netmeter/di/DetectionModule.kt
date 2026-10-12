package com.teckflame.netmeter.di

import com.teckflame.netmeter.core.detection.DetectionRules
import com.teckflame.netmeter.core.domain.rules.AppFindingRules
import com.teckflame.netmeter.core.domain.rules.NetworkFindingRules
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

/** Binds the domain's rule ports to the detection engine (V0.7, OD-066). `:app` is the only module that wires it. */
@Module
@InstallIn(SingletonComponent::class)
object DetectionModule {
    @Provides
    fun appFindingRules(): AppFindingRules = DetectionRules.app

    @Provides
    fun networkFindingRules(): NetworkFindingRules = DetectionRules.network
}

package com.teckflame.netmeter.di

import com.teckflame.netmeter.BuildConfig
import com.teckflame.netmeter.core.detection.DetectionRules
import com.teckflame.netmeter.core.domain.rules.AppFindingRules
import com.teckflame.netmeter.core.domain.rules.BaselineRules
import com.teckflame.netmeter.core.domain.rules.CorrelationRules
import com.teckflame.netmeter.core.domain.rules.NetworkFindingRules
import com.teckflame.netmeter.core.domain.rules.RejectionPolicy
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

    @Provides
    fun correlationRules(): CorrelationRules = DetectionRules.correlation

    /** V0.9 step 7: B-01 (the baseline rule) in the app scan. */
    @Provides
    fun baselineRules(): BaselineRules = DetectionRules.baseline

    /**
     * V0.7 step 8: a finding the engine kept back is a programming error. Debug builds fail fast; release builds drop
     * the finding (the engine has already left it out) and log nothing.
     */
    @Provides
    fun rejectionPolicy(): RejectionPolicy = rejectionPolicy(BuildConfig.DEBUG)

    internal fun rejectionPolicy(debug: Boolean): RejectionPolicy =
        if (debug) RejectionPolicy.FailFast else RejectionPolicy.Drop
}

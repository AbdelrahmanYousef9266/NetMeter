package com.teckflame.netmeter.core.data.di

import com.teckflame.netmeter.core.domain.dispatcher.DefaultDispatcher
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import javax.inject.Qualifier
import javax.inject.Singleton

/**
 * Qualifies the process-lifetime [CoroutineScope] that the data layer uses to share one platform registration
 * between several collectors (`shareIn`). Work in it runs only while something collects; see
 * DefaultNetworkRepository.
 */
@Qualifier
@Retention(AnnotationRetention.RUNTIME)
internal annotation class ApplicationScope

@Module
@InstallIn(SingletonComponent::class)
internal object CoroutineScopeModule {
    /** A [SupervisorJob], so one failing shared flow does not cancel the others. Never cancelled: process lifetime. */
    @Provides
    @Singleton
    @ApplicationScope
    fun provideApplicationScope(@DefaultDispatcher dispatcher: CoroutineDispatcher): CoroutineScope =
        CoroutineScope(SupervisorJob() + dispatcher)
}

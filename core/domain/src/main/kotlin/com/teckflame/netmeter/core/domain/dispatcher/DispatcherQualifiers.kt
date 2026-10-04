package com.teckflame.netmeter.core.domain.dispatcher

import javax.inject.Qualifier

/** Qualifies the coroutine dispatcher for blocking I/O (platform APIs, storage). */
@Qualifier
@Retention(AnnotationRetention.RUNTIME)
annotation class IoDispatcher

/** Qualifies the coroutine dispatcher for CPU-bound work (detection, aggregation). */
@Qualifier
@Retention(AnnotationRetention.RUNTIME)
annotation class DefaultDispatcher

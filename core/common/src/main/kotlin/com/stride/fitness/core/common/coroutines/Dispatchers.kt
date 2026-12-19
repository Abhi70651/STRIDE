package com.stride.fitness.core.common.coroutines

import javax.inject.Qualifier

/** Identifies an injected [kotlinx.coroutines.CoroutineDispatcher] so it can be swapped in tests. */
@Qualifier
@Retention(AnnotationRetention.RUNTIME)
annotation class Dispatcher(val dispatcher: StrideDispatchers)

enum class StrideDispatchers {
    Default,
    IO,
}

/** Long-lived scope for work that must outlive a single screen (e.g. writes after navigation). */
@Qualifier
@Retention(AnnotationRetention.RUNTIME)
annotation class ApplicationScope

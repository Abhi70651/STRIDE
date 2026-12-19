package com.stride.fitness.core.common.result

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart

/** State of an asynchronous load, used by ViewModels to drive loading / content / error UI. */
sealed interface LoadResult<out T> {
    data object Loading : LoadResult<Nothing>
    data class Success<T>(val data: T) : LoadResult<T>
    data class Error(val throwable: Throwable) : LoadResult<Nothing>
}

/** Wraps a data stream so failures surface as [LoadResult.Error] instead of crashing collectors. */
fun <T> Flow<T>.asLoadResult(): Flow<LoadResult<T>> =
    map<T, LoadResult<T>> { LoadResult.Success(it) }
        .onStart { emit(LoadResult.Loading) }
        .catch { error ->
            if (error is CancellationException) throw error
            emit(LoadResult.Error(error))
        }

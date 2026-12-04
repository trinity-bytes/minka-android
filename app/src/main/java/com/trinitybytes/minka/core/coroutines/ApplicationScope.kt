package com.trinitybytes.minka.core.coroutines

import android.util.Log
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Qualifier
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

/**
 * The scope of work that must outlive the screen that started it, such as an action waiting for its undo window
 * when the user leaves. It lives as long as the process; a failing child does not cancel its siblings.
 */
@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class ApplicationScope

@Module
@InstallIn(SingletonComponent::class)
object CoroutinesModule {
    @Provides
    @Singleton
    @ApplicationScope
    fun provideApplicationScope(): CoroutineScope = applicationScope { error ->
        Log.e("ApplicationScope", "Unhandled application coroutine failure", error)
    }
}

internal fun applicationScope(report: (Throwable) -> Unit): CoroutineScope = CoroutineScope(
    SupervisorJob() + Dispatchers.Default + CoroutineExceptionHandler { _, error -> report(error) },
)

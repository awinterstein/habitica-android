package com.habitrpg.android.habitica.modules

import android.content.Context
import com.habitrpg.android.habitica.helpers.AnalyticsManager
import com.habitrpg.android.habitica.helpers.CrashReporter
import com.habitrpg.android.habitica.helpers.FirebaseRemoteConfigSource
import com.habitrpg.android.habitica.helpers.NoOpAnalyticsManager
import com.habitrpg.android.habitica.helpers.NoOpCrashReporter
import com.habitrpg.android.habitica.helpers.NoOpPerformanceMonitor
import com.habitrpg.android.habitica.helpers.PerformanceMonitor
import com.habitrpg.android.habitica.helpers.RemoteConfig
import com.habitrpg.common.habitica.helpers.MainNavigationController
import com.habitrpg.common.habitica.helpers.Navigator
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent

@InstallIn(SingletonComponent::class)
@Module
abstract class PlatformServicesModule {
    @Binds
    abstract fun bindAnalyticsManager(manager: NoOpAnalyticsManager): AnalyticsManager

    @Binds
    abstract fun bindCrashReporter(reporter: NoOpCrashReporter): CrashReporter

    @Binds
    abstract fun bindRemoteConfig(config: FirebaseRemoteConfigSource): RemoteConfig

    @Binds
    abstract fun bindPerformanceMonitor(monitor: NoOpPerformanceMonitor): PerformanceMonitor

    companion object {
        @Provides
        fun provideNavigator(): Navigator = MainNavigationController
    }
}

@EntryPoint
@InstallIn(SingletonComponent::class)
interface PlatformServicesEntryPoint {
    fun navigator(): Navigator

    fun performanceMonitor(): PerformanceMonitor
}

val Context.platformServices: PlatformServicesEntryPoint
    get() = EntryPointAccessors.fromApplication(applicationContext, PlatformServicesEntryPoint::class.java)

val Context.navigator: Navigator
    get() = platformServices.navigator()

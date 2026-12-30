package com.fractions.launcher.core.system

import com.fractions.launcher.core.data.AppStartable
import com.fractions.launcher.core.data.apps.AppCatalog
import com.fractions.launcher.core.data.usage.UsageRepository
import com.fractions.launcher.core.ui.AppIconSource
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.Multibinds

@Module
@InstallIn(SingletonComponent::class)
abstract class SystemModule {
    @Binds abstract fun catalog(impl: LauncherAppCatalog): AppCatalog
    @Binds abstract fun usage(impl: UsageStatsRepository): UsageRepository
    @Binds abstract fun icons(impl: IconStore): AppIconSource
    @Multibinds abstract fun startables(): Set<AppStartable>
}

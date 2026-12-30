package com.fractions.launcher.core.data.conversations

import com.fractions.launcher.core.data.AppStartable
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.IntoSet

@Module
@InstallIn(SingletonComponent::class)
abstract class ConversationsModule {
    @Binds @IntoSet abstract fun startable(impl: ConversationsRepository): AppStartable
}

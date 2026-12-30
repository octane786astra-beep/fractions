package com.fractions.launcher

import android.app.Application
import com.fractions.launcher.core.data.AppStartable
import dagger.hilt.android.HiltAndroidApp
import javax.inject.Inject

@HiltAndroidApp
class FractionsApplication : Application() {
    @Inject lateinit var startables: Set<@JvmSuppressWildcards AppStartable>

    override fun onCreate() {
        super.onCreate()
        startables.forEach(AppStartable::start)
    }
}

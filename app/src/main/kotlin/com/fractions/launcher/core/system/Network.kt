package com.fractions.launcher.core.system

import android.content.Context
import android.net.ConnectivityManager
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class Network @Inject constructor(@ApplicationContext context: Context) {
    private val connectivity = context.getSystemService(ConnectivityManager::class.java)

    /** False when a request cannot succeed anyway. */
    fun isAvailable(): Boolean = connectivity.activeNetwork != null
}

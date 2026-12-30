package com.fractions.launcher.core.system

import android.annotation.SuppressLint
import android.content.Context
import android.location.Location
import android.location.LocationManager
import android.os.Build
import android.os.CancellationSignal
import android.os.SystemClock
import androidx.core.content.ContextCompat
import androidx.core.location.LocationManagerCompat
import androidx.core.util.Consumer
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.resume
import kotlin.math.roundToInt
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull

/** Latitude and longitude, rounded to about one kilometre. */
data class RoughPosition(val latitude: Double, val longitude: Double)

@Singleton
class CoarseLocation @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val permissions: Permissions,
) {
    private val manager = context.getSystemService(LocationManager::class.java)

    /** Null without permission, with location switched off, or when the phone finds no position in time. */
    @SuppressLint("MissingPermission")
    suspend fun current(): RoughPosition? {
        if (!permissions.isGranted(AppPermission.LOCATION) || !LocationManagerCompat.isLocationEnabled(manager)) return null
        val provider = provider() ?: return null
        val known = runCatching { manager.getLastKnownLocation(provider) }.getOrNull()
        val location = known?.takeIf(::isRecent) ?: withTimeoutOrNull(TIMEOUT_MS) { request(provider) } ?: known ?: return null
        return RoughPosition(rounded(location.latitude), rounded(location.longitude))
    }

    private fun provider(): String? {
        val wanted = if (Build.VERSION.SDK_INT >= 31) {
            listOf(LocationManager.FUSED_PROVIDER, LocationManager.NETWORK_PROVIDER)
        } else {
            listOf(LocationManager.NETWORK_PROVIDER)
        }
        return wanted.firstOrNull { it in manager.allProviders && manager.isProviderEnabled(it) }
    }

    private fun isRecent(location: Location) =
        SystemClock.elapsedRealtimeNanos() - location.elapsedRealtimeNanos < RECENT_MS * 1_000_000

    @SuppressLint("MissingPermission")
    private suspend fun request(provider: String): Location? = suspendCancellableCoroutine { waiting ->
        val signal = CancellationSignal()
        waiting.invokeOnCancellation { signal.cancel() }
        val answer = Consumer<Location?> { location -> if (waiting.isActive) waiting.resume(location) }
        try {
            LocationManagerCompat.getCurrentLocation(manager, provider, signal, ContextCompat.getMainExecutor(context), answer)
        } catch (e: SecurityException) {
            if (waiting.isActive) waiting.resume(null)
        }
    }

    private fun rounded(degrees: Double) = (degrees * 100).roundToInt() / 100.0

    private companion object {
        const val TIMEOUT_MS = 15_000L
        const val RECENT_MS = 30 * 60_000L
    }
}

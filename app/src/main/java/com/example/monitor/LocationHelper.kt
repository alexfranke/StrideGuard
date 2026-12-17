package com.example.monitor

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Build
import android.os.Looper
import androidx.core.content.ContextCompat
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume

object LocationHelper {

    fun hasAnyLocationPermission(context: Context): Boolean {
        val fine = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        val coarse = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        return fine || coarse
    }

    @SuppressLint("MissingPermission")
    suspend fun fetchBestAvailableLocation(context: Context): GeoPoint? {
        if (!hasAnyLocationPermission(context)) return null

        val fusedClient = LocationServices.getFusedLocationProviderClient(context)

        // Grab any quick cached Fused or LocationManager fix first as backup
        val cachedFused = withTimeoutOrNull(1000L) {
            suspendCancellableCoroutine<Location?> { cont ->
                fusedClient.lastLocation
                    .addOnSuccessListener { loc -> if (cont.isActive) cont.resume(loc) }
                    .addOnFailureListener { if (cont.isActive) cont.resume(null) }
            }
        }
        val cachedManager = getBestLastKnownFromManager(context)
        val bestCached = pickBetterLocation(cachedFused, cachedManager)

        // If cached fix is very fresh (< 20s old and <= 40m accurate), return immediately
        if (bestCached != null) {
            val ageMs = System.currentTimeMillis() - bestCached.time
            val acc = if (bestCached.hasAccuracy()) bestCached.accuracy else 50f
            if (ageMs in 0..20_000L && acc <= 40f) {
                return bestCached.toGeoPoint()
            }
        }

        // 1. Try current high-accuracy GPS fix
        val highAcc = requestFusedCurrent(fusedClient, Priority.PRIORITY_HIGH_ACCURACY, 2800L)
        if (highAcc != null) {
            return highAcc.toGeoPoint()
        }

        // 2. Fallback to balanced power (Wi-Fi / Cell works fast indoors)
        val balanced = requestFusedCurrent(fusedClient, Priority.PRIORITY_BALANCED_POWER_ACCURACY, 2400L)
        if (balanced != null) {
            return balanced.toGeoPoint()
        }

        // 3. Fallback to native LocationManager single-shot update
        val nativeFresh = requestNativeSingleFix(context, 1800L)
        if (nativeFresh != null) {
            return nativeFresh.toGeoPoint()
        }

        // 4. Return best cached fix even if slightly older rather than "no GPS fix"
        return bestCached?.toGeoPoint()
    }

    @SuppressLint("MissingPermission")
    private suspend fun requestFusedCurrent(
        fusedClient: com.google.android.gms.location.FusedLocationProviderClient,
        priority: Int,
        timeoutMs: Long
    ): Location? = withTimeoutOrNull(timeoutMs) {
        suspendCancellableCoroutine<Location?> { cont ->
            val cts = CancellationTokenSource()
            cont.invokeOnCancellation { cts.cancel() }
            fusedClient.getCurrentLocation(priority, cts.token)
                .addOnSuccessListener { loc ->
                    if (cont.isActive) cont.resume(loc)
                }
                .addOnFailureListener {
                    if (cont.isActive) cont.resume(null)
                }
        }
    }

    @SuppressLint("MissingPermission")
    private suspend fun requestNativeSingleFix(context: Context, timeoutMs: Long): Location? {
        val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return null
        val provider = when {
            lm.isProviderEnabled(LocationManager.NETWORK_PROVIDER) -> LocationManager.NETWORK_PROVIDER
            lm.isProviderEnabled(LocationManager.GPS_PROVIDER) -> LocationManager.GPS_PROVIDER
            else -> return null
        }

        return withTimeoutOrNull(timeoutMs) {
            suspendCancellableCoroutine<Location?> { cont ->
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    val cts = android.os.CancellationSignal()
                    cont.invokeOnCancellation { cts.cancel() }
                    try {
                        lm.getCurrentLocation(provider, cts, context.mainExecutor) { loc ->
                            if (cont.isActive) cont.resume(loc)
                        }
                    } catch (_: Throwable) {
                        if (cont.isActive) cont.resume(null)
                    }
                } else {
                    @Suppress("DEPRECATION")
                    val listener = object : LocationListener {
                        override fun onLocationChanged(location: Location) {
                            try {
                                lm.removeUpdates(this)
                            } catch (_: Throwable) {
                            }
                            if (cont.isActive) cont.resume(location)
                        }
                    }
                    cont.invokeOnCancellation {
                        try {
                            lm.removeUpdates(listener)
                        } catch (_: Throwable) {
                        }
                    }
                    try {
                        @Suppress("DEPRECATION")
                        lm.requestSingleUpdate(provider, listener, Looper.getMainLooper())
                    } catch (_: Throwable) {
                        if (cont.isActive) cont.resume(null)
                    }
                }
            }
        }
    }

    @SuppressLint("MissingPermission")
    fun getBestLastKnownFromManager(context: Context): Location? {
        if (!hasAnyLocationPermission(context)) return null
        val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return null
        val providers = listOf(
            LocationManager.GPS_PROVIDER,
            LocationManager.NETWORK_PROVIDER,
            LocationManager.PASSIVE_PROVIDER
        )
        var best: Location? = null
        for (provider in providers) {
            try {
                val loc = lm.getLastKnownLocation(provider) ?: continue
                best = pickBetterLocation(best, loc)
            } catch (_: Throwable) {
            }
        }
        return best
    }

    private fun pickBetterLocation(a: Location?, b: Location?): Location? {
        if (a == null) return b
        if (b == null) return a
        return if (b.time > a.time) b else a
    }

    fun Location.toGeoPoint(): GeoPoint = GeoPoint(
        latitude = latitude,
        longitude = longitude,
        accuracyMeters = if (hasAccuracy()) accuracy else 25f,
        timestampMillis = if (time > 0L) time else System.currentTimeMillis()
    )
}

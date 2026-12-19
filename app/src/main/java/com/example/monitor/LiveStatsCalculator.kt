package com.example.monitor

import java.util.Locale

enum class LiveStatMode(val title: String) {
    DISTANCE("DISTANCE"),
    PACE("AVERAGE PACE"),
    SPEED("AVERAGE SPEED"),
    TIME("RUN TIME")
}

object LiveStatsCalculator {
    const val METERS_PER_MILE = 1609.344
    const val METERS_PER_KM = 1000.0
    private const val MIN_DISTANCE_FOR_PACE_METERS = 30.0
    private const val MIN_ELAPSED_FOR_PACE_SECONDS = 5L

    fun formatPaceMinPerMile(distanceMeters: Double, elapsedSeconds: Long): String {
        if (distanceMeters < MIN_DISTANCE_FOR_PACE_METERS || elapsedSeconds < MIN_ELAPSED_FOR_PACE_SECONDS) {
            return "--:-- /mi"
        }
        val miles = distanceMeters / METERS_PER_MILE
        val secPerMile = (elapsedSeconds / miles).toLong().coerceIn(60L, 5999L)
        val m = secPerMile / 60L
        val s = secPerMile % 60L
        return String.format(Locale.US, "%d:%02d /mi", m, s)
    }

    fun formatPaceMinPerKm(distanceMeters: Double, elapsedSeconds: Long): String {
        if (distanceMeters < MIN_DISTANCE_FOR_PACE_METERS || elapsedSeconds < MIN_ELAPSED_FOR_PACE_SECONDS) {
            return "--:-- /km"
        }
        val km = distanceMeters / METERS_PER_KM
        val secPerKm = (elapsedSeconds / km).toLong().coerceIn(60L, 5999L)
        val m = secPerKm / 60L
        val s = secPerKm % 60L
        return String.format(Locale.US, "%d:%02d /km", m, s)
    }

    fun speedMph(distanceMeters: Double, elapsedSeconds: Long): Double {
        if (elapsedSeconds < MIN_ELAPSED_FOR_PACE_SECONDS || distanceMeters <= 0.0) return 0.0
        val miles = distanceMeters / METERS_PER_MILE
        val hours = elapsedSeconds / 3600.0
        return (miles / hours).coerceAtMost(99.9)
    }

    fun speedKmh(distanceMeters: Double, elapsedSeconds: Long): Double {
        if (elapsedSeconds < MIN_ELAPSED_FOR_PACE_SECONDS || distanceMeters <= 0.0) return 0.0
        val km = distanceMeters / METERS_PER_KM
        val hours = elapsedSeconds / 3600.0
        return (km / hours).coerceAtMost(150.0)
    }
}

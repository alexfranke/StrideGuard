package com.example.monitor

import com.example.data.RunSessionLog
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

data class StitchPreview(
    val older: RunSessionLog,
    val newer: RunSessionLog,
    val gapSeconds: Long,
    val gapDistanceMeters: Double,
    val usedGpsGapBridge: Boolean,
    val merged: RunSessionLog
)

object RunHistoryStitcher {

    private const val EARTH_RADIUS_METERS = 6_371_000.0
    // Sanity cap so unrelated runs from different trips never add thousands of miles
    private const val MAX_REASONABLE_GAP_METERS = 25_000.0

    fun haversineMeters(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val dLat = Math.toRadians(lat2 - lat1)
        val dLon = Math.toRadians(lon2 - lon1)
        val rLat1 = Math.toRadians(lat1)
        val rLat2 = Math.toRadians(lat2)

        val a = sin(dLat / 2.0) * sin(dLat / 2.0) +
            cos(rLat1) * cos(rLat2) * sin(dLon / 2.0) * sin(dLon / 2.0)
        val c = 2.0 * atan2(sqrt(a), sqrt((1.0 - a).coerceAtLeast(0.0)))
        return EARTH_RADIUS_METERS * c
    }

    /**
     * Builds a stitched preview merging [older] and [newer] run segments.
     * Repairs elapsed time using the clock gap between older.end and newer.start,
     * and repairs missing distance using crow-flies Haversine distance when coordinates exist.
     */
    fun previewStitch(older: RunSessionLog, newer: RunSessionLog): StitchPreview {
        val first = if (older.startedAtMillis <= newer.startedAtMillis) older else newer
        val second = if (older.startedAtMillis <= newer.startedAtMillis) newer else older

        val firstEndMs = first.effectiveEndedAtMillis
        val gapMillis = (second.startedAtMillis - firstEndMs).coerceAtLeast(0L)
        val gapSeconds = gapMillis / 1000L

        val endLat1 = first.endLat
        val endLon1 = first.endLon
        val startLat2 = second.startLat
        val startLon2 = second.startLon

        val canBridgeGps = endLat1 != null && endLon1 != null && startLat2 != null && startLon2 != null
        val rawGapMeters = if (canBridgeGps) {
            haversineMeters(endLat1, endLon1, startLat2, startLon2)
        } else {
            0.0
        }
        val bridgeValid = canBridgeGps && rawGapMeters <= MAX_REASONABLE_GAP_METERS
        val appliedGapMeters = if (bridgeValid) rawGapMeters else 0.0

        val secondEndMs = second.effectiveEndedAtMillis.coerceAtLeast(firstEndMs + second.durationSeconds * 1000L)
        val combinedDuration = (first.durationSeconds + gapSeconds + second.durationSeconds)
            .coerceAtLeast(((secondEndMs - first.startedAtMillis) / 1000L).coerceAtLeast(0L))

        val merged = RunSessionLog(
            id = 0L,
            startedAtMillis = first.startedAtMillis,
            durationSeconds = combinedDuration,
            distanceMeters = first.distanceMeters + appliedGapMeters + second.distanceMeters,
            totalStationarySeconds = first.totalStationarySeconds + second.totalStationarySeconds,
            alertTriggered = first.alertTriggered || second.alertTriggered,
            endedAtMillis = secondEndMs,
            startLat = first.startLat ?: second.startLat,
            startLon = first.startLon ?: second.startLon,
            endLat = second.endLat ?: first.endLat,
            endLon = second.endLon ?: first.endLon
        )

        return StitchPreview(
            older = first,
            newer = second,
            gapSeconds = gapSeconds,
            gapDistanceMeters = appliedGapMeters,
            usedGpsGapBridge = bridgeValid,
            merged = merged
        )
    }
}

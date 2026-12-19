package com.example

import com.example.data.EmergencyContact
import com.example.data.RunSessionLog
import com.example.monitor.AlertDispatcher
import com.example.monitor.GeoPoint
import com.example.monitor.LiveStatsCalculator
import com.example.monitor.MonitorPhase
import com.example.monitor.MonitorUiState
import com.example.monitor.RunHistoryStitcher
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StrideGuardLogicTest {

    @Test
    fun `distance converts accurately to miles and kilometers`() {
        val state = MonitorUiState(distanceMeters = 5000.0)
        assertEquals(5.0, state.distanceKilometers, 0.001)
        assertEquals(3.1068, state.distanceMiles, 0.001)
    }

    @Test
    fun `alert message includes gps coordinates maps link and dual distance`() {
        val contact = EmergencyContact(
            id = 1L,
            name = "Sarah",
            phoneNumber = "555-0199",
            customMessage = "Stopped moving on my run."
        )
        val state = MonitorUiState(
            phase = MonitorPhase.ALERT_TRIGGERED,
            distanceMeters = 1609.344,
            secondsSinceMovement = 120,
            currentLocation = GeoPoint(37.4220, -122.0841, 6f, 1000L)
        )

        val body = AlertDispatcher.buildAlertMessage(contact, state)
        assertTrue(body.contains("Stopped moving on my run."))
        assertTrue(body.contains("37.422000, -122.084100"))
        assertTrue(body.contains("https://maps.google.com/maps?q=37.422000%2C-122.084100"))
        assertTrue(body.contains("1.00 mi"))
        assertTrue(body.contains("1.61 km"))
    }

    @Test
    fun `phone number normalization handles 11-digit US numbers`() {
        assertEquals("+19195551212", AlertDispatcher.normalizePhoneForSms("19195551212"))
        assertEquals("+19195551212", AlertDispatcher.normalizePhoneForSms("1 (919) 555-1212"))
        assertEquals("+19195551212", AlertDispatcher.normalizePhoneForSms("+19195551212"))
        assertEquals("9195551212", AlertDispatcher.normalizePhoneForSms("919-555-1212"))
    }

    @Test
    fun `false alarm cancel message includes safe confirmation and dual distance`() {
        val state = MonitorUiState(
            distanceMeters = 5070.0,
            currentLocation = GeoPoint(35.7796, -78.6382, 8f, 1000L)
        )
        val msg = AlertDispatcher.buildFalseAlarmMessage(state)
        assertTrue(msg.contains("FALSE ALARM"))
        assertTrue(msg.contains("3.15 mi"))
        assertTrue(msg.contains("5.07 km"))
        assertTrue(msg.contains("35.779600, -78.638200"))
    }

    @Test
    fun `stitch runs bridges elapsed time and crow-flies gps gap`() {
        val older = RunSessionLog(
            id = 1L,
            startedAtMillis = 1_000_000L,
            endedAtMillis = 1_600_000L,
            durationSeconds = 600L,
            distanceMeters = 1609.344,
            totalStationarySeconds = 12L,
            alertTriggered = false,
            startLat = 35.7700,
            startLon = -78.6400,
            endLat = 35.7800,
            endLon = -78.6400
        )
        val newer = RunSessionLog(
            id = 2L,
            startedAtMillis = 1_630_000L, // 30s gap
            endedAtMillis = 2_230_000L,
            durationSeconds = 600L,
            distanceMeters = 1609.344,
            totalStationarySeconds = 8L,
            alertTriggered = true,
            startLat = 35.7810, // ~111m north
            startLon = -78.6400,
            endLat = 35.7900,
            endLon = -78.6400
        )
        val preview = RunHistoryStitcher.previewStitch(older, newer)
        assertTrue(preview.usedGpsGapBridge)
        assertEquals(30L, preview.gapSeconds)
        assertEquals(1230L, preview.merged.durationSeconds)
        assertEquals(20L, preview.merged.totalStationarySeconds)
        assertTrue(preview.merged.alertTriggered)
        assertEquals(111.2, preview.gapDistanceMeters, 5.0)
        assertEquals(3218.688 + preview.gapDistanceMeters, preview.merged.distanceMeters, 0.1)
    }

    @Test
    fun `stitch runs gracefully handles legacy entries without coordinates`() {
        val older = RunSessionLog(
            id = 1L,
            startedAtMillis = 1_000_000L,
            durationSeconds = 600L,
            distanceMeters = 1000.0,
            totalStationarySeconds = 38L,
            alertTriggered = false
        )
        val newer = RunSessionLog(
            id = 2L,
            startedAtMillis = 1_645_000L, // 45s after older estimated end
            durationSeconds = 300L,
            distanceMeters = 500.0,
            totalStationarySeconds = 0L,
            alertTriggered = false
        )
        val preview = RunHistoryStitcher.previewStitch(older, newer)
        assertFalse(preview.usedGpsGapBridge)
        assertEquals(45L, preview.gapSeconds)
        assertEquals(945L, preview.merged.durationSeconds)
        assertEquals(1500.0, preview.merged.distanceMeters, 0.01)
    }

    @Test
    fun `live stats calculator formats pace and speed accurately`() {
        // 1 mile in 10 minutes (600s) -> 10:00 /mi, 6.0 mph
        assertEquals("10:00 /mi", LiveStatsCalculator.formatPaceMinPerMile(1609.344, 600L))
        assertEquals(6.0, LiveStatsCalculator.speedMph(1609.344, 600L), 0.05)
        // 1 km in 5 minutes (300s) -> 5:00 /km, 12.0 km/h
        assertEquals("5:00 /km", LiveStatsCalculator.formatPaceMinPerKm(1000.0, 300L))
        assertEquals(12.0, LiveStatsCalculator.speedKmh(1000.0, 300L), 0.05)
        // Below threshold shows placeholder
        assertEquals("--:-- /mi", LiveStatsCalculator.formatPaceMinPerMile(10.0, 30L))
    }
}

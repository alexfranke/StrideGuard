package com.example

import com.example.data.EmergencyContact
import com.example.monitor.AlertDispatcher
import com.example.monitor.GeoPoint
import com.example.monitor.MonitorPhase
import com.example.monitor.MonitorUiState
import org.junit.Assert.assertEquals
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
}

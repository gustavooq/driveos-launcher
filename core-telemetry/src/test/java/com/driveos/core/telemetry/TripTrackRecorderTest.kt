package com.driveos.core.telemetry

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TripTrackRecorderTest {

    @Test
    fun `filters stationary and closely spaced points while keeping meaningful movement`() {
        val recorder = TripTrackRecorder(minDistanceMeters = 25.0)
        // Stationary ignored
        assertFalse(recorder.record(-23.5505, -46.6333, 0f, 1_000L))
        // First moving point accepted
        assertTrue(recorder.record(-23.5505, -46.6333, 35f, 2_000L))
        // Too close (< 25m) and similar speed -> ignored
        assertFalse(recorder.record(-23.55055, -46.6333, 36f, 3_000L))
        // > 25m away -> accepted
        assertTrue(recorder.record(-23.5510, -46.6333, 62f, 5_000L))
        assertEquals(2, recorder.snapshot().size)
    }

    @Test
    fun `encodeTrack and decodeTrack round-trip trip track points`() {
        val input = listOf(
            TripTrackPoint(-23.5505, -46.6333, 28.5f, 1_000L),
            TripTrackPoint(-23.5520, -46.6340, 84.0f, 5_000L)
        )
        val encoded = TripTrackRecorder.encodeTrack(input)
        val decoded = TripTrackRecorder.decodeTrack(encoded)
        assertEquals(2, decoded.size)
        assertEquals(-23.5505, decoded[0].lat, 0.00001)
        assertEquals(84.0f, decoded[1].speedKmh, 0.01f)
    }
}

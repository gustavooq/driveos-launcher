package com.driveos.feature.music

import com.driveos.feature.music.ui.util.TimeFormatter
import org.junit.Assert.assertEquals
import org.junit.Test

class TimeFormatterTest {

    @Test
    fun formatsZeroAndNegativeAsZero() {
        assertEquals("0:00", TimeFormatter.formatDuration(0L))
        assertEquals("0:00", TimeFormatter.formatDuration(-5000L))
    }

    @Test
    fun formatsMinutesAndSeconds() {
        assertEquals("0:09", TimeFormatter.formatDuration(9_000L))
        assertEquals("1:42", TimeFormatter.formatDuration(102_000L))
        assertEquals("4:18", TimeFormatter.formatDuration(258_900L))
    }

    @Test
    fun formatsHours() {
        assertEquals("1:02:05", TimeFormatter.formatDuration(3_725_000L))
    }
}

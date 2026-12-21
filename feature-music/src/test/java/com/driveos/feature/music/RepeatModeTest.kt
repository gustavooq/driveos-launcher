package com.driveos.feature.music

import com.driveos.feature.music.model.RepeatMode
import org.junit.Assert.assertEquals
import org.junit.Test

class RepeatModeTest {

    @Test
    fun cyclesOffAllOneOff() {
        assertEquals(RepeatMode.ALL, RepeatMode.OFF.next())
        assertEquals(RepeatMode.ONE, RepeatMode.ALL.next())
        assertEquals(RepeatMode.OFF, RepeatMode.ONE.next())
    }
}

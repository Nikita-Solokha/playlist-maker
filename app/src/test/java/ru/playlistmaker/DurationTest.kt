package ru.playlistmaker
import org.junit.Assert.assertEquals
import org.junit.Test
class DurationTest {
    @Test fun formatsDurations() {
        assertEquals("00:00", duration(0))
        assertEquals("01:05", duration(65000))
        assertEquals("12:09", duration(729000))
    }
}

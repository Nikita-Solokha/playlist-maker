package ru.playlistmaker
import org.junit.Assert.assertEquals
import org.junit.Test
class SearchTest { @Test fun durationUsesMinutesAndSeconds() { assertEquals("01:05",duration(65000));assertEquals("00:00",duration(0)) } }

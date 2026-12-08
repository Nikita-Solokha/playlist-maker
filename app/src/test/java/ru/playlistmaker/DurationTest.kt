package ru.playlistmaker
import org.junit.Assert.assertEquals
import org.junit.Test
class DurationTest {
    @Test fun trackMappingPreservesFavorite() {
        val entity = TrackEntity(42, "Title", "Artist", 1000, "art", "preview", true)
        assertEquals(entity, entity.toTrack().toEntity())
    }
    @Test fun formatsDurations() {
        assertEquals("00:00", duration(0))
        assertEquals("01:05", duration(65000))
        assertEquals("12:09", duration(729000))
    }
}

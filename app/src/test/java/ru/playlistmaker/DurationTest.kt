package ru.playlistmaker
import ru.playlistmaker.data.TrackEntity
import ru.playlistmaker.data.toEntity
import ru.playlistmaker.data.toTrack
import ru.playlistmaker.domain.formatDuration
import org.junit.Assert.assertEquals
import org.junit.Test
class DurationTest {
    @Test fun trackMappingPreservesFavorite() {
        val entity = TrackEntity(42, "Title", "Artist", 1000, "art", "preview", true)
        assertEquals(entity, entity.toTrack().toEntity())
    }
    @Test fun formatsDurations() {
        assertEquals("00:00", formatDuration(0))
        assertEquals("01:05", formatDuration(65000))
        assertEquals("12:09", formatDuration(729000))
    }
}

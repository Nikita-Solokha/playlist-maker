package ru.playlistmaker

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28], application = android.app.Application::class)
class MusicDaoTest {
    private lateinit var db: AppDatabase
    private lateinit var dao: MusicDao
    private val first = TrackEntity(1, "One", "Artist", 1000, "", "")
    private val second = TrackEntity(2, "Two", "Artist", 2000, "", "")
    @Before fun setup() { db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(), AppDatabase::class.java).allowMainThreadQueries().build(); dao = db.music() }
    @After fun close() { db.close() }
    @Test fun mergePreservesTracksWithoutDuplicatesAndDeletesSource() = runBlocking {
        val a = dao.addPlaylist(PlaylistEntity(name="A", description="")); val b = dao.addPlaylist(PlaylistEntity(name="B", description=""))
        dao.addTrack(a, first); dao.addTrack(a, second); dao.addTrack(b, first)
        assertTrue(dao.merge(a, b)); assertNull(dao.playlist(a)); assertEquals(setOf(1L, 2L), dao.playlistTracks(b).first().map { it.id }.toSet())
    }
    @Test fun deletingPlaylistRetainsFavoriteTracksAndOtherPlaylistLinks() = runBlocking {
        val a = dao.addPlaylist(PlaylistEntity(name="A", description="")); val b = dao.addPlaylist(PlaylistEntity(name="B", description=""))
        dao.addTrack(a, first); dao.addTrack(b, first); dao.toggle(first); dao.deletePlaylist(a)
        assertNull(dao.playlist(a)); assertEquals(listOf(1L), dao.playlistTracks(b).first().map { it.id }); assertTrue(dao.track(1)!!.isFavorite)
    }
    @Test fun deletingTrackRemovesOnlyTheSelectedPlaylistLink() = runBlocking {
        val a = dao.addPlaylist(PlaylistEntity(name="A", description="")); val b = dao.addPlaylist(PlaylistEntity(name="B", description=""))
        dao.addTrack(a, first); dao.addTrack(b, first); dao.removeTrack(a, first.id)
        assertTrue(dao.playlistTracks(a).first().isEmpty()); assertEquals(listOf(1L), dao.playlistTracks(b).first().map { it.id })
    }
    @Test fun updatingCachedMetadataPreservesLinksAndFavorite() = runBlocking {
        val a = dao.addPlaylist(PlaylistEntity(name="A", description="")); dao.addTrack(a, first); dao.toggle(first); dao.cache(first.copy(title="Updated"))
        assertEquals("Updated", dao.playlistTracks(a).first().single().title); assertTrue(dao.track(first.id)!!.isFavorite)
    }
}

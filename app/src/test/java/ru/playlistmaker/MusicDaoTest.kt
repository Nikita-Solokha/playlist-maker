package ru.playlistmaker

import android.content.Context
import ru.playlistmaker.data.AppDatabase
import ru.playlistmaker.data.MIGRATION_1_2
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import ru.playlistmaker.data.MusicDao
import ru.playlistmaker.data.PlaylistEntity
import ru.playlistmaker.data.TrackEntity
import ru.playlistmaker.data.TrackDto
import ru.playlistmaker.data.TracksRepositoryImpl
import ru.playlistmaker.data.NetworkClient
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
    @Test fun repositoryMapsDtoAndFormatsDuration() = runBlocking {
        val client = object : NetworkClient {
            override suspend fun search(term: String) = listOf(
                TrackDto(42, "Song", "Artist", 65000, "art", "preview"),
                TrackDto(null, "Invalid", "Artist", 0, null, null),
            )
        }
        val result = TracksRepositoryImpl(client, dao).search("song")
        assertEquals(1, result.size)
        assertEquals("01:05", result.single().durationText)
        assertEquals("Song", dao.track(42)?.title)
    }

    @Test fun migrationAddsEmptyCoverWithoutLosingPlaylist() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val config = SupportSQLiteOpenHelper.Configuration.builder(context).name(null)
            .callback(object : SupportSQLiteOpenHelper.Callback(1) {
                override fun onCreate(db: SupportSQLiteDatabase) {
                    db.execSQL("CREATE TABLE playlists (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, name TEXT NOT NULL, description TEXT NOT NULL)")
                    db.execSQL("INSERT INTO playlists(name, description) VALUES ('Old playlist', 'Saved')")
                }
                override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
            }).build()
        val helper = FrameworkSQLiteOpenHelperFactory().create(config)
        try {
            val sql = helper.writableDatabase
            MIGRATION_1_2.migrate(sql)
            sql.query("SELECT name, description, coverPath FROM playlists").use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals("Old playlist", cursor.getString(0))
                assertEquals("Saved", cursor.getString(1))
                assertEquals("", cursor.getString(2))
            }
        } finally { helper.close() }
    }

    @Test fun roomOpensDatabaseCreatedByPreviousVersion() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val name = "migration-check.db"
        context.deleteDatabase(name)
        context.openOrCreateDatabase(name, Context.MODE_PRIVATE, null).use { sql ->
            sql.execSQL("CREATE TABLE IF NOT EXISTS tracks (id INTEGER NOT NULL PRIMARY KEY, title TEXT NOT NULL, artist TEXT NOT NULL, duration INTEGER NOT NULL, artwork TEXT NOT NULL, preview TEXT NOT NULL, isFavorite INTEGER NOT NULL)")
            sql.execSQL("CREATE TABLE IF NOT EXISTS playlists (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, name TEXT NOT NULL, description TEXT NOT NULL)")
            sql.execSQL("CREATE TABLE IF NOT EXISTS playlist_tracks (playlistId INTEGER NOT NULL, trackId INTEGER NOT NULL, PRIMARY KEY(playlistId, trackId), FOREIGN KEY(playlistId) REFERENCES playlists(id) ON UPDATE NO ACTION ON DELETE CASCADE, FOREIGN KEY(trackId) REFERENCES tracks(id) ON UPDATE NO ACTION ON DELETE CASCADE)")
            sql.execSQL("CREATE INDEX IF NOT EXISTS index_playlist_tracks_trackId ON playlist_tracks(trackId)")
            sql.execSQL("INSERT INTO playlists(name, description) VALUES ('Existing', 'Preserved')")
            sql.version = 1
        }
        val migrated = Room.databaseBuilder(context, AppDatabase::class.java, name).addMigrations(MIGRATION_1_2).allowMainThreadQueries().build()
        try {
            val row = migrated.music().playlists().first().single().playlist
            assertEquals("Existing", row.name)
            assertEquals("Preserved", row.description)
            assertEquals("", row.coverPath)
        } finally { migrated.close(); context.deleteDatabase(name) }
    }

    @Test fun removingFavoriteUpdatesDatabaseAndFavoriteFlow() = runBlocking {
        dao.toggle(first)
        assertEquals(listOf(first.id), dao.favorites().first().map { it.id })
        dao.toggle(first)
        assertTrue(dao.favorites().first().isEmpty())
        assertFalse(dao.track(first.id)!!.isFavorite)
    }

}

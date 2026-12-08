package ru.playlistmaker

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import androidx.room.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

@Entity(tableName = "tracks")
data class TrackEntity(@PrimaryKey val id: Long, val title: String, val artist: String, val duration: Long, val artwork: String, val preview: String, val isFavorite: Boolean = false)
data class Track(val id: Long, val title: String, val artist: String, val duration: Long, val artwork: String, val preview: String, val isFavorite: Boolean = false)
fun TrackEntity.toTrack() = Track(id, title, artist, duration, artwork, preview, isFavorite)
fun Track.toEntity() = TrackEntity(id, title, artist, duration, artwork, preview, isFavorite)
@Entity(tableName = "playlists")
data class PlaylistEntity(@PrimaryKey(autoGenerate = true) val id: Long = 0, val name: String, val description: String)
@Entity(tableName = "playlist_tracks", primaryKeys = ["playlistId", "trackId"], foreignKeys = [ForeignKey(entity = PlaylistEntity::class, parentColumns = ["id"], childColumns = ["playlistId"], onDelete = ForeignKey.CASCADE), ForeignKey(entity = TrackEntity::class, parentColumns = ["id"], childColumns = ["trackId"], onDelete = ForeignKey.CASCADE)], indices = [Index("trackId")])
data class PlaylistTrack(val playlistId: Long, val trackId: Long)

data class PlaylistCount(@Embedded val playlist: PlaylistEntity, val count: Int)

@Dao
abstract class MusicDao {
    @Query("SELECT p.*, COUNT(pt.trackId) AS count FROM playlists p LEFT JOIN playlist_tracks pt ON p.id=pt.playlistId GROUP BY p.id ORDER BY p.id DESC") abstract fun playlists(): Flow<List<PlaylistCount>>
    @Query("SELECT * FROM tracks WHERE isFavorite=1 ORDER BY title") abstract fun favorites(): Flow<List<TrackEntity>>
    @Query("SELECT tracks.* FROM tracks JOIN playlist_tracks ON tracks.id=playlist_tracks.trackId WHERE playlist_tracks.playlistId=:id ORDER BY tracks.title") abstract fun playlistTracks(id: Long): Flow<List<TrackEntity>>
    @Query("SELECT * FROM playlists WHERE id=:id") abstract suspend fun playlist(id: Long): PlaylistEntity?
    @Query("SELECT * FROM tracks WHERE id=:id") abstract suspend fun track(id: Long): TrackEntity?
    @Insert abstract suspend fun addPlaylist(p: PlaylistEntity): Long
    @Insert(onConflict = OnConflictStrategy.IGNORE) protected abstract suspend fun insertTrack(t: TrackEntity): Long
    @Update protected abstract suspend fun updateTrack(t: TrackEntity)
    protected suspend fun putTrack(t: TrackEntity) { if (insertTrack(t) == -1L) updateTrack(t) }
    @Insert(onConflict = OnConflictStrategy.IGNORE) protected abstract suspend fun link(t: PlaylistTrack): Long
    @Query("UPDATE tracks SET isFavorite=:value WHERE id=:id") protected abstract suspend fun setFavorite(id: Long, value: Boolean)
    @Query("DELETE FROM playlists WHERE id=:id") protected abstract suspend fun deletePlaylistRow(id: Long)
    @Query("DELETE FROM playlist_tracks WHERE playlistId=:playlist AND trackId=:track") protected abstract suspend fun unlink(playlist: Long, track: Long)
    @Query("INSERT OR IGNORE INTO playlist_tracks(playlistId,trackId) SELECT :target,trackId FROM playlist_tracks WHERE playlistId=:source") protected abstract suspend fun copyTracks(source: Long, target: Long)
    @Query("DELETE FROM tracks WHERE isFavorite=0 AND NOT EXISTS (SELECT 1 FROM playlist_tracks WHERE trackId=tracks.id)") protected abstract suspend fun removeUnused()
    @Transaction open suspend fun cache(t: TrackEntity) { val old = track(t.id); putTrack(t.copy(isFavorite = old?.isFavorite ?: false)) }
    @Transaction open suspend fun toggle(t: TrackEntity) { val old = track(t.id); putTrack(t.copy(isFavorite = !(old?.isFavorite ?: false))) }
    @Transaction open suspend fun addTrack(playlist: Long, t: TrackEntity): Boolean { if (this.playlist(playlist) == null) return false; cache(t); return link(PlaylistTrack(playlist, t.id)) != -1L }
    @Transaction open suspend fun deletePlaylist(id: Long) { deletePlaylistRow(id); removeUnused() }
    @Transaction open suspend fun removeTrack(playlist: Long, track: Long) { unlink(playlist, track); removeUnused() }
    @Transaction open suspend fun merge(source: Long, target: Long): Boolean { if (source == target || playlist(source) == null || playlist(target) == null) return false; copyTracks(source, target); deletePlaylistRow(source); removeUnused(); return true }
}
@Database(entities = [TrackEntity::class, PlaylistEntity::class, PlaylistTrack::class], version = 1, exportSchema = false)
abstract class AppDatabase : RoomDatabase() { abstract fun music(): MusicDao }

interface NetworkClient { suspend fun search(term: String): List<Track> }
data class ItunesResponse(val results: List<ItunesTrack>)
data class ItunesTrack(val trackId: Long?, val trackName: String?, val artistName: String?, val trackTimeMillis: Long?, val artworkUrl100: String?, val previewUrl: String?)
interface ItunesApi {
    @retrofit2.http.GET("search") suspend fun search(@retrofit2.http.Query("term") term: String, @retrofit2.http.Query("entity") entity: String = "song", @retrofit2.http.Query("limit") limit: Int = 50): ItunesResponse
}
class ItunesClient(private val api: ItunesApi) : NetworkClient {
    override suspend fun search(term: String): List<Track> = api.search(term).results.mapNotNull { item ->
        item.trackId?.let { Track(it, item.trackName.orEmpty(), item.artistName.orEmpty(), item.trackTimeMillis ?: 0, item.artworkUrl100.orEmpty(), item.previewUrl.orEmpty()) }
    }
}
interface TracksRepository { suspend fun search(term: String): List<Track> }
class TracksRepositoryImpl(private val client: NetworkClient, private val dao: MusicDao) : TracksRepository {
    override suspend fun search(term: String): List<Track> = client.search(term).also { list -> list.forEach { dao.cache(it.toEntity()) } }
}
private val Context.historyStore by preferencesDataStore(name = "history")
class SearchHistory(private val context: Context) {
    private val key = stringPreferencesKey("queries")
    val queries: Flow<List<String>> = context.historyStore.data.map { it[key]?.split('\n')?.filter(String::isNotBlank) ?: emptyList() }
    suspend fun add(query: String) { context.historyStore.edit { val old = it[key]?.split('\n') ?: emptyList(); it[key] = (listOf(query) + old.filterNot { value -> value == query }).take(10).joinToString("\n") } }
    suspend fun clear() { context.historyStore.edit { it.remove(key) } }
}

class MusicRepository(private val dao: MusicDao) {
    fun playlists() = dao.playlists()
    fun favorites() = dao.favorites().map { list -> list.map { it.toTrack() } }
    fun playlistTracks(id: Long) = dao.playlistTracks(id).map { list -> list.map { it.toTrack() } }
    suspend fun track(id: Long) = dao.track(id)?.toTrack()
    suspend fun addPlaylist(p: PlaylistEntity) = dao.addPlaylist(p)
    suspend fun toggle(t: Track) = dao.toggle(t.toEntity())
    suspend fun addTrack(id: Long, t: Track) = dao.addTrack(id, t.toEntity())
    suspend fun deletePlaylist(id: Long) = dao.deletePlaylist(id)
    suspend fun removeTrack(playlist: Long, track: Long) = dao.removeTrack(playlist, track)
    suspend fun merge(source: Long, target: Long) = dao.merge(source, target)
}

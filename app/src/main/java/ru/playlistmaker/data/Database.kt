package ru.playlistmaker.data

import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.RoomDatabase
import androidx.room.Transaction
import androidx.room.Update
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.flow.Flow
import ru.playlistmaker.domain.Playlist
import ru.playlistmaker.domain.Track

@Entity(tableName = "tracks")
data class TrackEntity(@PrimaryKey val id: Long, val title: String, val artist: String, val duration: Long, val artwork: String, val preview: String, val isFavorite: Boolean = false)
@Entity(tableName = "playlists")
data class PlaylistEntity(@PrimaryKey(autoGenerate = true) val id: Long = 0, val name: String, val description: String, @ColumnInfo(defaultValue = "''") val coverPath: String = "")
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
@Database(entities = [TrackEntity::class, PlaylistEntity::class, PlaylistTrack::class], version = 2, exportSchema = false)
abstract class AppDatabase : RoomDatabase() { abstract fun music(): MusicDao }


fun TrackEntity.toTrack() = Track(id, title, artist, duration, artwork, preview, isFavorite)
fun Track.toEntity() = TrackEntity(id, title, artist, duration, artwork, preview, isFavorite)
fun PlaylistEntity.toPlaylist() = Playlist(id, name, description, coverPath)
fun Playlist.toEntity() = PlaylistEntity(id, name, description, coverPath)

val MIGRATION_1_2 = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE playlists ADD COLUMN coverPath TEXT NOT NULL DEFAULT ''")
    }
}

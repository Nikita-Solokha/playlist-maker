package ru.playlistmaker.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import ru.playlistmaker.domain.MusicRepository
import ru.playlistmaker.domain.Playlist
import ru.playlistmaker.domain.PlaylistSummary
import ru.playlistmaker.domain.SearchHistoryRepository
import ru.playlistmaker.domain.Track

private val Context.historyStore by preferencesDataStore(name = "history")
class SearchHistory(private val context: Context) : SearchHistoryRepository {
    private val key = stringPreferencesKey("queries")
    override val queries: Flow<List<String>> = context.historyStore.data.map { it[key]?.split('\n')?.filter(String::isNotBlank) ?: emptyList() }
    override suspend fun add(query: String) { context.historyStore.edit { val old = it[key]?.split('\n') ?: emptyList(); it[key] = (listOf(query) + old.filterNot { value -> value == query }).take(10).joinToString("\n") } }
    override suspend fun clear() { context.historyStore.edit { it.remove(key) } }
}

class MusicRepositoryImpl(private val dao: MusicDao) : MusicRepository {
    override fun playlists() = dao.playlists().map { rows -> rows.map { PlaylistSummary(it.playlist.toPlaylist(), it.count) } }
    override fun favorites() = dao.favorites().map { rows -> rows.map { it.toTrack() } }
    override fun playlistTracks(id: Long) = dao.playlistTracks(id).map { rows -> rows.map { it.toTrack() } }
    override suspend fun track(id: Long) = dao.track(id)?.toTrack()
    override suspend fun addPlaylist(playlist: Playlist) = dao.addPlaylist(playlist.toEntity())
    override suspend fun toggle(track: Track) = dao.toggle(track.toEntity())
    override suspend fun addTrack(id: Long, track: Track) = dao.addTrack(id, track.toEntity())
    override suspend fun deletePlaylist(id: Long) = dao.deletePlaylist(id)
    override suspend fun removeTrack(playlist: Long, track: Long) = dao.removeTrack(playlist, track)
    override suspend fun merge(source: Long, target: Long) = dao.merge(source, target)
}

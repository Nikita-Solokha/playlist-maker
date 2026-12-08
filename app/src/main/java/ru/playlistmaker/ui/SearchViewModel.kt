package ru.playlistmaker.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import ru.playlistmaker.domain.MusicRepository
import ru.playlistmaker.domain.Playlist
import ru.playlistmaker.domain.SearchHistoryRepository
import ru.playlistmaker.domain.Track
import ru.playlistmaker.domain.TracksRepository

sealed interface SearchState { data object Initial : SearchState; data object Cleared : SearchState; data object Searching : SearchState; data class Success(val tracks: List<Track>) : SearchState; data object Fail : SearchState }
class SearchViewModel(private val dao: MusicRepository, private val repository: TracksRepository, private val historyStore: SearchHistoryRepository) : ViewModel() {
    val playlists = dao.playlists().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val favorites = dao.favorites().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val history = historyStore.queries.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    private val _search = MutableStateFlow<SearchState>(SearchState.Initial)
    val search = _search.asStateFlow()
    private val _current = MutableStateFlow<Track?>(null)
    val current = _current.asStateFlow()
    private var searchJob: Job? = null
    var lastQuery = ""; private set
    fun search(query: String) { if (query.isBlank()) return; lastQuery = query; searchJob?.cancel(); searchJob = viewModelScope.launch { _search.value = SearchState.Searching; try { val result = repository.search(query); historyStore.add(query); _search.value = SearchState.Success(result) } catch (e: CancellationException) { throw e } catch (_: Exception) { _search.value = SearchState.Fail } } }
    fun clearSearch() { searchJob?.cancel(); lastQuery = ""; _search.value = SearchState.Cleared }
    fun clearHistory() { viewModelScope.launch { historyStore.clear() } }
    fun tracks(id: Long) = dao.playlistTracks(id)
    fun select(t: Track) { _current.value = t; viewModelScope.launch { val stored = dao.track(t.id) ?: t; if (_current.value?.id == t.id) _current.value = stored } }
    fun toggleFavorite(track: Track? = _current.value) { track ?: return; viewModelScope.launch { dao.toggle(track); if (_current.value?.id == track.id) _current.value = dao.track(track.id) } }
    fun create(name: String, description: String, coverPath: String = "") { if (name.isNotBlank()) viewModelScope.launch { dao.addPlaylist(Playlist(name = name.trim(), description = description.trim(), coverPath = coverPath)) } }
    fun addToPlaylist(id: Long, onResult: (Boolean) -> Unit) { val t = _current.value ?: return; viewModelScope.launch { onResult(dao.addTrack(id, t)) } }
    fun deletePlaylist(id: Long) { viewModelScope.launch { dao.deletePlaylist(id) } }
    fun deleteTrack(playlist: Long, track: Long) { viewModelScope.launch { dao.removeTrack(playlist, track) } }
    fun merge(source: Long, target: Long, onDone: (Boolean) -> Unit) { viewModelScope.launch { onDone(dao.merge(source, target)) } }
}

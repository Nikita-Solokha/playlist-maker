package ru.playlistmaker

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import ru.playlistmaker.domain.MusicRepository
import ru.playlistmaker.domain.Playlist
import ru.playlistmaker.domain.PlaylistSummary
import ru.playlistmaker.domain.SearchHistoryRepository
import ru.playlistmaker.domain.Track
import ru.playlistmaker.domain.TracksRepository
import ru.playlistmaker.ui.SearchState
import ru.playlistmaker.ui.SearchViewModel

@OptIn(ExperimentalCoroutinesApi::class)
class SearchViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val history = object : SearchHistoryRepository {
        override val queries = MutableStateFlow(emptyList<String>())
        override suspend fun add(query: String) = Unit
        override suspend fun clear() = Unit
    }
    private val music = object : MusicRepository {
        override fun playlists(): Flow<List<PlaylistSummary>> = MutableStateFlow(emptyList())
        override fun favorites(): Flow<List<Track>> = MutableStateFlow(emptyList())
        override fun playlistTracks(id: Long): Flow<List<Track>> = MutableStateFlow(emptyList())
        override suspend fun track(id: Long): Track? = null
        override suspend fun addPlaylist(playlist: Playlist): Long = 1
        override suspend fun toggle(track: Track) = Unit
        override suspend fun addTrack(id: Long, track: Track) = true
        override suspend fun deletePlaylist(id: Long) = Unit
        override suspend fun removeTrack(playlist: Long, track: Long) = Unit
        override suspend fun merge(source: Long, target: Long) = true
    }
    @Before fun setup() { Dispatchers.setMain(dispatcher) }
    @After fun reset() { Dispatchers.resetMain() }
    @Test fun clearCancelsPendingSearchAndPreventsOldResultsReturning() = runTest(dispatcher) {
        val response = CompletableDeferred<List<Track>>()
        val vm = SearchViewModel(music, object : TracksRepository {
            override suspend fun search(term: String) = response.await()
        }, history)
        vm.search("old")
        runCurrent()
        assertEquals(SearchState.Searching, vm.search.value)
        vm.clearSearch()
        response.complete(listOf(Track(1, "old", "artist", 0, "", "")))
        advanceUntilIdle()
        assertEquals(SearchState.Cleared, vm.search.value)
    }
}

package ru.playlistmaker
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.*
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
@OptIn(ExperimentalCoroutinesApi::class)
class SearchViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    @Before fun setup() { Dispatchers.setMain(dispatcher) }
    @After fun reset() { Dispatchers.resetMain() }
    @Test fun retryRepeatsFailedQuery() = runTest(dispatcher) {
        var calls=0
        val vm=SearchViewModel(object: TracksRepository { override suspend fun search(query:String):List<Track> { calls++; if(calls==1) error("network"); return listOf(Track(1,query,"artist",0,"")) } })
        vm.search("song"); advanceUntilIdle(); assertEquals(SearchState.Fail,vm.state.value)
        vm.retry(); advanceUntilIdle(); assertEquals("song",(vm.state.value as SearchState.Success).tracks.single().title); assertEquals(2,calls)
    }
}

package ru.playlistmaker
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.GET
import retrofit2.http.Query
import java.util.Locale

data class Track(val id: Long, val title: String, val artist: String, val duration: Long, val artwork: String, val preview: String = "", val isFavorite: Boolean = false)
data class SearchResponse(val results: List<ItunesTrack>)
data class ItunesTrack(val trackId: Long?, val trackName: String?, val artistName: String?, val trackTimeMillis: Long?, val artworkUrl100: String?, val previewUrl: String?)
interface ItunesApi { @GET("search") suspend fun search(@Query("term") term: String, @Query("entity") entity: String = "song"): SearchResponse }
interface NetworkClient { suspend fun search(query: String): List<Track> }
class ItunesClient : NetworkClient {
    private val api: ItunesApi by lazy { Retrofit.Builder().baseUrl("https://itunes.apple.com/").addConverterFactory(GsonConverterFactory.create()).build().create(ItunesApi::class.java) }
    override suspend fun search(query: String): List<Track> = api.search(query).results.mapNotNull { item -> item.trackId?.let { Track(it,item.trackName.orEmpty(),item.artistName.orEmpty(),item.trackTimeMillis?:0,item.artworkUrl100.orEmpty(),item.previewUrl.orEmpty()) } }
}
interface TracksRepository { suspend fun search(query: String): List<Track> }
class TracksRepositoryImpl(private val client: NetworkClient): TracksRepository { override suspend fun search(query: String)=client.search(query) }
sealed interface SearchState { data object Initial: SearchState; data object Searching: SearchState; data object Fail: SearchState; data class Success(val tracks: List<Track>): SearchState }
class SearchViewModel(private val repository: TracksRepository = TracksRepositoryImpl(ItunesClient())): ViewModel() {
    private val mutable = MutableStateFlow<SearchState>(SearchState.Initial)
    val state = mutable.asStateFlow()
    private var lastQuery = ""
    fun search(query: String) { if(query.isBlank()) return; lastQuery=query; viewModelScope.launch { mutable.value=SearchState.Searching; try { mutable.value=SearchState.Success(repository.search(query)) } catch (_:Exception) { mutable.value=SearchState.Fail } } }
    fun retry() = search(lastQuery)
}
fun duration(ms: Long): String = String.format(Locale.ROOT,"%02d:%02d",ms/60000,(ms/1000)%60)

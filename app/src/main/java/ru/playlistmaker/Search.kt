package ru.playlistmaker
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.GET
import retrofit2.http.Query
import java.util.Locale

data class Track(val id: Long, val title: String, val artist: String, val duration: Long, val artwork: String)
data class SearchResponse(val results: List<ItunesTrack>)
data class ItunesTrack(val trackId: Long?, val trackName: String?, val artistName: String?, val trackTimeMillis: Long?, val artworkUrl100: String?)
interface ItunesApi { @GET("search") suspend fun search(@Query("term") term: String, @Query("entity") entity: String = "song"): SearchResponse }
private val api: ItunesApi by lazy { Retrofit.Builder().baseUrl("https://itunes.apple.com/").addConverterFactory(GsonConverterFactory.create()).build().create(ItunesApi::class.java) }
suspend fun searchTracks(query: String): List<Track> = api.search(query).results.mapNotNull { item -> item.trackId?.let { Track(it,item.trackName.orEmpty(),item.artistName.orEmpty(),item.trackTimeMillis?:0,item.artworkUrl100.orEmpty()) } }
fun duration(ms: Long): String = String.format(Locale.ROOT,"%02d:%02d",ms/60000,(ms/1000)%60)

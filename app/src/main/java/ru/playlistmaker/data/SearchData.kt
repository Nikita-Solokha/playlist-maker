package ru.playlistmaker.data

import retrofit2.http.GET
import retrofit2.http.Query
import ru.playlistmaker.domain.Track
import ru.playlistmaker.domain.TracksRepository
import ru.playlistmaker.domain.formatDuration

data class ItunesResponse(val results: List<TrackDto> = emptyList())
data class TrackDto(
    val trackId: Long?,
    val trackName: String?,
    val artistName: String?,
    val trackTimeMillis: Long?,
    val artworkUrl100: String?,
    val previewUrl: String?,
)

interface ItunesApi {
    @GET("search")
    suspend fun search(@Query("term") term: String, @Query("entity") entity: String = "song", @Query("limit") limit: Int = 50): ItunesResponse
}

interface NetworkClient { suspend fun search(term: String): List<TrackDto> }
class ItunesClient(private val api: ItunesApi) : NetworkClient {
    override suspend fun search(term: String): List<TrackDto> = api.search(term).results
}

class TracksRepositoryImpl(private val client: NetworkClient, private val dao: MusicDao) : TracksRepository {
    override suspend fun search(term: String): List<Track> = client.search(term).mapNotNull { dto ->
        val id = dto.trackId ?: return@mapNotNull null
        val duration = dto.trackTimeMillis ?: 0L
        Track(id, dto.trackName.orEmpty(), dto.artistName.orEmpty(), duration,
            dto.artworkUrl100.orEmpty(), dto.previewUrl.orEmpty(), durationText = formatDuration(duration))
    }.also { tracks -> tracks.forEach { dao.cache(it.toEntity()) } }
}

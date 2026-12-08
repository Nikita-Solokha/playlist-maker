package ru.playlistmaker.domain

import kotlinx.coroutines.flow.Flow

interface TracksRepository {
    suspend fun search(term: String): List<Track>
}

interface MusicRepository {
    fun playlists(): Flow<List<PlaylistSummary>>
    fun favorites(): Flow<List<Track>>
    fun playlistTracks(id: Long): Flow<List<Track>>
    suspend fun track(id: Long): Track?
    suspend fun addPlaylist(playlist: Playlist): Long
    suspend fun toggle(track: Track)
    suspend fun addTrack(id: Long, track: Track): Boolean
    suspend fun deletePlaylist(id: Long)
    suspend fun removeTrack(playlist: Long, track: Long)
    suspend fun merge(source: Long, target: Long): Boolean
}

interface SearchHistoryRepository {
    val queries: Flow<List<String>>
    suspend fun add(query: String)
    suspend fun clear()
}

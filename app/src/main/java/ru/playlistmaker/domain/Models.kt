package ru.playlistmaker.domain

import java.util.Locale

data class Track(
    val id: Long,
    val title: String,
    val artist: String,
    val duration: Long,
    val artwork: String,
    val preview: String,
    val isFavorite: Boolean = false,
    val durationText: String = formatDuration(duration),
)

data class Playlist(val id: Long = 0, val name: String, val description: String, val coverPath: String = "")
data class PlaylistSummary(val playlist: Playlist, val count: Int)

fun formatDuration(milliseconds: Long): String =
    String.format(Locale.ROOT, "%02d:%02d", milliseconds.coerceAtLeast(0) / 60000, (milliseconds.coerceAtLeast(0) / 1000) % 60)

package ru.playlistmaker

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import ru.playlistmaker.domain.MusicRepository
import ru.playlistmaker.domain.Playlist
import ru.playlistmaker.domain.PlaylistSummary
import ru.playlistmaker.domain.SearchHistoryRepository
import ru.playlistmaker.domain.Track
import ru.playlistmaker.domain.TracksRepository
import ru.playlistmaker.ui.PlaylistHost
import ru.playlistmaker.ui.SearchViewModel

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28], application = android.app.Application::class)
class PlaylistUiTest {
    @get:Rule val compose = createComposeRule()
    private val track = Track(1, "Test song", "Artist", 65000, "", "")
    private val music = FakeMusicRepository()
    private val search = object : TracksRepository {
        override suspend fun search(term: String) = if (term == "missing") emptyList() else listOf(track)
    }
    private val history = object : SearchHistoryRepository {
        override val queries = MutableStateFlow(emptyList<String>())
        override suspend fun add(query: String) = Unit
        override suspend fun clear() = Unit
    }
    @Before fun setUp() {
        val vm = SearchViewModel(music, search, history)
        compose.setContent { MaterialTheme { PlaylistHost(vm) } }
    }
    @Test fun clearHidesResultsAndClearButtonAndEmptySearchIsVisible() {
        compose.onNodeWithText("Поиск").performClick()
        compose.onNode(hasSetTextAction()).performTextInput("song")
        compose.onNodeWithContentDescription("Поиск").performClick()
        compose.onNodeWithText("Test song").assertIsDisplayed()
        compose.onNodeWithContentDescription("Очистить").performClick()
        compose.onNodeWithText("Test song").assertDoesNotExist()
        compose.onNodeWithContentDescription("Очистить").assertDoesNotExist()
        compose.onNode(hasSetTextAction()).performTextInput("missing")
        compose.onNodeWithContentDescription("Поиск").performClick()
        compose.onNodeWithText("Ничего не найдено").assertIsDisplayed()
    }
    @Test fun playlistOpensAndTrackCanBeRemovedWithConfirmation() {
        music.playlistTracks.value = listOf(track)
        compose.onNodeWithText("Плейлисты").performClick()
        compose.onNodeWithText("My list").performClick()
        compose.onNodeWithContentDescription("Обложка плейлиста").assertIsDisplayed()
        compose.onNodeWithText("Test song").assertIsDisplayed()
        compose.onNodeWithText("Test song").performTouchInput { longClick() }
        compose.onNodeWithText("Удалить трек «Test song» из плейлиста?").assertIsDisplayed()
        compose.onNode(hasText("Удалить") and hasAnyAncestor(isDialog())).performClick()
        compose.onNodeWithText("Test song").assertDoesNotExist()
        compose.onNodeWithText("My list").assertIsDisplayed()
    }
    @Test fun favoriteEmptyStateAndRemovalAreVisible() {
        music.favoriteTracks.value = listOf(track.copy(isFavorite = true))
        compose.onNodeWithText("Медиатека").performClick()
        compose.onNodeWithText("Избранное").performClick()
        compose.onNodeWithText("Test song").performTouchInput { longClick() }
        compose.onNodeWithText("В избранном пока нет треков").assertIsDisplayed()
    }
    @Test fun newPlaylistCanBeCreatedAndOpenedFromHome() {
        compose.onNodeWithText("Плейлисты").performClick()
        compose.onNodeWithText("+").performClick()
        compose.onNodeWithText("Название").performTextInput("Created list")
        compose.onNodeWithText("Сохранить").performClick()
        compose.onNodeWithText("Created list").performClick()
        compose.onNodeWithText("Created list").assertIsDisplayed()
    }
    @Test fun trackCanBeAddedToPlaylistFromSearch() {
        compose.onNodeWithText("Поиск").performClick()
        compose.onNode(hasSetTextAction()).performTextInput("song")
        compose.onNodeWithContentDescription("Поиск").performClick()
        compose.onNodeWithText("Test song").performClick()
        compose.onNodeWithText("Добавить в плейлист").performScrollTo().performClick()
        compose.waitUntil(5000) { compose.onAllNodesWithText("My list", useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("My list", useUnmergedTree = true).performClick()
        compose.onNodeWithText("Назад").performClick()
        compose.onNodeWithText("Назад").performClick()
        compose.onNodeWithText("Плейлисты").performClick()
        compose.onNodeWithText("My list").performClick()
        compose.onNodeWithText("Test song").assertIsDisplayed()
    }

    private inner class FakeMusicRepository : MusicRepository {
        private val playlist = Playlist(1, "My list", "Description")
        private val summaries = MutableStateFlow(listOf(PlaylistSummary(playlist, 0)))
        val playlistTracks = MutableStateFlow(emptyList<Track>())
        val favoriteTracks = MutableStateFlow(emptyList<Track>())
        override fun playlists(): Flow<List<PlaylistSummary>> = summaries
        override fun favorites(): Flow<List<Track>> = favoriteTracks
        override fun playlistTracks(id: Long): Flow<List<Track>> = playlistTracks
        override suspend fun track(id: Long): Track? = track.takeIf { it.id == id }
        override suspend fun addPlaylist(playlist: Playlist): Long {
            summaries.value = summaries.value + PlaylistSummary(playlist.copy(id = 2), 0)
            return 2
        }
        override suspend fun toggle(track: Track) { favoriteTracks.value = favoriteTracks.value.filterNot { it.id == track.id } }
        override suspend fun addTrack(id: Long, track: Track): Boolean { playlistTracks.value = (playlistTracks.value + track).distinctBy { it.id }; return true }
        override suspend fun deletePlaylist(id: Long) = Unit
        override suspend fun removeTrack(playlist: Long, track: Long) { playlistTracks.value = playlistTracks.value.filterNot { it.id == track } }
        override suspend fun merge(source: Long, target: Long): Boolean = true
    }
}

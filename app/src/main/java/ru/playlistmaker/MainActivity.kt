package ru.playlistmaker

import android.content.Intent
import android.content.ActivityNotFoundException
import android.media.MediaPlayer
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import org.koin.androidx.compose.koinViewModel
import coil.compose.AsyncImage
import java.util.Locale

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) { super.onCreate(savedInstanceState); setContent { MaterialTheme { PlaylistHost() } } }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun PlaylistHost(vm: SearchViewModel = koinViewModel()) {
    var page by rememberSaveable { mutableStateOf("home") }; var previous by rememberSaveable { mutableStateOf("search") }
    var playlistId by rememberSaveable { mutableLongStateOf(0) }; var query by rememberSaveable { mutableStateOf("") }
    var playlistName by rememberSaveable { mutableStateOf("") }; var description by rememberSaveable { mutableStateOf("") }
    var actionPlaylist by remember { mutableStateOf<PlaylistEntity?>(null) }; var deletePlaylist by remember { mutableStateOf<PlaylistEntity?>(null) }
    var deleteTrack by remember { mutableStateOf<Track?>(null) }; var mergeSource by remember { mutableStateOf<PlaylistEntity?>(null) }; var mergeTarget by remember { mutableStateOf<PlaylistEntity?>(null) }
    var chooseTrackPlaylist by remember { mutableStateOf(false) }; var playing by remember { mutableStateOf(false) }
    val playlists by vm.playlists.collectAsState(); val favorites by vm.favorites.collectAsState(); val history by vm.history.collectAsState(); val search by vm.search.collectAsState(); val current by vm.current.collectAsState()
    val context = LocalContext.current; val player = remember { MediaPlayer() }
    DisposableEffect(Unit) { onDispose { player.release() } }
    fun back() { page = when(page) { "track" -> previous; "playlist", "new" -> "playlists"; "playlists", "favorites" -> "library"; else -> "home" } }
    BackHandler(enabled = page != "home") { back() }
    val currentPlaylist = playlists.firstOrNull { it.playlist.id == playlistId }?.playlist
    val tracks by remember(playlistId) { vm.tracks(playlistId) }.collectAsState(initial = emptyList())
    fun select(t: Track) { previous = page; vm.select(t); player.reset(); playing = false; page = "track" }
    Scaffold(topBar = { if (page != "home") TextButton(onClick = { back() }) { Text(stringResource(R.string.back)) } }, floatingActionButton = { if(page == "playlists") FloatingActionButton(onClick = { playlistName = ""; description = ""; page = "new" }) { Text("+") } }) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            when(page) {
                "home" -> { Text(stringResource(R.string.app_name), style = MaterialTheme.typography.headlineMedium); Button(onClick = { page="search" }) { Text(stringResource(R.string.search)) }; Button(onClick = { page="library" }) { Text(stringResource(R.string.library)) }; Button(onClick = { page="settings" }) { Text(stringResource(R.string.settings)) } }
                "library" -> { Button(onClick = { page="favorites" }) { Text(stringResource(R.string.favorites)) }; Button(onClick = { page="playlists" }) { Text(stringResource(R.string.playlists)) } }
                "search" -> {
                    Row(verticalAlignment = Alignment.CenterVertically) { OutlinedTextField(query, { query=it }, Modifier.weight(1f), singleLine=true, label={ Text(stringResource(R.string.search)) }); TextButton(onClick={query=""}) { Text(stringResource(R.string.clear)) }; Button(onClick={vm.search(query)}) { Text("⌕") } }
                    when(val state=search) {
                        SearchState.Initial -> { history.forEach { h -> TextButton(onClick={query=h; vm.search(h)}) { Text(h) } }; if(history.isNotEmpty()) TextButton(onClick=vm::clearHistory) { Text(stringResource(R.string.clear_history)) } }
                        SearchState.Searching -> CircularProgressIndicator()
                        SearchState.Fail -> { Text(stringResource(R.string.error)); Button(onClick={vm.search(vm.lastQuery)}) { Text(stringResource(R.string.retry)) } }
                        is SearchState.Success -> if(state.tracks.isEmpty()) Text(stringResource(R.string.empty)) else TrackList(state.tracks, onClick=::select)
                    }
                }
                "favorites" -> TrackList(favorites, onClick=::select, onLong={ vm.toggleFavorite(it) })
                "playlists" -> LazyColumn { items(playlists, key={it.playlist.id}) { item -> Row(Modifier.fillMaxWidth().combinedClickable(onClick={playlistId=item.playlist.id;page="playlist"}, onLongClick={actionPlaylist=item.playlist}).padding(12.dp), horizontalArrangement=Arrangement.SpaceBetween) { Text(item.playlist.name); Text(pluralStringResource(R.plurals.track_count,item.count,item.count)) } } }
                "new" -> { OutlinedTextField(playlistName,{playlistName=it}, label={Text(stringResource(R.string.name))}); OutlinedTextField(description,{description=it}, label={Text(stringResource(R.string.description))}); Button(enabled=playlistName.isNotBlank(),onClick={vm.create(playlistName,description);page="playlists"}) { Text(stringResource(R.string.save)) } }
                "playlist" -> { currentPlaylist?.let { p -> Text(p.name,style=MaterialTheme.typography.headlineSmall); Text(p.description); TextButton(onClick={deletePlaylist=p}) { Text(stringResource(R.string.delete)) }; TrackList(tracks,onClick=::select,onLong={deleteTrack=it}) } }
                "track" -> current?.let { t ->
                    AsyncImage(model=t.artwork,contentDescription=null,placeholder=painterResource(R.drawable.cover_placeholder),error=painterResource(R.drawable.cover_placeholder),fallback=painterResource(R.drawable.cover_placeholder),modifier=Modifier.size(200.dp)); Text(t.title,style=MaterialTheme.typography.headlineSmall); Text(t.artist); Text(duration(t.duration))
                    Button(onClick={ if (playing) { player.pause(); playing=false } else if(t.preview.isNotBlank()) { try { player.reset(); player.setDataSource(t.preview); player.setOnPreparedListener { it.start(); playing=true }; player.setOnCompletionListener { playing=false }; player.prepareAsync() } catch (_:Exception) { playing=false } } }) { Text(stringResource(if(playing) R.string.pause else R.string.play)) }
                    Button(onClick={vm.toggleFavorite()}) { Text(stringResource(if(t.isFavorite) R.string.remove_favorite else R.string.add_favorite)) }; Button(onClick={chooseTrackPlaylist=true}) { Text(stringResource(R.string.add_playlist)) }
                }
                "settings" -> {
                    val shareText=stringResource(R.string.share_text); val address=stringResource(R.string.support_email); val subject=stringResource(R.string.email_subject); val body=stringResource(R.string.email_body); val url=stringResource(R.string.agreement_url)
                    Button(onClick={ context.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT,shareText),null)) }) { Text(stringResource(R.string.share)) }
                    Button(onClick={ val intent=Intent(Intent.ACTION_SENDTO,Uri.parse("mailto:"+Uri.encode(address))).putExtra(Intent.EXTRA_SUBJECT,subject).putExtra(Intent.EXTRA_TEXT,body); try { context.startActivity(intent) } catch (_: ActivityNotFoundException) {} }) { Text(stringResource(R.string.email)) }
                    Button(onClick={ val intent=Intent(Intent.ACTION_VIEW,Uri.parse(url)); try { context.startActivity(intent) } catch (_: ActivityNotFoundException) {} }) { Text(stringResource(R.string.agreement)) }
                }
            }
        }
    }
    actionPlaylist?.let { p -> AlertDialog(onDismissRequest={actionPlaylist=null},title={Text(stringResource(R.string.choose_action))},text={ Column { TextButton(onClick={actionPlaylist=null;deletePlaylist=p}) { Text(stringResource(R.string.delete)) }; TextButton(onClick={actionPlaylist=null;mergeSource=p}) { Text(stringResource(R.string.merge)) } } },confirmButton={TextButton(onClick={actionPlaylist=null}){Text(stringResource(R.string.cancel))}}) }
    deletePlaylist?.let { p -> AlertDialog(onDismissRequest={deletePlaylist=null},text={Text(stringResource(R.string.confirm_delete_playlist,p.name))},confirmButton={TextButton(onClick={vm.deletePlaylist(p.id);deletePlaylist=null;if(page=="playlist")page="playlists"}){Text(stringResource(R.string.delete))}},dismissButton={TextButton(onClick={deletePlaylist=null}){Text(stringResource(R.string.cancel))}}) }
    deleteTrack?.let { t -> AlertDialog(onDismissRequest={deleteTrack=null},text={Text(stringResource(R.string.confirm_delete_track,t.title))},confirmButton={TextButton(onClick={vm.deleteTrack(playlistId,t.id);deleteTrack=null}){Text(stringResource(R.string.delete))}},dismissButton={TextButton(onClick={deleteTrack=null}){Text(stringResource(R.string.cancel))}}) }
    if(chooseTrackPlaylist) ModalBottomSheet(onDismissRequest={chooseTrackPlaylist=false}) { Text(stringResource(R.string.choose_playlist)); playlists.forEach { p -> TextButton(onClick={vm.addToPlaylist(p.playlist.id) { added -> Toast.makeText(context,if(added) R.string.added else R.string.already_added,Toast.LENGTH_SHORT).show() };chooseTrackPlaylist=false}) { Text(p.playlist.name) } }; Spacer(Modifier.height(32.dp)) }
    mergeSource?.let { source -> if(mergeTarget==null) ModalBottomSheet(onDismissRequest={mergeSource=null}) { Text(stringResource(R.string.choose_playlist)); playlists.filter { it.playlist.id!=source.id }.forEach { p -> TextButton(onClick={mergeTarget=p.playlist}) { Text(p.playlist.name) } }; Spacer(Modifier.height(32.dp)) } }
    val source=mergeSource; val target=mergeTarget
    if(source!=null && target!=null) { val message=stringResource(R.string.merged,source.name,target.name); AlertDialog(onDismissRequest={mergeTarget=null;mergeSource=null},text={Text(stringResource(R.string.confirm_merge,source.name,target.name))},confirmButton={TextButton(onClick={vm.merge(source.id,target.id) { if(it) Toast.makeText(context,message,Toast.LENGTH_SHORT).show() };mergeTarget=null;mergeSource=null}){Text(stringResource(R.string.confirm))}},dismissButton={TextButton(onClick={mergeTarget=null;mergeSource=null}){Text(stringResource(R.string.cancel))}}) }
}
@OptIn(ExperimentalFoundationApi::class)
@Composable fun TrackList(tracks: List<Track>, onClick: (Track)->Unit, onLong: ((Track)->Unit)? = null) { LazyColumn { items(tracks,key={it.id}) { t -> Row(Modifier.fillMaxWidth().combinedClickable(onClick={onClick(t)},onLongClick=if(onLong==null) null else {{onLong(t)}}).padding(8.dp),verticalAlignment=Alignment.CenterVertically) { AsyncImage(model=t.artwork,contentDescription=null,placeholder=painterResource(R.drawable.cover_placeholder),error=painterResource(R.drawable.cover_placeholder),fallback=painterResource(R.drawable.cover_placeholder),modifier=Modifier.size(52.dp)); Column(Modifier.weight(1f).padding(horizontal=8.dp)) { Text(t.title); Text(t.artist) }; Text(duration(t.duration)) } } } }
fun duration(milliseconds: Long): String = String.format(Locale.ROOT,"%02d:%02d",milliseconds/60000,(milliseconds/1000)%60)

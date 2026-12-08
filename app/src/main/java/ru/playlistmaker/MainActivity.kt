package ru.playlistmaker
import android.os.Bundle
import android.content.Intent
import android.media.MediaPlayer
import android.net.Uri
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.clickable
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.ui.Alignment
import coil.compose.AsyncImage
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) { super.onCreate(savedInstanceState); setContent { MaterialTheme { PlaylistHost() } } }
}
enum class Screen { HOME, SEARCH, LIBRARY, SETTINGS, TRACK, PLAYLIST }
fun backFrom(screen: Screen): Screen = when(screen) { Screen.TRACK -> Screen.SEARCH; Screen.PLAYLIST -> Screen.LIBRARY; else -> Screen.HOME }
@OptIn(ExperimentalMaterial3Api::class)
@Composable fun PlaylistHost() {
    var screen by rememberSaveable { mutableStateOf(Screen.HOME) }
    var query by rememberSaveable { mutableStateOf("") }
    val playlists = remember { mutableStateMapOf<String, List<Track>>() }
    var newPlaylist by rememberSaveable { mutableStateOf("") }
    var newDescription by rememberSaveable { mutableStateOf("") }
    var chosenPlaylist by rememberSaveable { mutableStateOf("") }
    var trackParent by remember { mutableStateOf(Screen.SEARCH) }
    val descriptions = remember { mutableStateMapOf<String, String>() }
    var creating by remember { mutableStateOf(false) }
    var selectedTrack by remember { mutableStateOf<Track?>(null) }
    var currentTrack by remember { mutableStateOf<Track?>(null) }
    val favorites = remember { mutableStateMapOf<Long, Track>() }
    var playing by remember { mutableStateOf(false) }
    val player = remember { MediaPlayer() }
    DisposableEffect(Unit) { onDispose { player.release() } }
    val searchViewModel: SearchViewModel = viewModel()
    val searchState by searchViewModel.state.collectAsState()
    fun search() { searchViewModel.search(query) }
    BackHandler(enabled=screen!=Screen.HOME) { screen=if(screen==Screen.TRACK) trackParent else backFrom(screen) }
    Column(Modifier.fillMaxSize().padding(16.dp),verticalArrangement=Arrangement.spacedBy(8.dp)) {
        if(screen==Screen.HOME) {
            Text(stringResource(R.string.app_name),style=MaterialTheme.typography.headlineMedium)
            Button(onClick={screen=Screen.SEARCH}) { Text(stringResource(R.string.search)) }
            Button(onClick={screen=Screen.LIBRARY}) { Text(stringResource(R.string.library)) }
            Button(onClick={screen=Screen.SETTINGS}) { Text(stringResource(R.string.settings)) }
        } else if (screen == Screen.SEARCH) {
            Row(verticalAlignment=Alignment.CenterVertically) {
                OutlinedTextField(query,{query=it},Modifier.weight(1f),label={Text(stringResource(R.string.search))},singleLine=true)
                TextButton(onClick={query=""}) { Text(stringResource(R.string.clear)) }
                Button(onClick={search()}) { Text("⌕") }
            }
            when(val state=searchState) {
                SearchState.Initial -> Unit
                SearchState.Searching -> CircularProgressIndicator()
                SearchState.Fail -> { Text(stringResource(R.string.error)); Button(onClick={searchViewModel.retry()}) { Text(stringResource(R.string.retry)) } }
                is SearchState.Success -> LazyColumn { items(state.tracks,key={it.id}) { track -> Row(Modifier.fillMaxWidth().clickable { currentTrack=track; trackParent=Screen.SEARCH; screen=Screen.TRACK }.padding(8.dp),verticalAlignment=Alignment.CenterVertically) { AsyncImage(model=track.artwork,contentDescription=null,modifier=Modifier.size(52.dp)); Column(Modifier.weight(1f).padding(horizontal=8.dp)) {Text(track.title);Text(track.artist)}; Text(duration(track.duration)) } } }
            }
            Button(onClick={screen=backFrom(screen)}) { Text(stringResource(R.string.back)) }
        } else if (screen == Screen.TRACK) {
            currentTrack?.let { track ->
                AsyncImage(model=track.artwork,contentDescription=null,modifier=Modifier.size(200.dp))
                Text(track.title,style=MaterialTheme.typography.headlineSmall);Text(track.artist);Text(duration(track.duration))
                Button(onClick={ if(playing) { player.pause(); playing=false } else if(track.preview.isNotBlank()) { try { player.reset(); player.setDataSource(track.preview); player.setOnPreparedListener { it.start(); playing=true };player.setOnCompletionListener { playing=false };player.prepareAsync() } catch (_:Exception) { playing=false } } }) { Text(stringResource(if(playing) R.string.pause else R.string.play)) }
                Button(onClick={if(favorites.containsKey(track.id)) favorites.remove(track.id) else favorites[track.id]=track}) { Text(stringResource(if(favorites.containsKey(track.id)) R.string.remove_favorite else R.string.add_favorite)) }
                Button(onClick={selectedTrack=track}) { Text(stringResource(R.string.add_playlist)) }
                Button(onClick={player.reset();playing=false;screen=trackParent}) { Text(stringResource(R.string.back)) }
            }
        } else if (screen == Screen.LIBRARY) {
            Text(stringResource(R.string.playlists), style=MaterialTheme.typography.headlineSmall)
            playlists.forEach { (name, tracks) -> Text("$name (${tracks.size})", modifier=Modifier.fillMaxWidth().clickable { chosenPlaylist=name;screen=Screen.PLAYLIST }.padding(8.dp)) }
            FloatingActionButton(onClick={creating=true}) { Text("+") }
            Button(onClick={screen=backFrom(screen)}) { Text(stringResource(R.string.back)) }
        } else if (screen == Screen.PLAYLIST) {
            Text(chosenPlaylist,style=MaterialTheme.typography.headlineSmall)
            Text(descriptions[chosenPlaylist].orEmpty())
            LazyColumn(Modifier.weight(1f)) { items(playlists[chosenPlaylist].orEmpty(),key={it.id}) { track -> Row(Modifier.fillMaxWidth().clickable { currentTrack=track;trackParent=Screen.PLAYLIST;screen=Screen.TRACK }.padding(8.dp)) { Text(track.title,Modifier.weight(1f));Text(duration(track.duration)) } } }
            Button(onClick={screen=Screen.LIBRARY}) { Text(stringResource(R.string.back)) }
        } else if (screen == Screen.SETTINGS) {
            val context = LocalContext.current
            val share = stringResource(R.string.share_text)
            val address = stringResource(R.string.support_email)
            val subject = stringResource(R.string.email_subject)
            val body = stringResource(R.string.email_body)
            val url = stringResource(R.string.agreement_url)
            Button(onClick={context.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT,share),null))}) { Text(stringResource(R.string.share)) }
            Button(onClick={val intent=Intent(Intent.ACTION_SENDTO,Uri.parse("mailto:"+Uri.encode(address))).putExtra(Intent.EXTRA_SUBJECT,subject).putExtra(Intent.EXTRA_TEXT,body); if(intent.resolveActivity(context.packageManager)!=null) context.startActivity(intent)}) { Text(stringResource(R.string.email)) }
            Button(onClick={val intent=Intent(Intent.ACTION_VIEW,Uri.parse(url)); if(intent.resolveActivity(context.packageManager)!=null) context.startActivity(intent)}) { Text(stringResource(R.string.agreement)) }
            Button(onClick={screen=backFrom(screen)}) { Text(stringResource(R.string.back)) }
        } else {
            Text(stringResource(when(screen) { Screen.SEARCH->R.string.search; Screen.LIBRARY->R.string.library; Screen.SETTINGS->R.string.settings; else->R.string.app_name }))
            Button(onClick={screen=backFrom(screen)}) { Text(stringResource(R.string.back)) }
        }
    }
    if(creating) AlertDialog(onDismissRequest={creating=false},title={Text(stringResource(R.string.new_playlist))},text={Column { OutlinedTextField(newPlaylist,{newPlaylist=it},label={Text(stringResource(R.string.name))});OutlinedTextField(newDescription,{newDescription=it},label={Text(stringResource(R.string.description))}) }},confirmButton={TextButton(enabled=newPlaylist.isNotBlank(),onClick={playlists[newPlaylist.trim()]=emptyList();descriptions[newPlaylist.trim()]=newDescription;newPlaylist="";newDescription="";creating=false}) { Text(stringResource(R.string.save)) }},dismissButton={TextButton(onClick={creating=false}) {Text(stringResource(R.string.cancel))}})
    selectedTrack?.let { track -> ModalBottomSheet(onDismissRequest={selectedTrack=null}) { Text(stringResource(R.string.choose_playlist)); playlists.forEach { (name, tracks) -> TextButton(onClick={playlists[name]=(tracks+track).distinctBy{it.id};selectedTrack=null}) {Text(name)} }; Spacer(Modifier.height(32.dp)) } }
}

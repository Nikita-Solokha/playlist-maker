package ru.playlistmaker
import android.os.Bundle
import android.content.Intent
import android.net.Uri
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.ui.Alignment
import coil.compose.AsyncImage
import kotlinx.coroutines.launch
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
enum class Screen { HOME, SEARCH, LIBRARY, SETTINGS }
fun backFrom(screen: Screen): Screen = if(screen == Screen.HOME) Screen.HOME else Screen.HOME
@Composable fun PlaylistHost() {
    var screen by rememberSaveable { mutableStateOf(Screen.HOME) }
    var query by rememberSaveable { mutableStateOf("") }
    var results by remember { mutableStateOf<List<Track>>(emptyList()) }
    var searching by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    fun search() { if(query.isNotBlank()) scope.launch { searching=true; failed=false; try { results = searchTracks(query) } catch (_:Exception) { failed=true }; searching=false } }
    BackHandler(enabled=screen!=Screen.HOME) { screen=backFrom(screen) }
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
            if(searching) CircularProgressIndicator()
            else if(failed) { Text(stringResource(R.string.error)); Button(onClick={search()}) { Text(stringResource(R.string.retry)) } }
            else LazyColumn { items(results,key={it.id}) { track -> Row(Modifier.fillMaxWidth().padding(8.dp),verticalAlignment=Alignment.CenterVertically) { AsyncImage(model=track.artwork,contentDescription=null,modifier=Modifier.size(52.dp)); Column(Modifier.weight(1f).padding(horizontal=8.dp)) {Text(track.title);Text(track.artist)}; Text(duration(track.duration)) } } }
            Button(onClick={screen=backFrom(screen)}) { Text(stringResource(R.string.back)) }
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
}

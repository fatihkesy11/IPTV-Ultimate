package com.iptv.ultimate

import android.content.Context
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import com.iptv.ultimate.data.Channel
import com.iptv.ultimate.data.PlaylistRepository
import com.iptv.ultimate.data.SeriesItem
import com.iptv.ultimate.data.XtreamRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val Background = Color(0xFF090B12)
private val SurfaceDark = Color(0xFF171B29)
private val Violet = Color(0xFF8065FF)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme(colorScheme = darkColorScheme(primary = Violet, background = Background, surface = SurfaceDark)) {
                IptvHome()
            }
        }
    }
}

@Composable
private fun IptvHome() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val repository = remember { PlaylistRepository() }
    val xtreamRepository = remember { XtreamRepository() }
    val player = remember { ExoPlayer.Builder(context).build() }
    DisposableEffect(Unit) { onDispose { player.release() } }
    var url by remember { mutableStateOf("") }
    var channels by remember { mutableStateOf(emptyList<Channel>()) }
    var seriesItems by remember { mutableStateOf(emptyList<SeriesItem>()) }
    var selectedSeries by remember { mutableStateOf<SeriesItem?>(null) }
    var seriesEpisodes by remember { mutableStateOf(emptyList<Channel>()) }
    var loadingSeries by remember { mutableStateOf(false) }
    var selected by remember { mutableStateOf<Channel?>(null) }
    var search by remember { mutableStateOf("") }
    var selectedType by remember { mutableStateOf("all") }
    var status by remember { mutableStateOf("M3U bağlantınızı ekleyerek başlayın.") }
    var loading by remember { mutableStateOf(false) }
    var checkingStreams by remember { mutableStateOf(false) }
    var addDialog by remember { mutableStateOf(false) }
    var manageDialog by remember { mutableStateOf(false) }
    var savedPlaylistUrls by remember { mutableStateOf(emptyList<String>()) }
    var xtreamDialog by remember { mutableStateOf(false) }
    var xtreamServer by remember { mutableStateOf("") }
    var xtreamUsername by remember { mutableStateOf("") }
    var xtreamPassword by remember { mutableStateOf("") }
    val preferences = remember {
        context.getSharedPreferences("iptv_ultimate", Context.MODE_PRIVATE)
    }

    BackHandler(enabled = selected != null) {
        player.stop()
        selected = null
    }

    LaunchedEffect(Unit) {
        val savedPlaylists = preferences.getStringSet("playlists", emptySet()).orEmpty().toList()
        if (savedPlaylists.isNotEmpty()) {
            loading = true
            status = "Kayıtlı listeler yükleniyor…"
            val restored = mutableListOf<Channel>()
            savedPlaylists.forEach { savedUrl ->
                runCatching { repository.load(savedUrl) }
                    .onSuccess { restored.addAll(it) }
                    .onFailure { status = it.message ?: "Bir kayıtlı liste yüklenemedi." }
            }
            channels = restored.distinctBy { it.url }
            if (channels.isNotEmpty()) status = "${channels.size} kanal hazır."
            else if (status == "Kayıtlı listeler yükleniyor…") status = "Kayıtlı liste bulunamadı."
            loading = false
        }
    }

    Column(Modifier.fillMaxSize().background(Background).padding(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            Icon(Icons.Default.LiveTv, null, tint = Violet, modifier = Modifier.size(34.dp))
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text("IPTV ULTIMATE", color = Color.White, fontSize = 21.sp, fontWeight = FontWeight.Black)
                Text("Tüm yayınların tek yerde", color = Color.LightGray, fontSize = 12.sp)
            }
            FilledTonalIconButton(onClick = { addDialog = true }) { Icon(Icons.Default.Add, "M3U listesi ekle") }
            IconButton(onClick = {
                savedPlaylistUrls = preferences.getStringSet("playlists", emptySet()).orEmpty().toList().sorted()
                manageDialog = true
            }) { Icon(Icons.Default.List, "Listeleri yönet", tint = Color.White) }
            TextButton(onClick = { xtreamDialog = true }) { Text("XTREAM") }
        }
        Spacer(Modifier.height(16.dp))
        if (selected != null) {
            Text(selected!!.name, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 18.sp)
            Spacer(Modifier.height(8.dp))
            AndroidView(
                factory = { viewContext -> PlayerView(viewContext).apply { this.player = player } },
                update = { it.player = player },
                modifier = Modifier.fillMaxWidth().height(220.dp)
            )
        } else {
            Box(Modifier.fillMaxWidth().height(132.dp).background(SurfaceDark, RoundedCornerShape(18.dp)), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(Icons.Default.LiveTv, null, tint = Violet, modifier = Modifier.size(38.dp))
                    Text("Keyifli seyirler", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                    Text(status, color = Color.LightGray, fontSize = 12.sp)
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        OutlinedTextField(
            value = search, onValueChange = { search = it }, modifier = Modifier.fillMaxWidth(),
            singleLine = true, placeholder = { Text("Kanal veya kategori ara") },
            leadingIcon = { Icon(Icons.Default.Search, null) }
        )
        Spacer(Modifier.height(10.dp))
        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(selected = selectedType == "all", onClick = { selectedType = "all" }, label = { Text("Tümü") })
            FilterChip(selected = selectedType == "live", onClick = { selectedType = "live" }, label = { Text("Canlı TV") })
            FilterChip(selected = selectedType == "movie", onClick = { selectedType = "movie" }, label = { Text("Filmler") })
            FilterChip(selected = selectedType == "series", onClick = { selectedType = "series" }, label = { Text("Diziler") })
        }
        if (channels.isNotEmpty()) {
            TextButton(
                enabled = !loading && !checkingStreams,
                onClick = {
                    scope.launch {
                        checkingStreams = true
                        status = "Yayın bağlantıları kontrol ediliyor…"
                        val (available, total) = repository.checkStreams(channels.take(300))
                        status = "$available / $total yayın erişilebilir. İlk 300 yayın kontrol edildi."
                        checkingStreams = false
                    }
                }
            ) {
                if (checkingStreams) CircularProgressIndicator(Modifier.size(16.dp))
                else Text("YAYINLARI TEST ET")
            }
        }
        val visibleChannels = channels.filter {
            (selectedType == "all" || it.mediaType == selectedType) &&
                (it.name.contains(search, true) || it.group.contains(search, true))
        }
        val visibleSeries = seriesItems.filter {
            it.name.contains(search, true) || it.category.contains(search, true)
        }
        val contentCount = if (selectedType == "series") visibleSeries.size else visibleChannels.size
        Text("İÇERİK  •  $contentCount", color = Color.LightGray, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        LazyColumn(verticalArrangement = Arrangement.spacedBy(7.dp), modifier = Modifier.weight(1f)) {
            if (selectedType == "series") {
                items(visibleSeries, key = { "series_${it.id}" }) { series ->
                    Row(
                        Modifier.fillMaxWidth().background(SurfaceDark, RoundedCornerShape(12.dp))
                            .clickable {
                                selectedSeries = series
                                loadingSeries = true
                                seriesEpisodes = emptyList()
                                scope.launch {
                                    runCatching { withContext(Dispatchers.IO) { xtreamRepository.loadSeriesEpisodes(series) } }
                                        .onSuccess { seriesEpisodes = it }
                                        .onFailure { status = it.message ?: "Dizi bölümleri yüklenemedi." }
                                    loadingSeries = false
                                }
                            }.padding(13.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.LiveTv, null, tint = Violet)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(series.name, color = Color.White, fontWeight = FontWeight.SemiBold)
                            Text(series.category, color = Color.LightGray, fontSize = 11.sp)
                        }
                        Text("DİZİ", color = Violet, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                }
            } else items(visibleChannels, key = { it.id }) { channel ->
                Row(
                    Modifier.fillMaxWidth().background(SurfaceDark, RoundedCornerShape(12.dp))
                        .clickable {
                            selected = channel
                            player.setMediaItem(MediaItem.fromUri(Uri.parse(channel.url)))
                            player.prepare()
                            player.play()
                        }.padding(13.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.LiveTv, null, tint = Violet)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(channel.name, color = Color.White, fontWeight = FontWeight.SemiBold)
                        Text(channel.group, color = Color.LightGray, fontSize = 11.sp)
                    }
                    Text(if (channel.mediaType == "movie") "FİLM" else "CANLI", color = Violet, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }

    if (manageDialog) {
        AlertDialog(
            onDismissRequest = { if (!loading) manageDialog = false },
            title = { Text("Kayıtlı M3U listeleri") },
            text = {
                if (savedPlaylistUrls.isEmpty()) {
                    Text("Henüz kayıtlı M3U listesi yok.")
                } else {
                    LazyColumn(Modifier.heightIn(max = 360.dp)) {
                        items(savedPlaylistUrls, key = { it }) { playlistUrl ->
                            Row(
                                Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    playlistUrl,
                                    color = Color.White,
                                    maxLines = 2,
                                    modifier = Modifier.weight(1f),
                                    fontSize = 12.sp
                                )
                                IconButton(
                                    enabled = !loading,
                                    onClick = {
                                        val remaining = savedPlaylistUrls.filterNot { it == playlistUrl }
                                        savedPlaylistUrls = remaining
                                        preferences.edit().putStringSet("playlists", remaining.toSet()).apply()
                                        scope.launch {
                                            loading = true
                                            val restored = mutableListOf<Channel>()
                                            remaining.forEach { savedUrl ->
                                                runCatching { withContext(Dispatchers.IO) { repository.load(savedUrl) } }
                                                    .onSuccess { restored.addAll(it) }
                                            }
                                            channels = restored.distinctBy { it.url }
                                            status = "${remaining.size} kayıtlı liste kaldı."
                                            loading = false
                                        }
                                    }
                                ) {
                                    Icon(Icons.Default.Delete, "Listeyi sil", tint = Color.LightGray)
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { manageDialog = false }) { Text("TAMAM") }
            }
        )
    }

    if (selectedSeries != null) {
        AlertDialog(
            onDismissRequest = { if (!loadingSeries) selectedSeries = null },
            title = { Text(selectedSeries?.name ?: "Dizi bölümleri") },
            text = {
                when {
                    loadingSeries -> Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                    seriesEpisodes.isEmpty() -> Text("Bu dizi için bölüm bulunamadı.")
                    else -> LazyColumn(Modifier.heightIn(max = 360.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(seriesEpisodes, key = { it.id }) { episode ->
                            TextButton(
                                onClick = {
                                    selected = episode
                                    player.setMediaItem(MediaItem.fromUri(Uri.parse(episode.url)))
                                    player.prepare()
                                    player.play()
                                    selectedSeries = null
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(episode.name, color = Color.White)
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { if (!loadingSeries) selectedSeries = null }) { Text("KAPAT") } }
        )
    }

    if (xtreamDialog) {
        AlertDialog(
            onDismissRequest = { if (!loading) xtreamDialog = false },
            title = { Text("Xtream Codes ile giriş") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = xtreamServer, onValueChange = { xtreamServer = it }, label = { Text("Sunucu adresi (http://...)") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri))
                    OutlinedTextField(value = xtreamUsername, onValueChange = { xtreamUsername = it }, label = { Text("Kullanıcı adı") }, singleLine = true)
                    OutlinedTextField(value = xtreamPassword, onValueChange = { xtreamPassword = it }, label = { Text("Şifre") }, singleLine = true, visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation())
                    Text(status, color = Color.LightGray, fontSize = 12.sp)
                }
            },
            confirmButton = {
                TextButton(enabled = !loading, onClick = {
                    scope.launch {
                        loading = true
                        status = "Xtream hesabı doğrulanıyor…"
                        runCatching { withContext(Dispatchers.IO) { xtreamRepository.login(xtreamServer.trim(), xtreamUsername.trim(), xtreamPassword) } }
                            .onSuccess { result ->
                                channels = (channels + result.channels).distinctBy { it.url }
                                seriesItems = (seriesItems + result.series).distinctBy { it.id }
                                status = "Xtream: ${result.accountStatus}. ${result.channels.count { it.mediaType == "live" }} canlı, ${result.channels.count { it.mediaType == "movie" }} film ve ${result.series.size} dizi yüklendi."
                                xtreamPassword = ""
                                xtreamDialog = false
                            }
                            .onFailure { status = it.message ?: "Xtream giriş işlemi başarısız." }
                        loading = false
                    }
                }) { if (loading) CircularProgressIndicator(Modifier.size(18.dp)) else Text("GİRİŞ YAP") }
            },
            dismissButton = { TextButton(enabled = !loading, onClick = { xtreamDialog = false }) { Text("İPTAL") } }
        )
    }
    if (addDialog) {
        AlertDialog(
            onDismissRequest = { if (!loading) addDialog = false },
            title = { Text("M3U listesi ekle") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = url, onValueChange = { url = it },
                        label = { Text("M3U bağlantıları (her satıra bir link)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                        minLines = 2,
                        maxLines = 5
                    )
                    Text(status, color = Color.LightGray, fontSize = 12.sp)
                }
            },
            confirmButton = {
                TextButton(enabled = !loading, onClick = {
                    scope.launch {
                        loading = true
                        status = "Liste indiriliyor ve kontrol ediliyor…"
                        runCatching {
                            val urls = url.split(Regex("[\\r\\n,;]+"))
                                .map { it.trim() }
                                .filter { it.startsWith("http://") || it.startsWith("https://") }
                                .distinct()
                            require(urls.isNotEmpty()) { "En az bir geçerli M3U bağlantısı girin." }
                            val imported = mutableListOf<Channel>()
                            val saved = preferences.getStringSet("playlists", emptySet()).orEmpty().toMutableSet()
                            val failures = mutableListOf<String>()
                            urls.forEach { playlistUrl ->
                                runCatching { repository.load(playlistUrl) }
                                    .onSuccess { imported.addAll(it); saved.add(playlistUrl) }
                                    .onFailure { failures.add(it.message ?: "Liste yüklenemedi.") }
                            }
                            require(imported.isNotEmpty()) {
                                failures.firstOrNull() ?: "Hiçbir listeden kanal alınamadı."
                            }
                            preferences.edit().putStringSet("playlists", saved).apply()
                            channels = (channels + imported).distinctBy { it.url }
                            status = "${urls.size} bağlantı işlendi, ${imported.size} kanal eklendi, ${failures.size} hata."
                            url = ""
                            addDialog = false
                        }.onFailure { status = it.message ?: "Listeler yüklenemedi." }
                        loading = false
                    }
                }) {
                    if (loading) CircularProgressIndicator(Modifier.size(18.dp)) else Text("YÜKLE")
                }
            },
            dismissButton = { TextButton(enabled = !loading, onClick = { addDialog = false }) { Text("İPTAL") } }
        )
    }
}

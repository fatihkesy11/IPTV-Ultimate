package com.iptv.ultimate

import android.content.Context
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.History
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import coil.compose.AsyncImage
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import com.iptv.ultimate.data.Channel
import com.iptv.ultimate.data.PlaylistRepository
import com.iptv.ultimate.data.SeriesItem
import com.iptv.ultimate.data.XtreamRepository
import com.iptv.ultimate.data.XmlTvRepository
import com.iptv.ultimate.data.EpgProgram
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val Background = Color(0xFF080D1B)
private val SurfaceDark = Color(0xFF131B30)
private val Violet = Color(0xFF8B72FF)
private data class PlaylistProfile(val id: String, val name: String, val url: String = "", val type: String = "m3u", val server: String = "", val username: String = "", val encryptedPassword: String = "")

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
    val xmlTvRepository = remember { XmlTvRepository() }
    val player = remember { ExoPlayer.Builder(context).build() }
    DisposableEffect(Unit) { onDispose { player.release() } }
    var url by remember { mutableStateOf("") }
    var channels by remember { mutableStateOf(emptyList<Channel>()) }
    var seriesItems by remember { mutableStateOf(emptyList<SeriesItem>()) }
    var selectedSeries by remember { mutableStateOf<SeriesItem?>(null) }
    var seriesEpisodes by remember { mutableStateOf(emptyList<Channel>()) }
    var loadingSeries by remember { mutableStateOf(false) }
    var selected by remember { mutableStateOf<Channel?>(null) }
    var playbackError by remember { mutableStateOf<String?>(null) }
    var playbackBuffering by remember { mutableStateOf(false) }
    var search by remember { mutableStateOf("") }
    var showSearch by remember { mutableStateOf(false) }
    var selectedType by remember { mutableStateOf("all") }
    var selectedLiveGroup by remember { mutableStateOf("Tümü") }
    var status by remember { mutableStateOf("M3U bağlantınızı ekleyerek başlayın.") }
    var loading by remember { mutableStateOf(false) }
    var checkingStreams by remember { mutableStateOf(false) }
    var addDialog by remember { mutableStateOf(false) }
    var manageDialog by remember { mutableStateOf(false) }
    var profileName by remember { mutableStateOf("") }
    var bulkUrls by remember { mutableStateOf("") }
    var profiles by remember { mutableStateOf(emptyList<PlaylistProfile>()) }
    var activeProfileId by remember { mutableStateOf("") }
    var favoriteIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var recentIds by remember { mutableStateOf<List<String>>(emptyList()) }
    var xtreamDialog by remember { mutableStateOf(false) }
    var xtreamServer by remember { mutableStateOf("") }
    var xtreamUsername by remember { mutableStateOf("") }
    var xtreamPassword by remember { mutableStateOf("") }
    var xtreamProfileName by remember { mutableStateOf("") }
    var epgUrl by remember { mutableStateOf("") }
    DisposableEffect(player) {
        val listener = object : Player.Listener {
            override fun onPlayerError(error: PlaybackException) {
                playbackError = error.localizedMessage ?: "Yayın başlatılamadı. Bağlantıyı kontrol edin."
                playbackBuffering = false
            }
            override fun onPlaybackStateChanged(playbackState: Int) {
                playbackBuffering = playbackState == Player.STATE_BUFFERING
                if (playbackState == Player.STATE_READY) playbackError = null
            }
        }
        player.addListener(listener)
        onDispose { player.removeListener(listener) }
    }
    var epgPrograms by remember { mutableStateOf(emptyList<EpgProgram>()) }
    var epgDialog by remember { mutableStateOf(false) }
    var loadingEpg by remember { mutableStateOf(false) }
    val preferences = remember {
        context.getSharedPreferences("iptv_ultimate", Context.MODE_PRIVATE)
    }

    LaunchedEffect(activeProfileId) {
        if (activeProfileId.isNotBlank()) {
            favoriteIds = preferences.getStringSet("favorites_$activeProfileId", emptySet()).orEmpty().toSet()
            recentIds = preferences.getString("recent_$activeProfileId", "").orEmpty().split("|").filter { it.isNotBlank() }.take(30)
        } else { favoriteIds = emptySet(); recentIds = emptyList() }
    }

    BackHandler(enabled = selected != null) {
        player.stop()
        selected = null
    }

    LaunchedEffect(Unit) {
        val json = preferences.getString("playlist_profiles", null)
        val loaded = mutableListOf<PlaylistProfile>()
        if (!json.isNullOrBlank()) runCatching {
            val array = org.json.JSONArray(json)
            for (i in 0 until array.length()) { val item = array.getJSONObject(i); loaded += PlaylistProfile(item.getString("id"), item.getString("name"), item.optString("url"), item.optString("type", "m3u"), item.optString("server"), item.optString("username"), item.optString("encryptedPassword")) }
        }
        if (loaded.isEmpty()) {
            preferences.getStringSet("playlists", emptySet()).orEmpty().sorted().forEachIndexed { index, oldUrl -> loaded += PlaylistProfile("legacy_$index", "Liste ${index + 1}", oldUrl) }
            if (loaded.isNotEmpty()) preferences.edit().putString("playlist_profiles", profilesToJson(loaded)).apply()
        }
        profiles = loaded
        val savedActive = preferences.getString("active_profile_id", "").orEmpty()
        activeProfileId = loaded.firstOrNull { it.id == savedActive }?.id ?: loaded.firstOrNull()?.id.orEmpty()
        loaded.firstOrNull { it.id == activeProfileId }?.let { active ->
            loading = true; status = "${active.name} yükleniyor…"
            runCatching {
                if (active.type == "xtream") {
                    val password = ProfilePasswordVault.decrypt(active.encryptedPassword)
                    withContext(Dispatchers.IO) { xtreamRepository.login(active.server, active.username, password) }
                } else null
            }.onSuccess { result ->
                if (active.type == "xtream" && result != null) { channels = result.channels; seriesItems = result.series; status = "${active.name}: ${result.channels.size} içerik yüklendi." }
                else runCatching { repository.load(active.url) }.onSuccess { channels = it; seriesItems = emptyList(); status = "${active.name}: ${it.size} içerik yüklendi." }.onFailure { status = it.message ?: "Profil yüklenemedi." }
            }.onFailure { status = it.message ?: "Profil yüklenemedi." }
            loading = false
        }
    }

    LaunchedEffect(activeProfileId) {
        val savedEpgUrl = preferencesEpgUrl(context, activeProfileId)
        if (savedEpgUrl.isNotBlank()) preferencesEpgSave(context, activeProfileId, savedEpgUrl)
        epgUrl = savedEpgUrl
        epgPrograms = emptyList()
        if (savedEpgUrl.isNotBlank()) {
            runCatching { xmlTvRepository.load(savedEpgUrl) }
                .onSuccess { if (activeProfileId.isNotBlank()) epgPrograms = it }
                .onFailure { status = it.message ?: "EPG yüklenemedi." }
        }
    }

    val playChannel: (Channel) -> Unit = { channel ->
        recentIds = (listOf(channel.id) + recentIds.filterNot { it == channel.id }).take(30)
        if (activeProfileId.isNotBlank()) preferences.edit().putString("recent_$activeProfileId", recentIds.joinToString("|")).apply()
        selected = channel
        playbackError = null
        playbackBuffering = true
        player.setMediaItem(MediaItem.fromUri(Uri.parse(channel.url)))
        player.prepare()
        player.play()
    }
    val liveItems = channels.filter { it.mediaType == "live" }
    val movieItems = channels.filter { it.mediaType == "movie" }
    val episodeItems = channels.filter { it.mediaType == "episode" }
    val recentItems = recentIds.mapNotNull { id -> channels.firstOrNull { it.id == id } }
    val favoriteItems = channels.filter { it.id in favoriteIds }
    val visibleChannels = channels.filter { (selectedType == "all" || (selectedType == "favorites" && it.id in favoriteIds) || (selectedType == "recent" && it.id in recentIds) || (selectedType == "series" && it.mediaType == "episode") || it.mediaType == selectedType) && (it.name.contains(search, true) || it.group.contains(search, true)) }.sortedBy { if (selectedType == "recent") recentIds.indexOf(it.id).let { index -> if (index < 0) Int.MAX_VALUE else index } else 0 }
    val visibleSeries = seriesItems.filter { it.name.contains(search, true) || it.category.contains(search, true) }

    Column(Modifier.fillMaxSize().background(Color(0xFF080D1B))) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 22.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Row {
                    Text("IPTV", color = Color.White, fontSize = 27.sp, fontWeight = FontWeight.Black, letterSpacing = 1.sp)
                    Text(" ULTIMATE", color = Color(0xFF8065FF), fontSize = 27.sp, fontWeight = FontWeight.Black, letterSpacing = 1.sp)
                }
                Text("SINIRSIZ EĞLENCE DÜNYASI", color = Color(0xFF9AAAC8), fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
            }
            IconButton(onClick = { showSearch = !showSearch; if (!showSearch) search = "" }) { Icon(Icons.Default.Search, "Ara", tint = if (showSearch) Violet else Color.White) }
            IconButton(onClick = {
                profiles = profiles.toList()
                manageDialog = true
            }) { Icon(Icons.Default.List, "Listeleri yönet", tint = Color.White) }
            FilledTonalButton(onClick = { addDialog = true }, colors = ButtonDefaults.filledTonalButtonColors(containerColor = Color(0xFF202B49), contentColor = Color.White)) {
                Icon(Icons.Default.Add, null, modifier = Modifier.size(16.dp)); Spacer(Modifier.width(4.dp)); Text("Ekle", fontSize = 13.sp)
            }
        }
        if (showSearch) {
            OutlinedTextField(
                value = search, onValueChange = { search = it }, modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp),
                singleLine = true, placeholder = { Text("Film, kanal veya kategori ara…") }, leadingIcon = { Icon(Icons.Default.Search, null) },
                colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = Color(0xFF8065FF), unfocusedBorderColor = Color(0xFF354363), focusedTextColor = Color.White, unfocusedTextColor = Color.White, focusedContainerColor = Color(0xFF121B30), unfocusedContainerColor = Color(0xFF121B30))
            )
        }
        if (selectedType != "all" || showSearch) {
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("all" to "Ana Sayfa", "live" to "Canlı TV", "movie" to "Filmler", "series" to "Diziler", "favorites" to "Favoriler", "recent" to "Son izlenenler", "guide" to "TV Rehberi").forEach { pair ->
                    FilterChip(selected = selectedType == pair.first, onClick = { selectedType = pair.first }, label = { Text(pair.second) }, colors = FilterChipDefaults.filterChipColors(selectedContainerColor = Violet, selectedLabelColor = Color.White, labelColor = Color.LightGray))
                }
            }
        }
        if (selected != null) {
            val activeItem = selected!!
            val playbackQueue = if (activeItem.mediaType == "episode") seriesEpisodes else channels.filter { it.mediaType == activeItem.mediaType }
            val activeIndex = playbackQueue.indexOfFirst { it.id == activeItem.id }
            val previousItem = playbackQueue.getOrNull(activeIndex - 1)
            val nextItem = playbackQueue.getOrNull(activeIndex + 1)
            Column(Modifier.fillMaxSize().padding(horizontal = 18.dp, vertical = 8.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(activeItem.name, color = Color.White, fontSize = 19.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(activeItem.group.ifBlank { "IPTV Ultimate" }, color = Color(0xFF9AAAC8), fontSize = 12.sp)
                    }
                    TextButton(onClick = { player.stop(); selected = null }) { Text("KAPAT", color = Color(0xFF8065FF), fontWeight = FontWeight.Bold) }
                }
                AndroidView(
                    factory = { c -> PlayerView(c).apply {
                        this.player = player
                        useController = true
                        controllerShowTimeoutMs = 4000
                        setShowBuffering(PlayerView.SHOW_BUFFERING_WHEN_PLAYING)
                    } },
                    update = { view ->
                        view.player = player
                        view.useController = true
                    },
                    modifier = Modifier.fillMaxWidth().weight(1f)
                )
                if (playbackBuffering) {
                    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                        CircularProgressIndicator(Modifier.size(16.dp), color = Violet, strokeWidth = 2.dp)
                        Spacer(Modifier.width(9.dp))
                        Text("Yayın yükleniyor…", color = Color(0xFFB9C7E4), fontSize = 12.sp)
                    }
                }
                playbackError?.let { message ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp).background(Color(0xFF3A1D2A), RoundedCornerShape(10.dp)).padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(message, Modifier.weight(1f), color = Color(0xFFFFC4C4), fontSize = 12.sp, maxLines = 3, overflow = TextOverflow.Ellipsis)
                        TextButton(onClick = {
                            playbackError = null
                            playbackBuffering = true
                            player.setMediaItem(MediaItem.fromUri(Uri.parse(activeItem.url)))
                            player.prepare()
                            player.play()
                        }) { Text("TEKRAR DENE", color = Color.White, fontWeight = FontWeight.Bold) }
                    }
                }
                Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    TextButton(enabled = previousItem != null, onClick = { previousItem?.let(playChannel) }) {
                        Text("‹  ÖNCEKİ", color = if (previousItem != null) Color.White else Color.Gray)
                    }
                    Text("${if (activeIndex >= 0) activeIndex + 1 else 1} / ${playbackQueue.size}", color = Color(0xFF9AAAC8), fontSize = 12.sp)
                    TextButton(enabled = nextItem != null, onClick = { nextItem?.let(playChannel) }) {
                        Text("SONRAKİ  ›", color = if (nextItem != null) Color.White else Color.Gray)
                    }
                }
            }
        } else {
            LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(20.dp)) {
                if (selectedType == "all" && search.isBlank()) {
                    item {
                        val activeProfile = profiles.firstOrNull { it.id == activeProfileId }
                        Column(Modifier.fillMaxWidth().padding(horizontal = 18.dp).background(Brush.linearGradient(listOf(Color(0xFF392B70), Color(0xFF1A2A4A), Color(0xFF101A30))), RoundedCornerShape(22.dp)).border(1.dp, Color(0xFF6554A8), RoundedCornerShape(22.dp)).padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Surface(color = Color(0xFF8065FF), shape = RoundedCornerShape(6.dp)) { Text("IPTV ULTIMATE", Modifier.padding(horizontal = 9.dp, vertical = 5.dp), color = Color.White, fontSize = 9.sp, fontWeight = FontWeight.Black, letterSpacing = 1.sp) }
                                Spacer(Modifier.weight(1f))
                                Text(if (activeProfile != null) "BAĞLI PROFİL" else "HOŞ GELDİN", color = Color(0xFFD4CCFF), fontSize = 9.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                            }
                            Text(if (activeProfile != null) "Eğlenceye kaldığın yerden devam et." else "Tüm eğlence tek yerde.", color = Color.White, fontSize = 25.sp, lineHeight = 30.sp, fontWeight = FontWeight.Black)
                            Text(if (activeProfile != null) activeProfile.name + " • " + channels.size + " içerik hazır" else "Canlı yayınlarını, filmlerini ve dizilerini tek ekrandan keşfet.", color = Color(0xFFC0C9E0), fontSize = 12.sp)
                            Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                                Button(onClick = { selectedType = if (liveItems.isNotEmpty()) "live" else "movie" }, colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF8065FF)), shape = RoundedCornerShape(10.dp)) { Icon(Icons.Default.PlayArrow, null, Modifier.size(18.dp)); Spacer(Modifier.width(5.dp)); Text("ŞİMDİ KEŞFET", fontWeight = FontWeight.Bold, fontSize = 11.sp) }
                                OutlinedButton(onClick = { if (activeProfile == null) addDialog = true else manageDialog = true }, shape = RoundedCornerShape(10.dp), border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF9B8BE0))) { Text(if (activeProfile == null) "LİSTE EKLE" else "PROFİLLER", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold) }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) { Text("● " + liveItems.size + " CANLI", color = Color(0xFFD7D0FF), fontSize = 10.sp, fontWeight = FontWeight.Bold); Text("● " + movieItems.size + " FİLM", color = Color(0xFFD7D0FF), fontSize = 10.sp, fontWeight = FontWeight.Bold); Text("● " + (seriesItems.size + episodeItems.size) + " DİZİ", color = Color(0xFFD7D0FF), fontSize = 10.sp, fontWeight = FontWeight.Bold) }
                        }
                    }
                    item {
                        Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text("KATEGORİLER", color = Color(0xFF9AAAC8), fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                HomeSectionCard("CANLI TV", "Canlı yayınlar", liveItems.size.toString() + " kanal", Icons.Default.LiveTv, Modifier.weight(1f)) { selectedType = "live" }
                                HomeSectionCard("FİLMLER", "Film arşivi", movieItems.size.toString() + " film", Icons.Default.Movie, Modifier.weight(1f)) { selectedType = "movie" }
                            }
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                HomeSectionCard("DİZİLER", "Dizi arşivi", (seriesItems.size + episodeItems.size).toString() + " dizi/bölüm", Icons.Default.VideoLibrary, Modifier.weight(1f)) { selectedType = "series" }
                                HomeSectionCard("TV REHBERİ", "Program akışı", if (epgPrograms.isEmpty()) "EPG ayarla" else epgPrograms.size.toString() + " program", Icons.Default.List, Modifier.weight(1f)) { selectedType = "guide"; if (epgPrograms.isEmpty()) epgDialog = true }
                            }
                        }
                    }
                    item {
                        val active = profiles.firstOrNull { it.id == activeProfileId }
                        Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp).background(Color(0xFF141F36), RoundedCornerShape(18.dp)).border(1.dp, Color(0xFF293957), RoundedCornerShape(18.dp)).padding(16.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.List, null, tint = Violet, modifier = Modifier.size(22.dp))
                                Spacer(Modifier.width(9.dp))
                                Text("KULLANICI BİLGİLERİ", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Black)
                                Spacer(Modifier.weight(1f))
                                TextButton(onClick = { manageDialog = true }) { Text("YÖNET", color = Color(0xFFB9A8FF)) }
                            }
                            Text(active?.name ?: "Henüz profil eklenmedi", color = Color.White, fontSize = 19.sp, fontWeight = FontWeight.Bold)
                            Text(when (active?.type) { "xtream" -> "Xtream Codes hesabı"; "m3u" -> "M3U oynatma listesi"; else -> "Bağlı kullanıcı bulunmuyor" }, color = Color(0xFFB5C2DF), fontSize = 12.sp)
                            if (active != null) Text(if (active.type == "xtream") "Sunucu: " + active.server + "   •   Kullanıcı: " + active.username else "Kaynak: " + safePlaylistAddress(active.url), color = Color(0xFF9AAAC8), fontSize = 11.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                                Text("${liveItems.size} canlı", color = Color.White, fontSize = 12.sp)
                                Text("${movieItems.size} film", color = Color.White, fontSize = 12.sp)
                                Text("${seriesItems.size} dizi", color = Color.White, fontSize = 12.sp)
                                Text("${profiles.size} liste", color = Color.White, fontSize = 12.sp)
                            }
                            Text(status, color = Color(0xFF9AAAC8), fontSize = 11.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(onClick = { addDialog = true }, colors = ButtonDefaults.buttonColors(containerColor = Violet)) { Icon(Icons.Default.Add, null); Text("Liste ekle") }
                                OutlinedButton(onClick = { xtreamDialog = true }) { Text("Xtream girişi") }
                            }
                        }
                    }
                    if (channels.isNotEmpty()) item {
                        Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text("Yayın kontrolü", Modifier.weight(1f), color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                            TextButton(enabled = !loading && !checkingStreams, onClick = {
                                scope.launch {
                                    checkingStreams = true
                                    status = "Tüm yayınlar kontrol ediliyor…"
                                    try {
                                        if (channels.isEmpty()) {
                                            status = "Kontrol edilecek yayın bulunamadı."
                                        } else {
                                            val result = repository.checkStreams(channels)
                                            status = "${result.first} / ${result.second} yayın erişilebilir. Toplam liste: ${channels.size}."
                                        }
                                    } catch (error: Exception) {
                                        status = error.localizedMessage ?: "Yayın kontrolü tamamlanamadı."
                                    } finally {
                                        checkingStreams = false
                                    }
                                }
                            }) { if (checkingStreams) CircularProgressIndicator(Modifier.size(15.dp), color = Violet) else Text("BAĞLANTILARI TEST ET", color = Color(0xFFB5A3FF), fontSize = 10.sp) }
                        }
                    }
                    if (recentItems.isNotEmpty()) item {
                        PremiumRail("Kaldığın Yerden Devam Et", "SON İZLENENLER", recentItems.take(16), playChannel)
                    }
                    if (favoriteItems.isNotEmpty()) item {
                        PremiumRail("Favorilerin", "SENİN LİSTEN", favoriteItems.take(16), playChannel)
                    }
                    if (movieItems.isNotEmpty()) item {
                        PremiumRail("Öne Çıkan Filmler", "FİLM ARŞİVİ", movieItems.take(16), playChannel)
                    }
                    if (liveItems.isNotEmpty()) item {
                        PremiumRail("Canlı Yayınlar", "ŞİMDİ İZLE", liveItems.take(16), playChannel)
                    }
                    if (episodeItems.isNotEmpty()) item {
                        PremiumRail("Dizi Bölümleri", "M3U DİZİ ARŞİVİ", episodeItems.take(16), playChannel)
                    }
                    if (seriesItems.isNotEmpty()) item {
                        PremiumSeriesRail("Diziler", "DİZİ ARŞİVİ", seriesItems.take(18)) { series ->
                            selectedSeries = series
                            seriesEpisodes = emptyList()
                            loadingSeries = true
                            scope.launch {
                                runCatching { withContext(Dispatchers.IO) { xtreamRepository.loadSeriesEpisodes(series) } }
                                    .onSuccess { seriesEpisodes = it }
                                    .onFailure { status = it.message ?: "Dizi bölümleri yüklenemedi." }
                                loadingSeries = false
                            }
                        }
                    }
                    if (channels.isEmpty() && seriesItems.isEmpty()) item {
                        Text("İçeriklerin görünmesi için bir M3U listesi ekle veya Xtream hesabınla giriş yap.", Modifier.padding(horizontal = 22.dp), color = Color(0xFF9AAAC8), fontSize = 13.sp)
                    }
                } else if (selectedType == "live") {
                    item {
                        LiveTvBrowser(
                            channels = liveItems.filter { selectedLiveGroup == "Tümü" || it.group.ifBlank { "Diğer" } == selectedLiveGroup }
                                .filter { it.name.contains(search, true) || it.group.contains(search, true) },
                            groups = listOf("Tümü") + liveItems.map { it.group.ifBlank { "Diğer" } }.distinct().sorted(),
                            selectedGroup = selectedLiveGroup,
                            favoriteIds = favoriteIds,
                            epgPrograms = epgPrograms,
                            onGroupSelected = { selectedLiveGroup = it },
                            onPlay = playChannel,
                            onFavorite = { channel ->
                                val updated = if (channel.id in favoriteIds) favoriteIds - channel.id else favoriteIds + channel.id
                                favoriteIds = updated
                                if (activeProfileId.isNotBlank()) preferences.edit().putStringSet("favorites_$activeProfileId", updated).apply()
                            }
                        )
                    }
                }else {
                    item { Text(when (selectedType) { "series" -> "DİZİ KÜTÜPHANESİ"; "favorites" -> "FAVORİLERİM"; "recent" -> "SON İZLENENLER"; else -> "İÇERİKLER" }, Modifier.padding(horizontal = 22.dp), color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Black) }
                    if (selectedType == "guide") {
                        item {
                            Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text(if (epgPrograms.isEmpty()) "Program rehberi için XMLTV bağlantısı ekleyin." else epgPrograms.size.toString() + " program yüklendi", Modifier.weight(1f), color = Color.LightGray, fontSize = 12.sp)
                                TextButton(onClick = { epgDialog = true }) { Text("EPG AYARLA", color = Color(0xFFB5A3FF)) }
                            }
                        }
                        items(liveItems, key = { "guide_" + it.id }) { channel ->
                            val matched = epgPrograms.filter { program ->
                                channel.tvgId?.equals(program.channelId, true) == true ||
                                    normalizeEpgName(channel.name) == normalizeEpgName(program.channelName) ||
                                    (channel.tvgId.isNullOrBlank() && normalizeEpgName(channel.name) == normalizeEpgName(program.channelId))
                            }
                            val now = System.currentTimeMillis()
                            val current = matched.firstOrNull { now >= it.startMillis && now < it.stopMillis }
                            val next = matched.firstOrNull { it.startMillis >= now }
                            var guideFocused by remember(channel.id) { mutableStateOf(false) }
                            Column(
                                Modifier.fillMaxWidth().padding(horizontal = 20.dp)
                                    .onFocusChanged { guideFocused = it.isFocused }
                                    .focusable()
                                    .border(if (guideFocused) 2.dp else 1.dp, if (guideFocused) Violet else Color(0xFF293957), RoundedCornerShape(12.dp))
                                    .background(Color(0xFF1B1B22), RoundedCornerShape(12.dp))
                                    .clickable { playChannel(channel) }
                                    .padding(13.dp),
                                verticalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(channel.name, Modifier.weight(1f), color = Color.White, fontWeight = FontWeight.Bold)
                                    Text(channel.group.ifBlank { "CANLI" }, color = Color(0xFF9AAAC8), fontSize = 10.sp, maxLines = 1)
                                }
                                Text(current?.let { formatEpgTime(it.startMillis) + "  " + it.title } ?: "Şu anda program bilgisi yok", color = Color(0xFFE6BD71), fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                if (current != null) {
                                    val progress = ((now - current.startMillis).toFloat() / (current.stopMillis - current.startMillis).coerceAtLeast(1L)).coerceIn(0f, 1f)
                                    Box(Modifier.fillMaxWidth().height(4.dp).background(Color(0xFF354363), RoundedCornerShape(4.dp))) {
                                        Box(Modifier.fillMaxWidth(progress).fillMaxHeight().background(Violet, RoundedCornerShape(4.dp)))
                                    }
                                    Text("${formatEpgTime(current.startMillis)} – ${formatEpgTime(current.stopMillis)}", color = Color(0xFF9AAAC8), fontSize = 10.sp)
                                }
                                Text(next?.let { "SONRAKİ  ${formatEpgTime(it.startMillis)}  ${it.title}" } ?: "Sonraki program bilgisi yok", color = Color.LightGray, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                if (current != null && current.description.isNotBlank()) Text(current.description, color = Color.Gray, fontSize = 12.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                    Text("KANALI İZLE  ›", color = Color(0xFFB9A8FF), fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    } else if (selectedType == "series" && visibleSeries.isNotEmpty()) items(visibleSeries, key = { "series_" + it.id }) { series ->
                        SeriesLibraryRow(series) {
                            selectedSeries = series
                            seriesEpisodes = emptyList()
                            loadingSeries = true
                            scope.launch {
                                runCatching { withContext(Dispatchers.IO) { xtreamRepository.loadSeriesEpisodes(series) } }
                                    .onSuccess { seriesEpisodes = it }
                                    .onFailure { status = it.message ?: "Dizi bölümleri yüklenemedi." }
                                loadingSeries = false
                            }
                        }
                    } else items(visibleChannels, key = { it.id }) { channel ->
                        Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp).background(Color(0xFF1B1B22), RoundedCornerShape(12.dp)).clickable { playChannel(channel) }.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(50.dp).background(Brush.linearGradient(listOf(Color(0xFF68232E), Color(0xFF25212A))), RoundedCornerShape(9.dp)), contentAlignment = Alignment.Center) { Text(channel.name.take(1).uppercase(), color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Black) }
                            Spacer(Modifier.width(12.dp)); Column(Modifier.weight(1f)) { Text(channel.name, color = Color.White, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis); Text(channel.group, color = Color.Gray, fontSize = 14.sp) }
                            Text(if (channel.mediaType == "movie") "FİLM" else "CANLI", color = Color(0xFFB5A3FF), fontSize = 10.sp, fontWeight = FontWeight.Bold)
                            IconButton(onClick = {
                                val updatedFavorites = if (channel.id in favoriteIds) favoriteIds - channel.id else favoriteIds + channel.id
                                favoriteIds = updatedFavorites
                                if (activeProfileId.isNotBlank()) {
                                    preferences.edit().putStringSet("favorites_$activeProfileId", updatedFavorites).apply()
                                }
                            }, modifier = Modifier.size(36.dp)) { Icon(Icons.Default.Star, "Favorilere ekle/çıkar", tint = if (channel.id in favoriteIds) Color(0xFFFFC857) else Color(0xFF777780)) }
                        }
                    }
                }
            }
        }
        Row(Modifier.fillMaxWidth().background(Color(0xFF0B1428)).padding(vertical = 9.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
            listOf("all" to "Ana Sayfa", "live" to "Canlı TV", "movie" to "Filmler", "series" to "Diziler", "guide" to "Rehber").forEach { pair ->
                var navFocused by remember { mutableStateOf(false) }
                Column(Modifier.weight(1f).onFocusChanged { navFocused = it.isFocused }.focusable()
                    .border(if (navFocused) 1.dp else 0.dp, if (navFocused) Violet else Color.Transparent, RoundedCornerShape(8.dp))
                    .clickable { selectedType = pair.first }.padding(3.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(when (pair.first) { "live" -> Icons.Default.LiveTv; "movie" -> Icons.Default.Movie; "series" -> Icons.Default.VideoLibrary; "guide" -> Icons.Default.List; else -> Icons.Default.Home }, pair.second, tint = if (selectedType == pair.first) Violet else Color(0xFF8798B8), modifier = Modifier.size(21.dp))
                    Text(pair.second, color = if (selectedType == pair.first) Color.White else Color(0xFF8798B8), fontSize = 10.sp, maxLines = 1)
                }
            }
        }
    }

    if (manageDialog) {
        AlertDialog(onDismissRequest = { if (!loading) manageDialog = false }, title = { Text("Listelerim ve profillerim") },
            text = {
                if (profiles.isEmpty()) Text("Henüz profil eklenmedi.")
                else LazyColumn(Modifier.heightIn(max = 380.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(profiles, key = { it.id }) { profile ->
                        Row(Modifier.fillMaxWidth().background(if (profile.id == activeProfileId) Color(0xFF30275A) else Color(0xFF172139), RoundedCornerShape(10.dp)).padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(profile.name, color = Color.White, fontWeight = FontWeight.Bold)
                                Text(if (profile.type == "xtream") "${profile.server} • ${profile.username}" else profile.url, color = Color.LightGray, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(if (profile.type == "xtream") "XTREAM HESABI" else "M3U LİSTESİ", color = Color(0xFFB5C2DF), fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                if (profile.id == activeProfileId) Text("ŞU AN SEÇİLİ", color = Color(0xFF8065FF), fontSize = 10.sp, fontWeight = FontWeight.Black)
                            }
                            TextButton(enabled = !loading, onClick = {
                                activeProfileId = profile.id; selectedLiveGroup = "Tümü"; preferences.edit().putString("active_profile_id", profile.id).apply()
                                player.stop()
                                selected = null
                                channels = emptyList()
                                seriesItems = emptyList()
                                seriesEpisodes = emptyList()
                                scope.launch {
                                    loading = true; status = "${profile.name} yükleniyor…"
                                    runCatching {
                                        if (profile.type == "xtream") withContext(Dispatchers.IO) { xtreamRepository.login(profile.server, profile.username, ProfilePasswordVault.decrypt(profile.encryptedPassword)) }
                                        else null
                                    }.onSuccess { result ->
                                        if (profile.type == "xtream" && result != null) { channels = result.channels; seriesItems = result.series; status = "${profile.name}: ${result.channels.size} içerik yüklendi." }
                                        else runCatching { repository.load(profile.url) }.onSuccess { channels = it; seriesItems = emptyList(); status = "${profile.name}: ${it.size} içerik yüklendi." }.onFailure { status = it.message ?: "Profil yüklenemedi." }
                                        selectedType = "all"; manageDialog = false
                                    }.onFailure { status = it.message ?: "Profil yüklenemedi." }
                                    loading = false
                                }
                            }) { Text("SEÇ") }
                            IconButton(enabled = !loading, onClick = {
                                val remaining = profiles.filterNot { it.id == profile.id }; profiles = remaining
                                preferences.edit().putString("playlist_profiles", profilesToJson(remaining)).apply()
                                if (activeProfileId == profile.id) {
                                    activeProfileId = remaining.firstOrNull()?.id.orEmpty(); preferences.edit().putString("active_profile_id", activeProfileId).apply()
                                    scope.launch {
                                        loading = true
                                        val next = remaining.firstOrNull()
                                        if (next == null) { channels = emptyList(); status = "Aktif profil silindi." }
                                        else if (next.type == "xtream") runCatching { withContext(Dispatchers.IO) { xtreamRepository.login(next.server, next.username, ProfilePasswordVault.decrypt(next.encryptedPassword)) } }.onSuccess { channels = it.channels; seriesItems = it.series; status = "${next.name} yüklendi." }.onFailure { channels = emptyList(); seriesItems = emptyList(); status = it.message ?: "Profil yüklenemedi." }
                                        else runCatching { repository.load(next.url) }.onSuccess { channels = it; seriesItems = emptyList(); status = "${next.name} yüklendi." }.onFailure { channels = emptyList(); seriesItems = emptyList(); status = it.message ?: "Profil yüklenemedi." }
                                        loading = false
                                    }
                                }
                            }) { Icon(Icons.Default.Delete, "Profili sil", tint = Color.LightGray) }
                        }
                    }
                }
            }, confirmButton = { TextButton(onClick = { manageDialog = false }) { Text("KAPAT") } })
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
                                    playChannel(episode)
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

    if (epgDialog) {
        AlertDialog(
            onDismissRequest = { if (!loadingEpg) epgDialog = false },
            title = { Text("XMLTV program rehberi") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = epgUrl, onValueChange = { epgUrl = it }, label = { Text("XMLTV / EPG adresi") }, minLines = 2, maxLines = 3, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri))
                    Text("M3U içindeki tvg-id bilgileriyle eşleştirme yapılır; bulunamazsa kanal adı denenir.", color = Color.LightGray, fontSize = 12.sp)
                    if (epgPrograms.isNotEmpty()) Text(epgPrograms.size.toString() + " program yüklü.", color = Color(0xFFE6BD71), fontSize = 14.sp)
                }
            },
            confirmButton = {
                TextButton(enabled = !loadingEpg, onClick = {
                    scope.launch {
                        loadingEpg = true
                        runCatching {
                            val clean = epgUrl.trim()
                            val loaded = xmlTvRepository.load(clean)
                            require(loaded.isNotEmpty()) { "XMLTV içinde program bulunamadı." }
                            epgPrograms = loaded
                            preferencesEpgSave(context, activeProfileId, clean)
                            status = loaded.size.toString() + " EPG programı yüklendi."
                            epgDialog = false
                        }.onFailure { status = it.message ?: "EPG yüklenemedi." }
                        loadingEpg = false
                    }
                }) { if (loadingEpg) CircularProgressIndicator(Modifier.size(16.dp)) else Text("REHBERİ YÜKLE") }
            },
            dismissButton = { TextButton(enabled = !loadingEpg, onClick = { epgDialog = false }) { Text("İPTAL") } }
        )
    }

    if (xtreamDialog) {
        AlertDialog(
            onDismissRequest = { if (!loading) xtreamDialog = false },
            title = { Text("Xtream Codes ile giriş") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = xtreamProfileName, onValueChange = { xtreamProfileName = it }, label = { Text("Profil adı (ör. Spor, Aile)") }, singleLine = true)
                    OutlinedTextField(value = xtreamServer, onValueChange = { xtreamServer = it }, label = { Text("Sunucu adresi (http://...)") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri))
                    OutlinedTextField(value = xtreamUsername, onValueChange = { xtreamUsername = it }, label = { Text("Kullanıcı adı") }, singleLine = true)
                    OutlinedTextField(value = xtreamPassword, onValueChange = { xtreamPassword = it }, label = { Text("Şifre") }, singleLine = true, visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation())
                    Text(status, color = Color.LightGray, fontSize = 14.sp)
                }
            },
            confirmButton = {
                TextButton(enabled = !loading, onClick = {
                    scope.launch {
                        loading = true
                        status = "Xtream hesabı doğrulanıyor…"
                        runCatching { withContext(Dispatchers.IO) { xtreamRepository.login(xtreamServer.trim(), xtreamUsername.trim(), xtreamPassword) } }
                            .onSuccess { result ->
                                val displayName = xtreamProfileName.trim().ifBlank { xtreamUsername.trim() }
                                val profile = PlaylistProfile(java.util.UUID.randomUUID().toString(), displayName, type = "xtream", server = xtreamServer.trim().trimEnd('/'), username = xtreamUsername.trim(), encryptedPassword = ProfilePasswordVault.encrypt(xtreamPassword))
                                val updated = profiles.filterNot { it.type == "xtream" && it.server == profile.server && it.username == profile.username } + profile
                                profiles = updated
                                preferences.edit().putString("playlist_profiles", profilesToJson(updated)).putString("active_profile_id", profile.id).apply()
                                activeProfileId = profile.id
                                channels = result.channels
                                seriesItems = result.series
                                status = "$displayName: ${result.channels.count { it.mediaType == "live" }} canlı, ${result.channels.count { it.mediaType == "movie" }} film ve ${result.series.size} dizi yüklendi."
                                xtreamPassword = ""
                                xtreamProfileName = ""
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
        AlertDialog(onDismissRequest = { if (!loading) addDialog = false }, title = { Text("Toplu M3U bağlantısı ekle") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(value = profileName, onValueChange = { profileName = it }, label = { Text("Profil adı (isteğe bağlı)") }, singleLine = true)
                    OutlinedTextField(value = bulkUrls, onValueChange = { bulkUrls = it }, label = { Text("M3U bağlantıları") }, placeholder = { Text("Her satıra bir bağlantı yapıştırın…") }, minLines = 5, maxLines = 8)
                    Text("Birden fazla M3U adresini alt alta yapıştırabilirsin. Her adres ayrı profil olarak eklenir ve tek tek denenir; çalışan listeler içe aktarılır.", color = Color.LightGray, fontSize = 14.sp)
                    Text(status, color = Color.LightGray, fontSize = 14.sp)
                }
            }, confirmButton = {
                TextButton(enabled = !loading, onClick = {
                    scope.launch {
                        val links = bulkUrls.lines().map { it.trim() }.filter { it.isNotBlank() }.distinct()
                        loading = true
                        var importedCount = 0
                        var failedCount = 0
                        val updated = profiles.toMutableList()
                        var lastImportedChannels = emptyList<Channel>()
                        val errors = mutableListOf<String>()
                        links.forEachIndexed { index, link ->
                            status = "${index + 1}/${links.size} bağlantı kontrol ediliyor…"
                            try {
                                require(link.startsWith("http://") || link.startsWith("https://")) { "Geçersiz adres" }
                                val imported = withContext(Dispatchers.IO) { repository.load(link) }
                                require(imported.isNotEmpty()) { "Liste boş" }
                                val baseName = profileName.trim().ifBlank { "Liste" }
                                val displayName = if (links.size == 1 && profileName.isNotBlank()) baseName else "$baseName ${index + 1}"
                                updated += PlaylistProfile(java.util.UUID.randomUUID().toString(), displayName, link)
                                lastImportedChannels = imported
                                importedCount++
                            } catch (error: Exception) {
                                failedCount++
                                errors += "Bağlantı ${index + 1}: ${error.message ?: "yüklenemedi"}"
                            }
                        }
                        if (importedCount > 0) {
                            profiles = updated
                            val active = updated.last()
                            activeProfileId = active.id
                            channels = lastImportedChannels
                            seriesItems = emptyList()
                            preferences.edit().putString("playlist_profiles", profilesToJson(updated)).putString("active_profile_id", active.id).apply()
                            selectedType = "all"
                            selectedLiveGroup = "Tümü"
                            status = "$importedCount liste eklendi" + if (failedCount > 0) ", $failedCount bağlantı başarısız." else "."
                            addDialog = false
                            bulkUrls = ""
                            profileName = ""
                        } else {
                            status = if (links.isEmpty()) "En az bir bağlantı girin." else "Hiçbir bağlantı içe aktarılamadı. " + errors.take(2).joinToString(" • ")
                        }
                        loading = false
                    }
                }) { if (loading) CircularProgressIndicator(Modifier.size(18.dp)) else Text("BAĞLANTILARI TEST ET VE EKLE") }
            }, dismissButton = { TextButton(enabled = !loading, onClick = { addDialog = false }) { Text("İPTAL") } })
    }
}


private fun preferencesEpgUrl(context: Context, profileId: String): String {
    val preferences = context.getSharedPreferences("iptv_ultimate", Context.MODE_PRIVATE)
    if (profileId.isBlank()) return ""
    return preferences.getString("xmltv_url_$profileId", null)
        ?: preferences.getString("xmltv_url", "").orEmpty() // migrate older global EPG setting
}

private fun preferencesEpgSave(context: Context, profileId: String, address: String) {
    if (profileId.isBlank()) return
    context.getSharedPreferences("iptv_ultimate", Context.MODE_PRIVATE).edit()
        .putString("xmltv_url_$profileId", address).apply()
}

private fun safePlaylistAddress(value: String): String = runCatching {
    val uri = Uri.parse(value)
    val host = uri.host ?: return@runCatching "Bağlantı adresi kayıtlı"
    val port = if (uri.port >= 0) ":${uri.port}" else ""
    "${uri.scheme ?: "https"}://$host$port"
}.getOrDefault("Bağlantı adresi kayıtlı")

private fun normalizeEpgName(value: String): String = value.lowercase(Locale.ROOT).filter { it.isLetterOrDigit() }

private fun formatEpgTime(value: Long): String = SimpleDateFormat("HH:mm", Locale("tr", "TR")).format(Date(value))

private fun profilesToJson(profiles: List<PlaylistProfile>): String {
    val array = org.json.JSONArray()
    profiles.forEach { profile -> array.put(org.json.JSONObject().put("id", profile.id).put("name", profile.name).put("url", profile.url).put("type", profile.type).put("server", profile.server).put("username", profile.username).put("encryptedPassword", profile.encryptedPassword)) }
    return array.toString()
}



@Composable
private fun LiveTvBrowser(
    channels: List<Channel>,
    groups: List<String>,
    selectedGroup: String,
    favoriteIds: Set<String>,
    epgPrograms: List<EpgProgram>,
    onGroupSelected: (String) -> Unit,
    onPlay: (Channel) -> Unit,
    onFavorite: (Channel) -> Unit
) {
    val screenWidth = androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp
    val tvLayout = screenWidth >= 600
    Column(Modifier.fillMaxWidth().padding(horizontal = 18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("CANLI TV", color = Color.White, fontSize = 21.sp, fontWeight = FontWeight.Black)
                Text("${channels.size} kanal • ${groups.size - 1} kategori", color = Color(0xFF9AAAC8), fontSize = 12.sp)
            }
            Text("KATEGORİLER", color = Color(0xFFB9A8FF), fontSize = 10.sp, fontWeight = FontWeight.Bold)
        }
        if (tvLayout) {
            Row(Modifier.fillMaxWidth().height(620.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                LazyColumn(
                    Modifier.width(210.dp).fillMaxHeight().background(Color(0xFF111A2D), RoundedCornerShape(14.dp)).padding(8.dp),
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    items(groups, key = { it }) { group ->
                        val active = group == selectedGroup
                        TextButton(
                            onClick = { onGroupSelected(group) },
                            modifier = Modifier.fillMaxWidth().background(if (active) Color(0xFF493B85) else Color.Transparent, RoundedCornerShape(9.dp))
                        ) {
                            Text(group, Modifier.fillMaxWidth(), color = if (active) Color.White else Color(0xFFB7C3DC), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
                LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    items(channels, key = { it.id }) { channel ->
                        LiveChannelRow(channel, channel.id in favoriteIds, epgPrograms, onPlay, onFavorite)
                    }
                }
            }
        } else {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                items(groups, key = { it }) { group ->
                    FilterChip(
                        selected = group == selectedGroup,
                        onClick = { onGroupSelected(group) },
                        label = { Text(group, maxLines = 1) },
                        colors = FilterChipDefaults.filterChipColors(selectedContainerColor = Violet, selectedLabelColor = Color.White, labelColor = Color.LightGray)
                    )
                }
            }
            LazyColumn(Modifier.fillMaxWidth().height(if (screenWidth < 600) 460.dp else 620.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                items(channels, key = { it.id }) { channel ->
                    LiveChannelRow(channel, channel.id in favoriteIds, epgPrograms, onPlay, onFavorite)
                }
            }
        }
        if (channels.isEmpty()) Text("Bu kategoride kanal bulunamadı.", color = Color(0xFF9AAAC8), modifier = Modifier.padding(12.dp))
    }
}

@Composable
private fun LiveChannelRow(
    channel: Channel,
    favorite: Boolean,
    epgPrograms: List<EpgProgram>,
    onPlay: (Channel) -> Unit,
    onFavorite: (Channel) -> Unit
) {
    val now = System.currentTimeMillis()
    val matched = epgPrograms.firstOrNull {
        (channel.tvgId?.equals(it.channelId, true) == true || normalizeEpgName(channel.name) == normalizeEpgName(it.channelName)) &&
            now >= it.startMillis && now < it.stopMillis
    }
    var focused by remember { mutableStateOf(false) }
    Row(
        Modifier.fillMaxWidth().onFocusChanged { focused = it.isFocused }.focusable()
            .border(if (focused) 2.dp else 1.dp, if (focused) Violet else Color(0xFF293957), RoundedCornerShape(12.dp))
            .background(Color(0xFF141F36), RoundedCornerShape(12.dp))
            .clickable { onPlay(channel) }.padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.size(48.dp).background(Color(0xFF202D4C), RoundedCornerShape(9.dp)), contentAlignment = Alignment.Center) {
            if (!channel.logo.isNullOrBlank()) AsyncImage(model = channel.logo, contentDescription = channel.name, modifier = Modifier.fillMaxSize().padding(4.dp), contentScale = ContentScale.Fit)
            else Text(channel.name.take(1).uppercase(), color = Color.White, fontWeight = FontWeight.Black, fontSize = 20.sp)
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(channel.name, color = Color.White, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(matched?.let { "${formatEpgTime(it.startMillis)}  ${it.title}" } ?: channel.group.ifBlank { "Canlı yayın" }, color = Color(0xFF9AAAC8), fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        IconButton(onClick = { onFavorite(channel) }) {
            Icon(Icons.Default.Star, contentDescription = "Favori", tint = if (favorite) Color(0xFFFFD166) else Color(0xFF71809D))
        }
        Icon(Icons.Default.PlayArrow, contentDescription = "Oynat", tint = Violet, modifier = Modifier.size(25.dp))
    }
}

@Composable
private fun HomeSectionCard(title: String, subtitle: String, count: String, icon: androidx.compose.ui.graphics.vector.ImageVector, modifier: Modifier = Modifier, onClick: () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    Column(modifier.height(116.dp).onFocusChanged { focused = it.isFocused }.focusable()
        .border(if (focused) 2.dp else 1.dp, if (focused) Violet else Color(0xFF293957), RoundedCornerShape(16.dp))
        .background(Brush.linearGradient(listOf(Color(0xFF202D4C), Color(0xFF131D33))), RoundedCornerShape(16.dp))
        .clickable(onClick = onClick).padding(13.dp), verticalArrangement = Arrangement.SpaceBetween) {
        Icon(icon, null, tint = Color(0xFFB9A8FF), modifier = Modifier.size(25.dp))
        Column {
            Text(title, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Black)
            Text(subtitle + " • " + count, color = Color(0xFF9AAAC8), fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun PremiumRail(title: String, eyebrow: String, channels: List<Channel>, onPlay: (Channel) -> Unit) {
    Column {
        Row(Modifier.fillMaxWidth().padding(horizontal = 22.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(title, color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            Text(eyebrow, color = Color(0xFFB9C7E4), fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
        }
        LazyRow(contentPadding = PaddingValues(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            items(channels, key = { it.id }) { channel -> PremiumPoster(channel.name, channel.group, when (channel.mediaType) { "movie" -> "FİLM"; "episode" -> "BÖLÜM"; else -> "CANLI" }, channel.logo) { onPlay(channel) } }
        }
    }
}

@Composable
private fun PremiumPoster(title: String, subtitle: String, tag: String, imageUrl: String? = null, onClick: () -> Unit) {
    val screenWidth = androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp
    val tvLayout = screenWidth >= 600
    val posterWidth = if (tvLayout) 176.dp else 148.dp
    val posterHeight = if (tvLayout) 218.dp else 184.dp
    var focused by remember { mutableStateOf(false) }
    Column(
        Modifier.width(posterWidth).onFocusChanged { focused = it.isFocused }.focusable()
            .border(if (focused) 2.dp else 1.dp, if (focused) Color(0xFF8065FF) else Color(0xFF344363), RoundedCornerShape(12.dp))
            .background(Color(0xFF172139), RoundedCornerShape(12.dp)).clickable(onClick = onClick)
    ) {
        Box(Modifier.fillMaxWidth().height(posterHeight).background(Brush.linearGradient(listOf(Color(0xFF45347D), Color(0xFF24365A), Color(0xFF111B30))), RoundedCornerShape(topStart = 11.dp, topEnd = 11.dp))) {
            if (!imageUrl.isNullOrBlank()) {
                AsyncImage(model = imageUrl, contentDescription = title, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            } else {
                Text(title.take(1).uppercase(), Modifier.align(Alignment.Center), color = Color(0x55FFFFFF), fontSize = if (tvLayout) 92.sp else 82.sp, fontWeight = FontWeight.Black)
            }
            Surface(Modifier.align(Alignment.TopStart).padding(8.dp), color = Color(0xFF8065FF), shape = RoundedCornerShape(4.dp)) {
                Text(tag, Modifier.padding(horizontal = 7.dp, vertical = 4.dp), color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Black)
            }
            Icon(Icons.Default.PlayArrow, null, Modifier.align(Alignment.BottomEnd).padding(8.dp).size(26.dp), tint = Color.White)
        }
        Column(Modifier.padding(horizontal = 10.dp, vertical = 9.dp)) {
            Text(title, color = Color.White, fontSize = if (tvLayout) 16.sp else 14.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(subtitle, color = Color(0xFF9AAAC8), fontSize = if (tvLayout) 13.sp else 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}


@Composable
private fun PremiumSeriesRail(
    title: String,
    eyebrow: String,
    series: List<SeriesItem>,
    onOpen: (SeriesItem) -> Unit
) {
    val screenWidth = androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp
    val tvLayout = screenWidth >= 600
    Column {
        Row(Modifier.fillMaxWidth().padding(horizontal = 22.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(title, color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            Text(eyebrow, color = Color(0xFFB9C7E4), fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
        }
        LazyRow(contentPadding = PaddingValues(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            items(series, key = { "series_poster_" + it.id }) { item ->
                SeriesPoster(item, tvLayout, onOpen)
            }
        }
    }
}

@Composable
private fun SeriesLibraryRow(series: SeriesItem, onOpen: () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 20.dp)
            .onFocusChanged { focused = it.isFocused }.focusable()
            .border(if (focused) 2.dp else 1.dp, if (focused) Violet else Color(0xFF293957), RoundedCornerShape(14.dp))
            .background(Color(0xFF141F36), RoundedCornerShape(14.dp))
            .clickable(onClick = onOpen).padding(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.size(width = 76.dp, height = 92.dp).background(Color(0xFF202D4C), RoundedCornerShape(9.dp)), contentAlignment = Alignment.Center) {
            if (!series.cover.isNullOrBlank()) {
                AsyncImage(model = series.cover, contentDescription = series.name, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            } else {
                Text(series.name.take(1).uppercase(), color = Color.White, fontSize = 28.sp, fontWeight = FontWeight.Black)
            }
        }
        Spacer(Modifier.width(13.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Text(series.name, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 15.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(series.category, color = Color(0xFF9AAAC8), fontSize = 12.sp)
            Text("BÖLÜMLERİ GÖR  ›", color = Color(0xFFB9A8FF), fontSize = 10.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun SeriesPoster(series: SeriesItem, tvLayout: Boolean, onOpen: (SeriesItem) -> Unit) {
    val width = if (tvLayout) 176.dp else 148.dp
    val height = if (tvLayout) 218.dp else 184.dp
    var focused by remember { mutableStateOf(false) }
    Column(
        Modifier.width(width).onFocusChanged { focused = it.isFocused }.focusable()
            .border(if (focused) 2.dp else 1.dp, if (focused) Violet else Color(0xFF293957), RoundedCornerShape(13.dp))
            .background(Color(0xFF141F36), RoundedCornerShape(13.dp))
            .clickable { onOpen(series) }
    ) {
        Box(Modifier.fillMaxWidth().height(height).background(Color(0xFF202D4C), RoundedCornerShape(topStart = 13.dp, topEnd = 13.dp)), contentAlignment = Alignment.Center) {
            if (!series.cover.isNullOrBlank()) {
                AsyncImage(model = series.cover, contentDescription = series.name, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            } else {
                Text(series.name.take(1).uppercase(), color = Color(0x55FFFFFF), fontSize = 82.sp, fontWeight = FontWeight.Black)
            }
            Surface(Modifier.align(Alignment.TopStart).padding(8.dp), color = Color(0xFF8065FF), shape = RoundedCornerShape(4.dp)) {
                Text("DİZİ", Modifier.padding(horizontal = 7.dp, vertical = 4.dp), color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Black)
            }
            Icon(Icons.Default.PlayArrow, null, Modifier.align(Alignment.BottomEnd).padding(8.dp).size(26.dp), tint = Color.White)
        }
        Column(Modifier.padding(horizontal = 10.dp, vertical = 9.dp)) {
            Text(series.name, color = Color.White, fontSize = if (tvLayout) 16.sp else 14.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(series.category, color = Color(0xFF9AAAC8), fontSize = if (tvLayout) 13.sp else 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

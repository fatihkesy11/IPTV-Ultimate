package com.iptv.ultimate.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL

class PlaylistRepository {
    suspend fun load(url: String): List<Channel> = withContext(Dispatchers.IO) {
        require(url.startsWith("https://") || url.startsWith("http://")) { "Geçerli bir M3U bağlantısı girin." }
        val connection = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 12000
            readTimeout = 20000
            instanceFollowRedirects = true
            setRequestProperty("User-Agent", "IPTV-Ultimate/1.0")
        }
        try {
            require(connection.responseCode in 200..299) { "Sunucu HTTP ${connection.responseCode} hatası döndürdü." }
            val text = connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            require(text.length <= 20_000_000) { "M3U listesi 20 MB sınırını aşıyor." }
            require(text.contains("#EXTM3U", true)) { "Bağlantı M3U listesi döndürmedi." }
            M3uParser.parse(text).also { require(it.isNotEmpty()) { "Listede kanal bulunamadı." } }
        } finally { connection.disconnect() }
    }
}

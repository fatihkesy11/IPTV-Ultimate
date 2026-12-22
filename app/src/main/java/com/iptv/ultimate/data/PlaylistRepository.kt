package com.iptv.ultimate.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL

class PlaylistRepository {
    suspend fun load(url: String): List<Channel> = withContext(Dispatchers.IO) {
        require(url.startsWith("https://") || url.startsWith("http://")) {
            "Geçerli bir M3U bağlantısı girin."
        }
        val connection = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 12000
            readTimeout = 20000
            instanceFollowRedirects = true
            setRequestProperty("User-Agent", "IPTV-Ultimate/1.0")
        }
        try {
            val code = connection.responseCode
            require(code in 200..299) { "Sunucu HTTP $code hatası döndürdü." }
            val bytes = connection.inputStream.use { it.readNBytes(MAX_PLAYLIST_BYTES + 1) }
            require(bytes.size <= MAX_PLAYLIST_BYTES) { "M3U listesi 20 MB sınırını aşıyor." }
            val text = bytes.toString(Charsets.UTF_8).removePrefix("\uFEFF")
            require(text.contains("#EXTM3U", true)) { "Bağlantı M3U listesi döndürmedi." }
            M3uParser.parse(text).also {
                require(it.isNotEmpty()) { "Listede kanal bulunamadı." }
            }
        } finally {
            connection.disconnect()
        }
    }

    private companion object {
        const val MAX_PLAYLIST_BYTES = 20 * 1024 * 1024
    }
}

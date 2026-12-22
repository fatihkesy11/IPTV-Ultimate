package com.iptv.ultimate.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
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
            val bytes = connection.inputStream.use { input ->
                val output = ByteArrayOutputStream()
                val buffer = ByteArray(8192)
                var total = 0
                while (true) {
                    val count = input.read(buffer)
                    if (count < 0) break
                    total += count
                    require(total <= MAX_PLAYLIST_BYTES) { "M3U listesi 20 MB sınırını aşıyor." }
                    output.write(buffer, 0, count)
                }
                output.toByteArray()
            }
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

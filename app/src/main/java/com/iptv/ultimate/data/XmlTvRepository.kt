package com.iptv.ultimate.data

import android.util.Xml
import org.xmlpull.v1.XmlPullParser
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

data class EpgProgram(
    val channelId: String,
    val title: String,
    val description: String,
    val startMillis: Long,
    val stopMillis: Long,
    val channelName: String = ""
)

class XmlTvRepository {
    suspend fun load(address: String): List<EpgProgram> = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
        require(address.startsWith("https://") || address.startsWith("http://")) { "Geçerli bir XMLTV adresi girin." }
        val connection = (URL(address).openConnection() as HttpURLConnection).apply {
            connectTimeout = 12000
            readTimeout = 20000
            instanceFollowRedirects = true
            setRequestProperty("User-Agent", "IPTV-Ultimate/1.0")
        }
        try {
            require(connection.responseCode in 200..299) { "EPG sunucusu HTTP ${connection.responseCode} hatası döndürdü." }
            val bytes = connection.inputStream.use { input ->
                val output = java.io.ByteArrayOutputStream()
                val buffer = ByteArray(8192)
                var total = 0
                while (true) {
                    val count = input.read(buffer)
                    if (count < 0) break
                    total += count
                    require(total <= 25 * 1024 * 1024) { "XMLTV dosyası 25 MB sınırını aşıyor." }
                    output.write(buffer, 0, count)
                }
                output.toByteArray()
            }
            parse(bytes.toString(Charsets.UTF_8))
        } finally { connection.disconnect() }
    }

    fun parse(xml: String): List<EpgProgram> {
        val parser = Xml.newPullParser()
        parser.setInput(xml.reader())
        val result = mutableListOf<EpgProgram>()
        var event = parser.eventType
        var channelId = ""
        var currentChannelId = ""
        val channelNames = mutableMapOf<String, String>()
        var title = ""
        var description = ""
        var start = 0L
        var stop = 0L
        while (event != XmlPullParser.END_DOCUMENT) {
            when (event) {
                XmlPullParser.START_TAG -> when (parser.name) {
                    "channel" -> currentChannelId = parser.getAttributeValue(null, "id").orEmpty()
                    "display-name" -> if (currentChannelId.isNotBlank()) {
                        val displayName = parser.nextText().trim()
                        if (displayName.isNotBlank() && !channelNames.containsKey(currentChannelId)) channelNames[currentChannelId] = displayName
                    }
                    "programme" -> {
                        channelId = parser.getAttributeValue(null, "channel").orEmpty()
                        start = parseDate(parser.getAttributeValue(null, "start").orEmpty())
                        stop = parseDate(parser.getAttributeValue(null, "stop").orEmpty())
                        title = ""; description = ""
                    }
                    "title" -> if (title.isBlank()) title = parser.nextText().trim()
                    "desc" -> if (description.isBlank()) description = parser.nextText().trim()
                }
                XmlPullParser.END_TAG -> if (parser.name == "programme" && channelId.isNotBlank() && title.isNotBlank() && stop > start) {
                    result += EpgProgram(channelId, title, description, start, stop, channelNames[channelId].orEmpty())
                }
            }
            event = parser.next()
        }
        return result.sortedBy { it.startMillis }
    }

    private fun parseDate(value: String): Long {
        val normalized = value.trim().replace(Regex("\\s+"), " ")
        val pattern = if (normalized.contains(" ")) "yyyyMMddHHmmss Z" else "yyyyMMddHHmmss"
        return runCatching {
            SimpleDateFormat(pattern, Locale.US).apply { isLenient = false }.parse(normalized)?.time ?: 0L
        }.getOrDefault(0L)
    }
}
